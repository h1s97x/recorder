package com.zenkit.recorder.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.zenkit.recorder.R
import com.zenkit.recorder.domain.recording.NameError
import com.zenkit.recorder.domain.recording.PlaybackMath
import com.zenkit.recorder.domain.recording.RecordingFormatter
import com.zenkit.recorder.domain.recording.RecordingNaming
import com.zenkit.recorder.domain.recording.RenameResult
import com.zenkit.recorder.domain.recording.TrashedRecording
import com.zenkit.recorder.domain.recording.TrimError
import com.zenkit.recorder.domain.recording.TrimMath
import com.zenkit.recorder.domain.recording.TrimResult
import com.zenkit.recorder.ui.theme.RecorderLargeShape
import com.zenkit.recorder.ui.theme.RecorderPillShape
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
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

/**
 * Custom dialog host with ColorOS-style choreography:
 * scrim fades in while the surface springs up from 88% scale, and dismissal plays the
 * reverse before the caller removes the dialog from composition.
 *
 * [content] receives `dismiss(force)`: pass `false` for user-initiated cancel (blocked while
 * `canDismiss()` returns false, e.g. while a rename is saving) and `true` after a successful
 * confirm that should always close.
 */
@Composable
private fun RecorderDialogCard(
    onDismiss: () -> Unit,
    canDismiss: () -> Boolean = { true },
    content: @Composable ColumnScope.(dismiss: (Boolean) -> Unit) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var shown by remember { mutableStateOf(false) }
    var closing by remember { mutableStateOf(false) }
    val visible = shown && !closing

    LaunchedEffect(Unit) { shown = true }
    LaunchedEffect(closing) {
        if (closing) {
            delay(190)
            onDismiss()
        }
    }

    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = if (visible) {
            spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow)
        } else {
            tween(durationMillis = 170, easing = FastOutLinearInEasing)
        },
        label = "dialogProgress",
    )
    val scrim by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = if (visible) 220 else 160, easing = FastOutLinearInEasing),
        label = "dialogScrim",
    )
    val dismiss: (Boolean) -> Unit = { force ->
        if ((force || canDismiss()) && !closing) closing = true
    }

    Dialog(
        onDismissRequest = { dismiss(false) },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        DisposableEffect(dialogWindow) {
            // Draw our own animated scrim instead of the static platform dim.
            runCatching { dialogWindow?.setDimAmount(0f) }
            onDispose { }
        }
        val scrimInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.46f * scrim.coerceIn(0f, 1f)))
                .clickable(
                    interactionSource = scrimInteraction,
                    indication = null,
                    onClick = { dismiss(false) },
                )
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 26.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = 0.88f + 0.12f * progress
                        scaleY = 0.88f + 0.12f * progress
                        alpha = progress.coerceIn(0f, 1f)
                        translationY = (1f - progress) * 24.dp.toPx()
                    }
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .pointerInput(Unit) { detectTapGestures { } }
                    .shadow(
                        elevation = 24.dp,
                        shape = RecorderLargeShape,
                        clip = false,
                        ambientColor = Color.Black.copy(alpha = 0.35f),
                        spotColor = Color.Black.copy(alpha = 0.35f),
                    )
                    .clip(RecorderLargeShape)
                    .background(scheme.surface)
                    .border(1.dp, scheme.outlineVariant.copy(alpha = 0.6f), RecorderLargeShape)
                    .padding(horizontal = 22.dp, vertical = 22.dp),
            ) {
                content(dismiss)
            }
        }
    }
}

/** Rename dialog that validates through the repository and shows inline Chinese errors. */
@Composable
fun RenameRecordingDialog(
    initialTitle: String,
    onDismiss: () -> Unit,
    onRename: suspend (String) -> RenameResult,
    onRenamed: () -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    var value by remember {
        mutableStateOf(TextFieldValue(initialTitle, TextRange(initialTitle.length)))
    }
    var error by remember { mutableStateOf<NameError?>(null) }
    var failed by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }

    val errorMessage: String? = when {
        failed -> stringResource(R.string.rename_failed)
        error != null -> nameErrorText(error!!)
        else -> null
    }

    LaunchedEffect(Unit) {
        delay(220)
        runCatching { focusRequester.requestFocus() }
    }

    RecorderDialogCard(
        onDismiss = onDismiss,
        canDismiss = { !busy },
    ) { dismiss ->
        val submit: () -> Unit = {
            if (!busy) {
                if (value.text.trim() == initialTitle) {
                    dismiss(false)
                } else {
                    busy = true
                    scope.launch {
                        val result = try {
                            onRename(value.text)
                        } catch (cancel: CancellationException) {
                            throw cancel
                        } catch (_: Throwable) {
                            null
                        }
                        when (result) {
                            is RenameResult.Success -> {
                                // Stay busy through the closing animation so confirm cannot fire twice.
                                runCatching { onRenamed() }
                                dismiss(true)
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
                }
            }
        }
        Text(
            text = stringResource(R.string.files_rename_title),
            style = MaterialTheme.typography.titleLarge,
            color = scheme.onSurface,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(14.dp))
        OutlinedTextField(
            value = value,
            onValueChange = { input ->
                val next = input.text.take(RecordingNaming.MAX_TITLE_LENGTH + 10)
                value = if (next.length != input.text.length) {
                    TextFieldValue(next, TextRange(next.length))
                } else {
                    input
                }
                error = null
                failed = false
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            label = { Text(stringResource(R.string.files_rename_label)) },
            placeholder = { Text(stringResource(R.string.files_rename_hint)) },
            isError = errorMessage != null,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = scheme.primary,
                unfocusedBorderColor = scheme.outline,
                errorBorderColor = scheme.error,
                focusedContainerColor = scheme.surfaceContainerLow,
                unfocusedContainerColor = scheme.surfaceContainerLow,
                errorContainerColor = scheme.surfaceContainerLow,
                cursorColor = scheme.primary,
                focusedLabelColor = scheme.primary,
                unfocusedLabelColor = scheme.onSurfaceVariant,
                errorLabelColor = scheme.error,
                focusedTextColor = scheme.onSurface,
                unfocusedTextColor = scheme.onSurface,
                errorTextColor = scheme.onSurface,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester),
        )
        AnimatedVisibility(
            visible = errorMessage != null,
            enter = fadeIn(tween(160)) + expandVertically(tween(180)),
            exit = fadeOut(tween(120)) + shrinkVertically(tween(160)),
        ) {
            Text(
                text = errorMessage.orEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, top = 6.dp),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.error,
            )
        }
        Spacer(Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            DialogPillButton(
                text = stringResource(R.string.files_rename_cancel),
                onClick = { dismiss(false) },
                modifier = Modifier.weight(1f),
                containerColor = scheme.surfaceContainerHigh,
                contentColor = scheme.onSurface,
                enabled = !busy,
            )
            DialogPillButton(
                text = stringResource(R.string.files_rename_confirm),
                onClick = submit,
                modifier = Modifier.weight(1f),
                containerColor = scheme.primary,
                contentColor = scheme.onPrimary,
                enabled = !busy,
            )
        }
    }
}

/** Prompt shown at launch when an interrupted recording left a `.part` draft on disk. */
@Composable
fun PendingRecoveryDialog(
    count: Int,
    onDismiss: () -> Unit,
    onRecover: suspend () -> Int,
    onDiscard: suspend () -> Int,
    onFinished: (restored: Boolean, count: Int) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    RecorderDialogCard(
        onDismiss = onDismiss,
        canDismiss = { !busy },
    ) { dismiss ->
        val runAction: (Boolean, suspend () -> Int) -> Unit = { restored, action ->
            if (!busy) {
                busy = true
                scope.launch {
                    val done = try {
                        action()
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (_: Throwable) {
                        0
                    }
                    runCatching { onFinished(restored, done) }
                    dismiss(true)
                }
            }
        }
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(scheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                RecorderIconImage(
                    icon = RecorderIcon.INFO,
                    modifier = Modifier.size(26.dp),
                    tint = scheme.primary,
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.recovery_title),
                style = MaterialTheme.typography.titleLarge,
                color = scheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.recovery_message, count),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                lineHeight = 21.sp,
            )
            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DialogPillButton(
                    text = stringResource(R.string.recovery_action_discard),
                    onClick = { runAction(false) { onDiscard() } },
                    modifier = Modifier.weight(1f),
                    containerColor = scheme.surfaceContainerHigh,
                    contentColor = scheme.error,
                    enabled = !busy,
                )
                DialogPillButton(
                    text = stringResource(R.string.recovery_action_restore),
                    onClick = { runAction(true) { onRecover() } },
                    modifier = Modifier.weight(1f),
                    containerColor = scheme.primary,
                    contentColor = scheme.onPrimary,
                    enabled = !busy,
                )
            }
        }
    }
}

/**
 * Trim dialog: shows a waveform preview with the selection highlighted and a range slider to pick
 * the part to keep. The original recording is never modified; a successful trim saves a new file.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrimRecordingDialog(
    title: String,
    durationMs: Long,
    waveform: List<Float>,
    onDismiss: () -> Unit,
    onTrim: suspend (startMs: Long, endMs: Long) -> TrimResult,
    onFinished: (TrimResult) -> Unit,
    markers: List<Long> = emptyList(),
) {
    val scheme = MaterialTheme.colorScheme
    val duration = durationMs.coerceAtLeast(0L)
    var range by remember(duration) { mutableStateOf(0f..1f) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<TrimError?>(null) }
    var failed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val startMs = PlaybackMath.positionForProgress(range.start, duration)
    val endMs = PlaybackMath.positionForProgress(range.endInclusive, duration)
    val trimmable = TrimMath.isTrimmable(startMs, endMs, duration)
    val errorMessage: String? = when {
        failed -> stringResource(R.string.trim_failed)
        error != null -> trimErrorText(error!!)
        !trimmable && duration > 0L -> stringResource(R.string.trim_too_short)
        else -> null
    }

    RecorderDialogCard(
        onDismiss = onDismiss,
        canDismiss = { !busy },
    ) { dismiss ->
        val submit: () -> Unit = {
            if (!busy && trimmable) {
                busy = true
                error = null
                failed = false
                scope.launch {
                    val result = try {
                        onTrim(startMs, endMs)
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (_: Throwable) {
                        TrimResult.Failed
                    }
                    when (result) {
                        is TrimResult.Success -> {
                            // Stay busy through the closing animation so confirm cannot fire twice.
                            runCatching { onFinished(result) }
                            dismiss(true)
                        }
                        is TrimResult.Invalid -> {
                            error = result.error
                            busy = false
                        }
                        TrimResult.Failed -> {
                            failed = true
                            busy = false
                        }
                    }
                }
            }
        }
        Text(
            text = stringResource(R.string.trim_title),
            style = MaterialTheme.typography.titleLarge,
            color = scheme.onSurface,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(16.dp))
        PlaybackWaveform(
            levels = waveform,
            progress = 0f,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            markerProgress = markers.map { PlaybackMath.progress(it, duration) },
            selection = range,
        )
        RangeSlider(
            value = range,
            onValueChange = {
                range = it.start.coerceIn(0f, 1f)..it.endInclusive.coerceIn(0f, 1f)
                error = null
                failed = false
            },
            enabled = duration > 0L && !busy,
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(
                thumbColor = scheme.primary,
                activeTrackColor = scheme.primary,
                inactiveTrackColor = scheme.surfaceContainerHighest,
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent,
            ),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.trim_start_label, RecordingFormatter.formatDuration(startMs)),
                style = TabularNumbers.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                color = scheme.primary,
            )
            Text(
                text = stringResource(R.string.trim_end_label, RecordingFormatter.formatDuration(endMs)),
                style = TabularNumbers.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                color = scheme.primary,
            )
        }
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RecorderPillShape)
                .background(scheme.surfaceContainerLow)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(
                    R.string.trim_length_label,
                    RecordingFormatter.formatDuration((endMs - startMs).coerceAtLeast(0L)),
                ),
                style = TabularNumbers.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                color = scheme.onSurface,
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = errorMessage ?: stringResource(R.string.trim_hint),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            color = if (errorMessage != null) scheme.error else scheme.onSurfaceVariant,
            lineHeight = 18.sp,
        )
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            DialogPillButton(
                text = stringResource(R.string.trim_cancel),
                onClick = { dismiss(false) },
                modifier = Modifier.weight(1f),
                containerColor = scheme.surfaceContainerHigh,
                contentColor = scheme.onSurface,
                enabled = !busy,
            )
            DialogPillButton(
                text = stringResource(R.string.trim_confirm),
                onClick = submit,
                modifier = Modifier.weight(1f),
                containerColor = scheme.primary,
                contentColor = scheme.onPrimary,
                enabled = !busy && trimmable,
            )
        }
    }
}

@Composable
private fun trimErrorText(error: TrimError): String = stringResource(
    when (error) {
        TrimError.TOO_SHORT -> R.string.trim_too_short
        TrimError.UNSUPPORTED_FORMAT -> R.string.trim_unsupported
        TrimError.NOT_FOUND, TrimError.FAILED -> R.string.trim_failed
    },
)

/** Second-step confirmation before permanently deleting a recording. */
@Composable
fun DeleteRecordingDialog(
    title: String,
    onDismiss: () -> Unit,
    onConfirm: suspend () -> Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    RecorderDialogCard(
        onDismiss = onDismiss,
        canDismiss = { !busy },
    ) { dismiss ->
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(scheme.errorContainer),
                contentAlignment = Alignment.Center,
            ) {
                RecorderIconImage(
                    icon = RecorderIcon.DELETE,
                    modifier = Modifier.size(26.dp),
                    tint = scheme.error,
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.files_delete_title),
                style = MaterialTheme.typography.titleLarge,
                color = scheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.files_delete_message, title),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                lineHeight = 21.sp,
            )
            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DialogPillButton(
                    text = stringResource(R.string.files_delete_cancel),
                    onClick = { dismiss(false) },
                    modifier = Modifier.weight(1f),
                    containerColor = scheme.surfaceContainerHigh,
                    contentColor = scheme.onSurface,
                    enabled = !busy,
                )
                DialogPillButton(
                    text = stringResource(R.string.files_delete_confirm),
                    onClick = {
                        busy = true
                        scope.launch {
                            try {
                                onConfirm()
                            } catch (cancel: CancellationException) {
                                throw cancel
                            } catch (_: Throwable) {
                                // Close anyway; the caller already reported the failure.
                            }
                            // busy stays true until the dialog is gone, preventing a double delete tap.
                            dismiss(true)
                        }
                    },
                    modifier = Modifier.weight(1f),
                    containerColor = scheme.error,
                    contentColor = scheme.onError,
                    enabled = !busy,
                )
            }
        }
    }
}

/** Second-step confirmation before permanently deleting the selected recordings. */
@Composable
fun DeleteSelectedDialog(
    count: Int,
    onDismiss: () -> Unit,
    onConfirm: suspend () -> Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    RecorderDialogCard(
        onDismiss = onDismiss,
        canDismiss = { !busy },
    ) { dismiss ->
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(scheme.errorContainer),
                contentAlignment = Alignment.Center,
            ) {
                RecorderIconImage(
                    icon = RecorderIcon.DELETE,
                    modifier = Modifier.size(26.dp),
                    tint = scheme.error,
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.files_delete_multi_title),
                style = MaterialTheme.typography.titleLarge,
                color = scheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.files_delete_multi_message, count),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                lineHeight = 21.sp,
            )
            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DialogPillButton(
                    text = stringResource(R.string.files_delete_cancel),
                    onClick = { dismiss(false) },
                    modifier = Modifier.weight(1f),
                    containerColor = scheme.surfaceContainerHigh,
                    contentColor = scheme.onSurface,
                    enabled = !busy,
                )
                DialogPillButton(
                    text = stringResource(R.string.files_delete_confirm),
                    onClick = {
                        busy = true
                        scope.launch {
                            try {
                                onConfirm()
                            } catch (cancel: CancellationException) {
                                throw cancel
                            } catch (_: Throwable) {
                                // Close anyway; the caller already reported the failure.
                            }
                            // busy stays true until the dialog is gone, preventing a double delete tap.
                            dismiss(true)
                        }
                    },
                    modifier = Modifier.weight(1f),
                    containerColor = scheme.error,
                    contentColor = scheme.onError,
                    enabled = !busy,
                )
            }
        }
    }
}

/**
 * Recycle bin dialog: lists deleted recordings with restore and delete-forever actions plus an
 * empty-all action. Destructive confirmations are shown inline so dialogs never stack.
 */
@Composable
fun TrashDialog(
    items: List<TrashedRecording>,
    onDismiss: () -> Unit,
    onRestore: suspend (TrashedRecording) -> Boolean,
    onDelete: suspend (TrashedRecording) -> Boolean,
    onEmptyAll: suspend () -> Int,
    onRestored: (TrashedRecording) -> Unit = {},
    onEmptied: (Int) -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var errorRes by remember { mutableStateOf<Int?>(null) }
    var pendingDelete by remember { mutableStateOf<TrashedRecording?>(null) }
    var pendingEmpty by remember { mutableStateOf(false) }

    RecorderDialogCard(
        onDismiss = onDismiss,
        canDismiss = { !busy },
    ) { dismiss ->
        val deleteTarget = pendingDelete
        when {
            deleteTarget != null -> TrashConfirmBody(
                title = stringResource(R.string.trash_confirm_delete_title),
                message = stringResource(R.string.trash_confirm_delete_message, deleteTarget.title),
                confirmText = stringResource(R.string.trash_action_delete),
                errorText = errorRes?.let { stringResource(it) },
                busy = busy,
                onCancel = { if (!busy) pendingDelete = null },
                onConfirm = {
                    if (!busy) {
                        busy = true
                        errorRes = null
                        scope.launch {
                            val removed = try {
                                onDelete(deleteTarget)
                            } catch (cancel: CancellationException) {
                                throw cancel
                            } catch (_: Throwable) {
                                false
                            }
                            busy = false
                            if (removed) {
                                pendingDelete = null
                            } else {
                                errorRes = R.string.trash_delete_failed
                            }
                        }
                    }
                },
            )
            pendingEmpty -> TrashConfirmBody(
                title = stringResource(R.string.trash_confirm_empty_title),
                message = stringResource(R.string.trash_confirm_empty_message, items.size),
                confirmText = stringResource(R.string.trash_action_empty),
                errorText = errorRes?.let { stringResource(it) },
                busy = busy,
                onCancel = { if (!busy) pendingEmpty = false },
                onConfirm = {
                    if (!busy) {
                        busy = true
                        errorRes = null
                        scope.launch {
                            val removed = try {
                                onEmptyAll()
                            } catch (cancel: CancellationException) {
                                throw cancel
                            } catch (_: Throwable) {
                                0
                            }
                            busy = false
                            if (removed > 0) {
                                pendingEmpty = false
                                runCatching { onEmptied(removed) }
                            } else {
                                errorRes = R.string.trash_delete_failed
                            }
                        }
                    }
                },
            )
            else -> {
                Text(
                    text = stringResource(R.string.trash_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = scheme.onSurface,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.trash_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    lineHeight = 18.sp,
                )
                Spacer(Modifier.height(14.dp))
                if (items.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 26.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.trash_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(items, key = { it.fileName }) { item ->
                            TrashRow(
                                item = item,
                                enabled = !busy,
                                onRestore = {
                                    if (!busy) {
                                        busy = true
                                        errorRes = null
                                        scope.launch {
                                            val restored = try {
                                                onRestore(item)
                                            } catch (cancel: CancellationException) {
                                                throw cancel
                                            } catch (_: Throwable) {
                                                false
                                            }
                                            busy = false
                                            if (restored) {
                                                runCatching { onRestored(item) }
                                            } else {
                                                errorRes = R.string.trash_restore_failed
                                            }
                                        }
                                    }
                                },
                                onDelete = {
                                    if (!busy) {
                                        errorRes = null
                                        pendingDelete = item
                                    }
                                },
                            )
                        }
                    }
                }
                errorRes?.let { res ->
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = stringResource(res),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.error,
                    )
                }
                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    DialogPillButton(
                        text = stringResource(R.string.trash_action_close),
                        onClick = { if (!busy) dismiss(false) },
                        modifier = Modifier.weight(1f),
                        containerColor = scheme.surfaceContainerHigh,
                        contentColor = scheme.onSurface,
                        enabled = !busy,
                    )
                    DialogPillButton(
                        text = stringResource(R.string.trash_action_empty),
                        onClick = {
                            if (!busy && items.isNotEmpty()) {
                                errorRes = null
                                pendingEmpty = true
                            }
                        },
                        modifier = Modifier.weight(1f),
                        containerColor = scheme.errorContainer,
                        contentColor = scheme.error,
                        enabled = !busy && items.isNotEmpty(),
                    )
                }
            }
        }
    }
}

@Composable
private fun TrashRow(
    item: TrashedRecording,
    enabled: Boolean,
    onRestore: () -> Unit,
    onDelete: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val locale = LocalConfiguration.current.locales[0]
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(scheme.surfaceContainerLow)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(
            text = item.title,
            style = MaterialTheme.typography.titleMedium,
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = stringResource(
                R.string.trash_meta_line,
                RecordingFormatter.formatDate(
                    item.deletedAtMillis,
                    System.currentTimeMillis(),
                    locale = locale,
                ),
                RecordingFormatter.formatDuration(item.durationMs),
                RecordingFormatter.formatSize(item.sizeBytes),
            ),
            style = TabularNumbers.copy(fontSize = 12.sp, lineHeight = 16.sp),
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DialogPillButton(
                text = stringResource(R.string.trash_action_restore),
                onClick = onRestore,
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp),
                containerColor = scheme.primaryContainer,
                contentColor = scheme.onPrimaryContainer,
                enabled = enabled,
            )
            DialogPillButton(
                text = stringResource(R.string.trash_action_delete),
                onClick = onDelete,
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp),
                containerColor = scheme.surfaceContainerHigh,
                contentColor = scheme.error,
                enabled = enabled,
            )
        }
    }
}

@Composable
private fun TrashConfirmBody(
    title: String,
    message: String,
    confirmText: String,
    errorText: String?,
    busy: Boolean,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(scheme.errorContainer),
            contentAlignment = Alignment.Center,
        ) {
            RecorderIconImage(
                icon = RecorderIcon.DELETE,
                modifier = Modifier.size(26.dp),
                tint = scheme.error,
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = scheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            lineHeight = 21.sp,
        )
        if (errorText != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.error,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            DialogPillButton(
                text = stringResource(R.string.files_delete_cancel),
                onClick = onCancel,
                modifier = Modifier.weight(1f),
                containerColor = scheme.surfaceContainerHigh,
                contentColor = scheme.onSurface,
                enabled = !busy,
            )
            DialogPillButton(
                text = confirmText,
                onClick = onConfirm,
                modifier = Modifier.weight(1f),
                containerColor = scheme.error,
                contentColor = scheme.onError,
                enabled = !busy,
            )
        }
    }
}
