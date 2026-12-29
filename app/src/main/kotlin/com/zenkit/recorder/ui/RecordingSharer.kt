package com.zenkit.recorder.ui

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.zenkit.recorder.R
import com.zenkit.recorder.domain.recording.Recording
import java.io.File

/** Shares a recording via FileProvider + the system share sheet. Pure local, no network. */
object RecordingSharer {
    const val MIME_TYPE = "audio/mp4"

    /** MIME type matching the recording's file extension so imported formats share with the right type. */
    fun mimeTypeFor(fileName: String): String = when {
        fileName.endsWith(".mp3", ignoreCase = true) -> "audio/mpeg"
        fileName.endsWith(".wav", ignoreCase = true) -> "audio/x-wav"
        fileName.endsWith(".ogg", ignoreCase = true) -> "audio/ogg"
        fileName.endsWith(".flac", ignoreCase = true) -> "audio/flac"
        fileName.endsWith(".aac", ignoreCase = true) -> "audio/aac"
        fileName.endsWith(".amr", ignoreCase = true) -> "audio/amr"
        fileName.endsWith(".opus", ignoreCase = true) -> "audio/opus"
        fileName.endsWith(".3gp", ignoreCase = true) -> "audio/3gpp"
        else -> MIME_TYPE
    }

    fun share(context: Context, recording: Recording): Boolean = try {
        val file = File(recording.filePath)
        if (!file.isFile) {
            false
        } else {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = mimeTypeFor(recording.fileName)
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, recording.title)
                clipData = android.content.ClipData.newRawUri(recording.title, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(send, context.getString(R.string.share_title)).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            if (context !is android.app.Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
            true
        }
    } catch (_: Throwable) {
        false
    }
}
