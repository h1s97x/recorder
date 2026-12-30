package com.zenkit.recorder.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.zenkit.recorder.R
import com.zenkit.recorder.RecorderApplication
import com.zenkit.recorder.data.AndroidAudioPlayer
import com.zenkit.recorder.files.AndroidAudioImporter
import com.zenkit.recorder.files.AndroidRecordingExporter
import com.zenkit.recorder.files.RecordingsScreen
import com.zenkit.recorder.files.RecordingsViewModel
import com.zenkit.recorder.player.PlayerScreen
import com.zenkit.recorder.player.PlayerViewModel
import com.zenkit.recorder.recorder.RecorderScreen
import com.zenkit.recorder.recorder.RecorderViewModel
import com.zenkit.recorder.recorder.messageRes
import com.zenkit.recorder.settings.SettingsScreen
import com.zenkit.recorder.settings.SettingsViewModel
import com.zenkit.recorder.ui.FloatingCapsuleNav
import com.zenkit.recorder.ui.PendingRecoveryDialog
import com.zenkit.recorder.ui.rememberAudioPermissionState
import com.zenkit.recorder.ui.theme.tonalPageBrush
import kotlinx.coroutines.launch

@Composable
fun RecorderApp(
    selectedTab: RecorderTab,
    onTabSelected: (RecorderTab) -> Unit,
    openRecorderSignal: Int = 0,
) {
    val context = LocalContext.current
    val container = remember(context) {
        (context.applicationContext as RecorderApplication).container
    }
    val recorderViewModel: RecorderViewModel = viewModel()
    val recordingsViewModel: RecordingsViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                RecordingsViewModel(
                    container.repository,
                    AndroidAudioImporter(context.applicationContext, container.repository),
                    AndroidRecordingExporter(context.applicationContext),
                    AndroidAudioPlayer(context.applicationContext),
                    container.waveformSource,
                    container.recordingSortStore,
                    container.favoriteStore,
                )
            }
        },
    )
    val playerViewModel: PlayerViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                PlayerViewModel(
                    container.repository,
                    AndroidAudioPlayer(context.applicationContext),
                    speedStore = container.playbackSpeedStore,
                    waveformSource = container.waveformSource,
                    markerSource = container.markerSource,
                )
            }
        },
    )
    val settingsViewModel: SettingsViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                SettingsViewModel(container.recordingSettingsStore)
            }
        },
    )
    val playerState by playerViewModel.state.collectAsState()
    val pendingDrafts by recordingsViewModel.pendingDrafts.collectAsState()
    var pendingDialogDismissed by rememberSaveable { mutableStateOf(false) }
    val permission = rememberAudioPermissionState()

    // Scan once at launch so leftover `.part` drafts from an interrupted recording are offered
    // for recovery even when the app opens on the recorder tab.
    LaunchedEffect(Unit) {
        recordingsViewModel.refresh()
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val showText: (String) -> Unit = { text ->
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(text)
        }
    }
    val showMessage: (Int) -> Unit = { resId -> showText(context.getString(resId)) }
    val showPlayer = playerState.recording != null

    // Tapping the recording notification always lands on the recorder tab, closing any open player.
    LaunchedEffect(openRecorderSignal) {
        if (openRecorderSignal > 0) playerViewModel.close()
    }

    val scheme = MaterialTheme.colorScheme
    val snackbarBottom by animateDpAsState(
        targetValue = if (showPlayer) 20.dp else 88.dp,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "snackbarBottom",
    )
    val snackbarContainer by animateColorAsState(scheme.inverseSurface, tween(260), label = "snackbarContainer")

    Box(modifier = Modifier.fillMaxSize()) {
        // Full-screen player slides up over the tab shell (which gently scales down).
        AnimatedContent(
            targetState = showPlayer,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                if (targetState) {
                    val enter = slideInVertically(
                        animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow),
                        initialOffsetY = { it / 5 },
                    ) + fadeIn(tween(260, delayMillis = 30))
                    val exit = fadeOut(tween(200)) + scaleOut(targetScale = 0.97f, animationSpec = tween(260))
                    enter togetherWith exit
                } else {
                    val enter = fadeIn(tween(260)) + scaleIn(initialScale = 0.97f, animationSpec = tween(280))
                    val exit = slideOutVertically(
                        animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow),
                        targetOffsetY = { it / 5 },
                    ) + fadeOut(tween(200))
                    enter togetherWith exit
                }
            },
            label = "playerLayer",
        ) { playerVisible ->
            if (!playerVisible) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(scheme.background)
                        .background(tonalPageBrush()),
                ) {
                    // Directional cross-slide between the two tabs.
                    AnimatedContent(
                        targetState = selectedTab,
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding(),
                        transitionSpec = {
                            val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                            val enter = fadeIn(tween(240, delayMillis = 50)) + slideInHorizontally(
                                animationSpec = tween(300, easing = FastOutSlowInEasing),
                            ) { dir * it / 12 }
                            val exit = fadeOut(tween(170)) + slideOutHorizontally(
                                animationSpec = tween(240, easing = FastOutSlowInEasing),
                            ) { -dir * it / 14 }
                            enter togetherWith exit
                        },
                        label = "tabContent",
                    ) { tab ->
                        when (tab) {
                            RecorderTab.RECORDER -> RecorderScreen(
                                viewModel = recorderViewModel,
                                permission = permission,
                                onSaved = { title -> showText(context.getString(R.string.saved_message, title)) },
                                onError = { error -> showMessage(error.messageRes()) },
                                storageProvider = container::usableStorageBytes,
                            )
                            RecorderTab.FILES -> RecordingsScreen(
                                viewModel = recordingsViewModel,
                                onOpenPlayer = { recording ->
                                    recordingsViewModel.stopInlinePlayback()
                                    playerViewModel.open(recording)
                                },
                                onMessage = showMessage,
                                onMessageText = showText,
                            )
                            RecorderTab.SETTINGS -> SettingsScreen(viewModel = settingsViewModel)
                        }
                    }
                    FloatingCapsuleNav(
                        selectedTab = selectedTab,
                        onTabSelected = onTabSelected,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 14.dp),
                    )
                }
            } else {
                PlayerScreen(
                    viewModel = playerViewModel,
                    onLibraryChanged = { recordingsViewModel.refresh() },
                    onMessage = showMessage,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = snackbarBottom),
        ) { data ->
            Snackbar(
                snackbarData = data,
                shape = RoundedCornerShape(20.dp),
                containerColor = snackbarContainer,
                contentColor = scheme.inverseOnSurface,
                actionColor = scheme.inversePrimary,
                dismissActionContentColor = scheme.inverseOnSurface.copy(alpha = 0.6f),
            )
        }
        if (pendingDrafts.isNotEmpty() && !pendingDialogDismissed) {
            PendingRecoveryDialog(
                count = pendingDrafts.size,
                onDismiss = { pendingDialogDismissed = true },
                onRecover = { recordingsViewModel.recoverPendingDrafts() },
                onDiscard = { recordingsViewModel.discardPendingDrafts() },
                onFinished = { restored, count ->
                    when {
                        restored && count > 0 -> showText(context.getString(R.string.recovery_restored, count))
                        restored -> showMessage(R.string.recovery_restore_failed)
                        else -> showText(context.getString(R.string.recovery_discarded, count))
                    }
                },
            )
        }
    }
}
