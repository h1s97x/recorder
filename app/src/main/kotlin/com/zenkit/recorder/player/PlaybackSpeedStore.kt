package com.zenkit.recorder.player

import com.zenkit.recorder.domain.recording.PlaybackSpeed

/** Persists the user's last chosen playback speed across recordings. */
interface PlaybackSpeedStore {
    fun load(): PlaybackSpeed

    fun save(speed: PlaybackSpeed)
}
