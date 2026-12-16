package com.satya.chinesechecker.ui

import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.satya.chinesechecker.R
import com.satya.chinesechecker.game.GameConfig
import com.satya.chinesechecker.game.PlayerColors
import com.satya.chinesechecker.game.SeatInfo
import com.satya.chinesechecker.game.SeatKind
import com.satya.chinesechecker.net.Discovery
import com.satya.chinesechecker.net.NetSession
import com.satya.chinesechecker.util.Prefs
import com.satya.chinesechecker.util.dpi
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import org.json.JSONArray
import org.json.JSONObject

/** Online lobby: host a game or join one on the same Wi-Fi network / hotspot. */
class OnlineActivity : BaseActivity(), NetSession.Listener {

    private enum class Mode { MENU, HOSTING, BROWSING, CONNECTING, JOINED }

    private lateinit var prefs: Prefs
    private lateinit var discovery: Discovery
    private lateinit var content: LinearLayout
    private var mode = Mode.MENU
    private var handedOff = false

    // Host lobby
    private val counts = listOf(2, 3, 4, 6)
    private var hostCountIdx = 0
    private var hostPort = 0
    private var aiLevel = 1

    // Client lobby
    private var lobbyNames: List<String?> = emptyList()
    private var mySeat = -1
    private var found: List<Discovery.FoundGame> = emptyList()

    private val permLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { pendingAction?.invoke(); pendingAction = null }
    private var pendingAction: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        discovery = Discovery(this)
        content = scrollScreen(getString(R.string.play_online))
        NetSession.listener = this
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (mode == Mode.MENU) finish() else { leaveLobby(); showMenu() }
            }
        })
        showMenu()
    }

    override fun onDestroy() {
        super.onDestroy()
        discovery.stopAll()
        if (!handedOff) {
            if (NetSession.isHost) NetSession.broadcast(NetSession.msg("bye"))
            if (NetSession.listener === this) NetSession.listener = null
            NetSession.close()
        }
    }

    /** Local-network permission (Android 17+). Runs [action] whatever the answer. */
    private fun withLocalNetwork(action: () -> Unit) {
        val perm = "android.permission.ACCESS_LOCAL_NETWORK"
        if (Build.VERSION.SDK_INT >= 37 && ContextCompat.checkSelfPermission(this, perm) != PackageManager.PERMISSION_GRANTED) {
            pendingAction = action
            try { permLauncher.launch(perm) } catch (_: Exception) { pendingAction = null; action() }
        } else action()
    }

    private fun leaveLobby() {
        discovery.stopAll()
        if (NetSession.isHost) NetSession.broadcast(NetSession.msg("bye"))
        NetSession.close()
        mySeat = -1
    }

    // ------------------------------------------------------------------ screens

    private fun showMenu() {
        mode = Mode.MENU
        findViewById<LinearLayout>(R.id.footer).visibility = View.GONE
        content.removeAllViews()
        section(content, "Your name")
        val name = EditText(this).apply {
            setText(prefs.playerName); isSingleLine = true; textSize = 16f
            setBackgroundResource(R.drawable.bg_input)
            setTextColor(ContextCompat.getColor(this@OnlineActivity, R.color.text_primary))
            setOnFocusChangeListener { _, has -> if (!has) saveName(this) }
        }
        content.addView(name)

        section(content, "Host")
        val c1 = card(content)
        label(c1, "Host a game", 18f, bold = true)
        secondary(c1, "Create a room on this phone. Friends on the same Wi-Fi or connected to your hotspot can join.")
        primaryButton(c1, "Host Game", R.drawable.ic_group) { saveName(name); withLocalNetwork { startHosting() } }

        section(content, "Join")
        val c2 = card(content)
        label(c2, "Join a game", 18f, bold = true)
        secondary(c2, "Find a game hosted by a friend nearby, or enter the host's IP address.")
        primaryButton(c2, "Join Game", R.drawable.ic_wifi) { saveName(name); withLocalNetwork { startBrowsing() } }

        section(content, "Good to know")
        secondary(content, "• All phones must be on the same network (a phone hotspot works best).\n" +
                "• Empty seats are filled by computer players when the host starts.\n" +
                "• If someone disconnects, the computer takes over their marbles.")
    }

    private fun saveName(e: EditText) {
        val n = e.text.toString().trim().take(16)
        if (n.isNotEmpty()) prefs.playerName = n
    }

    // ------------------------------------------------------------------ host

    private fun startHosting() {
        mode = Mode.HOSTING
        content.removeAllViews()
        spinner("Opening room…")
        NetSession.listener = this
        NetSession.startHost { port ->
            if (port == null) { toast("Could not open a network room"); showMenu(); return@startHost }
            hostPort = port
            discovery.advertise("${prefs.playerName}'s game", port)
            renderHostLobby()
        }
    }

    private fun hostNames(): List<String?> {
        val n = counts[hostCountIdx]
        val names = MutableList<String?>(n) { null }
        names[0] = prefs.playerName
        for ((_, seat) in NetSession.clientSeats) if (seat < n) names[seat] = clientNames[seat]
        return names
    }

    private val clientNames = HashMap<Int, String>() // seat -> name

    private fun renderHostLobby() {
        if (mode != Mode.HOSTING) return
        content.removeAllViews()
        section(content, "Room open")
        val c = card(content)
        val ip = NetSession.localIpAddress()
        label(c, if (ip != null) "IP address:  $ip" else "Not connected to Wi-Fi / hotspot", 17f, bold = true,
            color = ContextCompat.getColor(this, R.color.gold_light))
        if (hostPort != NetSession.DEFAULT_PORT) secondary(c, "Port: $hostPort  (friends enter $ip:$hostPort)")
        secondary(c, "Your game is visible to nearby players. They can also type this IP address to join.")

        section(content, "Number of players")
        val joined = NetSession.clientSeats.size
        secondary(content, "Play with 2, 3, 4 or 6. Only friends who join are human players. " +
                "Empty seats are played by the computer. If more friends join than there are seats, the room grows automatically.")
        chipRow(content, counts.map { "$it" }, hostCountIdx) { idx ->
            if (counts[idx] - 1 < joined) { toast("Too many players joined for ${counts[idx]} seats"); renderHostLobby(); return@chipRow }
            hostCountIdx = idx
            compactSeats()
            broadcastLobby(); renderHostLobby()
        }
        val names = hostNames()
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dpi(10), 0, 0) }
        content.addView(list)
        names.forEachIndexed { s, n -> seatRow(list, s, n ?: "Waiting… (computer if empty)", n != null, if (s == 0) "Host" else null) }

        section(content, "Computer players")
        chipRow(content, listOf("Easy", "Medium", "Hard"), aiLevel) { aiLevel = it }

        val footer = findViewById<LinearLayout>(R.id.footer)
        footer.removeAllViews(); footer.visibility = View.VISIBLE
        val total = names.size
        val humans = 1 + joined
        val bots = total - humans
        secondary(footer, if (bots == 0) "$humans players, all human"
            else "$humans human${if (humans > 1) "s" else ""} + $bots computer${if (bots > 1) "s" else ""}").gravity = Gravity.CENTER
        primaryButton(footer, "Start $total-Player Game", R.drawable.ic_play) {
            if (joined == 0) {
                MaterialAlertDialogBuilder(this)
                    .setTitle("No friends have joined yet")
                    .setMessage("Start anyway? All other seats will be played by the computer.")
                    .setPositiveButton("Start") { _, _ -> startOnlineGame() }
                    .setNegativeButton("Wait", null).show()
            } else startOnlineGame()
        }
    }

    private fun seatRow(parent: LinearLayout, seat: Int, text: String, filled: Boolean, tag: String?) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setBackgroundResource(if (filled) R.drawable.bg_chip_active else R.drawable.bg_chip)
            setPadding(dpi(14), dpi(12), dpi(14), dpi(12))
        }
        parent.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dpi(8) })
        row.addView(View(this).apply {
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(PlayerColors.BASE[seat]) }
        }, LinearLayout.LayoutParams(dpi(18), dpi(18)).apply { marginEnd = dpi(12) })
        val t = label(row, text, 15f, bold = filled,
            color = ContextCompat.getColor(this, if (filled) R.color.text_primary else R.color.text_secondary))
        t.layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        if (tag != null) label(row, tag, 12f, color = ContextCompat.getColor(this, R.color.gold))
    }

    /** Re-seat clients into seats 1..k (after a player count change or departure). */
    private fun compactSeats() {
        val ordered = NetSession.clientSeats.entries.sortedBy { it.value }.map { it.key to clientNames[it.value] }
        NetSession.clientSeats.clear(); clientNames.clear()
        ordered.forEachIndexed { i, (id, nm) ->
            NetSession.clientSeats[id] = i + 1; clientNames[i + 1] = nm ?: "Player"
            NetSession.sendTo(id, NetSession.msg("welcome").put("seat", i + 1))
        }
    }

    private fun broadcastLobby() {
        val arr = JSONArray()
        hostNames().forEach { arr.put(it ?: JSONObject.NULL) }
        NetSession.broadcast(NetSession.msg("lobby").put("players", arr))
    }

    private fun startOnlineGame() {
        val n = counts[hostCountIdx]
        val names = hostNames()
        val seatOwner = HashMap<Int, Int>() // seat -> clientId
        for ((id, seat) in NetSession.clientSeats) seatOwner[seat] = id
        val rules = prefs.rules()
        val hostSeats = (0 until n).map { s ->
            when {
                s == 0 -> SeatInfo(prefs.playerName, SeatKind.LOCAL)
                seatOwner.containsKey(s) -> SeatInfo(names[s] ?: "Player", SeatKind.REMOTE)
                else -> SeatInfo("${PlayerColors.NAMES[s]} Bot", SeatKind.AI, aiLevel, bot = true)
            }
        }
        for ((seat, id) in seatOwner) {
            val view = hostSeats.mapIndexed { s, info ->
                SeatInfo(info.name, if (s == seat) SeatKind.LOCAL else SeatKind.REMOTE, info.level, info.bot)
            }
            val cfg = GameConfig(view, rules, online = true, isHost = false)
            NetSession.sendTo(id, NetSession.msg("start").put("config", cfg.toJson()).put("seat", seat))
        }
        discovery.stopAll()
        launchGame(GameConfig(hostSeats, rules, online = true, isHost = true), 0)
    }

    private fun launchGame(cfg: GameConfig, seat: Int) {
        handedOff = true
        NetSession.listener = null // GameActivity attaches; messages are queued meanwhile
        startActivity(Intent(this, GameActivity::class.java)
            .putExtra(GameActivity.EXTRA_CONFIG, cfg.toJson().toString())
            .putExtra(GameActivity.EXTRA_LOCAL_SEAT, seat))
        finish()
    }

    // ------------------------------------------------------------------ join

    private fun startBrowsing() {
        mode = Mode.BROWSING
        findViewById<LinearLayout>(R.id.footer).visibility = View.GONE
        discovery.onChanged = { found = it; if (mode == Mode.BROWSING) renderBrowse() }
        discovery.startDiscovery()
        renderBrowse()
    }

    private fun renderBrowse() {
        content.removeAllViews()
        section(content, "Games nearby")
        if (found.isEmpty()) spinner("Searching your network…")
        for (g in found) {
            secondaryButton(content, "${g.name}   •   ${g.host}", R.drawable.ic_play) { connectTo(g.host, g.port) }
        }
        section(content, "Join by IP address")
        val c = card(content)
        secondary(c, "Ask the host for the IP address shown in their lobby.")
        val ipField = EditText(this).apply {
            hint = "e.g. 192.168.1.5"; isSingleLine = true; textSize = 16f
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            setBackgroundResource(R.drawable.bg_input)
            setTextColor(ContextCompat.getColor(this@OnlineActivity, R.color.text_primary))
            setHintTextColor(0x66FFFFFF)
        }
        c.addView(ipField, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dpi(8) })
        primaryButton(c, "Connect", R.drawable.ic_wifi) {
            val raw = ipField.text.toString().trim()
            if (raw.isEmpty()) { toast("Enter the host's IP address"); return@primaryButton }
            val parts = raw.split(":")
            connectTo(parts[0], parts.getOrNull(1)?.toIntOrNull() ?: NetSession.DEFAULT_PORT)
        }
    }

    private fun connectTo(host: String, port: Int) {
        mode = Mode.CONNECTING
        discovery.stopDiscovery()
        content.removeAllViews()
        spinner("Connecting to $host…")
        NetSession.listener = this
        NetSession.connect(host, port) { ok, err ->
            if (mode != Mode.CONNECTING) return@connect
            if (!ok) { toast("Could not connect: $err"); startBrowsing(); return@connect }
            NetSession.sendToHost(NetSession.msg("hello").put("name", prefs.playerName).put("v", NetSession.PROTOCOL))
        }
    }

    private fun renderJoined() {
        content.removeAllViews()
        section(content, "Joined")
        val c = card(content)
        label(c, "Waiting for the host to start…", 17f, bold = true, color = ContextCompat.getColor(this, R.color.gold_light))
        secondary(c, "Empty seats will be played by the computer.")
        section(content, "Players")
        lobbyNames.forEachIndexed { s, n ->
            seatRow(content, s, n ?: "Empty seat", n != null, when (s) { 0 -> "Host"; mySeat -> "You"; else -> null })
        }
        spinner(null)
    }

    private fun spinner(text: String?) {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(0, dpi(24), 0, dpi(24)) }
        box.addView(ProgressBar(this).apply { isIndeterminate = true; indeterminateTintList = ContextCompat.getColorStateList(this@OnlineActivity, R.color.gold) })
        content.addView(box, LinearLayout.LayoutParams(-1, -2))
        if (text != null) secondary(box, text).gravity = Gravity.CENTER
    }

    // ------------------------------------------------------------------ messages

    override fun onMessage(clientId: Int, msg: JSONObject) {
        when (msg.optString("t")) {
            // host side
            "hello" -> if (NetSession.isHost && mode == Mode.HOSTING) {
                if (msg.optInt("v") != NetSession.PROTOCOL) {
                    NetSession.sendTo(clientId, NetSession.msg("reject").put("reason", "Different app version – please update both phones"))
                    return
                }
                // Room full? Grow it to the next board size (2 → 3 → 4 → 6) so everyone who joins can play.
                if (NetSession.clientSeats.size + 1 >= counts[hostCountIdx] && hostCountIdx < counts.lastIndex) {
                    hostCountIdx++
                    compactSeats()
                }
                val n = counts[hostCountIdx]
                val taken = NetSession.clientSeats.values.toSet()
                val free = (1 until n).firstOrNull { it !in taken }
                if (free == null) {
                    NetSession.sendTo(clientId, NetSession.msg("reject").put("reason", "The game is full"))
                    return
                }
                NetSession.clientSeats[clientId] = free
                clientNames[free] = msg.optString("name", "Player").take(16).ifBlank { "Player" }
                NetSession.sendTo(clientId, NetSession.msg("welcome").put("seat", free))
                broadcastLobby(); renderHostLobby()
                toast("${clientNames[free]} joined")
            }
            // client side
            "welcome" -> { mySeat = msg.getInt("seat"); if (mode == Mode.CONNECTING) mode = Mode.JOINED; renderJoined() }
            "lobby" -> {
                val arr = msg.getJSONArray("players")
                lobbyNames = (0 until arr.length()).map { if (arr.isNull(it)) null else arr.getString(it) }
                if (mode == Mode.JOINED) renderJoined()
            }
            "reject" -> { toast(msg.optString("reason", "Could not join")); NetSession.close(); startBrowsing() }
            "start" -> if (!NetSession.isHost) {
                val cfg = GameConfig.fromJson(msg.getJSONObject("config"))
                launchGame(cfg, msg.getInt("seat"))
            }
            "bye" -> if (!NetSession.isHost) { toast("The host closed the room"); NetSession.close(); showMenu() }
        }
    }

    override fun onDisconnected(clientId: Int) {
        if (NetSession.isHost) {
            val seat = NetSession.clientSeats.remove(clientId) ?: return
            toast("${clientNames.remove(seat) ?: "A player"} left")
            compactSeats(); broadcastLobby(); renderHostLobby()
        } else if (mode == Mode.JOINED || mode == Mode.CONNECTING) {
            toast("Disconnected from host"); showMenu()
        }
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
}
