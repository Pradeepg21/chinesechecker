package com.satya.chinesechecker.game

import kotlin.random.Random

/**
 * Computer opponent. Works on its own copy of the state, so it is safe to call off the main thread.
 *  level 0 (Easy):   prefers forward moves but is often careless.
 *  level 1 (Medium): best immediate move with a little variety.
 *  level 2 (Hard):   looks two of its own moves ahead and keeps stragglers moving.
 */
object Ai {

    /**
     * cost[target][cell]: how far a marble on [cell] still is from target corner [target].
     * Progress is measured along the axis toward the target tip; outside the target, drifting
     * sideways from the centre line and parking in a foreign point (a dead end) are penalised.
     */
    private val cost: Array<DoubleArray> = Array(6) { t ->
        // Corner t lies where one cube coordinate passes 4: which one, and with which sign.
        val (axis, sign) = when (t) { 0 -> 2 to -1; 1 -> 0 to 1; 2 -> 1 to -1; 3 -> 2 to 1; 4 -> 0 to -1; else -> 1 to 1 }
        DoubleArray(Board.SIZE) { c ->
            val co = intArrayOf(Board.xs[c], Board.ys[c], Board.zs[c])
            val progress = sign * co[axis]
            val others = (0..2).filter { it != axis }
            val lateral = kotlin.math.abs(co[others[0]] - co[others[1]])
            val k = Board.cornerOf[c]
            var v = (8 - progress).toDouble()
            if (k != t) v += 0.3 * lateral
            if (k != -1 && k != t && k != (t + 3) % 6) v += 2.5
            v
        }
    }

    fun evaluate(g: GameState, seat: Int): Double {
        val target = g.targetCorner(seat)
        val home = g.homeCorner(seat)
        val table = cost[target]
        var sum = 0.0; var maxD = 0.0; var inHome = 0; var inTarget = 0
        val b = g.board
        for (c in 0 until Board.SIZE) {
            if (b[c] != seat) continue
            val d = table[c]
            sum += d
            if (d > maxD) maxD = d
            val k = Board.cornerOf[c]
            if (k == home) inHome++ else if (k == target) inTarget++
        }
        var score = -sum - 0.9 * maxD - 0.6 * inHome + 0.3 * inTarget
        if (g.hasWon(seat)) score += 1000.0
        return score
    }

    private inline fun <T> tryMove(g: GameState, path: IntArray, block: () -> T): T {
        val from = path.first(); val to = path.last()
        val seat = g.board[from]
        g.board[to] = seat; g.board[from] = -1
        try { return block() } finally { g.board[from] = seat; g.board[to] = -1 }
    }

    fun chooseMove(state: GameState, seat: Int, level: Int, rnd: Random = Random.Default): IntArray? {
        val g = state.copy()
        val moves = g.legalMoves(seat)
        if (moves.isEmpty()) return null
        val base = evaluate(g, seat)
        val scored = moves.map { m -> m to tryMove(g, m) { evaluate(g, seat) } }
            .sortedByDescending { it.second }

        // Take a win whenever it is available.
        scored.first().let { if (it.second > 500) return it.first }

        return when (level) {
            0 -> {
                if (rnd.nextDouble() < 0.25) moves[rnd.nextInt(moves.size)].takeIf {
                    tryMove(g, it) { evaluate(g, seat) } >= base - 1.0
                } ?: scored[rnd.nextInt(minOf(6, scored.size))].first
                else scored[rnd.nextInt(minOf(4, scored.size))].first
            }
            1 -> scored.maxByOrNull { it.second + rnd.nextDouble() * 0.9 }!!.first
            else -> {
                val top = scored.take(16)
                var best: IntArray = top.first().first
                var bestVal = Double.NEGATIVE_INFINITY
                for ((m, e1) in top) {
                    val v = tryMove(g, m) {
                        var e2 = e1
                        if (e1 < 500) for (m2 in g.legalMoves(seat)) {
                            val e = tryMove(g, m2) { evaluate(g, seat) }
                            if (e > e2) e2 = e
                        }
                        e2 * 0.7 + e1 * 0.3
                    } + rnd.nextDouble() * 0.05
                    if (v > bestVal) { bestVal = v; best = m }
                }
                best
            }
        }
    }
}
