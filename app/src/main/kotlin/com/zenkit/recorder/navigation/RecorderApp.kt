package com.zenkit.recorder.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.zenkit.recorder.R
import com.zenkit.recorder.RecorderApplication
import com.zenkit.recorder.data.AndroidAudioPlayer
import com.zenkit.recorder.files.RecordingsScreen
import com.zenkit.recorder.files.RecordingsViewModel
import com.zenkit.recorder.player.PlayerScreen
import com.zenkit.recorder.player.PlayerViewModel
import com.zenkit.recorder.recorder.RecorderScreen
import com.zenkit.recorder.recorder.RecorderViewModel
import com.zenkit.recorder.recorder.messageRes
import com.zenkit.recorder.ui.FloatingCapsuleNav
import com.zenkit.recorder.ui.rememberAudioPermissionState
import com.zenkit.recorder.ui.theme.RecorderPillShape
import kotlinx.coroutines.launch

@Composable
fun RecorderApp(
    selectedTab: RecorderTab,
    onTabSelected: (RecorderTab) -> Unit,
) {
    val context = LocalContext.current
    val container = remember(context) {
        (context.applicationContext as RecorderApplication).container
    }
    val recorderViewModel: RecorderViewModel = viewModel()
    val recordingsViewModel: RecordingsViewModel = viewModel(
        factory = viewModelFactory { initializer { RecordingsViewModel(container.repository) } },
    )
    val playerViewModel: PlayerViewModel = viewModel(
        factory = viewModelFactory {
            initializer { PlayerViewModel(container.repository, AndroidAudioPlayer()) }
        },
    )
    val playerState by playerViewModel.state.collectAsState()
    val permission = rememberAudioPermissionState()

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

    Box(modifier = Modifier.fillMaxSize()) {
        if (!showPlayer) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
            ) {
                when (selectedTab) {
                    RecorderTab.RECORDER -> RecorderScreen(
                        viewModel = recorderViewModel,
                        permission = permission,
                        onSaved = { title -> showText(context.getString(R.string.saved_message, title)) },
                        onError = { error -> showMessage(error.messageRes()) },
                    )
                    RecorderTab.FILES -> RecordingsScreen(
                        viewModel = recordingsViewModel,
                        onOpenPlayer = { recording -> playerViewModel.open(recording) },
                        onMessage = showMessage,
                    )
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
        } else {
            PlayerScreen(
                viewModel = playerViewModel,
                onLibraryChanged = { recordingsViewModel.refresh() },
                onMessage = showMessage,
                modifier = Modifier.fillMaxSize(),
            )
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = if (showPlayer) 20.dp else 86.dp),
        ) { data ->
            Snackbar(
                snackbarData = data,
                shape = RecorderPillShape,
                containerColor = MaterialTheme.colorScheme.onBackground,
                contentColor = MaterialTheme.colorScheme.background,
            )
        }
    }
}
