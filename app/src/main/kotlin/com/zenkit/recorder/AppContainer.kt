package com.zenkit.recorder

import android.content.Context
import android.os.Environment
import com.zenkit.recorder.data.AndroidAudioTrimmer
import com.zenkit.recorder.data.AndroidDurationProbe
import com.zenkit.recorder.data.FileMarkerSource
import com.zenkit.recorder.data.FileRecordingStore
import com.zenkit.recorder.data.FileWaveformSource
import com.zenkit.recorder.data.SharedPrefsPlaybackSpeedStore
import com.zenkit.recorder.domain.recording.MarkerSource
import com.zenkit.recorder.domain.recording.RecordingRepository
import com.zenkit.recorder.domain.recording.WaveformSource
import com.zenkit.recorder.player.PlaybackSpeedStore
import java.io.File

class AppContainer(context: Context) {
    val recordingsDir: File =
        File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: context.filesDir, RECORDINGS_DIR_NAME)

    val repository: RecordingRepository = FileRecordingStore(
        recordingsDir,
        titlePrefix = context.getString(R.string.recording_default_name_prefix),
        importPrefix = context.getString(R.string.import_default_name_prefix),
        durationProbe = AndroidDurationProbe::probe,
        trimmer = AndroidAudioTrimmer(),
        trimSuffix = context.getString(R.string.trim_default_suffix),
    )

    val playbackSpeedStore: PlaybackSpeedStore = SharedPrefsPlaybackSpeedStore(context)

    val waveformSource: WaveformSource = FileWaveformSource(recordingsDir)

    val markerSource: MarkerSource = FileMarkerSource(recordingsDir)

    companion object {
        const val RECORDINGS_DIR_NAME = "recordings"
    }
}
