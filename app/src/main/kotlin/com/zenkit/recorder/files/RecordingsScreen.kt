package com.zenkit.recorder.files

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.zenkit.recorder.R
import com.zenkit.recorder.domain.recording.PlaybackMath
import com.zenkit.recorder.domain.recording.Recording
import com.zenkit.recorder.domain.recording.RecordingFormatter
import com.zenkit.recorder.domain.recording.RecordingSort
import com.zenkit.recorder.ui.DeleteRecordingDialog
import com.zenkit.recorder.ui.DeleteSelectedDialog
import com.zenkit.recorder.ui.PlaybackWaveform
import com.zenkit.recorder.ui.RecorderIcon
import com.zenkit.recorder.ui.RecorderIconButton
import com.zenkit.recorder.ui.RecorderIconImage
import com.zenkit.recorder.ui.RecorderMotion
import com.zenkit.recorder.ui.RecordingSharer
import com.zenkit.recorder.ui.RenameRecordingDialog
import com.zenkit.recorder.ui.TabularNumbers
import com.zenkit.recorder.ui.TrashDialog
import com.zenkit.recorder.ui.ZenCard
import com.zenkit.recorder.ui.mutedContentColor
import com.zenkit.recorder.ui.pressScale
import com.zenkit.recorder.ui.rememberRecorderHaptics
import com.zenkit.recorder.ui.subtleCardBorder
import com.zenkit.recorder.ui.theme.RecorderPillShape
import kotlinx.coroutines.delay

@Composable
fun RecordingsScreen(
    viewModel: RecordingsViewModel,
    onOpenPlayer: (Recording) -> Unit,
    onMessage: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onMessageText: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val recordings by viewModel.recordings.collectAsState()
    val query by viewModel.query.collectAsState()
    val sort by viewModel.sort.collectAsState()
    val favorites by viewModel.favorites.collectAsState()
    val filter by viewModel.filter.collectAsState()
    val total by viewModel.totalCount.collectAsState()
    val loaded by viewModel.loaded.collectAsState()
    val importing by viewModel.importing.collectAsState()
    val exporting by viewModel.exporting.collectAsState()
    val inlinePlayback by viewModel.inlinePlayback.collectAsState()
    val selection by viewModel.selection.collectAsState()
    val trash by viewModel.trash.collectAsState()
    // Dialog / export targets are stored by file name so they survive rotation and process recreation.
    var renameTargetName by rememberSaveable { mutableStateOf<String?>(null) }
    var deleteTargetName by rememberSaveable { mutableStateOf<String?>(null) }
    var exportTargetName by rememberSaveable { mutableStateOf<String?>(null) }
    var deleteSelectionOpen by rememberSaveable { mutableStateOf(false) }
    var trashOpen by rememberSaveable { mutableStateOf(false) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            viewModel.importAudio(uri) { ok ->
                onMessage(if (ok) R.string.import_success else R.string.import_failed)
            }
        }
    }
    val exportOneLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/*")) { uri ->
        val targetName = exportTargetName
        exportTargetName = null
        if (uri != null && targetName != null) {
            viewModel.exportAudioByName(uri, targetName) { ok ->
                onMessage(if (ok) R.string.export_success else R.string.export_failed)
            }
        }
    }
    val exportAllLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { treeUri ->
        if (treeUri != null) {
            viewModel.exportAllTo(treeUri) { count ->
                if (count > 0) {
                    onMessageText(context.getString(R.string.export_all_result, count))
                } else {
                    onMessage(R.string.export_failed)
                }
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(Unit) { viewModel.refresh() }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.refresh()
                Lifecycle.Event.ON_STOP -> viewModel.stopInlinePlayback()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.stopInlinePlayback()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selection.active) {
                RecorderIconButton(
                    icon = RecorderIcon.BACK,
                    contentDescription = stringResource(R.string.files_selection_exit),
                    onClick = { viewModel.exitSelection() },
                    size = 40.dp,
                    iconSize = 20.dp,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.files_selection_count, selection.count),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val allVisibleSelected = recordings.isNotEmpty() && recordings.all { it.fileName in selection.selected }
                if (recordings.isNotEmpty()) {
                    CompactActionPill(
                        text = stringResource(
                            if (allVisibleSelected) R.string.files_selection_clear_all else R.string.files_selection_select_all,
                        ),
                        onClick = { viewModel.toggleSelectAll() },
                    )
                    Spacer(Modifier.width(6.dp))
                }
                val canDelete = selection.count > 0
                RecorderIconButton(
                    icon = RecorderIcon.DELETE,
                    contentDescription = stringResource(R.string.files_action_delete_selected),
                    onClick = { if (canDelete) deleteSelectionOpen = true },
                    size = 40.dp,
                    iconSize = 20.dp,
                    containerColor = if (canDelete) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    contentColor = if (canDelete) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline,
                )
            } else {
                Text(
                    text = stringResource(R.string.files_title),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (total > 0) {
                    CompactActionPill(
                        text = stringResource(R.string.files_action_select),
                        onClick = { viewModel.startSelection() },
                    )
                    Spacer(Modifier.width(6.dp))
                }
                if (importing) {
                    Box(
                        modifier = Modifier.size(48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 2.dp,
                        )
                    }
                } else {
                    RecorderIconButton(
                        icon = RecorderIcon.IMPORT,
                        contentDescription = stringResource(R.string.files_action_import),
                        onClick = { importLauncher.launch(arrayOf("audio/*")) },
                        size = 40.dp,
                        iconSize = 20.dp,
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    )
                }
                AnimatedVisibility(
                    visible = total > 0,
                    enter = fadeIn(tween(220)) + scaleIn(
                        initialScale = 0.8f,
                        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
                    ),
                    exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.8f),
                ) {
                    Spacer(Modifier.width(8.dp))
                    CountPill(
                        count = if (query.isBlank() && filter == LibraryFilter.ALL) total else recordings.size,
                        searching = query.isNotBlank() || filter == LibraryFilter.FAVORITES,
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        SearchBar(query = query, onQueryChange = viewModel::setQuery)
        Spacer(Modifier.height(10.dp))
        RecordingsToolbar(
            sort = sort,
            onSortChange = viewModel::setSort,
            filter = filter,
            onFilterChange = viewModel::setFilter,
            trashCount = trash.size,
            onOpenTrash = { trashOpen = true },
        )
        Spacer(Modifier.height(12.dp))

        val content = when {
            !loaded && total == 0 -> LibraryContent.LOADING
            total == 0 -> LibraryContent.EMPTY
            filter == LibraryFilter.FAVORITES && favorites.isEmpty() -> LibraryContent.EMPTY_FAVORITES
            recordings.isEmpty() -> LibraryContent.NO_MATCH
            else -> LibraryContent.LIST
        }
        AnimatedContent(
            targetState = content,
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            transitionSpec = {
                (fadeIn(tween(240, delayMillis = 40)) + scaleIn(initialScale = 0.98f, animationSpec = tween(260))) togetherWith
                    (fadeOut(tween(140)) + scaleOut(targetScale = 0.98f, animationSpec = tween(160)))
            },
            label = "libraryContent",
        ) { state ->
            when (state) {
                LibraryContent.LOADING -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary, strokeWidth = 2.5.dp)
                    }
                }
                LibraryContent.EMPTY -> EmptyLibrary()
                LibraryContent.EMPTY_FAVORITES -> EmptyFavorites()
                LibraryContent.NO_MATCH -> EmptySearch()
                LibraryContent.LIST -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 2.dp, bottom = 130.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        itemsIndexed(recordings, key = { _, recording -> recording.fileName }) { index, recording ->
                            RecordingCard(
                                recording = recording,
                                playback = inlinePlayback.takeIf { !selection.active && it.fileName == recording.fileName },
                                selectionMode = selection.active,
                                selected = recording.fileName in selection.selected,
                                favorite = recording.fileName in favorites,
                                onToggleFavorite = { viewModel.toggleFavorite(recording.fileName) },
                                onToggleSelect = { viewModel.toggleSelection(recording.fileName) },
                                onLongPress = { viewModel.startSelection(recording.fileName) },
                                onTogglePlay = { viewModel.toggleInlinePlayback(recording) },
                                onSeek = { positionMs -> viewModel.seekInlinePlayback(positionMs) },
                                onClick = {
                                    if (selection.active) {
                                        viewModel.toggleSelection(recording.fileName)
                                    } else {
                                        viewModel.stopInlinePlayback()
                                        onOpenPlayer(recording)
                                    }
                                },
                                onRename = { renameTargetName = recording.fileName },
                                onExport = {
                                    exportTargetName = recording.fileName
                                    exportOneLauncher.launch(recording.fileName)
                                },
                                onShare = {
                                    if (!RecordingSharer.share(context, recording)) onMessage(R.string.share_failed)
                                },
                                onDelete = { deleteTargetName = recording.fileName },
                                index = index,
                                modifier = Modifier.animateItem(),
                            )
                        }
                        if (!selection.active) {
                            item(key = "export_all") {
                                ExportAllButton(
                                    exporting = exporting,
                                    onClick = { exportAllLauncher.launch(null) },
                                    modifier = Modifier.animateItem(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    renameTargetName?.let { name ->
        viewModel.recordingByFileName(name)?.let { target ->
            RenameRecordingDialog(
                initialTitle = target.title,
                onDismiss = { renameTargetName = null },
                onRename = { newTitle -> viewModel.rename(target.fileName, newTitle) },
            )
        }
    }
    deleteTargetName?.let { name ->
        viewModel.recordingByFileName(name)?.let { target ->
            DeleteRecordingDialog(
                title = target.title,
                onDismiss = { deleteTargetName = null },
                onConfirm = {
                    val deleted = viewModel.delete(target.fileName)
                    if (!deleted) onMessage(R.string.delete_failed)
                    deleted
                },
            )
        }
    }
    if (deleteSelectionOpen && selection.active) {
        DeleteSelectedDialog(
            count = selection.count,
            onDismiss = { deleteSelectionOpen = false },
            onConfirm = {
                val deleted = viewModel.deleteSelected()
                deleteSelectionOpen = false
                if (deleted > 0) {
                    onMessageText(context.getString(R.string.files_delete_multi_result, deleted))
                } else {
                    onMessage(R.string.delete_failed)
                }
                deleted > 0
            },
        )
    }
    if (trashOpen) {
        TrashDialog(
            items = trash,
            onDismiss = { trashOpen = false },
            onRestore = { item -> viewModel.restoreFromTrash(item.fileName) },
            onDelete = { item -> viewModel.deleteFromTrash(item.fileName) },
            onEmptyAll = { viewModel.emptyTrash() },
            onRestored = { item -> onMessageText(context.getString(R.string.trash_restore_success, item.title)) },
            onEmptied = { count -> onMessageText(context.getString(R.string.trash_empty_result, count)) },
        )
    }
}

@Composable
private fun CompactActionPill(text: String, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RecorderPillShape,
        color = scheme.surface,
        contentColor = scheme.onSurface,
        border = subtleCardBorder(alpha = 0.6f),
    ) {
        Text(
            text = text,
            modifier = Modifier
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 9.dp),
            style = MaterialTheme.typography.labelLarge,
            color = scheme.onSurface,
            maxLines = 1,
        )
    }
}

private enum class LibraryContent { LOADING, EMPTY, EMPTY_FAVORITES, NO_MATCH, LIST }

@Composable
private fun FilterPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val haptics = rememberRecorderHaptics()
    Surface(
        shape = RecorderPillShape,
        color = if (selected) scheme.primaryContainer else scheme.surface,
        contentColor = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
        border = if (selected) null else subtleCardBorder(alpha = 0.6f),
    ) {
        Text(
            text = label,
            modifier = Modifier
                .clickable(
                    role = Role.Tab,
                    onClickLabel = label,
                    onClick = {
                        haptics.tick()
                        onClick()
                    },
                )
                .padding(horizontal = 14.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun RecordingsToolbar(
    sort: RecordingSort,
    onSortChange: (RecordingSort) -> Unit,
    filter: LibraryFilter,
    onFilterChange: (LibraryFilter) -> Unit,
    trashCount: Int,
    onOpenTrash: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var menuOpen by remember { mutableStateOf(false) }
    val sortLabel = stringResource(R.string.files_sort_action)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterPill(
            label = stringResource(R.string.files_filter_all),
            selected = filter == LibraryFilter.ALL,
            onClick = { onFilterChange(LibraryFilter.ALL) },
        )
        FilterPill(
            label = stringResource(R.string.files_filter_favorites),
            selected = filter == LibraryFilter.FAVORITES,
            onClick = { onFilterChange(LibraryFilter.FAVORITES) },
        )
        if (trashCount > 0) {
            TrashEntryPill(count = trashCount, onClick = onOpenTrash)
        }
        Box {
            Surface(
                shape = RecorderPillShape,
                color = scheme.surface,
                contentColor = scheme.onSurface,
                border = subtleCardBorder(alpha = 0.6f),
            ) {
                Row(
                    modifier = Modifier
                        .semantics { contentDescription = sortLabel }
                        .clickable(
                            role = Role.Button,
                            onClickLabel = sortLabel,
                            onClick = { menuOpen = true },
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RecorderIconImage(
                        icon = RecorderIcon.SORT,
                        modifier = Modifier.size(16.dp),
                        tint = scheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(sortLabelRes(sort)),
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.onSurface,
                        maxLines = 1,
                    )
                }
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                shape = RoundedCornerShape(20.dp),
                containerColor = scheme.surface,
                tonalElevation = 0.dp,
                shadowElevation = 10.dp,
            ) {
                RecordingSort.entries.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(sortLabelRes(option)),
                                style = MaterialTheme.typography.titleSmall,
                                color = scheme.onSurface,
                            )
                        },
                        trailingIcon = if (option == sort) {
                            {
                                RecorderIconImage(
                                    icon = RecorderIcon.CHECK,
                                    modifier = Modifier.size(18.dp),
                                    tint = scheme.primary,
                                )
                            }
                        } else {
                            null
                        },
                        onClick = {
                            menuOpen = false
                            onSortChange(option)
                        },
                    )
                }
            }
        }
    }
}

@StringRes
private fun sortLabelRes(sort: RecordingSort): Int = when (sort) {
    RecordingSort.NEWEST -> R.string.files_sort_newest
    RecordingSort.OLDEST -> R.string.files_sort_oldest
    RecordingSort.TITLE -> R.string.files_sort_title
    RecordingSort.DURATION -> R.string.files_sort_duration
    RecordingSort.SIZE -> R.string.files_sort_size
}

@Composable
private fun TrashEntryPill(count: Int, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val haptics = rememberRecorderHaptics()
    val label = stringResource(R.string.files_trash_entry_count, count)
    Surface(
        shape = RecorderPillShape,
        color = scheme.surface,
        contentColor = scheme.onSurface,
        border = subtleCardBorder(alpha = 0.6f),
    ) {
        Row(
            modifier = Modifier
                .clickable(
                    role = Role.Button,
                    onClickLabel = label,
                    onClick = {
                        haptics.tick()
                        onClick()
                    },
                )
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RecorderIconImage(
                icon = RecorderIcon.DELETE,
                modifier = Modifier.size(16.dp),
                tint = scheme.error,
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = scheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun CountPill(count: Int, searching: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RecorderPillShape,
        color = scheme.surface,
        contentColor = scheme.onSurfaceVariant,
        border = subtleCardBorder(alpha = 0.6f),
    ) {
        AnimatedContent(
            targetState = searching,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
            label = "countLabel",
        ) { isSearching ->
            Text(
                text = stringResource(if (isSearching) R.string.files_count_search else R.string.files_count, count),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    val borderColor by animateColorAsState(
        targetValue = if (focused) scheme.primary.copy(alpha = 0.8f) else scheme.outlineVariant.copy(alpha = 0.8f),
        animationSpec = tween(220),
        label = "searchBorder",
    )
    val iconTint by animateColorAsState(
        targetValue = if (focused) scheme.primary else scheme.onSurfaceVariant,
        animationSpec = tween(220),
        label = "searchIcon",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RecorderPillShape)
            .background(scheme.surface)
            .border(if (focused) 1.5.dp else 1.dp, borderColor, RecorderPillShape)
            .padding(start = 16.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RecorderIconImage(
            icon = RecorderIcon.SEARCH,
            modifier = Modifier.size(20.dp),
            tint = iconTint,
        )
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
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
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = scheme.onSurface),
                cursorBrush = SolidColor(scheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.isFocused },
            )
        }
        AnimatedVisibility(
            visible = query.isNotEmpty(),
            enter = fadeIn(tween(160)) + scaleIn(initialScale = 0.6f, animationSpec = tween(180)),
            exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.6f, animationSpec = tween(120)),
        ) {
            RecorderIconButton(
                icon = RecorderIcon.CLOSE,
                contentDescription = stringResource(R.string.files_search_clear),
                onClick = { onQueryChange("") },
                size = 36.dp,
                iconSize = 16.dp,
                containerColor = scheme.surfaceContainerHigh,
                contentColor = scheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RecordingCard(
    recording: Recording,
    playback: InlinePlaybackState?,
    selectionMode: Boolean,
    selected: Boolean,
    favorite: Boolean,
    onToggleFavorite: () -> Unit,
    onToggleSelect: () -> Unit,
    onLongPress: () -> Unit,
    onTogglePlay: () -> Unit,
    onSeek: (Long) -> Unit,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onExport: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    index: Int,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val haptics = rememberRecorderHaptics()
    var menuOpen by remember { mutableStateOf(false) }
    val errorColor = scheme.error
    val openPlayerLabel = stringResource(R.string.files_open_player)
    val selectLabel = stringResource(
        if (selected) R.string.files_selection_deselect else R.string.files_selection_select,
    )
    val clickLabel = if (selectionMode) selectLabel else openPlayerLabel
    val isActive = playback != null && !selectionMode
    val isPlaying = playback?.isPlaying == true
    val playLabel = stringResource(
        when {
            isPlaying -> R.string.files_action_pause_playback
            playback?.completed == true -> R.string.files_action_replay_playback
            else -> R.string.files_action_play
        },
    )
    val playIcon = when {
        isPlaying -> RecorderIcon.PAUSE
        playback?.completed == true -> RecorderIcon.REPLAY
        else -> RecorderIcon.PLAY
    }

    // Staggered entrance: first eight rows cascade 42ms apart, the rest join in together.
    // Keyed on the file only so filtering in the search box never replays the entrance.
    var appeared by remember(recording.fileName) { mutableStateOf(false) }
    LaunchedEffect(recording.fileName) {
        delay(minOf(index, 7) * 42L)
        appeared = true
    }
    val entranceAlpha by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "cardAlpha",
    )
    val entranceOffset by animateFloatAsState(
        targetValue = if (appeared) 0f else 30f,
        animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing),
        label = "cardOffset",
    )

    ZenCard(
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interaction, RecorderMotion.CARD_PRESS_SCALE)
            .graphicsLayer {
                alpha = entranceAlpha
                translationY = entranceOffset.dp.toPx()
            },
        border = if (selectionMode && selected) BorderStroke(1.5.dp, scheme.primary) else subtleCardBorder(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    interactionSource = interaction,
                    indication = LocalIndication.current,
                    onClickLabel = clickLabel,
                    onLongClickLabel = stringResource(R.string.files_action_select),
                    onLongClick = {
                        if (!selectionMode) {
                            haptics.confirm()
                            onLongPress()
                        }
                    },
                    onClick = {
                        haptics.tick()
                        onClick()
                    },
                )
                .padding(start = 14.dp, top = 14.dp, bottom = if (isActive) 8.dp else 14.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selectionMode) {
                Box(
                    modifier = Modifier.size(48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(if (selected) scheme.primary else scheme.surfaceContainerHigh)
                            .border(
                                width = 1.5.dp,
                                color = if (selected) scheme.primary else scheme.outlineVariant,
                                shape = CircleShape,
                            )
                            .semantics { contentDescription = selectLabel }
                            .clickable(
                                role = Role.Checkbox,
                                onClickLabel = selectLabel,
                                onClick = {
                                    haptics.tick()
                                    onToggleSelect()
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) {
                            RecorderIconImage(
                                icon = RecorderIcon.CHECK,
                                modifier = Modifier.size(16.dp),
                                tint = scheme.onPrimary,
                            )
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (isActive) scheme.primary else scheme.primaryContainer)
                        .semantics { contentDescription = playLabel }
                        .clickable(
                            role = Role.Button,
                            onClickLabel = playLabel,
                            onClick = {
                                haptics.tick()
                                onTogglePlay()
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    RecorderIconImage(
                        icon = playIcon,
                        modifier = Modifier.size(20.dp),
                        tint = if (isActive) scheme.onPrimary else scheme.primary,
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (favorite) {
                        RecorderIconImage(
                            icon = RecorderIcon.STAR,
                            modifier = Modifier.size(14.dp),
                            tint = scheme.primary,
                        )
                        Spacer(Modifier.width(5.dp))
                    }
                    Text(
                        text = recording.title,
                        modifier = Modifier.weight(1f, fill = false),
                        style = MaterialTheme.typography.titleMedium,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(
                        R.string.files_meta_line,
                        RecordingFormatter.formatDuration(recording.durationMs),
                        RecordingFormatter.formatSize(recording.sizeBytes),
                    ),
                    style = TabularNumbers.copy(
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        letterSpacing = 0.15.sp,
                    ),
                    color = mutedContentColor(),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = RecordingFormatter.formatDate(
                        recording.createdAtMillis,
                        System.currentTimeMillis(),
                        locale = LocalConfiguration.current.locales[0],
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = mutedContentColor(),
                )
            }
            if (!selectionMode) {
                Box {
                    RecorderIconButton(
                        icon = RecorderIcon.MORE,
                        contentDescription = stringResource(R.string.files_action_more),
                        onClick = { menuOpen = true },
                        size = 36.dp,
                        iconSize = 20.dp,
                        containerColor = Color.Transparent,
                        contentColor = scheme.onSurfaceVariant,
                    )
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        shape = RoundedCornerShape(20.dp),
                        containerColor = scheme.surface,
                        tonalElevation = 0.dp,
                        shadowElevation = 10.dp,
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(
                                        if (favorite) R.string.files_action_unfavorite else R.string.files_action_favorite,
                                    ),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = scheme.onSurface,
                                )
                            },
                            leadingIcon = {
                                RecorderIconImage(
                                    RecorderIcon.STAR,
                                    Modifier.size(20.dp),
                                    tint = if (favorite) scheme.primary else scheme.onSurface,
                                )
                            },
                            onClick = {
                                menuOpen = false
                                onToggleFavorite()
                            },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.files_action_rename),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = scheme.onSurface,
                                )
                            },
                            leadingIcon = {
                                RecorderIconImage(RecorderIcon.EDIT, Modifier.size(20.dp), tint = scheme.onSurface)
                            },
                            onClick = {
                                menuOpen = false
                                onRename()
                            },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.files_action_export),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = scheme.onSurface,
                                )
                            },
                            leadingIcon = {
                                RecorderIconImage(RecorderIcon.EXPORT, Modifier.size(20.dp), tint = scheme.onSurface)
                            },
                            onClick = {
                                menuOpen = false
                                onExport()
                            },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.files_action_share),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = scheme.onSurface,
                                )
                            },
                            leadingIcon = {
                                RecorderIconImage(RecorderIcon.SHARE, Modifier.size(20.dp), tint = scheme.onSurface)
                            },
                            onClick = {
                                menuOpen = false
                                onShare()
                            },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.files_action_delete),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = errorColor,
                                )
                            },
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
        if (playback != null && !selectionMode) {
            InlinePlaybackPanel(
                playback = playback,
                onSeek = onSeek,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 16.dp, bottom = 14.dp),
            )
        }
    }
}

@Composable
private fun InlinePlaybackPanel(
    playback: InlinePlaybackState,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val haptics = rememberRecorderHaptics()
    var scrubProgress by remember(playback.fileName) { mutableStateOf<Float?>(null) }
    if (playback.loadFailed) {
        Text(
            text = stringResource(R.string.player_load_failed),
            modifier = modifier,
            style = MaterialTheme.typography.bodySmall,
            color = scheme.error,
        )
        return
    }
    val progress = scrubProgress ?: PlaybackMath.progress(playback.positionMs, playback.durationMs)
    val displayPosition = scrubProgress?.let { PlaybackMath.positionForProgress(it, playback.durationMs) }
        ?: playback.positionMs
    val emphasized = playback.isPlaying || scrubProgress != null
    Column(modifier = modifier) {
        PlaybackWaveform(
            levels = playback.waveform,
            progress = progress,
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp),
            contentDescription = stringResource(R.string.files_action_waveform),
            onScrub = { scrubProgress = it },
            onSeek = if (playback.durationMs > 0L) {
                { target ->
                    scrubProgress = null
                    haptics.tick()
                    onSeek(PlaybackMath.positionForProgress(target, playback.durationMs))
                }
            } else {
                null
            },
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = RecordingFormatter.formatDuration(displayPosition),
                style = TabularNumbers.copy(fontSize = 12.sp),
                color = if (emphasized) scheme.primary else mutedContentColor(),
            )
            Text(
                text = RecordingFormatter.formatDuration(playback.durationMs),
                style = TabularNumbers.copy(fontSize = 12.sp),
                color = mutedContentColor(),
            )
        }
    }
}

@Composable
private fun ExportAllButton(
    exporting: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    if (exporting) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(54.dp),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = scheme.primary,
                strokeWidth = 2.dp,
            )
        }
        return
    }
    val interaction = remember { MutableInteractionSource() }
    val haptics = rememberRecorderHaptics()
    val label = stringResource(R.string.files_action_export_all)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .pressScale(interaction, RecorderMotion.PRESS_SCALE)
            .clip(RecorderPillShape)
            .background(scheme.surface)
            .border(1.dp, scheme.outlineVariant.copy(alpha = 0.8f), RecorderPillShape)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClickLabel = label,
                onClick = {
                    haptics.tick()
                    onClick()
                },
            )
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RecorderIconImage(
            icon = RecorderIcon.EXPORT,
            modifier = Modifier.size(20.dp),
            tint = scheme.onSurface,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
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
private fun EmptyFavorites() {
    EmptyState(
        icon = RecorderIcon.STAR,
        titleRes = R.string.files_favorites_empty_title,
        subtitleRes = R.string.files_favorites_empty_subtitle,
    )
}

@Composable
private fun EmptyState(
    icon: RecorderIcon,
    @StringRes titleRes: Int,
    @StringRes subtitleRes: Int,
) {
    val scheme = MaterialTheme.colorScheme
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val scale by animateFloatAsState(
        targetValue = if (shown) 1f else 0.86f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow),
        label = "emptyScale",
    )
    val alpha by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(320),
        label = "emptyAlpha",
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 100.dp)
            .graphicsLayer {
                this.alpha = alpha
                scaleX = scale
                scaleY = scale
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(124.dp)
                .clip(CircleShape)
                .background(scheme.surface.copy(alpha = 0.7f))
                .border(1.dp, scheme.outlineVariant.copy(alpha = 0.7f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(scheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                RecorderIconImage(
                    icon = icon,
                    modifier = Modifier.size(38.dp),
                    tint = scheme.primary,
                )
            }
        }
        Spacer(Modifier.height(22.dp))
        Text(
            text = stringResource(titleRes),
            style = MaterialTheme.typography.titleLarge,
            color = scheme.onBackground,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(subtitleRes),
            style = MaterialTheme.typography.bodyMedium,
            color = mutedContentColor(),
            textAlign = TextAlign.Center,
            lineHeight = 21.sp,
        )
    }
}
