package com.satya.chinesechecker.game

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Geometry of the 121-hole star board, using cube coordinates (x + y + z = 0).
 *
 * The star is the union of two big triangles: all coords <= 4, and all coords >= -4.
 * Corners (points of the star), numbered clockwise from the top:
 *   0 = top (z < -4), 1 = upper-right (x > 4), 2 = lower-right (y < -4),
 *   3 = bottom (z > 4), 4 = lower-left (x < -4), 5 = upper-left (y > 4).
 * The corner opposite corner c is (c + 3) % 6.
 */
object Board {
    const val SIZE = 121
    const val PIECES = 10

    val DIRS = arrayOf(
        intArrayOf(1, -1, 0), intArrayOf(1, 0, -1), intArrayOf(0, 1, -1),
        intArrayOf(-1, 1, 0), intArrayOf(-1, 0, 1), intArrayOf(0, -1, 1)
    )

    val xs: IntArray
    val ys: IntArray
    val zs: IntArray

    /** Layout position with neighbour spacing of 1.0, centred on (0,0), top corner up. */
    val px: FloatArray
    val py: FloatArray

    /** neighbors[cell][dir] or -1. */
    val neighbors: Array<IntArray>

    /** Corner index (0..5) a cell belongs to, or -1 for the central hexagon. */
    val cornerOf: IntArray

    /** The 10 cells of each corner. */
    val cornerCells: Array<IntArray>

    /** The outermost (tip) cell of each corner. */
    val tip = IntArray(6)

    private val lookup = HashMap<Int, Int>()

    private fun key(x: Int, y: Int) = (x + 16) * 64 + (y + 16)

    init {
        val cells = ArrayList<IntArray>()
        for (z in -8..8) for (x in -8..8) {
            val y = -x - z
            if (y < -8 || y > 8) continue
            val a = x <= 4 && y <= 4 && z <= 4
            val b = x >= -4 && y >= -4 && z >= -4
            if (a || b) cells.add(intArrayOf(x, y, z))
        }
        check(cells.size == SIZE)
        xs = IntArray(SIZE) { cells[it][0] }
        ys = IntArray(SIZE) { cells[it][1] }
        zs = IntArray(SIZE) { cells[it][2] }
        for (i in 0 until SIZE) lookup[key(xs[i], ys[i])] = i
        val h = (sqrt(3.0) / 2.0).toFloat()
        px = FloatArray(SIZE) { xs[it] + zs[it] / 2f }
        py = FloatArray(SIZE) { zs[it] * h }
        neighbors = Array(SIZE) { c ->
            IntArray(6) { d -> at(xs[c] + DIRS[d][0], ys[c] + DIRS[d][1]) }
        }
        cornerOf = IntArray(SIZE) { c ->
            val x = xs[c]; val y = ys[c]; val z = zs[c]
            when {
                z < -4 -> 0
                x > 4 -> 1
                y < -4 -> 2
                z > 4 -> 3
                x < -4 -> 4
                y > 4 -> 5
                else -> -1
            }
        }
        cornerCells = Array(6) { c -> (0 until SIZE).filter { cornerOf[it] == c }.toIntArray() }
        tip[0] = at(4, 4); tip[1] = at(8, -4); tip[2] = at(4, -8)
        tip[3] = at(-4, -4); tip[4] = at(-8, 4); tip[5] = at(-4, 8)
    }

    fun at(x: Int, y: Int): Int = lookup[key(x, y)] ?: -1

    fun distance(a: Int, b: Int): Int =
        (abs(xs[a] - xs[b]) + abs(ys[a] - ys[b]) + abs(zs[a] - zs[b])) / 2
}
