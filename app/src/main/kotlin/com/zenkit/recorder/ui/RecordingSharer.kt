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

    fun share(context: Context, recording: Recording): Boolean = try {
        val file = File(recording.filePath)
        if (!file.isFile) {
            false
        } else {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = MIME_TYPE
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
