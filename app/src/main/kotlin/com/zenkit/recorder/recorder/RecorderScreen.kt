package com.zenkit.recorder.recorder

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.recorder.R
import com.zenkit.recorder.domain.recording.RecorderStatus
import com.zenkit.recorder.domain.recording.RecordingFormatter
import com.zenkit.recorder.domain.recording.Waveform
import com.zenkit.recorder.ui.AudioPermissionState
import com.zenkit.recorder.ui.PrimaryActionButton
import com.zenkit.recorder.ui.SecondaryActionButton
import com.zenkit.recorder.ui.TabularNumbers
import com.zenkit.recorder.ui.ZenCard
import com.zenkit.recorder.ui.mutedContentColor
import com.zenkit.recorder.ui.theme.RecorderPillShape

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
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val status = state.status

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
            .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        Text(
            text = stringResource(R.string.recorder_title),
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(16.dp))

        if (!permission.granted) {
            PermissionCard(permission)
            Spacer(Modifier.height(16.dp))
        }

        ZenCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusPill(status)
                    Text(
                        text = stringResource(R.string.recorder_format_tag),
                        style = MaterialTheme.typography.labelMedium,
                        color = mutedContentColor(),
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = RecordingFormatter.formatDuration(state.elapsedMs),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    style = TabularNumbers.copy(
                        fontSize = 58.sp,
                        fontWeight = FontWeight.Light,
                        lineHeight = 64.sp,
                    ),
                    color = if (status == RecorderStatus.PAUSED) {
                        mutedContentColor()
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                )
                Text(
                    text = stringResource(statusHintRes(status)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium,
                    color = mutedContentColor(),
                )
                Spacer(Modifier.height(18.dp))
                WaveformView(
                    levels = state.waveform,
                    active = status == RecorderStatus.RECORDING,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp),
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (status) {
                RecorderStatus.IDLE -> {
                    PrimaryActionButton(
                        text = stringResource(R.string.recorder_start),
                        onClick = {
                            if (permission.granted) viewModel.start(context) else permission.request()
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                RecorderStatus.RECORDING -> {
                    SecondaryActionButton(
                        text = stringResource(R.string.recorder_pause),
                        onClick = { viewModel.pause(context) },
                        modifier = Modifier.weight(1f),
                    )
                    PrimaryActionButton(
                        text = stringResource(R.string.recorder_stop),
                        onClick = { viewModel.stop(context) },
                        modifier = Modifier.weight(1f),
                    )
                }
                RecorderStatus.PAUSED -> {
                    PrimaryActionButton(
                        text = stringResource(R.string.recorder_resume),
                        onClick = { viewModel.resume(context) },
                        modifier = Modifier.weight(1f),
                    )
                    SecondaryActionButton(
                        text = stringResource(R.string.recorder_stop),
                        onClick = { viewModel.stop(context) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        ZenCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(R.string.recorder_format_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = mutedContentColor(),
                )
                Text(
                    text = stringResource(R.string.recorder_privacy_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = mutedContentColor(),
                )
            }
        }
        Spacer(Modifier.height(110.dp))
    }
}

private fun statusHintRes(status: RecorderStatus): Int = when (status) {
    RecorderStatus.IDLE -> R.string.recorder_hint_idle
    RecorderStatus.RECORDING -> R.string.recorder_hint_recording
    RecorderStatus.PAUSED -> R.string.recorder_hint_paused
}

@Composable
private fun PermissionCard(permission: AudioPermissionState) {
    ZenCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = stringResource(R.string.permission_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(
                    if (permission.permanentlyDenied) R.string.permission_denied_hint else R.string.permission_message,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f),
            )
            Spacer(Modifier.height(14.dp))
            PrimaryActionButton(
                text = stringResource(
                    if (permission.permanentlyDenied) R.string.permission_settings else R.string.permission_grant,
                ),
                onClick = if (permission.permanentlyDenied) permission.openSettings else permission.request,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun StatusPill(status: RecorderStatus) {
    val active = status == RecorderStatus.RECORDING
    val paused = status == RecorderStatus.PAUSED
    val textRes = when (status) {
        RecorderStatus.IDLE -> R.string.recorder_status_idle
        RecorderStatus.RECORDING -> R.string.recorder_status_recording
        RecorderStatus.PAUSED -> R.string.recorder_status_paused
    }
    val containerColor = when {
        active -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val contentColor = when {
        active -> MaterialTheme.colorScheme.primary
        paused -> mutedContentColor()
        else -> mutedContentColor()
    }
    Surface(shape = RecorderPillShape, color = containerColor, contentColor = contentColor) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (active) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = stringResource(textRes),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

/** Live amplitude waveform: latest sample on the right, oldest pushed off the left edge. */
@Composable
fun WaveformView(
    levels: List<Float>,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val barColor = MaterialTheme.colorScheme.primary
    val idleColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)

    Canvas(modifier = modifier) {
        val slots = Waveform.DEFAULT_CAPACITY
        val gap = 2.dp.toPx()
        val slotWidth = ((size.width - gap * (slots - 1)) / slots).coerceAtLeast(1f)
        val barWidth = (slotWidth * 0.62f).coerceAtLeast(1.5f)
        val radius = CornerRadius(barWidth / 2f, barWidth / 2f)
        val maxHeight = size.height
        val minHeight = 4.dp.toPx()
        val centerY = size.height / 2f
        val paddingSlots = slots - levels.size.coerceAtMost(slots)

        for (i in 0 until slots) {
            val index = i - paddingSlots
            val hasData = index in levels.indices
            val level = if (hasData) levels[index] else 0f
            val height = (minHeight + level * (maxHeight - minHeight)).coerceAtMost(maxHeight)
            val x = i * (slotWidth + gap) + (slotWidth - barWidth) / 2f
            val color = when {
                hasData && active -> barColor
                hasData -> barColor.copy(alpha = 0.42f)
                else -> idleColor
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(x, centerY - height / 2f),
                size = Size(barWidth, height),
                cornerRadius = radius,
            )
        }
    }
}
