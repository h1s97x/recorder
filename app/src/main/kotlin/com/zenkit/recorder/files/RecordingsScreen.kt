package com.zenkit.recorder.files

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.zenkit.recorder.R
import com.zenkit.recorder.domain.recording.Recording
import com.zenkit.recorder.domain.recording.RecordingFormatter
import com.zenkit.recorder.ui.DeleteRecordingDialog
import com.zenkit.recorder.ui.RecorderIcon
import com.zenkit.recorder.ui.RecorderIconImage
import com.zenkit.recorder.ui.RecordingSharer
import com.zenkit.recorder.ui.RenameRecordingDialog
import com.zenkit.recorder.ui.ZenCard
import com.zenkit.recorder.ui.mutedContentColor
import com.zenkit.recorder.ui.theme.RecorderPillShape

@Composable
fun RecordingsScreen(
    viewModel: RecordingsViewModel,
    onOpenPlayer: (Recording) -> Unit,
    onMessage: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val recordings by viewModel.recordings.collectAsState()
    val query by viewModel.query.collectAsState()
    val total by viewModel.totalCount.collectAsState()
    val loaded by viewModel.loaded.collectAsState()
    var renameTarget by remember { mutableStateOf<Recording?>(null) }
    var deleteTarget by remember { mutableStateOf<Recording?>(null) }

    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(Unit) { viewModel.refresh() }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                text = stringResource(R.string.files_title),
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (total > 0) {
                Text(
                    text = stringResource(R.string.files_count, total),
                    modifier = Modifier.padding(bottom = 6.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = mutedContentColor(),
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        SearchBar(query = query, onQueryChange = viewModel::setQuery)
        Spacer(Modifier.height(14.dp))

        when {
            !loaded && total == 0 -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary, strokeWidth = 2.5.dp)
                }
            }
            total == 0 -> EmptyLibrary()
            recordings.isEmpty() -> EmptySearch()
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 130.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(recordings, key = { it.fileName }) { recording ->
                        RecordingCard(
                            recording = recording,
                            onClick = { onOpenPlayer(recording) },
                            onRename = { renameTarget = recording },
                            onShare = {
                                if (!RecordingSharer.share(context, recording)) onMessage(R.string.share_failed)
                            },
                            onDelete = { deleteTarget = recording },
                        )
                    }
                }
            }
        }
    }

    renameTarget?.let { target ->
        RenameRecordingDialog(
            initialTitle = target.title,
            onDismiss = { renameTarget = null },
            onRename = { newTitle -> viewModel.rename(target.fileName, newTitle) },
        )
    }
    deleteTarget?.let { target ->
        DeleteRecordingDialog(
            title = target.title,
            onDismiss = { deleteTarget = null },
            onConfirm = {
                val deleted = viewModel.delete(target.fileName)
                if (!deleted) onMessage(R.string.delete_failed)
                deleted
            },
        )
    }
}

@Composable
private fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RecorderPillShape,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RecorderIconImage(
                icon = RecorderIcon.SEARCH,
                modifier = Modifier.size(20.dp),
                tint = mutedContentColor(),
            )
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 14.dp),
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = stringResource(R.string.files_search_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = mutedContentColor(),
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(32.dp),
                ) {
                    RecorderIconImage(
                        icon = RecorderIcon.CLOSE,
                        modifier = Modifier.size(18.dp),
                        tint = mutedContentColor(),
                    )
                }
            }
        }
    }
}

@Composable
private fun RecordingCard(
    recording: Recording,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val errorColor = MaterialTheme.colorScheme.error

    ZenCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(start = 18.dp, top = 16.dp, bottom = 16.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = recording.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = stringResource(
                        R.string.files_meta_line,
                        RecordingFormatter.formatDuration(recording.durationMs),
                        RecordingFormatter.formatSize(recording.sizeBytes),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = mutedContentColor(),
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = RecordingFormatter.formatDate(recording.createdAtMillis, System.currentTimeMillis()),
                    style = MaterialTheme.typography.bodySmall,
                    color = mutedContentColor(),
                )
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    RecorderIconImage(
                        icon = RecorderIcon.MORE,
                        modifier = Modifier.size(22.dp),
                        tint = mutedContentColor(),
                    )
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    containerColor = MaterialTheme.colorScheme.surface,
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.files_action_rename)) },
                        leadingIcon = {
                            RecorderIconImage(RecorderIcon.EDIT, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurface)
                        },
                        onClick = {
                            menuOpen = false
                            onRename()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.files_action_share)) },
                        leadingIcon = {
                            RecorderIconImage(RecorderIcon.SHARE, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurface)
                        },
                        onClick = {
                            menuOpen = false
                            onShare()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.files_action_delete), color = errorColor) },
                        leadingIcon = {
                            RecorderIconImage(RecorderIcon.DELETE, Modifier.size(20.dp), tint = errorColor)
                        },
                        onClick = {
                            menuOpen = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyLibrary() {
    EmptyState(
        icon = RecorderIcon.MIC,
        titleRes = R.string.files_empty_title,
        subtitleRes = R.string.files_empty_subtitle,
    )
}

@Composable
private fun EmptySearch() {
    EmptyState(
        icon = RecorderIcon.SEARCH,
        titleRes = R.string.files_search_empty_title,
        subtitleRes = R.string.files_search_empty_subtitle,
    )
}

@Composable
private fun EmptyState(
    icon: RecorderIcon,
    @StringRes titleRes: Int,
    @StringRes subtitleRes: Int,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 100.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center,
        ) {
            RecorderIconImage(
                icon = icon,
                modifier = Modifier.size(36.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = stringResource(titleRes),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(subtitleRes),
            style = MaterialTheme.typography.bodyMedium,
            color = mutedContentColor(),
            textAlign = TextAlign.Center,
            lineHeight = 20.sp,
        )
    }
}
