package com.satya.chinesechecker.game

import org.json.JSONArray
import org.json.JSONObject

/** How a seat is controlled from the point of view of THIS device. */
enum class SeatKind { LOCAL, AI, REMOTE }

data class SeatInfo(
    val name: String,
    val kind: SeatKind,
    /** 0 = easy, 1 = medium, 2 = hard (AI only). */
    val level: Int = 1,
    /** True when the seat is played by a computer (also for remote bots run by the host). */
    val bot: Boolean = kind == SeatKind.AI
) {
    fun toJson(): JSONObject = JSONObject()
        .put("name", name).put("kind", kind.name).put("level", level).put("bot", bot)

    companion object {
        fun fromJson(o: JSONObject) = SeatInfo(
            o.getString("name"), SeatKind.valueOf(o.getString("kind")),
            o.optInt("level", 1), o.optBoolean("bot", false)
        )
    }
}

data class Rules(
    /** A player whose target is completely full wins if at least one of the marbles there is theirs. */
    val antiBlocking: Boolean = true,
    /** Marbles may pass through, but not stop in, corners that are neither their home nor their target. */
    val noParking: Boolean = false
) {
    fun toJson(): JSONObject = JSONObject().put("antiBlocking", antiBlocking).put("noParking", noParking)

    companion object {
        fun fromJson(o: JSONObject) = Rules(o.optBoolean("antiBlocking", true), o.optBoolean("noParking", false))
    }
}

data class GameConfig(
    val seats: List<SeatInfo>,
    val rules: Rules,
    val online: Boolean = false,
    val isHost: Boolean = false
) {
    val numPlayers get() = seats.size

    fun toJson(): JSONObject {
        val arr = JSONArray()
        seats.forEach { arr.put(it.toJson()) }
        return JSONObject().put("seats", arr).put("rules", rules.toJson())
            .put("online", online).put("isHost", isHost)
    }

    companion object {
        fun fromJson(o: JSONObject): GameConfig {
            val arr = o.getJSONArray("seats")
            val seats = (0 until arr.length()).map { SeatInfo.fromJson(arr.getJSONObject(it)) }
            return GameConfig(
                seats, Rules.fromJson(o.getJSONObject("rules")),
                o.optBoolean("online", false), o.optBoolean("isHost", false)
            )
        }
    }
}

object PlayerColors {
    /** Base marble colours per seat: Ruby, Sapphire, Emerald, Amber, Amethyst, Pearl. */
    val BASE = intArrayOf(
        0xFFE53946.toInt(), 0xFF2F7DEB.toInt(), 0xFF2DB36B.toInt(),
        0xFFF2B31B.toInt(), 0xFF9B5DE5.toInt(), 0xFFECEFF4.toInt()
    )
    val NAMES = arrayOf("Ruby", "Sapphire", "Emerald", "Amber", "Amethyst", "Pearl")
}
