package com.satya.chinesechecker.game

import org.json.JSONArray
import org.json.JSONObject

/**
 * Complete, rule-enforcing state of one game. Pure logic, no Android UI.
 */
class GameState(val numPlayers: Int, val rules: Rules) {

    /** Home corner of each seat. Seats are ordered clockwise starting at the bottom. */
    val seatCorner: IntArray = when (numPlayers) {
        2 -> intArrayOf(3, 0)
        3 -> intArrayOf(3, 5, 1)
        4 -> intArrayOf(3, 5, 0, 2)
        6 -> intArrayOf(3, 4, 5, 0, 1, 2)
        else -> throw IllegalArgumentException("Players must be 2, 3, 4 or 6")
    }

    /** Seat occupying each cell, or -1. */
    val board = IntArray(Board.SIZE) { -1 }
    var current = 0
    val finishOrder = ArrayList<Int>()
    var moveCount = 0
    var lastMove: IntArray? = null

    init {
        for (s in 0 until numPlayers) for (c in Board.cornerCells[seatCorner[s]]) board[c] = s
    }

    fun homeCorner(seat: Int) = seatCorner[seat]
    fun targetCorner(seat: Int) = (seatCorner[seat] + 3) % 6
    fun isFinished(seat: Int) = finishOrder.contains(seat)

    /** Seat whose home is [corner], or -1. */
    fun seatOfCorner(corner: Int) = seatCorner.indexOf(corner)

    fun piecesOf(seat: Int): IntArray =
        (0 until Board.SIZE).filter { board[it] == seat }.toIntArray()

    fun piecesInTarget(seat: Int): Int =
        Board.cornerCells[targetCorner(seat)].count { board[it] == seat }

    /** True when the game should stop: at most one player still has to finish. */
    val isOver: Boolean get() = finishOrder.size >= numPlayers - 1

    /**
     * All legal destinations of the marble on [from], each with the path that reaches it
     * (path[0] == from, last == destination).
     */
    fun destinations(from: Int): Map<Int, IntArray> {
        val seat = board[from]
        val result = LinkedHashMap<Int, IntArray>()
        if (seat < 0) return result
        val nb = Board.neighbors
        // Single steps
        for (d in 0 until 6) {
            val n = nb[from][d]
            if (n >= 0 && board[n] == -1) result[n] = intArrayOf(from, n)
        }
        // Hops (breadth first so that each landing gets the shortest chain)
        val parent = HashMap<Int, Int>()
        val queue = ArrayDeque<Int>()
        queue.add(from)
        parent[from] = -1
        while (queue.isNotEmpty()) {
            val c = queue.removeFirst()
            for (d in 0 until 6) {
                val over = nb[c][d]
                if (over < 0 || over == from || board[over] == -1) continue
                val land = nb[over][d]
                if (land < 0 || parent.containsKey(land)) continue
                if (board[land] != -1) continue
                parent[land] = c
                queue.add(land)
                if (!result.containsKey(land)) {
                    val path = ArrayList<Int>()
                    var p = land
                    while (p != -1) { path.add(p); p = parent[p]!! }
                    path.reverse()
                    result[land] = path.toIntArray()
                }
            }
        }
        if (rules.noParking) {
            val home = homeCorner(seat); val target = targetCorner(seat)
            result.keys.retainAll { val k = Board.cornerOf[it]; k == -1 || k == home || k == target }
        }
        return result
    }

    fun legalMoves(seat: Int): List<IntArray> {
        val list = ArrayList<IntArray>()
        for (c in 0 until Board.SIZE) if (board[c] == seat) list.addAll(destinations(c).values)
        return list
    }

    fun hasAnyMove(seat: Int): Boolean {
        for (c in 0 until Board.SIZE) if (board[c] == seat && destinations(c).isNotEmpty()) return true
        return false
    }

    fun isLegal(from: Int, to: Int): Boolean =
        from in 0 until Board.SIZE && board[from] == current && destinations(from).containsKey(to)

    fun hasWon(seat: Int): Boolean {
        val cells = Board.cornerCells[targetCorner(seat)]
        var own = 0
        for (c in cells) {
            val o = board[c]
            if (o == -1) return false
            if (o == seat) own++
        }
        return if (rules.antiBlocking) own > 0 else own == cells.size
    }

    /** Result of [applyMove]. */
    class MoveResult(val seat: Int, val path: IntArray, val finished: Boolean, val passedSeats: List<Int>)

    /** Moves the current player's marble along [path] (already validated) and advances the turn. */
    fun applyMove(path: IntArray): MoveResult {
        val seat = current
        val from = path.first(); val to = path.last()
        board[to] = board[from]
        board[from] = -1
        lastMove = path
        moveCount++
        var finished = false
        if (!isFinished(seat) && hasWon(seat)) {
            finishOrder.add(seat); finished = true
        }
        // Another player can also become "finished" by our move filling their target (anti-blocking).
        for (s in 0 until numPlayers) if (s != seat && !isFinished(s) && hasWon(s)) finishOrder.add(s)
        val passed = advanceTurn()
        return MoveResult(seat, path, finished, passed)
    }

    /** Moves the turn to the next unfinished player that can move. Returns seats that had to pass. */
    fun advanceTurn(): List<Int> {
        val passed = ArrayList<Int>()
        if (isOver) return passed
        var s = current
        for (i in 0 until numPlayers * 2) {
            s = (s + 1) % numPlayers
            if (isFinished(s)) continue
            if (!hasAnyMove(s)) { passed.add(s); continue }
            current = s
            return passed
        }
        return passed
    }

    /** Final placings: finishers in order, then everyone else by how far they still have to go. */
    fun ranking(): List<Int> {
        val rest = (0 until numPlayers).filter { !isFinished(it) }
            .sortedWith(compareByDescending<Int> { piecesInTarget(it) }.thenBy { remainingDistance(it) })
        return finishOrder + rest
    }

    fun remainingDistance(seat: Int): Int {
        val t = Board.tip[targetCorner(seat)]
        var sum = 0
        for (c in 0 until Board.SIZE) if (board[c] == seat) sum += Board.distance(c, t)
        // A perfectly filled target triangle sums to 0+1+1+2+2+2+3+3+3+3 = 20.
        return sum - 20
    }

    fun copy(): GameState {
        val g = GameState(numPlayers, rules)
        board.copyInto(g.board)
        g.current = current
        g.finishOrder.addAll(finishOrder)
        g.moveCount = moveCount
        g.lastMove = lastMove
        return g
    }

    fun toJson(): JSONObject {
        val b = JSONArray(); board.forEach { b.put(it) }
        val f = JSONArray(); finishOrder.forEach { f.put(it) }
        val lm = JSONArray(); lastMove?.forEach { lm.put(it) }
        return JSONObject().put("n", numPlayers).put("rules", rules.toJson()).put("board", b)
            .put("current", current).put("finish", f).put("moves", moveCount).put("last", lm)
    }

    companion object {
        fun fromJson(o: JSONObject): GameState {
            val g = GameState(o.getInt("n"), Rules.fromJson(o.getJSONObject("rules")))
            val b = o.getJSONArray("board")
            for (i in 0 until Board.SIZE) g.board[i] = b.getInt(i)
            g.current = o.getInt("current")
            val f = o.getJSONArray("finish")
            for (i in 0 until f.length()) g.finishOrder.add(f.getInt(i))
            g.moveCount = o.optInt("moves", 0)
            val lm = o.optJSONArray("last")
            if (lm != null && lm.length() > 1) g.lastMove = IntArray(lm.length()) { lm.getInt(it) }
            return g
        }
    }
}
