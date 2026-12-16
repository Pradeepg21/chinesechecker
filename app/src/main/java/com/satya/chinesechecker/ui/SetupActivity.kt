package com.satya.chinesechecker.ui

import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import androidx.core.content.ContextCompat
import com.satya.chinesechecker.R
import com.satya.chinesechecker.game.GameConfig
import com.satya.chinesechecker.game.PlayerColors
import com.satya.chinesechecker.game.SeatInfo
import com.satya.chinesechecker.game.SeatKind
import com.satya.chinesechecker.util.Prefs
import com.satya.chinesechecker.util.dpi

/** Offline game setup: player count and who controls each seat. */
class SetupActivity : BaseActivity() {

    private val counts = listOf(2, 3, 4, 6)
    private var countIdx = 0
    /** Per seat: 0 = human, 1 = easy, 2 = medium, 3 = hard. */
    private val control = intArrayOf(0, 2, 2, 2, 2, 2)
    private val names = Array(6) { "" }
    private lateinit var seatsBox: LinearLayout
    private lateinit var prefs: Prefs

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        names[0] = prefs.playerName
        for (i in 1 until 6) names[i] = PlayerColors.NAMES[i]
        val content = scrollScreen(getString(R.string.play_offline))

        section(content, "Number of players")
        chipRow(content, counts.map { "$it" }, countIdx) { countIdx = it; buildSeats() }

        section(content, "Players")
        secondary(content, "Tap a player's role to switch between Human and Computer. Several humans can share this device (pass & play).")
        seatsBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(seatsBox)
        buildSeats()

        section(content, "Rules")
        val r = prefs.rules()
        secondary(content, "Anti-blocking: " + (if (r.antiBlocking) "On" else "Off") +
                "   •   No parking: " + (if (r.noParking) "On" else "Off") + "\nChange these in Settings.")

        val footer = findViewById<LinearLayout>(R.id.footer)
        footer.visibility = View.VISIBLE
        primaryButton(footer, "Start Game", R.drawable.ic_play) { start() }
    }

    private fun buildSeats() {
        seatsBox.removeAllViews()
        val n = counts[countIdx]
        val levelNames = arrayOf("Human", "Computer • Easy", "Computer • Medium", "Computer • Hard")
        for (s in 0 until n) {
            val c = card(seatsBox)
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            c.addView(row)
            val dot = View(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    colors = intArrayOf(PlayerColors.BASE[s], PlayerColors.BASE[s])
                    setStroke(dpi(2), 0x66FFFFFF)
                }
            }
            row.addView(dot, LinearLayout.LayoutParams(dpi(26), dpi(26)).apply { marginEnd = dpi(12) })
            val name = EditText(this).apply {
                setText(names[s]); textSize = 16f; isSingleLine = true
                setTextColor(ContextCompat.getColor(this@SetupActivity, R.color.text_primary))
                background = null; setPadding(0, 0, 0, 0)
                setOnFocusChangeListener { _, has -> if (!has) names[s] = text.toString().trim().ifEmpty { PlayerColors.NAMES[s] } }
                addTextChangedListener(object : android.text.TextWatcher {
                    override fun afterTextChanged(e: android.text.Editable?) { names[s] = e.toString() }
                    override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
                    override fun onTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
                })
            }
            row.addView(name, LinearLayout.LayoutParams(0, -2, 1f))
            val role = label(row, levelNames[control[s]], 13f, bold = true, color = ContextCompat.getColor(this, R.color.gold_light))
            role.setBackgroundResource(R.drawable.bg_chip)
            role.setPadding(dpi(12), dpi(8), dpi(12), dpi(8))
            role.setCompoundDrawablesRelativeWithIntrinsicBounds(if (control[s] == 0) R.drawable.ic_person else R.drawable.ic_robot, 0, 0, 0)
            role.compoundDrawablePadding = dpi(6)
            role.compoundDrawableTintList = ContextCompat.getColorStateList(this, R.color.gold)
            role.setOnClickListener {
                control[s] = (control[s] + 1) % 4
                buildSeats()
            }
        }
    }

    private fun start() {
        currentFocus?.clearFocus()
        val n = counts[countIdx]
        val seats = (0 until n).map { s ->
            val nm = names[s].trim().ifEmpty { PlayerColors.NAMES[s] }
            if (control[s] == 0) SeatInfo(nm, SeatKind.LOCAL)
            else SeatInfo(nm, SeatKind.AI, control[s] - 1)
        }
        if (control[0] == 0) prefs.playerName = seats[0].name
        val cfg = GameConfig(seats, prefs.rules())
        startActivity(Intent(this, GameActivity::class.java).putExtra(GameActivity.EXTRA_CONFIG, cfg.toJson().toString()))
    }
}
