package com.zenkit.recorder.recorder

import com.zenkit.recorder.domain.recording.RecorderStatus
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RecorderControllerTest {

    @BeforeTest
    fun setUp() {
        RecorderController.reset()
    }

    @AfterTest
    fun tearDown() {
        RecorderController.reset()
    }

    @Test
    fun initialState_isIdleWithoutEvents() {
        assertEquals(RecorderUiState(), RecorderController.state.value)
        assertEquals(RecorderStatus.IDLE, RecorderController.state.value.status)
        assertEquals(0L, RecorderController.state.value.elapsedMs)
        assertNull(RecorderController.state.value.savedTitle)
        assertNull(RecorderController.state.value.error)
    }

    @Test
    fun update_appliesTransformToCurrentState() {
        RecorderController.update {
            it.copy(status = RecorderStatus.RECORDING, elapsedMs = 1_500L, waveform = listOf(0.1f, 0.9f))
        }
        RecorderController.update { it.copy(elapsedMs = 2_000L) }

        val state = RecorderController.state.value
        assertEquals(RecorderStatus.RECORDING, state.status)
        assertEquals(2_000L, state.elapsedMs)
        assertEquals(listOf(0.1f, 0.9f), state.waveform)
    }

    @Test
    fun reset_clearsSessionAndPendingEvents() {
        RecorderController.update {
            it.copy(
                status = RecorderStatus.PAUSED,
                elapsedMs = 5_000L,
                savedTitle = "录音_1",
                error = RecorderError.STOP_FAILED,
            )
        }

        RecorderController.reset()

        assertEquals(RecorderUiState(), RecorderController.state.value)
    }

    @Test
    fun consumeSaved_clearsOnlySavedTitle() {
        RecorderController.update {
            it.copy(status = RecorderStatus.IDLE, savedTitle = "录音_1", error = RecorderError.TOO_SHORT)
        }

        RecorderController.consumeSaved()

        val state = RecorderController.state.value
        assertNull(state.savedTitle)
        assertEquals(RecorderError.TOO_SHORT, state.error)
    }

    @Test
    fun consumeError_clearsOnlyError() {
        RecorderController.update {
            it.copy(status = RecorderStatus.IDLE, savedTitle = "录音_1", error = RecorderError.TOO_SHORT)
        }

        RecorderController.consumeError()

        val state = RecorderController.state.value
        assertEquals("录音_1", state.savedTitle)
        assertNull(state.error)
    }

    @Test
    fun consumeOnCleanState_isNoOp() {
        val clean = RecorderController.state.value

        RecorderController.consumeSaved()
        RecorderController.consumeError()

        assertEquals(clean, RecorderController.state.value)
    }

    @Test
    fun focusPauseFlag_survivesTickerUpdatesUntilResumedOrReset() {
        RecorderController.update {
            it.copy(status = RecorderStatus.PAUSED, elapsedMs = 3_000L, pausedByFocusLoss = true)
        }
        // The service ticker keeps updating status/elapsed/waveform while paused.
        RecorderController.update {
            it.copy(status = RecorderStatus.PAUSED, elapsedMs = 3_100L, waveform = listOf(0.4f))
        }

        val paused = RecorderController.state.value
        assertEquals(RecorderStatus.PAUSED, paused.status)
        assertTrue(paused.pausedByFocusLoss)

        RecorderController.update {
            it.copy(status = RecorderStatus.RECORDING, elapsedMs = 3_100L, pausedByFocusLoss = false)
        }
        assertFalse(RecorderController.state.value.pausedByFocusLoss)

        RecorderController.update { it.copy(pausedByFocusLoss = true) }
        RecorderController.reset()
        assertFalse(RecorderController.state.value.pausedByFocusLoss)
    }
}
