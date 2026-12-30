package com.zenkit.recorder.player

import com.zenkit.recorder.data.AudioPlayer
import com.zenkit.recorder.domain.recording.MarkerSource
import com.zenkit.recorder.domain.recording.NameError
import com.zenkit.recorder.domain.recording.PlaybackSpeed
import com.zenkit.recorder.domain.recording.Recording
import com.zenkit.recorder.domain.recording.RecordingDraft
import com.zenkit.recorder.domain.recording.RecordingRepository
import com.zenkit.recorder.domain.recording.RenameResult
import com.zenkit.recorder.domain.recording.TrimError
import com.zenkit.recorder.domain.recording.TrimResult
import com.zenkit.recorder.domain.recording.Waveform
import com.zenkit.recorder.domain.recording.WaveformSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import java.io.InputStream
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    private class FakeAudioPlayer : AudioPlayer {
        override var onCompletion: (() -> Unit)? = null
        override var onFocusPaused: (() -> Unit)? = null
        override var onFocusResumed: (() -> Unit)? = null
        var loadError: Throwable? = null
        var focusDenied = false
        var loadedPath: String? = null
        var playing = false
        var position = 0L
        var duration = 10_000L
        var currentSpeed = 1.0f
        val seekCalls = mutableListOf<Long>()
        val speedCalls = mutableListOf<Float>()
        var releaseCount = 0

        override fun load(path: String) {
            loadError?.let { throw it }
            loadedPath = path
        }

        override fun play(): Boolean {
            if (focusDenied) return false
            playing = true
            return true
        }

        override fun pause() {
            playing = false
        }

        override fun seekTo(positionMs: Long) {
            position = positionMs
            seekCalls += positionMs
        }

        override fun setSpeed(rate: Float) {
            currentSpeed = rate
            speedCalls += rate
        }

        override fun currentPositionMs(): Long = position

        override fun durationMs(): Long = duration

        override fun release() {
            releaseCount++
            playing = false
        }

        fun complete() {
            playing = false
            onCompletion?.invoke()
        }

        fun loseFocusTransiently() {
            playing = false
            onFocusPaused?.invoke()
        }

        fun regainFocus() {
            playing = true
            onFocusResumed?.invoke()
        }
    }

    private class FakeSpeedStore(initial: PlaybackSpeed = PlaybackSpeed.X1) : PlaybackSpeedStore {
        var saved: PlaybackSpeed = initial
        var saveCount = 0
        var loadError: Throwable? = null
        var saveError: Throwable? = null

        override fun load(): PlaybackSpeed {
            loadError?.let { throw it }
            return saved
        }

        override fun save(speed: PlaybackSpeed) {
            saveError?.let { throw it }
            saved = speed
            saveCount++
        }
    }

    private class FakeRepository(private val recording: Recording) : RecordingRepository {
        var renameResult: RenameResult? = null
        var deleteResult = true
        var renameError: Throwable? = null
        var deleteError: Throwable? = null
        var trimResult: TrimResult? = null
        var trimError: Throwable? = null
        val trimCalls = mutableListOf<Triple<String, Long, Long>>()

        override suspend fun loadAll(): List<Recording> = listOf(recording)

        override fun createDraft(timestampMillis: Long, extension: String): RecordingDraft = error("not used")

        override suspend fun rename(fileName: String, newTitle: String): RenameResult {
            renameError?.let { throw it }
            return renameResult ?: RenameResult.Success(recording.copy(title = newTitle.trim(), fileName = "${newTitle.trim()}.m4a"))
        }

        override suspend fun delete(fileName: String): Boolean {
            deleteError?.let { throw it }
            return deleteResult
        }

        override suspend fun importAudio(displayName: String?, open: () -> InputStream, timestampMillis: Long): Recording? =
            error("not used")

        override suspend fun trim(fileName: String, startMs: Long, endMs: Long): TrimResult {
            trimError?.let { throw it }
            trimCalls += Triple(fileName, startMs, endMs)
            return trimResult ?: TrimResult.Failed
        }
    }

    private class FakeMarkerSource(
        var result: List<Long> = emptyList(),
        var error: Throwable? = null,
    ) : MarkerSource {
        val requested = mutableListOf<String>()
        var pending: CompletableDeferred<List<Long>>? = null

        override suspend fun load(fileName: String): List<Long> {
            requested += fileName
            pending?.let { return it.await() }
            error?.let { throw it }
            return result
        }
    }

    private class FakeWaveformSource(
        var result: List<Float>? = null,
        var error: Throwable? = null,
    ) : WaveformSource {
        val requested = mutableListOf<String>()
        var pending: CompletableDeferred<List<Float>?>? = null

        override suspend fun load(fileName: String): List<Float>? {
            requested += fileName
            pending?.let { return it.await() }
            error?.let { throw it }
            return result
        }
    }

    private val recording = Recording(
        fileName = "会议.m4a",
        title = "会议",
        durationMs = 8_000L,
        sizeBytes = 64_000L,
        createdAtMillis = 1_700_000_000_000L,
        filePath = "/tmp/会议.m4a",
    )

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun open_loadsAndAutoPlays() = runTest(dispatcher) {
        val fake = FakeAudioPlayer().apply { duration = 12_345L }
        val viewModel = PlayerViewModel(FakeRepository(recording), fake)
        assertNull(viewModel.state.value.recording)

        viewModel.open(recording)

        val state = viewModel.state.value
        assertEquals(recording, state.recording)
        assertEquals("/tmp/会议.m4a", fake.loadedPath)
        assertEquals(12_345L, state.durationMs, "prefers player-reported duration")
        assertTrue(state.isPlaying)
        assertTrue(fake.playing)
        assertEquals(PlaybackSpeed.X1, state.speed)
        assertEquals(1.0f, fake.currentSpeed)
        viewModel.close()
    }

    @Test
    fun open_fallsBackToStoredDurationWhenPlayerReportsNothing() = runTest(dispatcher) {
        val fake = FakeAudioPlayer().apply { duration = 0L }
        val viewModel = PlayerViewModel(FakeRepository(recording), fake)

        viewModel.open(recording)

        assertEquals(8_000L, viewModel.state.value.durationMs)
        viewModel.close()
    }

    @Test
    fun open_loadFailureSetsLoadFailedAndSkipsPlayback() = runTest(dispatcher) {
        val fake = FakeAudioPlayer().apply { loadError = IllegalStateException("bad file") }
        val viewModel = PlayerViewModel(FakeRepository(recording), fake)

        viewModel.open(recording)

        val state = viewModel.state.value
        assertEquals(recording, state.recording)
        assertTrue(state.loadFailed)
        assertFalse(state.isPlaying)
        assertEquals(8_000L, state.durationMs)
        assertFalse(fake.playing)

        viewModel.togglePlay()
        assertFalse(viewModel.state.value.isPlaying)
        viewModel.close()
    }

    @Test
    fun togglePlay_pausesAndResumes() = runTest(dispatcher) {
        val fake = FakeAudioPlayer()
        val viewModel = PlayerViewModel(FakeRepository(recording), fake)
        viewModel.open(recording)

        viewModel.togglePlay()
        assertFalse(viewModel.state.value.isPlaying)
        assertFalse(fake.playing)

        viewModel.togglePlay()
        assertTrue(viewModel.state.value.isPlaying)
        assertTrue(fake.playing)
        viewModel.close()
    }

    @Test
    fun pause_whenAlreadyPausedIsNoOp() = runTest(dispatcher) {
        val fake = FakeAudioPlayer()
        val viewModel = PlayerViewModel(FakeRepository(recording), fake)
        viewModel.open(recording)
        viewModel.pause()
        viewModel.pause()
        assertFalse(viewModel.state.value.isPlaying)
        assertFalse(fake.playing)
        viewModel.close()
    }

    @Test
    fun seekTo_clampsAndForwardsToPlayer() = runTest(dispatcher) {
        val fake = FakeAudioPlayer().apply { duration = 10_000L }
        val viewModel = PlayerViewModel(FakeRepository(recording), fake)
        viewModel.open(recording)

        viewModel.seekTo(4_000L)
        assertEquals(4_000L, viewModel.state.value.positionMs)
        assertEquals(4_000L, fake.position)

        viewModel.seekTo(-50L)
        assertEquals(0L, viewModel.state.value.positionMs)

        viewModel.seekTo(99_999L)
        assertEquals(10_000L, viewModel.state.value.positionMs)
        assertEquals(10_000L, fake.position)
        viewModel.close()
    }

    @Test
    fun seekTo_whilePlayingContinuesFromNewPosition() = runTest(dispatcher) {
        val fake = FakeAudioPlayer().apply { duration = 10_000L }
        val viewModel = PlayerViewModel(FakeRepository(recording), fake)
        viewModel.open(recording)
        assertTrue(viewModel.state.value.isPlaying)

        viewModel.seekTo(6_000L)

        val state = viewModel.state.value
        assertTrue(state.isPlaying)
        assertFalse(state.completed)
        assertEquals(6_000L, state.positionMs)
        assertEquals(6_000L, fake.position)
        assertTrue(fake.playing)
        viewModel.close()
    }

    @Test
    fun cycleSpeed_rotatesAndUpdatesPlayerRate() = runTest(dispatcher) {
        val fake = FakeAudioPlayer()
        val viewModel = PlayerViewModel(FakeRepository(recording), fake)
        viewModel.open(recording)

        viewModel.cycleSpeed()
        assertEquals(PlaybackSpeed.X1_5, viewModel.state.value.speed)
        assertEquals(1.5f, fake.currentSpeed)

        viewModel.cycleSpeed()
        assertEquals(PlaybackSpeed.X2, viewModel.state.value.speed)
        assertEquals(2.0f, fake.currentSpeed)

        viewModel.cycleSpeed()
        assertEquals(PlaybackSpeed.X0_5, viewModel.state.value.speed)
        assertEquals(0.5f, fake.currentSpeed)

        viewModel.cycleSpeed()
        assertEquals(PlaybackSpeed.X1, viewModel.state.value.speed)
        assertEquals(1.0f, fake.currentSpeed)
        viewModel.close()
    }

    @Test
    fun open_appliesRememberedSpeedFromStore() = runTest(dispatcher) {
        val fake = FakeAudioPlayer()
        val store = FakeSpeedStore(PlaybackSpeed.X2)
        val viewModel = PlayerViewModel(FakeRepository(recording), fake, speedStore = store)

        viewModel.open(recording)

        assertEquals(PlaybackSpeed.X2, viewModel.state.value.speed)
        assertEquals(2.0f, fake.currentSpeed)
        assertEquals(0, store.saveCount)
        viewModel.close()
    }

    @Test
    fun cycleSpeed_savesAndNextOpenKeepsLastSpeed() = runTest(dispatcher) {
        val store = FakeSpeedStore(PlaybackSpeed.X1)
        val first = PlayerViewModel(FakeRepository(recording), FakeAudioPlayer(), speedStore = store)
        first.open(recording)
        first.cycleSpeed()
        assertEquals(PlaybackSpeed.X1_5, store.saved)
        assertEquals(1, store.saveCount)
        first.close()

        val fake = FakeAudioPlayer()
        val second = PlayerViewModel(FakeRepository(recording), fake, speedStore = store)
        second.open(recording)
        assertEquals(PlaybackSpeed.X1_5, second.state.value.speed)
        assertEquals(1.5f, fake.currentSpeed)
        second.close()
    }

    @Test
    fun ticker_updatesPositionWhilePlayingOnly() = runTest(dispatcher) {
        val fake = FakeAudioPlayer().apply { duration = 10_000L }
        val viewModel = PlayerViewModel(FakeRepository(recording), fake)
        viewModel.open(recording)

        fake.position = 1_500L
        advanceTimeBy(250)
        runCurrent()
        assertEquals(1_500L, viewModel.state.value.positionMs)

        viewModel.pause()
        fake.position = 7_000L
        advanceTimeBy(350)
        runCurrent()
        assertEquals(1_500L, viewModel.state.value.positionMs, "must not poll while paused")
        viewModel.close()
    }

    @Test
    fun completion_marksCompletedAndReplayRestartsFromZero() = runTest(dispatcher) {
        val fake = FakeAudioPlayer().apply { duration = 6_000L }
        val viewModel = PlayerViewModel(FakeRepository(recording), fake)
        viewModel.open(recording)

        fake.complete()

        val completed = viewModel.state.value
        assertFalse(completed.isPlaying)
        assertTrue(completed.completed)
        assertEquals(6_000L, completed.positionMs)

        viewModel.togglePlay()

        val replayed = viewModel.state.value
        assertTrue(replayed.isPlaying)
        assertFalse(replayed.completed)
        assertEquals(0L, replayed.positionMs)
        assertEquals(listOf(0L), fake.seekCalls)
        assertTrue(fake.playing)
        viewModel.close()
    }

    @Test
    fun togglePlay_atEndWithoutCompletionCallbackRestarts() = runTest(dispatcher) {
        val fake = FakeAudioPlayer().apply { duration = 6_000L }
        val viewModel = PlayerViewModel(FakeRepository(recording), fake)
        viewModel.open(recording)
        viewModel.seekTo(6_000L)
        viewModel.togglePlay() // pause
        viewModel.togglePlay() // position at end -> restart

        assertEquals(0L, viewModel.state.value.positionMs)
        assertTrue(viewModel.state.value.isPlaying)
        assertTrue(fake.playing)
        viewModel.close()
    }

    @Test
    fun rename_successUpdatesCurrentRecording() = runTest(dispatcher) {
        val viewModel = PlayerViewModel(FakeRepository(recording), FakeAudioPlayer())
        viewModel.open(recording)

        val result = viewModel.rename("  新会议  ")

        val success = assertIs<RenameResult.Success>(result)
        assertEquals("新会议", success.recording.title)
        assertEquals("新会议", viewModel.state.value.recording?.title)
        assertEquals("新会议.m4a", viewModel.state.value.recording?.fileName)
        viewModel.close()
    }

    @Test
    fun rename_invalidKeepsCurrentRecording() = runTest(dispatcher) {
        val repo = FakeRepository(recording).apply {
            renameResult = RenameResult.Invalid(NameError.ILLEGAL_CHARACTER)
        }
        val viewModel = PlayerViewModel(repo, FakeAudioPlayer())
        viewModel.open(recording)

        val result = viewModel.rename("a/b")

        assertEquals(RenameResult.Invalid(NameError.ILLEGAL_CHARACTER), result)
        assertEquals("会议", viewModel.state.value.recording?.title)
        viewModel.close()
    }

    @Test
    fun rename_withoutRecordingReturnsNotFound() = runTest(dispatcher) {
        val viewModel = PlayerViewModel(FakeRepository(recording), FakeAudioPlayer())
        assertEquals(RenameResult.NotFound, viewModel.rename("x"))
    }

    @Test
    fun deleteCurrent_successClosesPlayer() = runTest(dispatcher) {
        val fake = FakeAudioPlayer()
        val viewModel = PlayerViewModel(FakeRepository(recording), fake)
        viewModel.open(recording)
        val releasesBefore = fake.releaseCount

        val deleted = viewModel.deleteCurrent()

        assertTrue(deleted)
        assertNull(viewModel.state.value.recording)
        assertFalse(viewModel.state.value.isPlaying)
        assertEquals(releasesBefore + 1, fake.releaseCount)
    }

    @Test
    fun deleteCurrent_failureKeepsPlayerOpen() = runTest(dispatcher) {
        val repo = FakeRepository(recording).apply { deleteResult = false }
        val fake = FakeAudioPlayer()
        val viewModel = PlayerViewModel(repo, fake)
        viewModel.open(recording)

        val deleted = viewModel.deleteCurrent()

        assertFalse(deleted)
        assertEquals(recording, viewModel.state.value.recording)
        viewModel.close()
    }

    @Test
    fun deleteCurrent_withoutRecordingReturnsFalse() = runTest(dispatcher) {
        val viewModel = PlayerViewModel(FakeRepository(recording), FakeAudioPlayer())
        assertFalse(viewModel.deleteCurrent())
    }

    @Test
    fun open_secondRecordingReplacesState() = runTest(dispatcher) {
        val fake = FakeAudioPlayer()
        val viewModel = PlayerViewModel(FakeRepository(recording), fake)
        viewModel.open(recording)
        viewModel.seekTo(3_000L)
        val releasesBefore = fake.releaseCount

        val other = recording.copy(fileName = "备忘.m4a", title = "备忘", filePath = "/tmp/备忘.m4a")
        viewModel.open(other)

        assertEquals("备忘", viewModel.state.value.recording?.title)
        assertEquals(0L, viewModel.state.value.positionMs)
        assertEquals(PlaybackSpeed.X1, viewModel.state.value.speed)
        assertEquals(releasesBefore + 1, fake.releaseCount)
        assertEquals("/tmp/备忘.m4a", fake.loadedPath)
        viewModel.close()
    }

    @Test
    fun open_deniedAudioFocusKeepsPaused() = runTest(dispatcher) {
        val fake = FakeAudioPlayer().apply { focusDenied = true }
        val viewModel = PlayerViewModel(FakeRepository(recording), fake)

        viewModel.open(recording)

        val state = viewModel.state.value
        assertEquals(recording, state.recording)
        assertFalse(state.isPlaying)
        assertFalse(fake.playing)
        assertFalse(state.loadFailed)

        viewModel.togglePlay()
        assertFalse(viewModel.state.value.isPlaying)
        assertFalse(fake.playing)
        viewModel.close()
    }

    @Test
    fun focusLossPausesAndTransientRegainResumesPlayback() = runTest(dispatcher) {
        val fake = FakeAudioPlayer()
        val viewModel = PlayerViewModel(FakeRepository(recording), fake)
        viewModel.open(recording)
        assertTrue(viewModel.state.value.isPlaying)

        fake.loseFocusTransiently()
        assertFalse(viewModel.state.value.isPlaying)
        assertFalse(fake.playing)

        fake.regainFocus()
        assertTrue(viewModel.state.value.isPlaying)
        assertTrue(fake.playing)
        viewModel.close()
    }

    @Test
    fun focusResumedAfterCloseIsIgnored() = runTest(dispatcher) {
        val fake = FakeAudioPlayer()
        val viewModel = PlayerViewModel(FakeRepository(recording), fake)
        viewModel.open(recording)
        viewModel.close()

        fake.regainFocus()

        assertEquals(PlayerUiState(), viewModel.state.value)
    }

    @Test
    fun focusResumedAfterCompletionDoesNotRestartPlayback() = runTest(dispatcher) {
        val fake = FakeAudioPlayer().apply { duration = 6_000L }
        val viewModel = PlayerViewModel(FakeRepository(recording), fake)
        viewModel.open(recording)

        fake.complete()
        assertTrue(viewModel.state.value.completed)

        fake.regainFocus()

        assertTrue(viewModel.state.value.completed)
        assertFalse(viewModel.state.value.isPlaying, "focus regain must not restart a finished recording")
        viewModel.close()
    }

    @Test
    fun open_afterLoadFailureWithGoodRecordingRecovers() = runTest(dispatcher) {
        val fake = FakeAudioPlayer().apply { loadError = IllegalStateException("bad file") }
        val viewModel = PlayerViewModel(FakeRepository(recording), fake)
        viewModel.open(recording)
        assertTrue(viewModel.state.value.loadFailed)

        fake.loadError = null
        viewModel.open(recording)

        assertFalse(viewModel.state.value.loadFailed)
        assertTrue(viewModel.state.value.isPlaying)
        viewModel.close()
    }

    @Test
    fun cycleSpeedAndSeekIgnoredWithoutRecording() = runTest(dispatcher) {
        val fake = FakeAudioPlayer()
        val viewModel = PlayerViewModel(FakeRepository(recording), fake)

        viewModel.cycleSpeed()
        viewModel.seekTo(1_000L)
        viewModel.togglePlay()

        assertEquals(PlayerUiState(), viewModel.state.value)
        assertTrue(fake.speedCalls.isEmpty())
        assertTrue(fake.seekCalls.isEmpty())
        assertFalse(fake.playing)
    }

    @Test
    fun cycleSpeedIgnoredWhenLoadFailed() = runTest(dispatcher) {
        val fake = FakeAudioPlayer().apply { loadError = IllegalStateException("bad file") }
        val store = FakeSpeedStore(PlaybackSpeed.X1)
        val viewModel = PlayerViewModel(FakeRepository(recording), fake, speedStore = store)
        viewModel.open(recording)

        viewModel.cycleSpeed()

        assertEquals(PlaybackSpeed.X1, viewModel.state.value.speed)
        assertEquals(0, store.saveCount)
        assertTrue(fake.speedCalls.isEmpty())
        viewModel.close()
    }

    @Test
    fun close_releasesPlayerAndResetsState() = runTest(dispatcher) {
        val fake = FakeAudioPlayer()
        val viewModel = PlayerViewModel(FakeRepository(recording), fake)
        viewModel.open(recording)

        viewModel.close()

        assertEquals(PlayerUiState(), viewModel.state.value)
        assertTrue(fake.releaseCount >= 1)
        assertFalse(fake.playing)
    }

    @Test
    fun rename_repositoryExceptionReturnsFailedAndKeepsRecording() = runTest(dispatcher) {
        val repo = FakeRepository(recording).apply { renameError = IllegalStateException("rename broke") }
        val viewModel = PlayerViewModel(repo, FakeAudioPlayer())
        viewModel.open(recording)

        val result = viewModel.rename("新名字")

        assertEquals(RenameResult.Failed, result)
        assertEquals(recording, viewModel.state.value.recording)
        viewModel.close()
    }

    @Test
    fun deleteCurrent_repositoryExceptionReturnsFalseAndKeepsPlayerOpen() = runTest(dispatcher) {
        val repo = FakeRepository(recording).apply { deleteError = IllegalStateException("delete broke") }
        val viewModel = PlayerViewModel(repo, FakeAudioPlayer())
        viewModel.open(recording)

        val deleted = viewModel.deleteCurrent()

        assertFalse(deleted)
        assertEquals(recording, viewModel.state.value.recording)
        viewModel.close()
    }

    @Test
    fun open_speedStoreLoadFailureFallsBackToNormalSpeed() = runTest(dispatcher) {
        val fake = FakeAudioPlayer()
        val store = FakeSpeedStore(PlaybackSpeed.X2).apply { loadError = IllegalStateException("prefs broken") }
        val viewModel = PlayerViewModel(FakeRepository(recording), fake, speedStore = store)

        viewModel.open(recording)

        assertEquals(PlaybackSpeed.X1, viewModel.state.value.speed)
        assertEquals(1.0f, fake.currentSpeed)
        assertTrue(viewModel.state.value.isPlaying)
        viewModel.close()
    }

    @Test
    fun cycleSpeed_speedStoreSaveFailureStillAdvancesSpeed() = runTest(dispatcher) {
        val fake = FakeAudioPlayer()
        val store = FakeSpeedStore(PlaybackSpeed.X1).apply { saveError = IllegalStateException("prefs broken") }
        val viewModel = PlayerViewModel(FakeRepository(recording), fake, speedStore = store)
        viewModel.open(recording)

        viewModel.cycleSpeed()

        assertEquals(PlaybackSpeed.X1_5, viewModel.state.value.speed)
        assertEquals(1.5f, fake.currentSpeed)
        assertEquals(0, store.saveCount)
        viewModel.close()
    }

    @Test
    fun seekAfterCompletionClearsCompletedAndAllowsReplay() = runTest(dispatcher) {
        val fake = FakeAudioPlayer()
        val viewModel = PlayerViewModel(FakeRepository(recording), fake)
        viewModel.open(recording)
        fake.complete()
        assertTrue(viewModel.state.value.completed)

        viewModel.seekTo(2_000L)

        assertFalse(viewModel.state.value.completed)
        assertEquals(2_000L, viewModel.state.value.positionMs)
        assertFalse(viewModel.state.value.isPlaying)
        assertEquals(2_000L, fake.seekCalls.last())

        viewModel.togglePlay()
        assertTrue(viewModel.state.value.isPlaying)
        assertFalse(viewModel.state.value.completed)
        viewModel.close()
    }

    @Test
    fun rename_repositoryCancellationIsRethrown() = runTest(dispatcher) {
        val repo = FakeRepository(recording).apply { renameError = CancellationException("cancelled") }
        val viewModel = PlayerViewModel(repo, FakeAudioPlayer())
        viewModel.open(recording)

        assertFailsWith<CancellationException> { viewModel.rename("新名字") }

        assertEquals(recording, viewModel.state.value.recording)
        viewModel.close()
    }

    @Test
    fun deleteCurrent_repositoryCancellationIsRethrown() = runTest(dispatcher) {
        val repo = FakeRepository(recording).apply { deleteError = CancellationException("cancelled") }
        val fake = FakeAudioPlayer()
        val viewModel = PlayerViewModel(repo, fake)
        viewModel.open(recording)
        val releasesBefore = fake.releaseCount

        assertFailsWith<CancellationException> { viewModel.deleteCurrent() }

        assertEquals(recording, viewModel.state.value.recording)
        assertEquals(releasesBefore, fake.releaseCount, "a cancelled delete must keep the player alive")
        viewModel.close()
    }

    @Test
    fun focusResumedIgnoredWhenLoadFailed() = runTest(dispatcher) {
        val fake = FakeAudioPlayer().apply { loadError = IllegalStateException("bad file") }
        val viewModel = PlayerViewModel(FakeRepository(recording), fake)
        viewModel.open(recording)
        assertTrue(viewModel.state.value.loadFailed)

        fake.onFocusResumed?.invoke()

        assertFalse(viewModel.state.value.isPlaying)
        assertFalse(fake.playing)
        viewModel.close()
    }

    @Test
    fun seekIgnoredWhenLoadFailed() = runTest(dispatcher) {
        val fake = FakeAudioPlayer().apply { loadError = IllegalStateException("bad file") }
        val viewModel = PlayerViewModel(FakeRepository(recording), fake)
        viewModel.open(recording)

        viewModel.seekTo(2_000L)

        assertEquals(0L, viewModel.state.value.positionMs)
        assertTrue(fake.seekCalls.isEmpty())
        viewModel.close()
    }

    @Test
    fun cycleSpeed_savesEachStepToStore() = runTest(dispatcher) {
        val store = FakeSpeedStore(PlaybackSpeed.X1)
        val viewModel = PlayerViewModel(FakeRepository(recording), FakeAudioPlayer(), speedStore = store)
        viewModel.open(recording)

        repeat(4) { viewModel.cycleSpeed() }

        assertEquals(4, store.saveCount)
        assertEquals(PlaybackSpeed.X1, store.saved)
        assertEquals(PlaybackSpeed.X1, viewModel.state.value.speed)
        viewModel.close()
    }

    @Test
    fun open_negativeStoredDurationIsClampedToZero() = runTest(dispatcher) {
        val fake = FakeAudioPlayer().apply { duration = 0L }
        val broken = recording.copy(durationMs = -500L)
        val viewModel = PlayerViewModel(FakeRepository(broken), fake)

        viewModel.open(broken)
        assertEquals(0L, viewModel.state.value.durationMs)

        viewModel.seekTo(1_000L)
        assertEquals(0L, viewModel.state.value.positionMs)
        assertEquals(listOf(0L), fake.seekCalls)
        viewModel.close()
    }

    @Test
    fun open_afterCompletionStartsFreshForNextRecording() = runTest(dispatcher) {
        val fake = FakeAudioPlayer().apply { duration = 6_000L }
        val viewModel = PlayerViewModel(FakeRepository(recording), fake)
        viewModel.open(recording)
        fake.complete()
        assertTrue(viewModel.state.value.completed)

        val other = recording.copy(fileName = "备忘.m4a", title = "备忘", filePath = "/tmp/备忘.m4a")
        viewModel.open(other)

        val state = viewModel.state.value
        assertFalse(state.completed)
        assertEquals(0L, state.positionMs)
        assertTrue(state.isPlaying)
        viewModel.close()
    }

    @Test
    fun showRenameAndDeleteDialogsToggleAndDismiss() = runTest(dispatcher) {
        val viewModel = PlayerViewModel(FakeRepository(recording), FakeAudioPlayer())
        viewModel.open(recording)

        assertNull(viewModel.state.value.dialog)
        viewModel.showRenameDialog()
        assertEquals(PlayerDialog.RENAME, viewModel.state.value.dialog)
        viewModel.showDeleteDialog()
        assertEquals(PlayerDialog.DELETE, viewModel.state.value.dialog)
        viewModel.dismissDialog()
        assertNull(viewModel.state.value.dialog)
        viewModel.dismissDialog()
        assertNull(viewModel.state.value.dialog)
        viewModel.close()
    }

    @Test
    fun dialogActionsIgnoredWithoutOpenRecording() = runTest(dispatcher) {
        val viewModel = PlayerViewModel(FakeRepository(recording), FakeAudioPlayer())

        viewModel.showRenameDialog()
        assertEquals(PlayerUiState(), viewModel.state.value)
        viewModel.showDeleteDialog()
        viewModel.dismissDialog()

        assertEquals(PlayerUiState(), viewModel.state.value)
    }

    @Test
    fun open_otherRecordingResetsDialog() = runTest(dispatcher) {
        val viewModel = PlayerViewModel(FakeRepository(recording), FakeAudioPlayer())
        viewModel.open(recording)
        viewModel.showDeleteDialog()
        assertEquals(PlayerDialog.DELETE, viewModel.state.value.dialog)

        val other = recording.copy(fileName = "备忘.m4a", title = "备忘", filePath = "/tmp/备忘.m4a")
        viewModel.open(other)

        assertNull(viewModel.state.value.dialog)
        assertEquals(other, viewModel.state.value.recording)
        viewModel.close()
    }

    @Test
    fun close_clearsOpenDialog() = runTest(dispatcher) {
        val viewModel = PlayerViewModel(FakeRepository(recording), FakeAudioPlayer())
        viewModel.open(recording)
        viewModel.showRenameDialog()

        viewModel.close()

        assertEquals(PlayerUiState(), viewModel.state.value)
        assertNull(viewModel.state.value.dialog)
    }

    @Test
    fun deleteCurrent_successClosesPlayerAndClearsDialog() = runTest(dispatcher) {
        val fake = FakeAudioPlayer()
        val viewModel = PlayerViewModel(FakeRepository(recording), fake)
        viewModel.open(recording)
        viewModel.showDeleteDialog()

        val deleted = viewModel.deleteCurrent()

        assertTrue(deleted)
        assertEquals(PlayerUiState(), viewModel.state.value)
        assertFalse(fake.playing)
    }

    @Test
    fun open_showsPlaceholderWaveformUntilPersistedOneLoads() = runTest(dispatcher) {
        val source = FakeWaveformSource(result = listOf(0.25f, 0.75f))
        val viewModel = PlayerViewModel(FakeRepository(recording), FakeAudioPlayer(), waveformSource = source)

        viewModel.open(recording)

        assertEquals(Waveform.placeholder(recording.fileName), viewModel.state.value.waveform)

        runCurrent()

        assertEquals(listOf("会议.m4a"), source.requested)
        assertEquals(listOf(0.25f, 0.75f), viewModel.state.value.waveform)
        viewModel.close()
    }

    @Test
    fun open_fallsBackToPlaceholderWhenNoWaveformSaved() = runTest(dispatcher) {
        val source = FakeWaveformSource(result = null)
        val viewModel = PlayerViewModel(FakeRepository(recording), FakeAudioPlayer(), waveformSource = source)

        viewModel.open(recording)
        runCurrent()

        assertEquals(listOf("会议.m4a"), source.requested)
        assertEquals(Waveform.placeholder(recording.fileName), viewModel.state.value.waveform)
        viewModel.close()
    }

    @Test
    fun open_keepsPlaceholderWhenWaveformSourceThrowsOrReturnsEmpty() = runTest(dispatcher) {
        val throwing = FakeWaveformSource(error = IllegalStateException("io"))
        val failingModel = PlayerViewModel(FakeRepository(recording), FakeAudioPlayer(), waveformSource = throwing)
        failingModel.open(recording)
        runCurrent()
        assertEquals(Waveform.placeholder(recording.fileName), failingModel.state.value.waveform)
        failingModel.close()

        val empty = FakeWaveformSource(result = emptyList())
        val emptyModel = PlayerViewModel(FakeRepository(recording), FakeAudioPlayer(), waveformSource = empty)
        emptyModel.open(recording)
        runCurrent()
        assertEquals(Waveform.placeholder(recording.fileName), emptyModel.state.value.waveform)
        emptyModel.close()
    }

    @Test
    fun open_withoutWaveformSourceUsesPlaceholder() = runTest(dispatcher) {
        val viewModel = PlayerViewModel(FakeRepository(recording), FakeAudioPlayer())

        viewModel.open(recording)

        assertEquals(Waveform.placeholder(recording.fileName), viewModel.state.value.waveform)
        viewModel.close()
    }

    @Test
    fun open_switchingRecordingResetsToNewPlaceholder() = runTest(dispatcher) {
        val second = recording.copy(fileName = "第二条.m4a", title = "第二条", filePath = "/tmp/第二条.m4a")
        val source = FakeWaveformSource(result = listOf(0.3f))
        val viewModel = PlayerViewModel(FakeRepository(recording), FakeAudioPlayer(), waveformSource = source)
        viewModel.open(recording)
        runCurrent()
        assertEquals(listOf(0.3f), viewModel.state.value.waveform)

        viewModel.open(second)

        assertEquals(Waveform.placeholder(second.fileName), viewModel.state.value.waveform)
        runCurrent()
        assertEquals(listOf("会议.m4a", "第二条.m4a"), source.requested)
        assertEquals(listOf(0.3f), viewModel.state.value.waveform)
        viewModel.close()
    }

    @Test
    fun close_discardsWaveformAndIgnoresLateLoad() = runTest(dispatcher) {
        val pending = CompletableDeferred<List<Float>?>()
        val source = FakeWaveformSource().apply { this.pending = pending }
        val viewModel = PlayerViewModel(FakeRepository(recording), FakeAudioPlayer(), waveformSource = source)
        viewModel.open(recording)
        runCurrent()

        viewModel.close()
        pending.complete(listOf(0.9f))
        runCurrent()

        assertEquals(PlayerUiState(), viewModel.state.value)
    }

    @Test
    fun rename_keepsLoadedWaveform() = runTest(dispatcher) {
        val saved = listOf(0.15f, 0.85f)
        val source = FakeWaveformSource(result = saved)
        val viewModel = PlayerViewModel(FakeRepository(recording), FakeAudioPlayer(), waveformSource = source)
        viewModel.open(recording)
        runCurrent()

        val result = viewModel.rename("新名字")

        assertIs<RenameResult.Success>(result)
        assertEquals(saved, viewModel.state.value.waveform)
        viewModel.close()
    }

    @Test
    fun rename_failureKeepsDialogAndRecordingForRetry() = runTest(dispatcher) {
        val repo = FakeRepository(recording).apply {
            renameResult = RenameResult.Invalid(NameError.ILLEGAL_CHARACTER)
        }
        val viewModel = PlayerViewModel(repo, FakeAudioPlayer())
        viewModel.open(recording)
        viewModel.showRenameDialog()

        val result = viewModel.rename("a/b")

        assertEquals(RenameResult.Invalid(NameError.ILLEGAL_CHARACTER), result)
        assertEquals(PlayerDialog.RENAME, viewModel.state.value.dialog)
        assertEquals(recording, viewModel.state.value.recording)
        viewModel.close()
    }

    @Test
    fun open_loadsSavedMarkers() = runTest(dispatcher) {
        val source = FakeMarkerSource(result = listOf(2_000L, 5_500L))
        val viewModel = PlayerViewModel(FakeRepository(recording), FakeAudioPlayer(), markerSource = source)

        viewModel.open(recording)
        assertTrue(viewModel.state.value.markers.isEmpty(), "markers load asynchronously")
        runCurrent()

        assertEquals(listOf("会议.m4a"), source.requested)
        assertEquals(listOf(2_000L, 5_500L), viewModel.state.value.markers)
        viewModel.close()
    }

    @Test
    fun open_keepsMarkersEmptyWhenNoneSavedOrSourceThrows() = runTest(dispatcher) {
        val empty = FakeMarkerSource(result = emptyList())
        val emptyModel = PlayerViewModel(FakeRepository(recording), FakeAudioPlayer(), markerSource = empty)
        emptyModel.open(recording)
        runCurrent()
        assertTrue(emptyModel.state.value.markers.isEmpty())
        emptyModel.close()

        val throwing = FakeMarkerSource(error = IllegalStateException("io"))
        val failingModel = PlayerViewModel(FakeRepository(recording), FakeAudioPlayer(), markerSource = throwing)
        failingModel.open(recording)
        runCurrent()
        assertTrue(failingModel.state.value.markers.isEmpty())
        failingModel.close()
    }

    @Test
    fun close_discardsMarkersAndIgnoresLateLoad() = runTest(dispatcher) {
        val pending = CompletableDeferred<List<Long>>()
        val source = FakeMarkerSource().apply { this.pending = pending }
        val viewModel = PlayerViewModel(FakeRepository(recording), FakeAudioPlayer(), markerSource = source)
        viewModel.open(recording)
        runCurrent()

        viewModel.close()
        pending.complete(listOf(1_000L))
        runCurrent()

        assertEquals(PlayerUiState(), viewModel.state.value)
    }

    @Test
    fun seekToMarker_jumpsToMarkerAndClampsToDuration() = runTest(dispatcher) {
        val fake = FakeAudioPlayer().apply { duration = 10_000L }
        val source = FakeMarkerSource(result = listOf(3_000L, 9_000L))
        val viewModel = PlayerViewModel(FakeRepository(recording), fake, markerSource = source)
        viewModel.open(recording)
        runCurrent()

        viewModel.seekToMarker(3_000L)
        assertEquals(3_000L, viewModel.state.value.positionMs)
        assertEquals(3_000L, fake.position)
        assertTrue(viewModel.state.value.isPlaying, "jumping to a marker keeps playback state")

        viewModel.seekToMarker(99_000L)
        assertEquals(10_000L, viewModel.state.value.positionMs)
        viewModel.close()
    }

    @Test
    fun seekToMarker_ignoredWithoutRecordingOrWhenLoadFailed() = runTest(dispatcher) {
        val fake = FakeAudioPlayer()
        val idle = PlayerViewModel(FakeRepository(recording), fake)
        idle.seekToMarker(1_000L)
        assertTrue(fake.seekCalls.isEmpty())

        val broken = FakeAudioPlayer().apply { loadError = IllegalStateException("bad file") }
        val viewModel = PlayerViewModel(FakeRepository(recording), broken)
        viewModel.open(recording)
        viewModel.seekToMarker(1_000L)
        assertTrue(broken.seekCalls.isEmpty())
        assertEquals(0L, viewModel.state.value.positionMs)
        viewModel.close()
    }

    @Test
    fun open_switchingRecordingReloadsMarkers() = runTest(dispatcher) {
        val second = recording.copy(fileName = "第二条.m4a", title = "第二条", filePath = "/tmp/第二条.m4a")
        val source = FakeMarkerSource(result = listOf(1_000L))
        val viewModel = PlayerViewModel(FakeRepository(recording), FakeAudioPlayer(), markerSource = source)
        viewModel.open(recording)
        runCurrent()
        assertEquals(listOf(1_000L), viewModel.state.value.markers)

        viewModel.open(second)
        assertTrue(viewModel.state.value.markers.isEmpty())
        runCurrent()
        assertEquals(listOf("会议.m4a", "第二条.m4a"), source.requested)
        assertEquals(listOf(1_000L), viewModel.state.value.markers)
        viewModel.close()
    }

    @Test
    fun showTrimDialogTogglesAndDismisses() = runTest(dispatcher) {
        val viewModel = PlayerViewModel(FakeRepository(recording), FakeAudioPlayer())
        viewModel.open(recording)

        viewModel.showTrimDialog()
        assertEquals(PlayerDialog.TRIM, viewModel.state.value.dialog)
        viewModel.dismissDialog()
        assertNull(viewModel.state.value.dialog)
        viewModel.close()
    }

    @Test
    fun showTrimDialogIgnoredWithoutRecordingOrWhenLoadFailed() = runTest(dispatcher) {
        val idle = PlayerViewModel(FakeRepository(recording), FakeAudioPlayer())
        idle.showTrimDialog()
        assertEquals(PlayerUiState(), idle.state.value)

        val fake = FakeAudioPlayer().apply { loadError = IllegalStateException("bad file") }
        val broken = PlayerViewModel(FakeRepository(recording), fake)
        broken.open(recording)
        broken.showTrimDialog()
        assertNull(broken.state.value.dialog)
        broken.close()
    }

    @Test
    fun trim_delegatesToRepositoryAndReturnsResult() = runTest(dispatcher) {
        val trimmed = recording.copy(fileName = "会议 (剪辑).m4a", title = "会议 (剪辑)", durationMs = 3_000L)
        val repo = FakeRepository(recording).apply { trimResult = TrimResult.Success(trimmed) }
        val viewModel = PlayerViewModel(repo, FakeAudioPlayer())
        viewModel.open(recording)

        val result = viewModel.trim(1_000L, 4_000L)

        assertEquals(TrimResult.Success(trimmed), result)
        assertEquals(listOf(Triple("会议.m4a", 1_000L, 4_000L)), repo.trimCalls)
        assertEquals(recording, viewModel.state.value.recording, "trimming keeps the original open")
        viewModel.close()
    }

    @Test
    fun trim_withoutRecordingReturnsFailed() = runTest(dispatcher) {
        val repo = FakeRepository(recording)
        val viewModel = PlayerViewModel(repo, FakeAudioPlayer())

        assertEquals(TrimResult.Failed, viewModel.trim(0L, 1_000L))
        assertTrue(repo.trimCalls.isEmpty())
    }

    @Test
    fun trim_propagatesInvalidAndFailedResults() = runTest(dispatcher) {
        val repo = FakeRepository(recording).apply { trimResult = TrimResult.Invalid(TrimError.TOO_SHORT) }
        val viewModel = PlayerViewModel(repo, FakeAudioPlayer())
        viewModel.open(recording)

        assertEquals(TrimResult.Invalid(TrimError.TOO_SHORT), viewModel.trim(0L, 500L))
        repo.trimResult = TrimResult.Invalid(TrimError.UNSUPPORTED_FORMAT)
        assertEquals(TrimResult.Invalid(TrimError.UNSUPPORTED_FORMAT), viewModel.trim(0L, 2_000L))
        viewModel.close()
    }

    @Test
    fun trim_repositoryExceptionReturnsFailed() = runTest(dispatcher) {
        val repo = FakeRepository(recording).apply { trimError = IllegalStateException("trim broke") }
        val viewModel = PlayerViewModel(repo, FakeAudioPlayer())
        viewModel.open(recording)

        assertEquals(TrimResult.Failed, viewModel.trim(0L, 2_000L))
        assertEquals(recording, viewModel.state.value.recording)
        viewModel.close()
    }

    @Test
    fun trim_repositoryCancellationIsRethrown() = runTest(dispatcher) {
        val repo = FakeRepository(recording).apply { trimError = CancellationException("cancelled") }
        val viewModel = PlayerViewModel(repo, FakeAudioPlayer())
        viewModel.open(recording)

        assertFailsWith<CancellationException> { viewModel.trim(0L, 2_000L) }
        viewModel.close()
    }
}
