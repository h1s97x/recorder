package com.zenkit.recorder.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.recorder.R
import com.zenkit.recorder.domain.recording.PlaybackMath
import com.zenkit.recorder.domain.recording.PlaybackSpeed
import com.zenkit.recorder.domain.recording.RecordingFormatter
import com.zenkit.recorder.domain.recording.TrimResult
import com.zenkit.recorder.ui.CircleActionButton
import com.zenkit.recorder.ui.DeleteRecordingDialog
import com.zenkit.recorder.ui.PlaybackWaveform
import com.zenkit.recorder.ui.RecorderIcon
import com.zenkit.recorder.ui.RecorderIconButton
import com.zenkit.recorder.ui.RecorderIconImage
import com.zenkit.recorder.ui.RecordingSharer
import com.zenkit.recorder.ui.RenameRecordingDialog
import com.zenkit.recorder.ui.TabularNumbers
import com.zenkit.recorder.ui.TrimRecordingDialog
import com.zenkit.recorder.ui.ZenCard
import com.zenkit.recorder.ui.mutedContentColor
import com.zenkit.recorder.ui.pressScale
import com.zenkit.recorder.ui.rememberRecorderHaptics
import com.zenkit.recorder.ui.theme.RecorderLargeShape
import com.zenkit.recorder.ui.theme.RecorderPillShape
import com.zenkit.recorder.ui.theme.tonalPlayerBrush

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    viewModel: PlayerViewModel,
    onLibraryChanged: () -> Unit,
    onMessage: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsState()
    val recording = state.recording ?: return
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val scheme = MaterialTheme.colorScheme
    val haptics = rememberRecorderHaptics()
    var dragProgress by remember(recording.fileName) { mutableStateOf<Float?>(null) }
    val dialog = state.dialog

    val duration = state.durationMs
    val progress = dragProgress ?: PlaybackMath.progress(state.positionMs, duration)
    val displayPosition = dragProgress?.let { PlaybackMath.positionForProgress(it, duration) } ?: state.positionMs
    val dragging = dragProgress != null

    BackHandler {
        viewModel.close()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(scheme.background)
            .background(tonalPlayerBrush())
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RecorderIconButton(
                icon = RecorderIcon.BACK,
                contentDescription = stringResource(R.string.action_back),
                onClick = { viewModel.close() },
                size = 42.dp,
                iconSize = 22.dp,
                containerColor = scheme.surface,
                contentColor = scheme.onBackground,
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = stringResource(R.string.player_title),
                style = MaterialTheme.typography.titleLarge,
                color = scheme.onBackground,
            )
        }

        Spacer(Modifier.height(16.dp))

        ZenCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RecorderLargeShape,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = recording.title,
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.titleLarge,
                    color = scheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(
                        R.string.player_meta_line,
                        RecordingFormatter.formatDuration(duration),
                        RecordingFormatter.formatSize(recording.sizeBytes),
                        RecordingFormatter.formatDate(
                            recording.createdAtMillis,
                            System.currentTimeMillis(),
                            locale = locale,
                        ),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodySmall,
                    color = mutedContentColor(),
                )

                Spacer(Modifier.height(22.dp))

                if (state.loadFailed) {
                    Text(
                        text = stringResource(R.string.player_load_failed),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.error,
                    )
                } else {
                    PlaybackWaveform(
                        levels = state.waveform,
                        progress = progress,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        contentDescription = stringResource(R.string.files_action_waveform),
                        onScrub = { dragProgress = it },
                        onSeek = if (duration > 0L) {
                            { target ->
                                dragProgress = null
                                haptics.tick()
                                viewModel.seekTo(PlaybackMath.positionForProgress(target, duration))
                            }
                        } else {
                            null
                        },
                        markerProgress = state.markers.map { PlaybackMath.progress(it, duration) },
                    )
                    Spacer(Modifier.height(14.dp))
                    Slider(
                        value = progress,
                        onValueChange = { dragProgress = it },
                        onValueChangeFinished = {
                            dragProgress?.let { viewModel.seekTo(PlaybackMath.positionForProgress(it, duration)) }
                            dragProgress = null
                        },
                        enabled = duration > 0L,
                        colors = SliderDefaults.colors(
                            thumbColor = scheme.primary,
                            activeTrackColor = scheme.primary,
                            inactiveTrackColor = scheme.surfaceContainerHighest,
                            activeTickColor = Color.Transparent,
                            inactiveTickColor = Color.Transparent,
                            disabledThumbColor = scheme.outline,
                            disabledActiveTrackColor = scheme.outlineVariant,
                            disabledInactiveTrackColor = scheme.surfaceContainerHighest,
                        ),
                        thumb = {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .shadow(
                                        elevation = 4.dp,
                                        shape = CircleShape,
                                        clip = false,
                                        ambientColor = scheme.primary.copy(alpha = 0.45f),
                                        spotColor = scheme.primary.copy(alpha = 0.45f),
                                    )
                                    .background(if (duration > 0L) scheme.primary else scheme.outline, CircleShape),
                            )
                        },
                    )
                    val emphasized = dragging || state.isPlaying
                    val positionColor by animateColorAsState(
                        targetValue = if (emphasized) scheme.primary else scheme.onSurfaceVariant,
                        animationSpec = tween(220),
                        label = "positionColor",
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = RecordingFormatter.formatDuration(displayPosition),
                            style = TabularNumbers.copy(
                                fontSize = 12.sp,
                                fontWeight = if (emphasized) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = positionColor,
                        )
                        Text(
                            text = RecordingFormatter.formatDuration(duration),
                            style = TabularNumbers.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                            color = mutedContentColor(),
                        )
                    }

                    if (state.markers.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            state.markers.forEachIndexed { index, markerMs ->
                                MarkerChip(
                                    index = index + 1,
                                    markerMs = markerMs,
                                    onClick = {
                                        haptics.tick()
                                        viewModel.seekToMarker(markerMs)
                                    },
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    val playIcon = when {
                        state.isPlaying -> RecorderIcon.PAUSE
                        state.completed -> RecorderIcon.REPLAY
                        else -> RecorderIcon.PLAY
                    }
                    val playDescription = stringResource(
                        when {
                            state.isPlaying -> R.string.player_action_pause
                            state.completed -> R.string.player_action_replay
                            else -> R.string.player_action_play
                        },
                    )
                    CircleActionButton(
                        icon = playIcon,
                        onClick = {
                            haptics.confirm()
                            viewModel.togglePlay()
                        },
                        contentDescription = playDescription,
                        size = 84.dp,
                        iconSize = 32.dp,
                        halo = state.isPlaying,
                    )

                    Spacer(Modifier.height(4.dp))

                    SpeedPill(
                        speed = state.speed,
                        onClick = {
                            haptics.tick()
                            viewModel.cycleSpeed()
                        },
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PlayerActionButton(
                label = stringResource(R.string.player_rename),
                icon = RecorderIcon.EDIT,
                modifier = Modifier.weight(1f),
                onClick = { viewModel.showRenameDialog() },
            )
            PlayerActionButton(
                label = stringResource(R.string.player_trim),
                icon = RecorderIcon.TRIM,
                modifier = Modifier.weight(1f),
                enabled = duration > 0L,
                onClick = { viewModel.showTrimDialog() },
            )
            PlayerActionButton(
                label = stringResource(R.string.player_share),
                icon = RecorderIcon.SHARE,
                modifier = Modifier.weight(1f),
                onClick = {
                    if (!RecordingSharer.share(context, recording)) onMessage(R.string.share_failed)
                },
            )
            PlayerActionButton(
                label = stringResource(R.string.player_delete),
                icon = RecorderIcon.DELETE,
                modifier = Modifier.weight(1f),
                tint = scheme.error,
                onClick = { viewModel.showDeleteDialog() },
            )
        }
        Spacer(Modifier.height(16.dp))
    }

    if (dialog == PlayerDialog.RENAME) {
        RenameRecordingDialog(
            initialTitle = recording.title,
            onDismiss = { viewModel.dismissDialog() },
            onRename = { newTitle -> viewModel.rename(newTitle) },
            onRenamed = { onLibraryChanged() },
        )
    }
    if (dialog == PlayerDialog.TRIM) {
        TrimRecordingDialog(
            title = recording.title,
            durationMs = duration,
            waveform = state.waveform,
            markers = state.markers,
            onDismiss = { viewModel.dismissDialog() },
            onTrim = { startMs, endMs -> viewModel.trim(startMs, endMs) },
            onFinished = { result ->
                if (result is TrimResult.Success) {
                    onLibraryChanged()
                    onMessage(R.string.trim_success)
                }
            },
        )
    }
    if (dialog == PlayerDialog.DELETE) {
        DeleteRecordingDialog(
            title = recording.title,
            onDismiss = { viewModel.dismissDialog() },
            onConfirm = {
                val deleted = viewModel.deleteCurrent()
                if (!deleted) onMessage(R.string.delete_failed)
                onLibraryChanged()
                deleted
            },
        )
    }
}

/** Speed selector pill: label rolls vertically on change and the pill bounces in accent while non-1x. */
@Composable
private fun SpeedPill(
    speed: PlaybackSpeed,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val highlighted = speed != PlaybackSpeed.X1
    val container by animateColorAsState(
        targetValue = if (highlighted) scheme.primaryContainer else scheme.surfaceContainerHigh,
        animationSpec = tween(260),
        label = "speedContainer",
    )
    val content by animateColorAsState(
        targetValue = if (highlighted) scheme.primary else scheme.onSurface,
        animationSpec = tween(260),
        label = "speedContent",
    )
    val bounce = remember { Animatable(1f) }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(speed) {
        if (first) {
            first = false
            return@LaunchedEffect
        }
        bounce.snapTo(1.14f)
        bounce.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow))
    }
    Row(
        modifier = Modifier
            .graphicsLayer {
                scaleX = bounce.value
                scaleY = bounce.value
            }
            .pressScale(interaction, 0.93f)
            .heightIn(min = 48.dp)
            .clip(RecorderPillShape)
            .background(container)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClickLabel = stringResource(R.string.player_speed_action),
                onClick = onClick,
            )
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedContent(
            targetState = speed,
            transitionSpec = {
                val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                (slideInVertically(tween(200)) { dir * it / 2 } + fadeIn(tween(170))) togetherWith
                    (slideOutVertically(tween(160)) { -dir * it / 2 } + fadeOut(tween(120)))
            },
            label = "speedLabel",
        ) { target ->
            Text(
                text = stringResource(R.string.player_speed, target.label),
                style = MaterialTheme.typography.labelLarge,
                color = content,
            )
        }
    }
}

/** Compact bookmark chip; tapping jumps playback to the saved marker time. */
@Composable
private fun MarkerChip(
    index: Int,
    markerMs: Long,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val time = RecordingFormatter.formatDuration(markerMs)
    val jumpLabel = stringResource(R.string.player_marker_jump, time)
    Row(
        modifier = Modifier
            .pressScale(interaction, 0.94f)
            .heightIn(min = 32.dp)
            .clip(RecorderPillShape)
            .background(scheme.primaryContainer)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClickLabel = jumpLabel,
                onClick = onClick,
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RecorderIconImage(
            icon = RecorderIcon.MARK,
            modifier = Modifier.size(12.dp),
            tint = scheme.primary,
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = stringResource(R.string.player_marker_chip, index, time),
            style = TabularNumbers.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
            color = scheme.primary,
            maxLines = 1,
        )
    }
}

@Composable
private fun PlayerActionButton(
    label: String,
    icon: RecorderIcon,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    enabled: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val haptics = rememberRecorderHaptics()
    val shape = RoundedCornerShape(22.dp)
    val content = if (enabled) tint else tint.copy(alpha = 0.35f)
    Column(
        modifier = modifier
            .pressScale(interaction, 0.96f)
            .clip(shape)
            .background(scheme.surface)
            .border(1.dp, scheme.outlineVariant.copy(alpha = 0.75f), shape)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                enabled = enabled,
                role = Role.Button,
                onClickLabel = label,
                onClick = {
                    haptics.tick()
                    onClick()
                },
            )
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RecorderIconImage(icon = icon, modifier = Modifier.size(22.dp), tint = content)
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = content,
            maxLines = 1,
        )
    }
}
