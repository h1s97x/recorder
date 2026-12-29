package com.zenkit.recorder

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.zenkit.recorder.navigation.RecorderApp
import com.zenkit.recorder.navigation.RecorderTab
import com.zenkit.recorder.ui.theme.RecorderTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    private val openRecorderEvents = MutableStateFlow(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val openRecorder = intent?.getBooleanExtra(EXTRA_OPEN_RECORDER, false) == true
        intent?.removeExtra(EXTRA_OPEN_RECORDER)
        if (openRecorder) openRecorderEvents.value += 1
        setContent {
            RecorderTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    var selectedOrdinal by rememberSaveable {
                        mutableIntStateOf(if (openRecorder) RecorderTab.RECORDER.ordinal else 0)
                    }
                    val openEvents by openRecorderEvents.collectAsState()
                    LaunchedEffect(openEvents) {
                        if (openEvents > 0) selectedOrdinal = RecorderTab.RECORDER.ordinal
                    }
                    RecorderApp(
                        selectedTab = RecorderTab.entries.getOrElse(selectedOrdinal) { RecorderTab.RECORDER },
                        onTabSelected = { selectedOrdinal = it.ordinal },
                        openRecorderSignal = openEvents,
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val openRecorder = intent.getBooleanExtra(EXTRA_OPEN_RECORDER, false)
        intent.removeExtra(EXTRA_OPEN_RECORDER)
        setIntent(intent)
        if (openRecorder) {
            openRecorderEvents.value += 1
        }
    }

    companion object {
        const val EXTRA_OPEN_RECORDER = "open_recorder"
    }
}
