package com.example.sudokukids

import android.content.Context

class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("sudoku_kids", Context.MODE_PRIVATE)

    var lastRoute: String
        get() = sp.getString("lastRoute", "menu") ?: "menu"
        set(v) { sp.edit().putString("lastRoute", v).apply() }

    var sound: Boolean
        get() = sp.getBoolean("sound", true)
        set(v) { sp.edit().putBoolean("sound", v).apply() }

    var vibrate: Boolean
        get() = sp.getBoolean("vibrate", true)
        set(v) { sp.edit().putBoolean("vibrate", v).apply() }

    fun best(key: String): Int = sp.getInt("best_$key", 0)
    fun bestTime(key: String): Int = sp.getInt("time_$key", 0)

    /** 返回 0=未超过最高分，1=首次成绩，2=打破历史记录 */
    fun saveScore(key: String, score: Int, seconds: Int): Int {
        val old = best(key)
        if (score > old || old == 0) {
            sp.edit().putInt("best_$key", score).putInt("time_$key", seconds).apply()
            return if (old == 0) 1 else 2
        }
        return 0
    }
}
