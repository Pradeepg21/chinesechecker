package com.satya.chinesechecker.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.Bundle
import android.text.Html
import android.view.View
import android.widget.LinearLayout
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.satya.chinesechecker.R
import com.satya.chinesechecker.game.PlayerColors
import com.satya.chinesechecker.util.dpi
import kotlin.math.min
import kotlin.math.sqrt

/** The rules & help screen. Reachable from every screen, including mid-game, via the ? button. */
class GuideActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val content = scrollScreen(getString(R.string.how_to_play), showGuide = false)

        val sections = listOf(
            R.string.g_objective_t to R.string.g_objective,
            R.string.g_board_t to R.string.g_board,
            R.string.g_players_t to R.string.g_players,
            R.string.g_turn_t to R.string.g_turn,
            R.string.g_win_t to R.string.g_win,
            R.string.g_rules_t to R.string.g_rules,
            R.string.g_controls_t to R.string.g_controls,
            R.string.g_modes_t to R.string.g_modes,
            R.string.g_trouble_t to R.string.g_trouble,
            R.string.g_tips_t to R.string.g_tips
        )
        for ((t, body) in sections) {
            section(content, getString(t))
            val c = card(content)
            label(c, Html.fromHtml(getString(body), Html.FROM_HTML_MODE_COMPACT), 15f)
            if (t == R.string.g_turn_t) {
                val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                c.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dpi(14) })
                for (mode in 0..2) {
                    val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = android.view.Gravity.CENTER_HORIZONTAL }
                    row.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
                    col.addView(MoveDiagram(this, mode), LinearLayout.LayoutParams(-1, dpi(110)))
                    secondary(col, arrayOf("Step", "Hop", "Chain hop")[mode], 12f).gravity = android.view.Gravity.CENTER
                }
            }
        }
        section(content, "Ready?")
        secondary(content, "You can come back to this guide at any time with the ? button, even in the middle of a game – your game will be waiting for you.")
    }

    /** Small illustration of a step, a hop or a chain of hops. */
    private class MoveDiagram(context: Context, private val mode: Int) : View(context) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
            color = ContextCompat.getColor(context, R.color.gold)
        }

        override fun onDraw(canvas: Canvas) {
            val u = min(width / 5.4f, height / 4.9f)
            val cx = width / 2f; val cy = height / 2f
            val h = sqrt(3f) / 2f
            fun pos(q: Int, r: Int) = Pair(cx + (q + r / 2f) * u, cy + r * h * u)
            // background patch
            p.color = 0x33E2B57A
            canvas.drawRoundRect(cx - 2.6f * u, cy - 2.4f * u, cx + 2.6f * u, cy + 2.4f * u, u * 0.4f, u * 0.4f, p)
            val cells = ArrayList<Pair<Int, Int>>()
            for (r in -2..2) for (q in -3..3) {
                val (x, _) = pos(q, r)
                if (x > cx - 2.3f * u && x < cx + 2.3f * u) cells.add(q to r)
            }
            for ((q, r) in cells) { val (x, y) = pos(q, r); p.color = 0xFF3B2414.toInt(); canvas.drawCircle(x, y, u * 0.2f, p) }

            val red = PlayerColors.BASE[0]; val blue = PlayerColors.BASE[1]
            val (path, others) = when (mode) {
                0 -> listOf(-1 to 1, 0 to 1) to listOf<Pair<Int, Int>>()
                1 -> listOf(-1 to 1, 1 to 1) to listOf(0 to 1)
                else -> listOf(-2 to 2, 0 to 2, 2 to 0, 2 to -2) to listOf(-1 to 2, 1 to 1, 2 to -1)
            }
            line.strokeWidth = u * 0.1f
            line.pathEffect = DashPathEffect(floatArrayOf(u * 0.2f, u * 0.15f), 0f)
            val pth = Path()
            path.forEachIndexed { i, (q, r) -> val (x, y) = pos(q, r); if (i == 0) pth.moveTo(x, y) else pth.lineTo(x, y) }
            canvas.drawPath(pth, line)
            for (o in others) marble(canvas, pos(o.first, o.second), blue, u)
            val end = pos(path.last().first, path.last().second)
            line.pathEffect = null; line.strokeWidth = u * 0.07f
            canvas.drawCircle(end.first, end.second, u * 0.33f, line)
            marble(canvas, pos(path.first().first, path.first().second), red, u)
        }

        private fun marble(c: Canvas, at: Pair<Float, Float>, color: Int, u: Float) {
            val (x, y) = at; val r = u * 0.34f
            p.shader = RadialGradient(x - r * 0.35f, y - r * 0.4f, r * 1.4f,
                intArrayOf(ColorUtils.blendARGB(color, Color.WHITE, 0.55f), color, ColorUtils.blendARGB(color, Color.BLACK, 0.55f)),
                floatArrayOf(0f, 0.4f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(x, y, r, p)
            p.shader = null
        }
    }
}
