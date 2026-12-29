package com.zenkit.recorder.data

import android.content.Context
import com.zenkit.recorder.domain.recording.PlaybackSpeed
import com.zenkit.recorder.player.PlaybackSpeedStore

/** Stores the playback speed in private shared preferences. */
class SharedPrefsPlaybackSpeedStore(context: Context) : PlaybackSpeedStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): PlaybackSpeed = PlaybackSpeed.fromName(prefs.getString(KEY_SPEED, null))

    override fun save(speed: PlaybackSpeed) {
        prefs.edit().putString(KEY_SPEED, speed.name).apply()
    }

    companion object {
        const val PREFS_NAME = "player_settings"
        const val KEY_SPEED = "playback_speed"
    }
}
