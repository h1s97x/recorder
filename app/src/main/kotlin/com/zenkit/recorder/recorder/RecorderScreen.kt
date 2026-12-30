package com.zenkit.recorder.recorder

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.recorder.R
import com.zenkit.recorder.domain.recording.RecorderStatus
import com.zenkit.recorder.domain.recording.RecordingFormatter
import com.zenkit.recorder.domain.recording.StorageAdvisory
import com.zenkit.recorder.domain.recording.Waveform
import com.zenkit.recorder.ui.AudioPermissionState
import com.zenkit.recorder.ui.CircleActionButton
import com.zenkit.recorder.ui.PrimaryActionButton
import com.zenkit.recorder.ui.RecorderIcon
import com.zenkit.recorder.ui.RecorderIconImage
import com.zenkit.recorder.ui.TabularNumbers
import com.zenkit.recorder.ui.ZenCard
import com.zenkit.recorder.ui.mutedContentColor
import com.zenkit.recorder.ui.rememberPulsePhase
import com.zenkit.recorder.ui.rememberRecorderHaptics
import com.zenkit.recorder.ui.subtleCardBorder
import com.zenkit.recorder.ui.theme.RecorderHeroShape
import com.zenkit.recorder.ui.theme.RecorderPillShape
import kotlin.math.sin

fun RecorderError.messageRes(): Int = when (this) {
    RecorderError.START_FAILED -> R.string.error_start_failed
    RecorderError.STOP_FAILED -> R.string.error_stop_failed
    RecorderError.TOO_SHORT -> R.string.error_too_short
}

@Composable
fun RecorderScreen(
    viewModel: RecorderViewModel,
    permission: AudioPermissionState,
    onSaved: (String) -> Unit,
    onError: (RecorderError) -> Unit,
    storageProvider: () -> Long? = { null },
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val status = state.status
    var storage by remember { mutableStateOf<StorageAdvisory?>(null) }

    // Refresh the free-space hint whenever recording returns to idle (launch and after each save).
    LaunchedEffect(status) {
        if (status == RecorderStatus.IDLE) storage = StorageAdvisory.from(storageProvider())
    }

    LaunchedEffect(state.savedTitle) {
        state.savedTitle?.let {
            onSaved(it)
            viewModel.consumeSaved()
        }
    }
    LaunchedEffect(state.error) {
        state.error?.let {
            onError(it)
            viewModel.consumeError()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.recorder_title),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.width(12.dp))
            LocalOnlyTag()
        }
        Spacer(Modifier.height(18.dp))

        AnimatedVisibility(
            visible = !permission.granted,
            enter = fadeIn(tween(240)) + expandVertically(spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)),
            exit = fadeOut(tween(160)) + shrinkVertically(tween(220)),
        ) {
            Box(modifier = Modifier.padding(bottom = 16.dp)) {
                PermissionCard(permission)
            }
        }

        ZenCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RecorderHeroShape,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusPill(status)
                    FormatTag()
                }
                Spacer(Modifier.height(14.dp))
                val timerColor by animateColorAsState(
                    targetValue = when (status) {
                        RecorderStatus.RECORDING -> MaterialTheme.colorScheme.primary
                        RecorderStatus.PAUSED -> MaterialTheme.colorScheme.onSurfaceVariant
                        RecorderStatus.IDLE -> MaterialTheme.colorScheme.onSurface
                    },
                    animationSpec = tween(320),
                    label = "timerColor",
                )
                val timerText = RecordingFormatter.formatDuration(state.elapsedMs)
                val timerDescription = stringResource(R.string.recorder_timer_a11y, timerText)
                val fontScale = LocalDensity.current.fontScale
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    // Tabular digits + colons run ~4.05em wide; 4.2 leaves slack for the font.
                    val fittedSize = (maxWidth.value / (4.2f * fontScale)).coerceIn(34f, 62f)
                    Text(
                        text = timerText,
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { contentDescription = timerDescription },
                        textAlign = TextAlign.Center,
                        style = TabularNumbers.copy(
                            fontSize = fittedSize.sp,
                            fontWeight = FontWeight.Light,
                            lineHeight = (fittedSize * 1.1f).sp,
                            letterSpacing = 1.sp,
                        ),
                        color = timerColor,
                        maxLines = 1,
                    )
                }
                AnimatedContent(
                    targetState = status,
                    transitionSpec = {
                        (fadeIn(tween(220, delayMillis = 40)) + slideInVertically(tween(240)) { it / 4 }) togetherWith
                            fadeOut(tween(130))
                    },
                    contentAlignment = Alignment.Center,
                    label = "statusHint",
                ) { target ->
                    Text(
                        text = stringResource(statusHintRes(target, state.pausedByFocusLoss)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (target == RecorderStatus.PAUSED && state.pausedByFocusLoss) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            mutedContentColor()
                        },
                    )
                }
                Spacer(Modifier.height(16.dp))
                WaveformView(
                    levels = state.waveform,
                    active = status == RecorderStatus.RECORDING,
                    paused = status == RecorderStatus.PAUSED,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp),
                )
                if (state.markers.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        state.markers.forEach { markerMs ->
                            Surface(
                                shape = RecorderPillShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.primary,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RecorderIconImage(
                                        icon = RecorderIcon.MARK,
                                        modifier = Modifier.size(12.dp),
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = RecordingFormatter.formatDuration(markerMs),
                                        style = TabularNumbers.copy(fontSize = 12.sp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        CaptureControls(
            status = status,
            markerCount = state.markers.size,
            onStart = {
                if (permission.granted) viewModel.start(context) else permission.request()
            },
            onPause = { viewModel.pause(context) },
            onResume = { viewModel.resume(context) },
            onMark = { viewModel.mark(context) },
            onStop = { viewModel.stop(context) },
        )

        Spacer(Modifier.height(8.dp))
        NotesCard(storage = storage)
        Spacer(Modifier.height(120.dp))
    }
}

private fun statusHintRes(status: RecorderStatus, pausedByFocusLoss: Boolean): Int = when (status) {
    RecorderStatus.IDLE -> R.string.recorder_hint_idle
    RecorderStatus.RECORDING -> R.string.recorder_hint_recording
    RecorderStatus.PAUSED ->
        if (pausedByFocusLoss) R.string.recorder_hint_paused_focus else R.string.recorder_hint_paused
}

@Composable
private fun LocalOnlyTag() {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RecorderPillShape,
        color = scheme.surface,
        contentColor = scheme.onSurfaceVariant,
        border = subtleCardBorder(alpha = 0.6f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RecorderIconImage(
                icon = RecorderIcon.LOCK,
                modifier = Modifier.size(13.dp),
                tint = scheme.primary,
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = stringResource(R.string.recorder_local_tag),
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun FormatTag() {
    Surface(
        shape = RecorderPillShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Text(
            text = stringResource(R.string.recorder_format_tag),
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Composable
private fun PermissionCard(permission: AudioPermissionState) {
    val scheme = MaterialTheme.colorScheme
    ZenCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = scheme.primaryContainer,
        border = null,
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(scheme.surface),
                    contentAlignment = Alignment.Center,
                ) {
                    RecorderIconImage(
                        icon = RecorderIcon.MIC,
                        modifier = Modifier.size(22.dp),
                        tint = scheme.primary,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.permission_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onPrimaryContainer,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(
                    if (permission.permanentlyDenied) R.string.permission_denied_hint else R.string.permission_message,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onPrimaryContainer.copy(alpha = 0.82f),
            )
            Spacer(Modifier.height(16.dp))
            PrimaryActionButton(
                text = stringResource(
                    if (permission.permanentlyDenied) R.string.permission_settings else R.string.permission_grant,
                ),
                onClick = if (permission.permanentlyDenied) permission.openSettings else permission.request,
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = if (permission.permanentlyDenied) null else RecorderIcon.MIC,
            )
        }
    }
}

@Composable
private fun StatusPill(status: RecorderStatus) {
    val scheme = MaterialTheme.colorScheme
    val active = status == RecorderStatus.RECORDING
    val textRes = when (status) {
        RecorderStatus.IDLE -> R.string.recorder_status_idle
        RecorderStatus.RECORDING -> R.string.recorder_status_recording
        RecorderStatus.PAUSED -> R.string.recorder_status_paused
    }
    val containerColor by animateColorAsState(
        targetValue = if (active) scheme.primary.copy(alpha = 0.14f) else scheme.surfaceContainerHigh,
        animationSpec = tween(280),
        label = "statusPillContainer",
    )
    val contentColor by animateColorAsState(
        targetValue = if (active) scheme.primary else scheme.onSurfaceVariant,
        animationSpec = tween(280),
        label = "statusPillContent",
    )
    val phase = rememberPulsePhase(active = active, durationMillis = 1400)
    Surface(shape = RecorderPillShape, color = containerColor, contentColor = contentColor) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (active) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .graphicsLayer {
                            val scale = 0.8f + 0.4f * (1f - phase)
                            scaleX = scale
                            scaleY = scale
                            alpha = 1f - 0.55f * phase
                        }
                        .background(scheme.primary, CircleShape),
                )
                Spacer(Modifier.width(7.dp))
            }
            AnimatedContent(
                targetState = textRes,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                label = "statusLabel",
            ) { res ->
                Text(
                    text = stringResource(res),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun CaptureControls(
    status: RecorderStatus,
    markerCount: Int,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onMark: () -> Unit,
    onStop: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val haptics = rememberRecorderHaptics()
    val idle = status == RecorderStatus.IDLE
    val paused = status == RecorderStatus.PAUSED

    AnimatedContent(
        targetState = idle,
        modifier = Modifier.fillMaxWidth(),
        transitionSpec = {
            val enter = fadeIn(tween(220)) + scaleIn(
                initialScale = 0.9f,
                animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
            )
            val exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.9f)
            enter togetherWith exit
        },
        contentAlignment = Alignment.Center,
        label = "captureControls",
    ) { isIdle ->
        if (isIdle) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircleActionButton(
                    icon = RecorderIcon.MIC,
                    onClick = {
                        haptics.confirm()
                        onStart()
                    },
                    contentDescription = stringResource(R.string.recorder_start),
                    size = 86.dp,
                    iconSize = 34.dp,
                    halo = true,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.recorder_start),
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onBackground,
                )
                Spacer(Modifier.height(6.dp))
            }
        } else {
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(92.dp),
                ) {
                    Box(modifier = Modifier.height(114.dp), contentAlignment = Alignment.Center) {
                        CircleActionButton(
                            icon = RecorderIcon.MARK,
                            onClick = {
                                haptics.tick()
                                onMark()
                            },
                            contentDescription = stringResource(R.string.recorder_mark),
                            size = 56.dp,
                            iconSize = 22.dp,
                            containerColor = if (markerCount > 0) scheme.primaryContainer else scheme.surface,
                            contentColor = if (markerCount > 0) scheme.primary else scheme.onSurfaceVariant,
                            border = if (markerCount > 0) null else BorderStroke(1.dp, scheme.outlineVariant),
                            elevation = 1.dp,
                        )
                    }
                    Text(
                        text = stringResource(R.string.recorder_mark),
                        style = MaterialTheme.typography.titleSmall,
                        color = scheme.onBackground,
                    )
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(92.dp),
                ) {
                    Box(modifier = Modifier.height(114.dp), contentAlignment = Alignment.Center) {
                        CircleActionButton(
                            icon = if (paused) RecorderIcon.PLAY else RecorderIcon.PAUSE,
                            onClick = {
                                haptics.confirm()
                                if (paused) onResume() else onPause()
                            },
                            contentDescription = stringResource(
                                if (paused) R.string.recorder_resume else R.string.recorder_pause,
                            ),
                            size = 68.dp,
                            iconSize = 28.dp,
                            containerColor = if (paused) scheme.primary else scheme.surface,
                            contentColor = if (paused) scheme.onPrimary else scheme.onSurface,
                            border = if (paused) null else BorderStroke(1.dp, scheme.outlineVariant),
                            elevation = if (paused) 6.dp else 2.dp,
                        )
                    }
                    AnimatedContent(
                        targetState = paused,
                        transitionSpec = {
                            (fadeIn(tween(180)) + scaleIn(initialScale = 0.8f)) togetherWith
                                (fadeOut(tween(110)) + scaleOut(targetScale = 0.8f))
                        },
                        label = "toggleLabel",
                    ) { isPaused ->
                        Text(
                            text = stringResource(if (isPaused) R.string.recorder_resume else R.string.recorder_pause),
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isPaused) scheme.primary else scheme.onBackground,
                        )
                    }
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(92.dp),
                ) {
                    Box(modifier = Modifier.height(114.dp), contentAlignment = Alignment.Center) {
                        CircleActionButton(
                            icon = RecorderIcon.STOP,
                            onClick = {
                                haptics.confirm()
                                onStop()
                            },
                            contentDescription = stringResource(R.string.recorder_stop),
                            size = 80.dp,
                            iconSize = 29.dp,
                            containerColor = if (paused) scheme.surface else scheme.primary,
                            contentColor = if (paused) scheme.error else scheme.onPrimary,
                            border = if (paused) BorderStroke(1.dp, scheme.outlineVariant) else null,
                            halo = !paused,
                            haloColor = scheme.primary,
                        )
                    }
                    Text(
                        text = stringResource(R.string.recorder_stop),
                        style = MaterialTheme.typography.titleSmall,
                        color = scheme.onBackground,
                    )
                }
            }
        }
    }
}

@Composable
private fun NotesCard(storage: StorageAdvisory?) {
    val scheme = MaterialTheme.colorScheme
    ZenCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = scheme.surface,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            NoteRow(icon = RecorderIcon.INFO, text = stringResource(R.string.recorder_format_note))
            if (storage != null) {
                NoteRow(
                    icon = RecorderIcon.INFO,
                    text = stringResource(
                        if (storage.lowSpace) R.string.recorder_storage_low else R.string.recorder_storage_available,
                        RecordingFormatter.formatSize(storage.usableBytes),
                    ),
                    warning = storage.lowSpace,
                )
            }
            NoteRow(icon = RecorderIcon.LOCK, text = stringResource(R.string.recorder_privacy_note))
        }
    }
}

@Composable
private fun NoteRow(icon: RecorderIcon, text: String, warning: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(if (warning) scheme.errorContainer else scheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            RecorderIconImage(
                icon = icon,
                modifier = Modifier.size(15.dp),
                tint = if (warning) scheme.error else scheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = if (warning) scheme.error else mutedContentColor(),
        )
    }
}

/** Live amplitude waveform: latest sample on the right, oldest pushed off the left edge. */
@Composable
fun WaveformView(
    levels: List<Float>,
    active: Boolean,
    modifier: Modifier = Modifier,
    paused: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val slots = Waveform.DEFAULT_CAPACITY
    val barColor = scheme.primary
    val idleColor = scheme.onSurface.copy(alpha = 0.10f)
    val flatColor = scheme.onSurfaceVariant.copy(alpha = 0.34f)
    val idlePattern = remember(slots) {
        List(slots) { i ->
            0.08f + 0.20f * (0.5f + 0.5f * sin(i * 0.46f)) * (0.55f + 0.45f * (0.5f + 0.5f * sin(i * 0.13f + 0.8f)))
        }
    }
    val visibleCount = levels.size.coerceAtMost(slots)
    val paddingSlots = slots - visibleCount

    Row(
        modifier = modifier.clearAndSetSemantics { },
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (i in 0 until slots) {
            val index = i - paddingSlots
            val hasData = index in levels.indices
            val level = if (hasData) levels[index].coerceIn(0f, 1f) else 0f
            val recency = if (hasData) ((index + 1).toFloat() / levels.size.coerceAtLeast(1)).coerceIn(0f, 1f) else 0f
            val targetHeight = when {
                hasData && active -> 0.10f + level * 0.90f
                hasData && paused -> 0.08f + level * 0.66f
                hasData -> 0.08f + level * 0.80f
                active -> 0.05f
                paused -> 0.05f
                else -> idlePattern[i]
            }
            val targetColor = when {
                hasData && active -> barColor.copy(alpha = 0.32f + 0.68f * recency)
                hasData && paused -> barColor.copy(alpha = 0.42f)
                hasData -> barColor.copy(alpha = 0.72f)
                active || paused -> flatColor.copy(alpha = if (active) 0.26f else 0.22f)
                else -> idleColor
            }
            val fraction by animateFloatAsState(
                targetValue = targetHeight.coerceIn(0.04f, 1f),
                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow),
                label = "waveBar",
            )
            val color by animateColorAsState(
                targetValue = targetColor,
                animationSpec = tween(220),
                label = "waveColor",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(fraction)
                    .clip(RecorderPillShape)
                    .background(color),
            )
        }
    }
}
