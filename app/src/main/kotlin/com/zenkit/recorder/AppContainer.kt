package com.zenkit.recorder

import android.content.Context
import android.os.Environment
import com.zenkit.recorder.data.AndroidDurationProbe
import com.zenkit.recorder.data.FileRecordingStore
import com.zenkit.recorder.domain.recording.RecordingRepository
import java.io.File

class AppContainer(context: Context) {
    val recordingsDir: File =
        File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: context.filesDir, RECORDINGS_DIR_NAME)

    val repository: RecordingRepository = FileRecordingStore(
        recordingsDir,
        titlePrefix = context.getString(R.string.recording_default_name_prefix),
        durationProbe = AndroidDurationProbe::probe,
    )

    companion object {
        const val RECORDINGS_DIR_NAME = "recordings"
    }
}
