package com.satya.chinesechecker.ui

import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.core.content.ContextCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.satya.chinesechecker.R
import com.satya.chinesechecker.game.Ai
import com.satya.chinesechecker.game.Board
import com.satya.chinesechecker.game.GameConfig
import com.satya.chinesechecker.game.GameState
import com.satya.chinesechecker.game.PlayerColors
import com.satya.chinesechecker.game.SeatInfo
import com.satya.chinesechecker.game.SeatKind
import com.satya.chinesechecker.net.NetSession
import com.satya.chinesechecker.util.Prefs
import com.satya.chinesechecker.util.Sound
import com.satya.chinesechecker.util.buzz
import com.satya.chinesechecker.util.dpi
import org.json.JSONObject
import java.util.concurrent.Executors

class GameActivity : BaseActivity(), BoardView.Listener, NetSession.Listener {

    companion object {
        const val EXTRA_CONFIG = "config"
        const val EXTRA_RESUME = "resume"
        const val EXTRA_LOCAL_SEAT = "localSeat"
        private val PLACES = arrayOf("1st", "2nd", "3rd", "4th", "5th", "6th")
        private val MEDALS = arrayOf("🥇", "🥈", "🥉", "4.", "5.", "6.")
    }

    private lateinit var config: GameConfig
    private lateinit var state: GameState
    private lateinit var board: BoardView
    private lateinit var statusView: TextView
    private lateinit var playersBox: LinearLayout
    private lateinit var prefs: Prefs
    private lateinit var sound: Sound

    private val history = ArrayList<GameState>()
    private val executor = Executors.newSingleThreadExecutor()
    private var aiGen = 0
    private var busy = false
    private var gameOverShown = false
    private var localSeat = -1
    private var waitingForHost = false

    /** Network moves waiting to be played: (seat, from, to). */
    private val queue = ArrayDeque<Triple<Int, Int, Int>>()

    private val online get() = config.online
    private val isHost get() = config.isHost
    private val localSeats get() = config.seats.indices.filter { config.seats[it].kind == SeatKind.LOCAL }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        sound = Sound(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        if (!loadGame()) { finish(); return }

        setContentView(R.layout.activity_game)
        board = findViewById(R.id.board)
        statusView = findViewById(R.id.status)
        playersBox = findViewById(R.id.players)
        board.listener = this
        board.showHints = prefs.showHints
        board.state = state

        // Turn the board so "my" home is at the bottom when only one person plays on this device.
        val mine = localSeats
        if (online) board.rotateToCorner(state.homeCorner(localSeat))
        else if (mine.size == 1) board.rotateToCorner(state.homeCorner(mine[0]))
        else board.rotateToCorner(3)

        findViewById<TextView>(R.id.title).text = when {
            online && isHost -> "Online • Host"
            online -> "Online Game"
            else -> "${config.numPlayers} Players • Offline"
        }
        findViewById<View>(R.id.btnBack).setOnClickListener { confirmLeave() }
        findViewById<View>(R.id.btnGuide).setOnClickListener { openGuide() }
        val undo = findViewById<View>(R.id.btnUndo)
        if (online) undo.visibility = View.GONE else undo.setOnClickListener { undo() }
        findViewById<View>(R.id.btnHint).setOnClickListener { hint() }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = confirmLeave()
        })

        if (online) NetSession.listener = this
        buildPlayerChips()
        nextTurn()
    }

    private fun loadGame(): Boolean = try {
        if (intent.getBooleanExtra(EXTRA_RESUME, false)) {
            val saved = JSONObject(prefs.savedGame ?: return false)
            config = GameConfig.fromJson(saved.getJSONObject("config"))
            state = GameState.fromJson(saved.getJSONObject("state"))
        } else {
            config = GameConfig.fromJson(JSONObject(intent.getStringExtra(EXTRA_CONFIG)!!))
            state = GameState(config.numPlayers, config.rules)
        }
        localSeat = intent.getIntExtra(EXTRA_LOCAL_SEAT, if (online) 0 else -1)
        true
    } catch (e: Exception) {
        Toast.makeText(this, "Could not load the game", Toast.LENGTH_LONG).show()
        prefs.savedGame = null
        false
    }

    override fun onResume() {
        super.onResume()
        board.showHints = prefs.showHints
    }

    override fun onPause() {
        super.onPause()
        saveGame()
    }

    override fun onDestroy() {
        super.onDestroy()
        aiGen++
        executor.shutdownNow()
        if (::sound.isInitialized) sound.release()
        if (::config.isInitialized && online && isFinishing) {
            if (NetSession.listener === this) NetSession.listener = null
            NetSession.close()
        }
    }

    // ------------------------------------------------------------------ turn flow

    private fun nextTurn() {
        if (isFinishing || isDestroyed) return
        updateHud()
        if (checkGameOver()) return
        val seat = state.current
        val info = config.seats[seat]
        board.interactiveSeat = if (info.kind == SeatKind.LOCAL && !busy && !waitingForHost) seat else -1
        when (info.kind) {
            SeatKind.LOCAL -> if (localSeats.size > 1 && !online) buzz(12)
            SeatKind.AI -> if (!online || isHost) runAi(seat)
            SeatKind.REMOTE -> Unit
        }
        processQueue()
    }

    private fun runAi(seat: Int) {
        val gen = ++aiGen
        val snapshot = state.copy()
        val level = config.seats[seat].level
        val started = SystemClock.uptimeMillis()
        val minThink = when (prefs.animSpeed) { 0 -> 700L; 2 -> 250L; else -> 450L }
        executor.execute {
            val move = try { Ai.chooseMove(snapshot, seat, level) } catch (e: Exception) { null }
            val wait = minThink - (SystemClock.uptimeMillis() - started)
            if (wait > 0) try { Thread.sleep(wait) } catch (_: InterruptedException) { return@execute }
            runOnUiThread {
                if (gen != aiGen || isFinishing || state.current != seat || busy) return@runOnUiThread
                if (move == null) { state.advanceTurn(); nextTurn() } else commitMove(move)
            }
        }
    }

    /** A move decided on this device (local human or AI run here). */
    private fun commitMove(path: IntArray) {
        val seat = state.current
        if (online && !isHost) {
            NetSession.sendToHost(NetSession.msg("move").put("from", path.first()).put("to", path.last()))
            waitingForHost = true
            board.interactiveSeat = -1
            updateHud()
            return
        }
        if (online) NetSession.broadcast(
            NetSession.msg("move").put("seat", seat).put("from", path.first()).put("to", path.last())
        )
        playMove(path)
    }

    private fun playMove(path: IntArray) {
        busy = true
        waitingForHost = false
        board.interactiveSeat = -1
        board.showHint(null)
        if (!online) history.add(state.copy())
        val seat = state.current
        val res = state.applyMove(path)
        updateHud()
        board.animateMove(path, seat, prefs.hopMillis(),
            onLand = { jump -> if (jump) sound.hop() else sound.step(); buzz(if (jump) 8 else 12) },
            onEnd = {
                busy = false
                if (res.finished) announceFinish(seat)
                for (p in res.passedSeats) toast("${config.seats[p].name} has no legal move and passes")
                saveGame()
                nextTurn()
            })
    }

    private fun processQueue() {
        while (!busy && queue.isNotEmpty()) {
            val (seat, from, to) = queue.removeFirst()
            val path = if (state.current == seat && from in 0 until Board.SIZE && state.board[from] == seat)
                state.destinations(from)[to] else null
            if (path == null) continue // stale or illegal: ignore
            if (isHost) commitMove(path) else playMove(path)
        }
    }

    private fun announceFinish(seat: Int) {
        val place = state.finishOrder.indexOf(seat)
        val name = config.seats[seat].name
        if (config.seats[seat].kind == SeatKind.LOCAL) {
            sound.win(); buzz(60)
            toast(if (place == 0) "🏆 $name wins!" else "🎉 $name finished ${PLACES[place]}!")
        } else {
            toast(if (place == 0) "🏆 $name wins!" else "$name finished ${PLACES[place]}")
        }
    }

    private fun checkGameOver(): Boolean {
        if (gameOverShown) return true
        val humansLeft = localSeats.any { !state.isFinished(it) }
        val over = state.isOver || (!online && localSeats.isNotEmpty() && !humansLeft)
        if (!over) return false
        gameOverShown = true
        board.interactiveSeat = -1
        if (!online) prefs.savedGame = null
        statusView.text = "Game over"
        showResults()
        return true
    }

    private fun showResults() {
        val ranking = state.ranking()
        val sb = StringBuilder()
        ranking.forEachIndexed { i, s ->
            val seat = config.seats[s]
            val extra = if (state.isFinished(s)) "" else "  (${state.piecesInTarget(s)}/10 home)"
            sb.append(MEDALS[i]).append("  ").append(seat.name).append(extra).append('\n')
        }
        if (localSeats.contains(ranking[0])) sound.win()
        val b = MaterialAlertDialogBuilder(this)
            .setTitle("🏆  ${config.seats[ranking[0]].name} wins!")
            .setMessage(sb.toString().trim() + "\n\nTotal moves: ${state.moveCount}")
            .setCancelable(false)
            .setNegativeButton("Main menu") { _, _ -> leave() }
            .setNeutralButton("View board", null)
        if (!online) b.setPositiveButton("Play again") { _, _ ->
            startActivity(Intent(this, GameActivity::class.java).putExtra(EXTRA_CONFIG, config.toJson().toString()))
            finish()
        }
        b.show()
    }

    // ------------------------------------------------------------------ user actions

    override fun onMoveChosen(path: IntArray) {
        if (busy || waitingForHost || config.seats[state.current].kind != SeatKind.LOCAL) return
        commitMove(path)
    }

    override fun onPieceSelected(cell: Int, hasMoves: Boolean) {
        if (hasMoves) { sound.select(); buzz(6) } else { sound.error(); toast("This marble can't move right now") }
    }

    private fun undo() {
        if (busy || online) return
        if (history.isEmpty()) { toast("Nothing to undo"); return }
        aiGen++ // cancel any pending computer move
        var restored = history.removeAt(history.size - 1)
        while (history.isNotEmpty() && config.seats[restored.current].kind != SeatKind.LOCAL) {
            restored = history.removeAt(history.size - 1)
        }
        state = restored
        gameOverShown = false
        board.cancelAnimation()
        board.state = state
        saveGame()
        nextTurn()
    }

    private fun hint() {
        val seat = state.current
        if (busy || gameOverShown || config.seats[seat].kind != SeatKind.LOCAL) {
            toast("Hints are available on your turn"); return
        }
        val gen = aiGen
        val snapshot = state.copy()
        executor.execute {
            val m = Ai.chooseMove(snapshot, seat, 2)
            runOnUiThread {
                if (gen == aiGen && !busy && state.current == seat && m != null) {
                    board.showHint(m); sound.select()
                }
            }
        }
    }

    private fun confirmLeave() {
        val msg = when {
            online && isHost -> "Leaving will end the game for everyone."
            online -> "You will leave this online game. The computer will take over your marbles."
            gameOverShown -> null
            else -> "Your game is saved. You can continue it from the main menu."
        }
        if (msg == null) { leave(); return }
        MaterialAlertDialogBuilder(this)
            .setTitle("Leave game?")
            .setMessage(msg)
            .setPositiveButton("Leave") { _, _ -> leave() }
            .setNegativeButton("Stay", null)
            .show()
    }

    private fun leave() {
        if (online) {
            if (isHost) NetSession.broadcast(NetSession.msg("bye"))
            NetSession.listener = null
            NetSession.close()
        }
        val i = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        startActivity(i)
        finish()
    }

    private fun saveGame() {
        if (!::config.isInitialized || online || gameOverShown) return
        prefs.savedGame = JSONObject().put("config", config.toJson()).put("state", state.toJson()).toString()
    }

    // ------------------------------------------------------------------ network

    override fun onMessage(clientId: Int, msg: JSONObject) {
        when (msg.optString("t")) {
            "move" -> {
                val seat = if (isHost) NetSession.clientSeats[clientId] ?: return else msg.getInt("seat")
                queue.addLast(Triple(seat, msg.getInt("from"), msg.getInt("to")))
                processQueue()
            }
            "left" -> if (!isHost) {
                val seat = msg.getInt("seat")
                replaceSeat(seat, config.seats[seat].copy(name = config.seats[seat].name + " (bot)", bot = true))
                toast("${config.seats[seat].name} took over a player who left")
            }
            "bye" -> if (!isHost) hostGone("The host ended the game.")
        }
    }

    override fun onDisconnected(clientId: Int) {
        if (!isHost) { hostGone("Connection to the host was lost."); return }
        val seat = NetSession.clientSeats.remove(clientId) ?: return
        val old = config.seats[seat]
        replaceSeat(seat, SeatInfo(old.name + " (bot)", SeatKind.AI, 1, bot = true))
        NetSession.broadcast(NetSession.msg("left").put("seat", seat))
        toast("${old.name} disconnected – the computer takes over")
        if (state.current == seat && !busy && !gameOverShown) nextTurn()
    }

    private fun replaceSeat(seat: Int, info: SeatInfo) {
        config = config.copy(seats = config.seats.toMutableList().also { it[seat] = info })
        buildPlayerChips(); updateHud()
    }

    private fun hostGone(reason: String) {
        if (isFinishing || gameOverShown) return
        board.interactiveSeat = -1
        MaterialAlertDialogBuilder(this)
            .setTitle("Disconnected")
            .setMessage(reason)
            .setCancelable(false)
            .setPositiveButton("OK") { _, _ -> leave() }
            .show()
    }

    // ------------------------------------------------------------------ HUD

    private val chipViews = ArrayList<Triple<LinearLayout, TextView, TextView>>()

    private fun buildPlayerChips() {
        playersBox.removeAllViews(); chipViews.clear()
        for (s in 0 until config.numPlayers) {
            val chip = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(dpi(10), dpi(6), dpi(12), dpi(6))
            }
            val dot = View(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL; setColor(PlayerColors.BASE[s]); setStroke(dpi(1), 0x88FFFFFF.toInt())
                }
            }
            chip.addView(dot, LinearLayout.LayoutParams(dpi(16), dpi(16)).apply { marginEnd = dpi(8) })
            val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            chip.addView(texts)
            val seat = config.seats[s]
            val name = TextView(this).apply {
                text = seat.name + if (seat.bot) " 🤖" else if (seat.kind == SeatKind.LOCAL && (online || localSeats.size == 1)) " (You)" else ""
                textSize = 13f; setTypeface(typeface, Typeface.BOLD)
                setTextColor(ContextCompat.getColor(this@GameActivity, R.color.text_primary))
                maxLines = 1
            }
            val sub = TextView(this).apply {
                textSize = 11f; setTextColor(ContextCompat.getColor(this@GameActivity, R.color.text_secondary))
            }
            texts.addView(name); texts.addView(sub)
            playersBox.addView(chip, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dpi(8) })
            chipViews.add(Triple(chip, name, sub))
        }
    }

    private fun updateHud() {
        if (!::statusView.isInitialized) return
        for (s in 0 until config.numPlayers) {
            val (chip, _, sub) = chipViews.getOrNull(s) ?: continue
            val active = s == state.current && !gameOverShown && !state.isFinished(s)
            chip.setBackgroundResource(if (active) R.drawable.bg_chip_active else R.drawable.bg_chip)
            val place = state.finishOrder.indexOf(s)
            sub.text = if (place >= 0) "${MEDALS[place]} ${PLACES[place]}" else "${state.piecesInTarget(s)}/10 home"
            chip.alpha = if (place >= 0) 0.75f else 1f
            if (active) chip.post {
                // Keep the active player's chip centred in the strip (in both scroll directions).
                (playersBox.parent as? android.widget.HorizontalScrollView)?.let { sv ->
                    sv.smoothScrollTo((chip.left + chip.width / 2 - sv.width / 2).coerceAtLeast(0), 0)
                }
            }
        }
        findViewById<TextView>(R.id.moveCount)?.text = "Move ${state.moveCount + 1}"
        if (gameOverShown) return
        val seat = state.current
        val info = config.seats[seat]
        val color = PlayerColors.BASE[seat]
        statusView.setTextColor(androidx.core.graphics.ColorUtils.blendARGB(color, android.graphics.Color.WHITE, 0.35f))
        statusView.text = when {
            waitingForHost -> "Sending move…"
            info.kind == SeatKind.LOCAL && (online || localSeats.size == 1) -> "Your turn – tap a marble"
            info.kind == SeatKind.LOCAL -> "${info.name}'s turn"
            info.kind == SeatKind.AI -> "${info.name} is thinking…"
            info.bot -> "${info.name} is thinking…"
            else -> "Waiting for ${info.name}…"
        }
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
}
