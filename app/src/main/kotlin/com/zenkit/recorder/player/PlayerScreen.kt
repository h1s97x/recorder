package com.zenkit.recorder.player

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.recorder.R
import com.zenkit.recorder.domain.recording.PlaybackMath
import com.zenkit.recorder.domain.recording.RecordingFormatter
import com.zenkit.recorder.ui.DeleteRecordingDialog
import com.zenkit.recorder.ui.RecorderIcon
import com.zenkit.recorder.ui.RecorderIconImage
import com.zenkit.recorder.ui.RecordingSharer
import com.zenkit.recorder.ui.RenameRecordingDialog
import com.zenkit.recorder.ui.TabularNumbers
import com.zenkit.recorder.ui.ZenCard
import com.zenkit.recorder.ui.mutedContentColor
import com.zenkit.recorder.ui.theme.RecorderPillShape
import com.zenkit.recorder.ui.theme.RecorderSmallShape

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
    var dragProgress by remember(recording.fileName) { mutableStateOf<Float?>(null) }
    var renameOpen by remember { mutableStateOf(false) }
    var deleteOpen by remember { mutableStateOf(false) }

    val duration = state.durationMs
    val progress = dragProgress ?: PlaybackMath.progress(state.positionMs, duration)
    val displayPosition = dragProgress?.let { PlaybackMath.positionForProgress(it, duration) } ?: state.positionMs

    BackHandler {
        viewModel.close()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { viewModel.close() }) {
                RecorderIconImage(
                    icon = RecorderIcon.BACK,
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = stringResource(R.string.player_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        Spacer(Modifier.height(12.dp))

        ZenCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(22.dp)) {
                Text(
                    text = recording.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(
                        R.string.player_meta_line,
                        RecordingFormatter.formatDuration(duration),
                        RecordingFormatter.formatSize(recording.sizeBytes),
                        RecordingFormatter.formatDate(recording.createdAtMillis, System.currentTimeMillis()),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = mutedContentColor(),
                )

                Spacer(Modifier.height(26.dp))

                if (state.loadFailed) {
                    Text(
                        text = stringResource(R.string.player_load_failed),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else {
                    Slider(
                        value = progress,
                        onValueChange = { dragProgress = it },
                        onValueChangeFinished = {
                            dragProgress?.let { viewModel.seekTo(PlaybackMath.positionForProgress(it, duration)) }
                            dragProgress = null
                        },
                        enabled = duration > 0L,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant,
                        ),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = RecordingFormatter.formatDuration(displayPosition),
                            style = TabularNumbers.copy(fontSize = 12.sp, fontWeight = FontWeight.Normal),
                            color = mutedContentColor(),
                        )
                        Text(
                            text = RecordingFormatter.formatDuration(duration),
                            style = TabularNumbers.copy(fontSize = 12.sp, fontWeight = FontWeight.Normal),
                            color = mutedContentColor(),
                        )
                    }

                    Spacer(Modifier.height(24.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .clickable(onClick = viewModel::togglePlay),
                            contentAlignment = Alignment.Center,
                        ) {
                            val icon = when {
                                state.isPlaying -> RecorderIcon.PAUSE
                                state.completed -> RecorderIcon.REPLAY
                                else -> RecorderIcon.PLAY
                            }
                            RecorderIconImage(
                                icon = icon,
                                modifier = Modifier.size(34.dp),
                                tint = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                    }

                    Spacer(Modifier.height(22.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RecorderPillShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable(onClick = viewModel::cycleSpeed)
                                .padding(horizontal = 18.dp, vertical = 9.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.player_speed, state.speed.label),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PlayerActionButton(
                label = stringResource(R.string.player_rename),
                icon = RecorderIcon.EDIT,
                modifier = Modifier.weight(1f),
                onClick = { renameOpen = true },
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
                tint = MaterialTheme.colorScheme.error,
                onClick = { deleteOpen = true },
            )
        }
    }

    if (renameOpen) {
        RenameRecordingDialog(
            initialTitle = recording.title,
            onDismiss = { renameOpen = false },
            onRename = { newTitle -> viewModel.rename(newTitle) },
            onRenamed = { onLibraryChanged() },
        )
    }
    if (deleteOpen) {
        DeleteRecordingDialog(
            title = recording.title,
            onDismiss = { deleteOpen = false },
            onConfirm = {
                val deleted = viewModel.deleteCurrent()
                if (!deleted) onMessage(R.string.delete_failed)
                onLibraryChanged()
                deleted
            },
        )
    }
}

@Composable
private fun PlayerActionButton(
    label: String,
    icon: RecorderIcon,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
) {
    Column(
        modifier = modifier
            .clip(RecorderSmallShape)
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RecorderIconImage(icon = icon, modifier = Modifier.size(22.dp), tint = tint)
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = tint,
            maxLines = 1,
        )
    }
}
