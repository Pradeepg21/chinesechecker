package com.satya.chinesechecker.ui

import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.satya.chinesechecker.R
import com.satya.chinesechecker.util.applySystemBarInsets
import com.satya.chinesechecker.util.dpi

/** Shared look & helpers for every screen. */
abstract class BaseActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        // The app is always dark, so force light system-bar icons regardless of the device theme.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
    }

    override fun setContentView(layoutResID: Int) {
        super.setContentView(layoutResID)
        findViewById<View>(R.id.root)?.let { applySystemBarInsets(it) }
    }

    fun openGuide() = startActivity(Intent(this, GuideActivity::class.java))

    /** Uses the generic scrolling layout; returns its content container. */
    fun scrollScreen(title: String, showGuide: Boolean = true): LinearLayout {
        setContentView(R.layout.activity_scroll)
        findViewById<TextView>(R.id.title).text = title
        findViewById<View>(R.id.btnBack).setOnClickListener { onBackPressedDispatcher.onBackPressed() }
        val g = findViewById<View>(R.id.btnGuide)
        if (showGuide) g.setOnClickListener { openGuide() } else g.visibility = View.GONE
        return findViewById(R.id.content)
    }

    // ---------------------------------------------------------- tiny view builders

    fun section(parent: ViewGroup, text: String): TextView = TextView(this).apply {
        setTextAppearance(R.style.CC_Section)
        this.text = text
        setPadding(dpi(4), dpi(20), dpi(4), dpi(8))
        parent.addView(this)
    }

    fun card(parent: ViewGroup): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundResource(R.drawable.bg_card)
        setPadding(dpi(16), dpi(14), dpi(16), dpi(14))
        parent.addView(this, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dpi(10) })
    }

    fun label(parent: ViewGroup, text: CharSequence, sizeSp: Float = 15f, bold: Boolean = false,
              color: Int = ContextCompat.getColor(this, R.color.text_primary)): TextView =
        TextView(this).apply {
            this.text = text; textSize = sizeSp; setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            setLineSpacing(0f, 1.2f)
            parent.addView(this)
        }

    fun secondary(parent: ViewGroup, text: CharSequence, sizeSp: Float = 13f) =
        label(parent, text, sizeSp, color = ContextCompat.getColor(this, R.color.text_secondary))

    /** A row of selectable chips; returns setter for the selected index. */
    fun chipRow(parent: ViewGroup, options: List<String>, selected: Int, onSelect: (Int) -> Unit): (Int) -> Unit {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        parent.addView(row, LinearLayout.LayoutParams(-1, -2))
        val views = ArrayList<TextView>()
        val apply: (Int) -> Unit = { sel ->
            views.forEachIndexed { i, v ->
                v.setBackgroundResource(if (i == sel) R.drawable.bg_chip_active else R.drawable.bg_chip)
                v.setTextColor(ContextCompat.getColor(this, if (i == sel) R.color.gold_light else R.color.text_secondary))
            }
        }
        options.forEachIndexed { i, s ->
            val tv = TextView(this).apply {
                text = s; gravity = Gravity.CENTER; textSize = 15f
                setTypeface(typeface, Typeface.BOLD)
                setPadding(dpi(6), dpi(12), dpi(6), dpi(12))
                setOnClickListener { apply(i); onSelect(i) }
            }
            views.add(tv)
            row.addView(tv, LinearLayout.LayoutParams(0, -2, 1f).apply {
                if (i > 0) marginStart = dpi(8)
            })
        }
        apply(selected)
        return apply
    }

    fun primaryButton(parent: ViewGroup, text: String, icon: Int = 0, onClick: () -> Unit): MaterialButton =
        styledButton(parent, text, icon, true, onClick)

    fun secondaryButton(parent: ViewGroup, text: String, icon: Int = 0, onClick: () -> Unit): MaterialButton =
        styledButton(parent, text, icon, false, onClick)

    private fun styledButton(parent: ViewGroup, text: String, icon: Int, primary: Boolean, onClick: () -> Unit): MaterialButton {
        val b = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonStyle)
        b.text = text
        b.isAllCaps = false
        b.textSize = if (primary) 17f else 15f
        b.minHeight = dpi(54)
        b.cornerRadius = dpi(18)
        if (primary) {
            b.backgroundTintList = ContextCompat.getColorStateList(this, R.color.gold)
            b.setTextColor(ContextCompat.getColor(this, R.color.on_gold))
            b.iconTint = ContextCompat.getColorStateList(this, R.color.on_gold)
            b.setTypeface(b.typeface, Typeface.BOLD)
        } else {
            b.backgroundTintList = ContextCompat.getColorStateList(this, R.color.surface_light)
            b.setTextColor(ContextCompat.getColor(this, R.color.text_primary))
            b.iconTint = ContextCompat.getColorStateList(this, R.color.gold)
            b.strokeColor = ContextCompat.getColorStateList(this, R.color.stroke)
            b.strokeWidth = dpi(1)
        }
        if (icon != 0) b.setIconResource(icon)
        b.setOnClickListener { onClick() }
        parent.addView(b, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dpi(6) })
        return b
    }
}
