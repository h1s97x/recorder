package com.zenkit.recorder.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.zenkit.recorder.R
import com.zenkit.recorder.domain.recording.NameError
import com.zenkit.recorder.domain.recording.RecordingNaming
import com.zenkit.recorder.domain.recording.RenameResult
import kotlinx.coroutines.launch

@Composable
fun nameErrorText(error: NameError): String = stringResource(
    when (error) {
        NameError.BLANK -> R.string.rename_error_blank
        NameError.TOO_LONG -> R.string.rename_error_too_long
        NameError.ILLEGAL_CHARACTER -> R.string.rename_error_illegal
        NameError.DUPLICATE -> R.string.rename_error_duplicate
    },
)

/** Rename dialog that validates through the repository and shows inline Chinese errors. */
@Composable
fun RenameRecordingDialog(
    initialTitle: String,
    onDismiss: () -> Unit,
    onRename: suspend (String) -> RenameResult,
    onRenamed: () -> Unit = {},
) {
    var text by remember { mutableStateOf(initialTitle) }
    var error by remember { mutableStateOf<NameError?>(null) }
    var failed by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val errorMessage: String? = when {
        failed -> stringResource(R.string.rename_failed)
        error != null -> nameErrorText(error!!)
        else -> null
    }
    val supporting: (@Composable () -> Unit)? = if (errorMessage != null) {
        { Text(errorMessage) }
    } else {
        null
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(stringResource(R.string.files_rename_title)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = {
                    text = it.take(RecordingNaming.MAX_TITLE_LENGTH + 10)
                    error = null
                    failed = false
                },
                singleLine = true,
                label = { Text(stringResource(R.string.files_rename_label)) },
                placeholder = { Text(stringResource(R.string.files_rename_hint)) },
                isError = errorMessage != null,
                supportingText = supporting,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                enabled = !busy,
                onClick = {
                    if (text.trim() == initialTitle) {
                        onDismiss()
                        return@TextButton
                    }
                    busy = true
                    scope.launch {
                        when (val result = onRename(text)) {
                            is RenameResult.Success -> {
                                busy = false
                                onRenamed()
                                onDismiss()
                            }
                            is RenameResult.Invalid -> {
                                error = result.error
                                busy = false
                            }
                            else -> {
                                failed = true
                                busy = false
                            }
                        }
                    }
                },
            ) {
                Text(stringResource(R.string.files_rename_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) {
                Text(stringResource(R.string.files_rename_cancel))
            }
        },
    )
}

/** Second-step confirmation before permanently deleting a recording. */
@Composable
fun DeleteRecordingDialog(
    title: String,
    onDismiss: () -> Unit,
    onConfirm: suspend () -> Boolean,
) {
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(stringResource(R.string.files_delete_title)) },
        text = { Text(stringResource(R.string.files_delete_message, title)) },
        confirmButton = {
            TextButton(
                enabled = !busy,
                onClick = {
                    busy = true
                    scope.launch {
                        onConfirm()
                        busy = false
                        onDismiss()
                    }
                },
            ) {
                Text(stringResource(R.string.files_delete_confirm), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) {
                Text(stringResource(R.string.files_delete_cancel))
            }
        },
    )
}
