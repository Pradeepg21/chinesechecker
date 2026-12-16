package com.satya.chinesechecker.ui

import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import com.google.android.material.materialswitch.MaterialSwitch
import com.satya.chinesechecker.R
import com.satya.chinesechecker.util.Prefs
import com.satya.chinesechecker.util.dpi

class SettingsActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val p = Prefs(this)
        val content = scrollScreen(getString(R.string.settings))

        section(content, "Gameplay")
        val c1 = card(content)
        toggle(c1, "Show possible moves", "Highlight every hole the selected marble can reach.", p.showHints) { p.showHints = it }
        secondary(c1, "Animation speed").setPadding(0, dpi(12), 0, dpi(6))
        chipRow(c1, listOf("Relaxed", "Normal", "Fast"), p.animSpeed) { p.animSpeed = it }

        section(content, "Rules (offline & hosted games)")
        val c2 = card(content)
        toggle(c2, "Anti-blocking rule", "If your target is full and at least one marble there is yours, you finish.", p.antiBlocking) { p.antiBlocking = it }
        toggle(c2, "No parking", "Marbles may hop through, but not stop in, points that are not their home or target.", p.noParking) { p.noParking = it }

        section(content, "Sound & feel")
        val c3 = card(content)
        toggle(c3, "Sound effects", "Marble clicks and win chime.", p.sound) { p.sound = it }
        toggle(c3, "Vibration", "Short haptic feedback on moves.", p.haptics) { p.haptics = it }
    }

    private fun toggle(parent: ViewGroup, title: String, desc: String, value: Boolean, onChange: (Boolean) -> Unit) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dpi(6), 0, dpi(6))
        }
        parent.addView(row)
        val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        row.addView(texts, LinearLayout.LayoutParams(0, -2, 1f))
        label(texts, title, 16f, bold = true)
        secondary(texts, desc, 12f)
        val sw = MaterialSwitch(this).apply { isChecked = value; setOnCheckedChangeListener { _, b -> onChange(b) } }
        row.addView(sw)
        row.setOnClickListener { sw.toggle() }
    }
}
