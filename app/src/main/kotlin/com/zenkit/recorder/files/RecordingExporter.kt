package com.zenkit.recorder.files

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.zenkit.recorder.domain.recording.Recording
import com.zenkit.recorder.ui.RecordingSharer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File

/** Copies recordings out of the app-private library into user-picked SAF destinations. */
interface RecordingExporter {
    /** Copies [recording] into the single document [uri] returned by the system create-document picker. */
    suspend fun exportTo(uri: Uri, recording: Recording): Boolean

    /** Copies every recording into the user-picked folder tree; returns how many files were written. */
    suspend fun exportAllTo(treeUri: Uri, recordings: List<Recording>): Int
}

/** SAF-backed [RecordingExporter]; works on every supported Android version without storage permissions. */
class AndroidRecordingExporter(context: Context) : RecordingExporter {
    private val resolver = context.applicationContext.contentResolver

    override suspend fun exportTo(uri: Uri, recording: Recording): Boolean = withContext(Dispatchers.IO) {
        if (write(uri, recording)) {
            true
        } else {
            // The picker already created an empty document; remove it so a failed copy leaves no artifact.
            runCatching { DocumentsContract.deleteDocument(resolver, uri) }
            false
        }
    }

    override suspend fun exportAllTo(treeUri: Uri, recordings: List<Recording>): Int = withContext(Dispatchers.IO) {
        val parent = try {
            DocumentsContract.buildDocumentUriUsingTree(treeUri, DocumentsContract.getTreeDocumentId(treeUri))
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Throwable) {
            return@withContext 0
        }
        var exported = 0
        for (recording in recordings) {
            // The blocking copy below has no suspension points: stop the batch between files
            // instead of creating an empty document for a cancelled export.
            currentCoroutineContext().ensureActive()
            val documentUri = try {
                DocumentsContract.createDocument(
                    resolver,
                    parent,
                    RecordingSharer.mimeTypeFor(recording.fileName),
                    recording.fileName,
                )
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Throwable) {
                null
            }
            when {
                documentUri == null -> Unit
                write(documentUri, recording) -> exported++
                else -> runCatching { DocumentsContract.deleteDocument(resolver, documentUri) }
            }
        }
        exported
    }

    private fun write(uri: Uri, recording: Recording): Boolean = try {
        val source = File(recording.filePath)
        if (!source.isFile) {
            false
        } else {
            val output = resolver.openOutputStream(uri, "w")
            if (output == null) {
                false
            } else {
                output.use { out -> source.inputStream().use { input -> input.copyTo(out) } }
                true
            }
        }
    } catch (_: Throwable) {
        false
    }
}
