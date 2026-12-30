package com.zenkit.recorder.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.zenkit.recorder.domain.recording.PlaybackMath
import com.zenkit.recorder.domain.recording.Waveform
import com.zenkit.recorder.ui.theme.RecorderPillShape
import kotlin.math.roundToInt

/**
 * Replay waveform: one bar per bucket, bars before [progress] highlighted in the primary colour.
 * [levels] is downsampled to [Waveform.DEFAULT_CAPACITY] bars; an empty list renders a
 * deterministic placeholder pattern so the layout never collapses.
 *
 * When [onSeek] is set the waveform is an interactive scrubber: pressing or dragging reports the
 * target progress through [onScrub] (so callers can preview the target time) and releasing commits
 * the final position through [onSeek]. Both callbacks receive a 0..1 fraction of the track width.
 *
 * [markerProgress] draws thin bookmark ticks at the given 0..1 positions (e.g. recording markers),
 * and [selection] (when set) highlights only the bars inside a 0..1 range, used by the trim preview.
 *
 * This compact variant always fits the viewport; the player screen uses [ScrollingPlaybackWaveform]
 * for a wider, horizontally scrollable waveform.
 */
@Composable
fun PlaybackWaveform(
    levels: List<Float>,
    progress: Float,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    onScrub: ((Float) -> Unit)? = null,
    onSeek: ((Float) -> Unit)? = null,
    markerProgress: List<Float> = emptyList(),
    selection: ClosedFloatingPointRange<Float>? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val slots = Waveform.DEFAULT_CAPACITY
    val bars = remember(levels) {
        if (levels.isEmpty()) Waveform.placeholder("playback", slots) else Waveform.downsample(levels, slots)
    }
    val played = (progress.coerceIn(0f, 1f) * bars.size).toInt().coerceIn(0, bars.size)
    val label = contentDescription
    val currentOnScrub by rememberUpdatedState(onScrub)
    val currentOnSeek by rememberUpdatedState(onSeek)
    val seekable = onSeek != null
    val scrubModifier = if (seekable) {
        Modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                var target = PlaybackMath.progressForX(down.position.x, size.width.toFloat())
                currentOnScrub?.invoke(target)
                drag(down.id) { change ->
                    target = PlaybackMath.progressForX(change.position.x, size.width.toFloat())
                    currentOnScrub?.invoke(target)
                    change.consume()
                }
                currentOnSeek?.invoke(target)
            }
        }
    } else {
        Modifier
    }
    BoxWithConstraints(
        modifier = modifier
            .then(scrubModifier)
            .clearAndSetSemantics {
                if (label != null) this.contentDescription = label
            },
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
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
                val center = (index + 0.5f) / slots
                val selected = selection == null ||
                    (center >= selection.start && center <= selection.endInclusive)
                val color by animateColorAsState(
                    targetValue = when {
                        !selected -> scheme.onSurfaceVariant.copy(alpha = 0.16f)
                        selection != null -> scheme.primary
                        index < played -> scheme.primary
                        else -> scheme.onSurfaceVariant.copy(alpha = 0.28f)
                    },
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
        val tickWidth = 2.dp
        markerProgress.forEach { raw ->
            val clamped = raw.coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = (maxWidth - tickWidth) * clamped)
                    .width(tickWidth)
                    .fillMaxHeight()
                    .clip(RecorderPillShape)
                    .background(scheme.tertiary),
            )
        }
    }
}

private val SCROLL_BAR_GAP = 4.dp
private val SCROLL_SLOT_WIDTH = 11.dp

/**
 * Wide replay waveform for the player screen: the full 64-bucket track is wider than the viewport
 * and scrolls horizontally. Tapping seeks to the tapped position; while playback advances the
 * viewport follows the playhead unless the user is actively scrolling. Marker ticks use the same
 * 0..1 positions as [PlaybackWaveform].
 */
@Composable
fun ScrollingPlaybackWaveform(
    levels: List<Float>,
    progress: Float,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    onSeek: ((Float) -> Unit)? = null,
    markerProgress: List<Float> = emptyList(),
) {
    val scheme = MaterialTheme.colorScheme
    val slots = Waveform.DEFAULT_CAPACITY
    val bars = remember(levels) {
        if (levels.isEmpty()) Waveform.placeholder("playback-scroll", slots) else Waveform.downsample(levels, slots)
    }
    val played = (progress.coerceIn(0f, 1f) * bars.size).toInt().coerceIn(0, bars.size)
    val label = contentDescription
    val currentOnSeek by rememberUpdatedState(onSeek)
    val latestProgress by rememberUpdatedState(progress)
    val seekable = onSeek != null
    val contentWidth = SCROLL_SLOT_WIDTH * slots
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val contentWidthPx = with(density) { contentWidth.toPx() }
    val tapModifier = if (seekable) {
        Modifier.pointerInput(Unit) {
            detectTapGestures { offset ->
                currentOnSeek?.invoke(PlaybackMath.progressForX(offset.x, contentWidthPx))
            }
        }
    } else {
        Modifier
    }
    BoxWithConstraints(
        modifier = modifier.clearAndSetSemantics {
            if (label != null) this.contentDescription = label
        },
    ) {
        val viewportWidthPx = with(density) { maxWidth.toPx() }
        LaunchedEffect(contentWidthPx, viewportWidthPx) {
            snapshotFlow { latestProgress }.collect { target ->
                if (!scrollState.isScrollInProgress) {
                    val offset = PlaybackMath.scrollOffsetForProgress(target, contentWidthPx, viewportWidthPx)
                    scrollState.scrollTo(offset.roundToInt())
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .horizontalScroll(scrollState),
        ) {
            Box(
                modifier = Modifier
                    .width(contentWidth)
                    .fillMaxHeight()
                    .then(tapModifier),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(SCROLL_BAR_GAP),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    for (index in 0 until slots) {
                        val level = bars.getOrElse(index) { 0f }.coerceIn(0f, 1f)
                        val fraction by animateFloatAsState(
                            targetValue = 0.10f + level * 0.90f,
                            animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessLow),
                            label = "scrollWaveBar",
                        )
                        val color by animateColorAsState(
                            targetValue = if (index < played) {
                                scheme.primary
                            } else {
                                scheme.onSurfaceVariant.copy(alpha = 0.28f)
                            },
                            animationSpec = tween(180),
                            label = "scrollWaveColor",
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
                val tickWidth = 2.dp
                markerProgress.forEach { raw ->
                    val clamped = raw.coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .offset(x = (contentWidth - tickWidth) * clamped)
                            .width(tickWidth)
                            .fillMaxHeight()
                            .clip(RecorderPillShape)
                            .background(scheme.tertiary),
                    )
                }
            }
        }
    }
}
