package com.zenkit.recorder.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.zenkit.recorder.domain.recording.Waveform
import com.zenkit.recorder.ui.theme.RecorderPillShape

/**
 * Replay waveform: one bar per bucket, bars before [progress] highlighted in the primary colour.
 * [levels] is downsampled to [Waveform.DEFAULT_CAPACITY] bars; an empty list renders a
 * deterministic placeholder pattern so the layout never collapses.
 */
@Composable
fun PlaybackWaveform(
    levels: List<Float>,
    progress: Float,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val slots = Waveform.DEFAULT_CAPACITY
    val bars = remember(levels) {
        if (levels.isEmpty()) Waveform.placeholder("playback", slots) else Waveform.downsample(levels, slots)
    }
    val played = (progress.coerceIn(0f, 1f) * bars.size).toInt().coerceIn(0, bars.size)
    val label = contentDescription
    Row(
        modifier = modifier.clearAndSetSemantics {
            if (label != null) this.contentDescription = label
        },
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (index in 0 until slots) {
            val level = bars.getOrElse(index) { 0f }.coerceIn(0f, 1f)
            val fraction by animateFloatAsState(
                targetValue = 0.10f + level * 0.90f,
                animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessLow),
                label = "playbackWaveBar",
            )
            val color by animateColorAsState(
                targetValue = if (index < played) scheme.primary else scheme.onSurfaceVariant.copy(alpha = 0.28f),
                animationSpec = tween(180),
                label = "playbackWaveColor",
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
