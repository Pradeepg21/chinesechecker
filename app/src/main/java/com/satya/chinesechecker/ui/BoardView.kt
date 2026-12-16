package com.satya.chinesechecker.ui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.core.graphics.ColorUtils
import com.satya.chinesechecker.game.Board
import com.satya.chinesechecker.game.GameState
import com.satya.chinesechecker.game.PlayerColors
import kotlin.math.*

/** Draws the star board and marbles, handles taps and animates moves. */
class BoardView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    interface Listener {
        fun onMoveChosen(path: IntArray)
        fun onPieceSelected(cell: Int, hasMoves: Boolean)
    }

    var listener: Listener? = null
    var state: GameState? = null
        set(v) { field = v; clearSelection(); computeLayout(); invalidate() }

    /** Seat that may currently be moved by touch, or -1. */
    var interactiveSeat = -1
        set(v) { field = v; if (v < 0) clearSelection(); invalidate() }

    var showHints = true
    /** Highlighted suggestion (from, to) shown in gold. */
    var hint: IntArray? = null
        set(v) { field = v; invalidate() }

    /** Rotation in degrees so a chosen corner sits at the bottom. */
    var boardRotation = 0f
        set(v) { field = v; computeLayout(); invalidate() }

    fun rotateToCorner(corner: Int) { boardRotation = 180f - 60f * corner }

    private var selected = -1
    private var dests: Map<Int, IntArray> = emptyMap()

    // Animation
    private var animPath: IntArray? = null
    private var animSeat = -1
    private var animT = 0f
    private var animator: ValueAnimator? = null
    val isAnimating get() = animator != null

    private var pulse = 0f
    private val pulseAnim = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 1100; repeatCount = ValueAnimator.INFINITE; repeatMode = ValueAnimator.REVERSE
        addUpdateListener { pulse = it.animatedValue as Float; invalidate() }
    }

    // Layout
    private val sx = FloatArray(Board.SIZE)
    private val sy = FloatArray(Board.SIZE)
    private var unit = 1f
    private var cx = 0f
    private var cy = 0f
    private val starPath = Path()
    private val grainPath = Path()
    private val cornerPaths = Array(6) { Path() }

    // Paints
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val woodPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val vignettePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND }
    private val holePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val marblePaints = Array(6) { Paint(Paint.ANTI_ALIAS_FLAG) }
    private val specPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x55000000 }
    private val corner = CornerPathEffect(1f)

    private val holeR get() = unit * 0.27f
    private val marbleR get() = unit * 0.40f

    private fun rot(x: Float, y: Float): PointF {
        val a = Math.toRadians(boardRotation.toDouble())
        val c = cos(a).toFloat(); val s = sin(a).toFloat()
        return PointF(cx + (x * c - y * s) * unit, cy + (x * s + y * c) * unit)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        computeLayout()
    }

    private fun computeLayout() {
        if (width == 0 || height == 0) return
        unit = min(width / 15.4f, height / 17.6f)
        cx = width / 2f; cy = height / 2f
        for (i in 0 until Board.SIZE) {
            val p = rot(Board.px[i], Board.py[i]); sx[i] = p.x; sy[i] = p.y
        }
        // Star outline: alternate tips and inner corners every 30 degrees, padded outward.
        starPath.reset()
        val tipR = 6.928f + 1.55f; val innerR = 4f + 0.92f
        for (k in 0 until 12) {
            val ang = Math.toRadians(-90.0 + 30.0 * k)
            val r = if (k % 2 == 0) tipR else innerR
            val p = rot((r * cos(ang)).toFloat(), (r * sin(ang)).toFloat())
            if (k == 0) starPath.moveTo(p.x, p.y) else starPath.lineTo(p.x, p.y)
        }
        starPath.close()

        // Wood grain, generated once per size with a fixed seed.
        grainPath.reset()
        val rnd = java.util.Random(11)
        var y = cy - 9 * unit
        while (y < cy + 9 * unit) {
            val amp = unit * (0.08f + rnd.nextFloat() * 0.18f)
            val freq = 0.6f + rnd.nextFloat() * 0.8f
            val phase = rnd.nextFloat() * 6f
            var x = cx - 9 * unit
            grainPath.moveTo(x, y)
            while (x < cx + 9 * unit) {
                x += unit * 0.4f
                grainPath.lineTo(x, y + amp * sin((x / unit) * freq + phase))
            }
            y += unit * (0.22f + rnd.nextFloat() * 0.35f)
        }

        for (c in 0 until 6) {
            val tip = Board.tip[c]
            val far = Board.cornerCells[c].filter { Board.distance(it, tip) == 3 }
            var a = far[0]; var b = far[1]; var best = -1
            for (i in far) for (j in far) { val d = Board.distance(i, j); if (d > best) { best = d; a = i; b = j } }
            cornerPaths[c].reset()
            cornerPaths[c].moveTo(sx[tip], sy[tip]); cornerPaths[c].lineTo(sx[a], sy[a])
            cornerPaths[c].lineTo(sx[b], sy[b]); cornerPaths[c].close()
        }

        woodPaint.shader = LinearGradient(
            cx - 8 * unit, cy - 8 * unit, cx + 8 * unit, cy + 8 * unit,
            intArrayOf(0xFFE2B57A.toInt(), 0xFFB9814A.toInt(), 0xFF8E5A2E.toInt()), null, Shader.TileMode.CLAMP
        )
        vignettePaint.shader = RadialGradient(
            cx, cy, 9 * unit, intArrayOf(0x22FFF4DC, 0x00000000, 0x55301606), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
        )
        rimPaint.strokeWidth = unit * 0.2f
        rimPaint.pathEffect = CornerPathEffect(unit * 0.6f)
        rimPaint.shader = LinearGradient(
            cx, cy - 9 * unit, cx, cy + 9 * unit,
            intArrayOf(0xFFFFE7A3.toInt(), 0xFFC9963D.toInt(), 0xFFFFE19A.toInt(), 0xFF9C6B22.toInt()), null, Shader.TileMode.CLAMP
        )
        holePaint.shader = RadialGradient(
            -holeR * 0.25f, -holeR * 0.35f, holeR * 1.25f,
            intArrayOf(0xFF1C1009.toInt(), 0xFF3B2414.toInt(), 0xFF6B4423.toInt()), floatArrayOf(0f, 0.7f, 1f), Shader.TileMode.CLAMP
        )
        for (s in 0 until 6) {
            val base = PlayerColors.BASE[s]
            marblePaints[s].shader = RadialGradient(
                -marbleR * 0.35f, -marbleR * 0.4f, marbleR * 1.45f,
                intArrayOf(
                    ColorUtils.blendARGB(base, Color.WHITE, 0.55f), base,
                    ColorUtils.blendARGB(base, Color.BLACK, 0.45f), ColorUtils.blendARGB(base, Color.BLACK, 0.7f)
                ),
                floatArrayOf(0f, 0.35f, 0.82f, 1f), Shader.TileMode.CLAMP
            )
        }
        specPaint.shader = RadialGradient(
            -marbleR * 0.32f, -marbleR * 0.38f, marbleR * 0.42f,
            intArrayOf(0xE6FFFFFF.toInt(), 0x00FFFFFF), null, Shader.TileMode.CLAMP
        )
    }

    // ---------------------------------------------------------------- drawing

    override fun onDraw(canvas: Canvas) {
        val g = state ?: return
        if (unit <= 1f) computeLayout()

        // Board shadow, body, grain, vignette and gold rim
        canvas.save(); canvas.translate(0f, unit * 0.35f)
        fill.shader = null; fill.color = 0x66000000; fill.pathEffect = CornerPathEffect(unit * 0.6f)
        canvas.drawPath(starPath, fill)
        canvas.restore()
        woodPaint.pathEffect = CornerPathEffect(unit * 0.6f)
        canvas.drawPath(starPath, woodPaint)
        canvas.save(); canvas.clipPath(starPath)
        stroke.shader = null; stroke.color = 0x1A3A1A05; stroke.strokeWidth = unit * 0.05f; stroke.pathEffect = null
        canvas.drawPath(grainPath, stroke)
        canvas.drawPath(starPath, vignettePaint)
        canvas.restore()
        canvas.drawPath(starPath, rimPaint)
        fill.pathEffect = null

        drawCorners(canvas, g)

        // Holes
        for (i in 0 until Board.SIZE) {
            canvas.save(); canvas.translate(sx[i], sy[i])
            canvas.drawCircle(0f, 0f, holeR, holePaint)
            canvas.restore()
        }

        drawLastMove(canvas, g)

        // Destinations under the marbles
        if (selected >= 0 && showHints) {
            val col = PlayerColors.BASE[g.board[selected].coerceAtLeast(0)]
            for ((cell, _) in dests) {
                fill.shader = null
                fill.color = ColorUtils.setAlphaComponent(col, (90 + 70 * pulse).toInt())
                canvas.drawCircle(sx[cell], sy[cell], holeR * 1.05f, fill)
                stroke.color = ColorUtils.setAlphaComponent(Color.WHITE, 200)
                stroke.strokeWidth = unit * 0.05f
                canvas.drawCircle(sx[cell], sy[cell], holeR * 1.25f, stroke)
            }
        }
        hint?.let { h ->
            stroke.color = 0xFFFFD54F.toInt(); stroke.strokeWidth = unit * 0.09f
            canvas.drawCircle(sx[h.last()], sy[h.last()], holeR * 1.35f + pulse * unit * 0.08f, stroke)
        }

        // Marbles
        val hideCell = if (animPath != null) animPath!!.last() else -1
        for (i in 0 until Board.SIZE) {
            val s = g.board[i]
            if (s < 0 || i == hideCell) continue
            drawMarble(canvas, sx[i], sy[i], s, 1f)
        }

        // Selection ring
        if (selected >= 0 && animPath == null) {
            stroke.color = 0xFFFFF3C4.toInt(); stroke.strokeWidth = unit * 0.08f
            canvas.drawCircle(sx[selected], sy[selected], marbleR * (1.18f + 0.1f * pulse), stroke)
        }
        hint?.let { h ->
            stroke.color = 0xFFFFD54F.toInt(); stroke.strokeWidth = unit * 0.09f
            canvas.drawCircle(sx[h.first()], sy[h.first()], marbleR * (1.2f + 0.1f * pulse), stroke)
        }

        // Moving marble on top
        animPath?.let { p ->
            val segs = p.size - 1
            val seg = min(segs - 1, animT.toInt())
            val f = (animT - seg).coerceIn(0f, 1f)
            val e = f * f * (3 - 2 * f)
            val a = p[seg]; val b = p[seg + 1]
            val x = sx[a] + (sx[b] - sx[a]) * e
            val y = sy[a] + (sy[b] - sy[a]) * e
            val isJump = Board.distance(a, b) == 2
            val lift = sin(PI * f).toFloat() * (if (isJump) 0.28f else 0.1f)
            drawMarble(canvas, x, y - lift * unit * 0.6f, animSeat, 1f + lift, lift)
        }
    }

    private fun drawCorners(canvas: Canvas, g: GameState) {
        for (c in 0 until 6) {
            val home = g.seatOfCorner(c)
            val targetOf = g.seatOfCorner((c + 3) % 6)
            val color: Int; val alpha: Int
            when {
                home >= 0 -> { color = PlayerColors.BASE[home]; alpha = 80 }
                targetOf >= 0 -> { color = PlayerColors.BASE[targetOf]; alpha = 40 }
                else -> { color = Color.BLACK; alpha = 20 }
            }
            fill.shader = null; fill.color = ColorUtils.setAlphaComponent(color, alpha)
            stroke.shader = null; stroke.pathEffect = null
            stroke.color = fill.color; stroke.strokeWidth = unit * 0.95f
            canvas.drawPath(cornerPaths[c], fill)
            canvas.drawPath(cornerPaths[c], stroke)
        }
    }

    private fun drawLastMove(canvas: Canvas, g: GameState) {
        val p = g.lastMove ?: return
        if (animPath != null || p.size < 2) return
        val seat = g.board[p.last()].coerceAtLeast(0)
        stroke.color = ColorUtils.setAlphaComponent(ColorUtils.blendARGB(PlayerColors.BASE[seat], Color.WHITE, 0.3f), 170)
        stroke.strokeWidth = unit * 0.09f
        stroke.pathEffect = DashPathEffect(floatArrayOf(unit * 0.18f, unit * 0.14f), 0f)
        val path = Path()
        path.moveTo(sx[p[0]], sy[p[0]])
        for (k in 1 until p.size) path.lineTo(sx[p[k]], sy[p[k]])
        canvas.drawPath(path, stroke)
        stroke.pathEffect = null
        stroke.strokeWidth = unit * 0.06f
        canvas.drawCircle(sx[p[0]], sy[p[0]], holeR * 1.2f, stroke)
    }

    private fun drawMarble(canvas: Canvas, x: Float, y: Float, seat: Int, scale: Float, lift: Float = 0f) {
        canvas.save()
        canvas.translate(x, y)
        // Shadow drifts away as the marble lifts during a hop.
        canvas.drawCircle(unit * (0.06f + lift * 0.3f), unit * (0.08f + lift * 0.6f), marbleR * (1f - lift * 0.2f), shadowPaint)
        canvas.scale(scale, scale)
        canvas.drawCircle(0f, 0f, marbleR, marblePaints[seat])
        canvas.drawCircle(0f, 0f, marbleR, specPaint)
        canvas.restore()
    }

    // ---------------------------------------------------------------- input

    fun clearSelection() {
        selected = -1; dests = emptyMap()
        if (pulseAnim.isStarted && hint == null) pulseAnim.cancel()
        invalidate()
    }

    fun showHint(path: IntArray?) {
        clearSelection()
        hint = path
        if (path != null && !pulseAnim.isStarted) pulseAnim.start()
    }

    private fun cellAt(x: Float, y: Float): Int {
        var best = -1; var bestD = Float.MAX_VALUE
        for (i in 0 until Board.SIZE) {
            val d = hypot(sx[i] - x, sy[i] - y)
            if (d < bestD) { bestD = d; best = i }
        }
        return if (bestD <= unit * 0.6f) best else -1
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val g = state ?: return false
        if (event.actionMasked == MotionEvent.ACTION_DOWN) return true
        if (event.actionMasked != MotionEvent.ACTION_UP) return true
        performClick()
        if (isAnimating || interactiveSeat < 0 || g.current != interactiveSeat) return true
        val cell = cellAt(event.x, event.y)
        if (cell >= 0 && g.board[cell] == interactiveSeat) {
            if (cell == selected) { clearSelection(); return true }
            hint = null
            selected = cell
            dests = g.destinations(cell)
            if (!pulseAnim.isStarted) pulseAnim.start()
            listener?.onPieceSelected(cell, dests.isNotEmpty())
            invalidate()
        } else if (cell >= 0 && selected >= 0 && dests.containsKey(cell)) {
            val path = dests[cell]!!
            hint = null
            clearSelection()
            listener?.onMoveChosen(path)
        } else {
            clearSelection()
        }
        return true
    }

    override fun performClick(): Boolean = super.performClick()

    /** Animates the marble along [path]. The state must already contain the move. */
    fun animateMove(path: IntArray, seat: Int, hopMs: Long, onLand: (jump: Boolean) -> Unit, onEnd: () -> Unit) {
        animator?.cancel()
        clearSelection(); hint = null
        val segs = path.size - 1
        animPath = path; animSeat = seat; animT = 0f
        var landed = 0
        val a = ValueAnimator.ofFloat(0f, segs.toFloat())
        a.duration = hopMs * segs
        a.interpolator = LinearInterpolator()
        a.addUpdateListener {
            animT = it.animatedValue as Float
            while (landed < segs && animT >= landed + 1 - 0.001f) {
                onLand(Board.distance(path[landed], path[landed + 1]) == 2); landed++
            }
            invalidate()
        }
        a.addListener(object : AnimatorListenerAdapter() {
            private var cancelled = false
            override fun onAnimationCancel(animation: Animator) { cancelled = true }
            override fun onAnimationEnd(animation: Animator) {
                if (animator === a) { animator = null; animPath = null }
                invalidate()
                if (!cancelled) onEnd()
            }
        })
        animator = a
        a.start()
    }

    fun cancelAnimation() {
        animator?.cancel(); animator = null; animPath = null; invalidate()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        pulseAnim.cancel(); animator?.cancel()
    }
}
