package com.satya.chinesechecker.util

import android.content.Context
import android.content.SharedPreferences
import com.satya.chinesechecker.game.Rules

class Prefs(context: Context) {
    private val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences("cc_prefs", Context.MODE_PRIVATE)

    var sound: Boolean
        get() = sp.getBoolean("sound", true)
        set(v) = sp.edit().putBoolean("sound", v).apply()

    var haptics: Boolean
        get() = sp.getBoolean("haptics", true)
        set(v) = sp.edit().putBoolean("haptics", v).apply()

    var showHints: Boolean
        get() = sp.getBoolean("hints", true)
        set(v) = sp.edit().putBoolean("hints", v).apply()

    /** 0 = relaxed, 1 = normal, 2 = fast. */
    var animSpeed: Int
        get() = sp.getInt("anim", 1)
        set(v) = sp.edit().putInt("anim", v).apply()

    var antiBlocking: Boolean
        get() = sp.getBoolean("antiBlocking", true)
        set(v) = sp.edit().putBoolean("antiBlocking", v).apply()

    var noParking: Boolean
        get() = sp.getBoolean("noParking", false)
        set(v) = sp.edit().putBoolean("noParking", v).apply()

    var playerName: String
        get() = sp.getString("name", null) ?: "Player"
        set(v) = sp.edit().putString("name", v).apply()

    var firstLaunch: Boolean
        get() = sp.getBoolean("first", true)
        set(v) = sp.edit().putBoolean("first", v).apply()

    /** Saved offline game (config + state JSON), or null. */
    var savedGame: String?
        get() = sp.getString("saved", null)
        set(v) = sp.edit().putString("saved", v).apply()

    fun rules() = Rules(antiBlocking, noParking)

    /** Milliseconds for one step/hop of the move animation. */
    fun hopMillis(): Long = when (animSpeed) { 0 -> 260L; 2 -> 110L; else -> 170L }
}
