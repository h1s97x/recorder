package com.zenkit.recorder.files

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.zenkit.recorder.domain.recording.Recording
import com.zenkit.recorder.domain.recording.RecordingRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.IOException

/** Imports an audio document picked through the system file picker. */
fun interface AudioImporter {
    suspend fun import(uri: Uri): Recording?
}

/** SAF-backed [AudioImporter] that copies the picked document into the recording library. */
class AndroidAudioImporter(
    context: Context,
    private val repository: RecordingRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) : AudioImporter {
    private val appContext = context.applicationContext

    override suspend fun import(uri: Uri): Recording? = withContext(Dispatchers.IO) {
        val resolver = appContext.contentResolver
        val displayName = runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
        // Honour cancellation before the blocking copy so a closed screen does not create a recording.
        currentCoroutineContext().ensureActive()
        repository.importAudio(
            displayName = displayName,
            open = { resolver.openInputStream(uri) ?: throw IOException("Cannot open $uri") },
            timestampMillis = clock(),
        )
    }
}
