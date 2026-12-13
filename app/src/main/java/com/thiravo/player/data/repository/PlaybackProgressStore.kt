package com.thiravo.player.data.repository

import android.content.Context
import android.content.SharedPreferences

class PlaybackProgressStore(context: Context) {

    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        "thiravo_playback_progress",
        Context.MODE_PRIVATE
    )

    fun savePosition(uriString: String, positionMs: Long, durationMs: Long) {
        if (durationMs <= 0L) return
        val ratio = positionMs.toFloat() / durationMs.toFloat()
        prefs.edit().apply {
            if (ratio >= 0.95f || positionMs < 2000L) {
                remove(uriString)
            } else {
                putLong(uriString, positionMs)
            }
            apply()
        }
    }

    fun getPosition(uriString: String): Long {
        return prefs.getLong(uriString, 0L)
    }

    fun getAllPositions(): Map<String, Long> {
        return prefs.all.mapNotNull { (key, value) ->
            (value as? Long)?.let { key to it }
        }.toMap()
    }

    fun clearPosition(uriString: String) {
        prefs.edit().remove(uriString).apply()
    }

    fun clearAll() {
        prefs.edit().clear().apply()
    }
}