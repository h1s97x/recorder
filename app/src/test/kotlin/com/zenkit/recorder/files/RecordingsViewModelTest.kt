package com.zenkit.recorder.files

import android.net.StubUri
import android.net.Uri
import com.zenkit.recorder.data.AudioPlayer
import com.zenkit.recorder.domain.recording.FavoriteStore
import com.zenkit.recorder.domain.recording.NameError
import com.zenkit.recorder.domain.recording.PendingRecording
import com.zenkit.recorder.domain.recording.Recording
import com.zenkit.recorder.domain.recording.RecordingDraft
import com.zenkit.recorder.domain.recording.RecordingRepository
import com.zenkit.recorder.domain.recording.RecordingSort
import com.zenkit.recorder.domain.recording.RecordingSortStore
import com.zenkit.recorder.domain.recording.RenameResult
import com.zenkit.recorder.domain.recording.TrashedRecording
import com.zenkit.recorder.domain.recording.Waveform
import com.zenkit.recorder.domain.recording.WaveformSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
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
class RecordingsViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    private class FakeRepository(initial: List<Recording>) : RecordingRepository {
        val items = initial.toMutableList()
        var loadCount = 0
        var renameHandler: (String, String) -> RenameResult = { fileName, newTitle ->
            val index = items.indexOfFirst { it.fileName == fileName }
            if (index < 0) {
                RenameResult.NotFound
            } else {
                val updated = items[index].copy(title = newTitle.trim(), fileName = "${newTitle.trim()}.m4a")
                items[index] = updated
                RenameResult.Success(updated)
            }
        }
        var deleteResult: Boolean? = null
        val rejectDelete = mutableSetOf<String>()
        var loadError: Throwable? = null
        var renameError: Throwable? = null
        var deleteError: Throwable? = null

        override suspend fun loadAll(): List<Recording> {
            loadCount++
            loadError?.let { throw it }
            return items.toList()
        }

        override fun createDraft(timestampMillis: Long, extension: String): RecordingDraft = error("not used")

        override suspend fun rename(fileName: String, newTitle: String): RenameResult {
            renameError?.let { throw it }
            return renameHandler(fileName, newTitle)
        }

        override suspend fun delete(fileName: String): Boolean {
            deleteError?.let { throw it }
            if (fileName in rejectDelete) return false
            deleteResult?.let { return it }
            val removed = items.firstOrNull { it.fileName == fileName } ?: return false
            items.remove(removed)
            trash += TrashedRecording(
                fileName = removed.fileName,
                title = removed.title,
                durationMs = removed.durationMs,
                sizeBytes = removed.sizeBytes,
                deletedAtMillis = nextDeletedAtMillis++,
                createdAtMillis = removed.createdAtMillis,
            )
            return true
        }

        val trash = mutableListOf<TrashedRecording>()
        var nextDeletedAtMillis = System.currentTimeMillis()
        val purgeNowCalls = mutableListOf<Long>()
        var purgeError: Throwable? = null
        var loadTrashError: Throwable? = null
        var restoreError: Throwable? = null
        var deleteFromTrashError: Throwable? = null
        var emptyTrashError: Throwable? = null

        override suspend fun loadTrash(): List<TrashedRecording> {
            loadTrashError?.let { throw it }
            return trash.sortedByDescending { it.deletedAtMillis }
        }

        override suspend fun restoreFromTrash(fileName: String): Boolean {
            restoreError?.let { throw it }
            val item = trash.firstOrNull { it.fileName == fileName } ?: return false
            trash.remove(item)
            items += Recording(
                fileName = item.fileName,
                title = item.title,
                durationMs = item.durationMs,
                sizeBytes = item.sizeBytes,
                createdAtMillis = item.createdAtMillis,
                filePath = "/tmp/${item.fileName}",
            )
            return true
        }

        override suspend fun deleteFromTrash(fileName: String): Boolean {
            deleteFromTrashError?.let { throw it }
            return trash.removeAll { it.fileName == fileName }
        }

        override suspend fun emptyTrash(): Int {
            emptyTrashError?.let { throw it }
            val removed = trash.size
            trash.clear()
            return removed
        }

        override suspend fun purgeTrash(nowMillis: Long, retentionMillis: Long): Int {
            purgeNowCalls += nowMillis
            purgeError?.let { throw it }
            if (retentionMillis <= 0L) return 0
            val cutoff = nowMillis - retentionMillis
            val expired = trash.filter { it.deletedAtMillis < cutoff }
            trash.removeAll(expired)
            return expired.size
        }

        override suspend fun importAudio(displayName: String?, open: () -> InputStream, timestampMillis: Long): Recording? =
            error("not used")

        val pending = mutableListOf<PendingRecording>()
        val recoveredDrafts = mutableListOf<PendingRecording>()
        val discardedDrafts = mutableListOf<PendingRecording>()
        val rejectRecover = mutableSetOf<String>()
        var pendingError: Throwable? = null
        var recoverError: Throwable? = null
        var discardError: Throwable? = null

        override suspend fun pendingDrafts(): List<PendingRecording> {
            pendingError?.let { throw it }
            return pending.sortedByDescending { it.modifiedAtMillis }
        }

        override suspend fun recoverDraft(draft: PendingRecording): Recording? {
            recoverError?.let { throw it }
            if (draft.tempFileName in rejectRecover) return null
            if (!pending.remove(draft)) return null
            recoveredDrafts += draft
            val restored = Recording(
                fileName = draft.targetFileName,
                title = draft.title,
                durationMs = 4_000L,
                sizeBytes = draft.sizeBytes,
                createdAtMillis = draft.modifiedAtMillis,
                filePath = "/tmp/${draft.targetFileName}",
            )
            items += restored
            return restored
        }

        override suspend fun discardDraft(draft: PendingRecording): Boolean {
            discardError?.let { throw it }
            discardedDrafts += draft
            return pending.remove(draft)
        }
    }

    private class FakeImporter(
        var result: Recording? = null,
        var error: Throwable? = null,
    ) : AudioImporter {
        var calls = 0

        override suspend fun import(uri: Uri): Recording? {
            calls++
            error?.let { throw it }
            return result
        }
    }

    private class FakeExporter(
        var singleResult: Boolean = true,
        var batchResult: Int = 0,
        var singleError: Throwable? = null,
        var batchError: Throwable? = null,
    ) : RecordingExporter {
        val exportedSingle = mutableListOf<Recording>()
        val batchLists = mutableListOf<List<Recording>>()

        override suspend fun exportTo(uri: Uri, recording: Recording): Boolean {
            singleError?.let { throw it }
            exportedSingle += recording
            return singleResult
        }

        override suspend fun exportAllTo(treeUri: Uri, recordings: List<Recording>): Int {
            batchError?.let { throw it }
            batchLists += recordings
            return batchResult
        }
    }

    private class FakePlayer : AudioPlayer {
        override var onCompletion: (() -> Unit)? = null
        override var onFocusPaused: (() -> Unit)? = null
        override var onFocusResumed: (() -> Unit)? = null
        var loadError: Throwable? = null
        var playResult = true
        var loadedPath: String? = null
        var playing = false
        var position = 0L
        var duration = 12_000L
        var currentSpeed = 1f
        val seekCalls = mutableListOf<Long>()
        var releaseCount = 0

        override fun load(path: String) {
            loadError?.let { throw it }
            loadedPath = path
        }

        override fun play(): Boolean {
            if (!playResult) return false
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

        fun loseFocus() {
            playing = false
            onFocusPaused?.invoke()
        }

        fun regainFocus() {
            playing = true
            onFocusResumed?.invoke()
        }
    }

    private class FakeWaveformSource(
        var result: List<Float>? = null,
        var error: Throwable? = null,
    ) : WaveformSource {
        val requested = mutableListOf<String>()

        override suspend fun load(fileName: String): List<Float>? {
            requested += fileName
            error?.let { throw it }
            return result
        }
    }

    private val stubUri: Uri = StubUri()

    private fun recording(title: String, createdAt: Long) = Recording(
        fileName = "$title.m4a",
        title = title,
        durationMs = 12_000L,
        sizeBytes = 40_000L,
        createdAtMillis = createdAt,
        filePath = "/tmp/$title.m4a",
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
    fun refresh_loadsNewestFirstAndMarksLoaded() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("旧", 100L), recording("新", 300L), recording("中", 200L)))
        val viewModel = RecordingsViewModel(repo)
        assertFalse(viewModel.loaded.value)
        assertEquals(emptyList(), viewModel.recordings.value)

        viewModel.refresh()
        advanceUntilIdle()

        assertTrue(viewModel.loaded.value)
        assertEquals(3, viewModel.totalCount.value)
        assertEquals(listOf("新", "中", "旧"), viewModel.recordings.value.map { it.title })
    }

    @Test
    fun setQuery_filtersWithoutChangingTotalCount() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("周会", 100L), recording("晨会", 300L), recording("备忘", 200L)))
        val viewModel = RecordingsViewModel(repo)
        viewModel.refresh()
        advanceUntilIdle()

        viewModel.setQuery("会")
        advanceUntilIdle()
        assertEquals(listOf("晨会", "周会"), viewModel.recordings.value.map { it.title })
        assertEquals(3, viewModel.totalCount.value)
        assertEquals("会", viewModel.query.value)

        viewModel.setQuery("  ")
        advanceUntilIdle()
        assertEquals(3, viewModel.recordings.value.size)

        viewModel.setQuery("不存在")
        advanceUntilIdle()
        assertTrue(viewModel.recordings.value.isEmpty())
        assertEquals(3, viewModel.totalCount.value)
    }

    @Test
    fun rename_successRefreshesList() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("旧名", 100L)))
        val viewModel = RecordingsViewModel(repo)
        viewModel.refresh()
        advanceUntilIdle()

        val result = viewModel.rename("旧名.m4a", "新名")
        advanceUntilIdle()

        assertIs<RenameResult.Success>(result)
        assertEquals("新名", viewModel.recordings.value.single().title)
        assertEquals("新名.m4a", viewModel.recordings.value.single().fileName)
        assertEquals(2, repo.loadCount)
    }

    @Test
    fun rename_invalidKeepsListAndReturnsError() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("旧名", 100L)))
        repo.renameHandler = { _, _ -> RenameResult.Invalid(NameError.DUPLICATE) }
        val viewModel = RecordingsViewModel(repo)
        viewModel.refresh()
        advanceUntilIdle()
        val loadsBefore = repo.loadCount

        val result = viewModel.rename("旧名.m4a", "同名")

        assertEquals(RenameResult.Invalid(NameError.DUPLICATE), result)
        assertEquals("旧名", viewModel.recordings.value.single().title)
        assertEquals(loadsBefore, repo.loadCount)
    }

    @Test
    fun delete_successRemovesAndRefreshes() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("保留", 200L), recording("删除", 100L)))
        val viewModel = RecordingsViewModel(repo)
        viewModel.refresh()
        advanceUntilIdle()

        val deleted = viewModel.delete("删除.m4a")
        advanceUntilIdle()

        assertTrue(deleted)
        assertEquals(listOf("保留"), viewModel.recordings.value.map { it.title })
        assertEquals(1, viewModel.totalCount.value)
    }

    @Test
    fun delete_failureReportsFalseAndKeepsList() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("保留", 200L)))
        repo.deleteResult = false
        val viewModel = RecordingsViewModel(repo)
        viewModel.refresh()
        advanceUntilIdle()
        val loadsBefore = repo.loadCount

        val deleted = viewModel.delete("保留.m4a")

        assertFalse(deleted)
        assertEquals(listOf("保留"), viewModel.recordings.value.map { it.title })
        assertEquals(loadsBefore, repo.loadCount)
    }

    @Test
    fun importFrom_successRefreshesLibraryAndReportsTrue() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("旧", 100L)))
        val viewModel = RecordingsViewModel(repo)
        viewModel.refresh()
        advanceUntilIdle()
        var result: Boolean? = null
        var importingDuring = false

        viewModel.importFrom({
            importingDuring = viewModel.importing.value
            recording("导入", 500L)
                .copy(fileName = "导入.mp3")
                .also { repo.items += it }
        }) { result = it }
        advanceUntilIdle()

        assertTrue(importingDuring)
        assertEquals(true, result)
        assertFalse(viewModel.importing.value)
        assertEquals(listOf("导入", "旧"), viewModel.recordings.value.map { it.title })
        assertTrue(viewModel.loaded.value)
    }

    @Test
    fun importFrom_nullOrFailureReportsFalseWithoutRefreshing() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("保留", 100L)))
        val viewModel = RecordingsViewModel(repo)
        viewModel.refresh()
        advanceUntilIdle()
        val loadsBefore = repo.loadCount
        var result: Boolean? = null

        viewModel.importFrom({ null }) { result = it }
        advanceUntilIdle()
        assertEquals(false, result)

        viewModel.importFrom({ throw IllegalStateException("read failed") }) { result = it }
        advanceUntilIdle()

        assertEquals(false, result)
        assertFalse(viewModel.importing.value)
        assertEquals(loadsBefore, repo.loadCount)
        assertEquals(listOf("保留"), viewModel.recordings.value.map { it.title })
    }

    @Test
    fun exportFrom_reportsCountAndTogglesState() = runTest(dispatcher) {
        val viewModel = RecordingsViewModel(FakeRepository(emptyList()))
        var exportingDuring = false
        var result: Int? = null

        viewModel.exportFrom({
            exportingDuring = viewModel.exporting.value
            3
        }) { result = it }
        advanceUntilIdle()

        assertTrue(exportingDuring)
        assertEquals(3, result)
        assertFalse(viewModel.exporting.value)
    }

    @Test
    fun refresh_failureStillMarksLoadedAndKeepsPreviousList() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("保留", 100L)))
        val viewModel = RecordingsViewModel(repo)
        viewModel.refresh()
        advanceUntilIdle()
        assertTrue(viewModel.loaded.value)

        repo.loadError = IllegalStateException("io broken")
        viewModel.refresh()
        advanceUntilIdle()

        assertTrue(viewModel.loaded.value, "must not stay stuck on loading")
        assertEquals(listOf("保留"), viewModel.recordings.value.map { it.title })

        val fresh = RecordingsViewModel(repo)
        fresh.refresh()
        advanceUntilIdle()
        assertTrue(fresh.loaded.value)
        assertEquals(emptyList(), fresh.recordings.value)
    }

    @Test
    fun importFrom_loadFailureStillFinishesAndReportsSuccess() = runTest(dispatcher) {
        val repo = FakeRepository(emptyList())
        val viewModel = RecordingsViewModel(repo)
        viewModel.refresh()
        advanceUntilIdle()
        repo.loadError = IllegalStateException("io broken")
        var result: Boolean? = null

        viewModel.importFrom({ recording("导入", 500L) }) { result = it }
        advanceUntilIdle()

        assertEquals(true, result)
        assertFalse(viewModel.importing.value, "import spinner must stop even when refresh fails")
        assertTrue(viewModel.loaded.value)
    }

    @Test
    fun recordingByFileName_findsRecordsHiddenBySearch() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("周会", 200L), recording("照片", 100L)))
        val viewModel = RecordingsViewModel(repo)
        viewModel.refresh()
        advanceUntilIdle()
        viewModel.setQuery("周")
        advanceUntilIdle()

        assertTrue(viewModel.recordings.value.none { it.fileName == "照片.m4a" })
        assertEquals("照片.m4a", viewModel.recordingByFileName("照片.m4a")?.fileName)
        assertNull(viewModel.recordingByFileName("不存在.m4a"))
    }

    @Test
    fun resolveRecording_prefersLoadedListAndFallsBackToRepository() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("已有", 100L)))
        val viewModel = RecordingsViewModel(repo)
        viewModel.refresh()
        advanceUntilIdle()
        val loadsBefore = repo.loadCount

        assertEquals("已有", viewModel.resolveRecording("已有.m4a")?.title)
        assertEquals(loadsBefore, repo.loadCount, "loaded list should satisfy the lookup")

        repo.items += recording("新入库", 200L)
        assertEquals("新入库", viewModel.resolveRecording("新入库.m4a")?.title)
        assertNull(viewModel.resolveRecording("不存在.m4a"))

        repo.loadError = IllegalStateException("io broken")
        assertNull(viewModel.resolveRecording("另一个.m4a"))
    }

    @Test
    fun exportFrom_exceptionReportsZero() = runTest(dispatcher) {
        val viewModel = RecordingsViewModel(FakeRepository(emptyList()))
        var result: Int? = null

        viewModel.exportFrom({ throw IllegalStateException("no write access") }) { result = it }
        advanceUntilIdle()

        assertEquals(0, result)
        assertFalse(viewModel.exporting.value)
    }

    @Test
    fun exportFrom_negativeCountIsClampedToZero() = runTest(dispatcher) {
        val viewModel = RecordingsViewModel(FakeRepository(emptyList()))
        var result: Int? = null

        viewModel.exportFrom({ -4 }) { result = it }
        advanceUntilIdle()

        assertEquals(0, result)
        assertFalse(viewModel.exporting.value)
    }

    @Test
    fun rename_repositoryExceptionReturnsFailedAndKeepsList() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("旧名", 100L)))
        val viewModel = RecordingsViewModel(repo)
        viewModel.refresh()
        advanceUntilIdle()
        val loadsBefore = repo.loadCount
        repo.renameError = IllegalStateException("rename broke")

        val result = viewModel.rename("旧名.m4a", "新名")
        advanceUntilIdle()

        assertEquals(RenameResult.Failed, result)
        assertEquals(listOf("旧名"), viewModel.recordings.value.map { it.title })
        assertEquals(loadsBefore, repo.loadCount)
    }

    @Test
    fun delete_repositoryExceptionReturnsFalseAndKeepsList() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("保留", 200L)))
        val viewModel = RecordingsViewModel(repo)
        viewModel.refresh()
        advanceUntilIdle()
        val loadsBefore = repo.loadCount
        repo.deleteError = IllegalStateException("delete broke")

        val deleted = viewModel.delete("保留.m4a")
        advanceUntilIdle()

        assertFalse(deleted)
        assertEquals(listOf("保留"), viewModel.recordings.value.map { it.title })
        assertEquals(loadsBefore, repo.loadCount)
    }

    @Test
    fun exportFrom_cancellationStopsExportingWithoutReportingResult() = runTest(dispatcher) {
        val viewModel = RecordingsViewModel(FakeRepository(emptyList()))
        var result: Int? = null

        viewModel.exportFrom({ throw CancellationException("cancelled") }) { result = it }
        advanceUntilIdle()

        assertNull(result, "a cancelled export must not report a result")
        assertFalse(viewModel.exporting.value)
    }

    @Test
    fun importFrom_cancellationResetsImportingWithoutReportingResult() = runTest(dispatcher) {
        val repo = FakeRepository(emptyList())
        val viewModel = RecordingsViewModel(repo)
        viewModel.refresh()
        advanceUntilIdle()
        val loadsBefore = repo.loadCount
        var result: Boolean? = null

        viewModel.importFrom({ throw CancellationException("cancelled") }) { result = it }
        advanceUntilIdle()

        assertNull(result, "a cancelled import must not report a result")
        assertFalse(viewModel.importing.value)
        assertEquals(loadsBefore, repo.loadCount)
    }

    @Test
    fun rename_repositoryCancellationIsRethrown() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("旧名", 100L))).apply {
            renameError = CancellationException("cancelled")
        }
        val viewModel = RecordingsViewModel(repo)
        viewModel.refresh()
        advanceUntilIdle()
        val loadsBefore = repo.loadCount

        assertFailsWith<CancellationException> { viewModel.rename("旧名.m4a", "新名") }
        advanceUntilIdle()

        assertEquals(loadsBefore, repo.loadCount)
        assertEquals(listOf("旧名"), viewModel.recordings.value.map { it.title })
    }

    @Test
    fun delete_repositoryCancellationIsRethrown() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("保留", 200L))).apply {
            deleteError = CancellationException("cancelled")
        }
        val viewModel = RecordingsViewModel(repo)
        viewModel.refresh()
        advanceUntilIdle()
        val loadsBefore = repo.loadCount

        assertFailsWith<CancellationException> { viewModel.delete("保留.m4a") }
        advanceUntilIdle()

        assertEquals(loadsBefore, repo.loadCount)
        assertEquals(listOf("保留"), viewModel.recordings.value.map { it.title })
    }

    @Test
    fun resolveRecording_repositoryCancellationIsRethrown() = runTest(dispatcher) {
        val repo = FakeRepository(emptyList()).apply { loadError = CancellationException("cancelled") }
        val viewModel = RecordingsViewModel(repo)

        assertFailsWith<CancellationException> { viewModel.resolveRecording("不存在.m4a") }
    }

    @Test
    fun importAudio_withoutImporterReportsFalseImmediately() = runTest(dispatcher) {
        val viewModel = RecordingsViewModel(FakeRepository(emptyList()))
        var result: Boolean? = null

        viewModel.importAudio(stubUri) { result = it }

        assertEquals(false, result)
        assertFalse(viewModel.importing.value)
    }

    @Test
    fun importAudio_withImporterRefreshesLibraryAndReportsSuccess() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("已有", 100L)))
        val imported = recording("导入", 300L)
        val importer = FakeImporter(result = imported)
        val viewModel = RecordingsViewModel(repo, importer = importer)
        var result: Boolean? = null

        viewModel.importAudio(stubUri) { result = it }
        advanceUntilIdle()

        assertEquals(1, importer.calls)
        assertEquals(true, result)
        assertEquals(1, repo.loadCount)
        assertTrue(viewModel.loaded.value)
        assertFalse(viewModel.importing.value)
    }

    @Test
    fun importAudio_importerExceptionReportsFalseWithoutRefreshing() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("已有", 100L)))
        val importer = FakeImporter(error = IllegalStateException("copy failed"))
        val viewModel = RecordingsViewModel(repo, importer = importer)
        var result: Boolean? = null

        viewModel.importAudio(stubUri) { result = it }
        advanceUntilIdle()

        assertEquals(1, importer.calls)
        assertEquals(false, result)
        assertEquals(0, repo.loadCount)
        assertFalse(viewModel.importing.value)
    }

    @Test
    fun exportAudio_withoutExporterReportsFalseImmediately() = runTest(dispatcher) {
        val viewModel = RecordingsViewModel(FakeRepository(emptyList()))
        var result: Boolean? = null

        viewModel.exportAudio(stubUri, recording("单条", 100L)) { result = it }

        assertEquals(false, result)
        assertFalse(viewModel.exporting.value)
    }

    @Test
    fun exportAudio_withExporterReportsOutcomeAndPassesRecording() = runTest(dispatcher) {
        val target = recording("单条", 100L)
        val exporter = FakeExporter(singleResult = true)
        val viewModel = RecordingsViewModel(FakeRepository(emptyList()), exporter = exporter)
        var result: Boolean? = null

        viewModel.exportAudio(stubUri, target) { result = it }
        advanceUntilIdle()

        assertEquals(true, result)
        assertEquals(listOf(target), exporter.exportedSingle)
        assertFalse(viewModel.exporting.value)

        exporter.singleResult = false
        var second: Boolean? = null
        viewModel.exportAudio(stubUri, target) { second = it }
        advanceUntilIdle()

        assertEquals(false, second)
        assertEquals(2, exporter.exportedSingle.size)
    }

    @Test
    fun exportAudio_exporterExceptionReportsFalse() = runTest(dispatcher) {
        val exporter = FakeExporter(singleError = IllegalStateException("write failed"))
        val viewModel = RecordingsViewModel(FakeRepository(emptyList()), exporter = exporter)
        var result: Boolean? = null

        viewModel.exportAudio(stubUri, recording("单条", 100L)) { result = it }
        advanceUntilIdle()

        assertEquals(false, result)
        assertFalse(viewModel.exporting.value)
    }

    @Test
    fun exportAllTo_withoutExporterReportsZeroImmediately() = runTest(dispatcher) {
        val viewModel = RecordingsViewModel(FakeRepository(emptyList()))
        var result: Int? = null

        viewModel.exportAllTo(stubUri) { result = it }

        assertEquals(0, result)
        assertFalse(viewModel.exporting.value)
    }

    @Test
    fun exportAllTo_fallsBackToRepositoryWhenLibraryNotLoaded() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("旧", 100L), recording("新", 200L)))
        val exporter = FakeExporter(batchResult = 2)
        val viewModel = RecordingsViewModel(repo, exporter = exporter)
        var result: Int? = null

        viewModel.exportAllTo(stubUri) { result = it }
        advanceUntilIdle()

        assertEquals(1, repo.loadCount)
        assertEquals(2, result)
        assertEquals(listOf(listOf("旧", "新")), exporter.batchLists.map { list -> list.map { it.title } })
        assertFalse(viewModel.exporting.value)
    }

    @Test
    fun exportAllTo_reusesLoadedLibraryWithoutReloading() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("甲", 100L), recording("乙", 200L)))
        val exporter = FakeExporter(batchResult = 2)
        val viewModel = RecordingsViewModel(repo, exporter = exporter)
        viewModel.refresh()
        advanceUntilIdle()
        assertEquals(1, repo.loadCount)
        var result: Int? = null

        viewModel.exportAllTo(stubUri) { result = it }
        advanceUntilIdle()

        assertEquals(1, repo.loadCount)
        assertEquals(2, result)
        assertEquals(listOf(listOf("甲", "乙")), exporter.batchLists.map { list -> list.map { it.title } })
    }

    @Test
    fun exportAllTo_exporterExceptionReportsZero() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("甲", 100L)))
        val exporter = FakeExporter(batchError = IllegalStateException("tree lost"))
        val viewModel = RecordingsViewModel(repo, exporter = exporter)
        viewModel.refresh()
        advanceUntilIdle()
        var result: Int? = null

        viewModel.exportAllTo(stubUri) { result = it }
        advanceUntilIdle()

        assertEquals(0, result)
        assertFalse(viewModel.exporting.value)
    }

    @Test
    fun exportAudioByName_withoutExporterReportsFalseImmediately() = runTest(dispatcher) {
        val viewModel = RecordingsViewModel(FakeRepository(emptyList()))
        var result: Boolean? = null

        viewModel.exportAudioByName(stubUri, "任意.m4a") { result = it }

        assertEquals(false, result)
        assertFalse(viewModel.exporting.value)
    }

    @Test
    fun exportAudioByName_resolvesRecordingHiddenBySearch() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("周会", 100L), recording("备忘", 200L)))
        val exporter = FakeExporter(singleResult = true)
        val viewModel = RecordingsViewModel(repo, exporter = exporter)
        viewModel.refresh()
        advanceUntilIdle()
        viewModel.setQuery("会")
        advanceUntilIdle()
        assertEquals(listOf("周会"), viewModel.recordings.value.map { it.title })
        val loadsBefore = repo.loadCount
        var result: Boolean? = null

        viewModel.exportAudioByName(stubUri, "备忘.m4a") { result = it }
        advanceUntilIdle()

        assertEquals(true, result)
        assertEquals(listOf("备忘"), exporter.exportedSingle.map { it.title })
        assertEquals(loadsBefore, repo.loadCount)
        assertFalse(viewModel.exporting.value)
    }

    @Test
    fun exportAudioByName_missingRecordingReportsFalseWithoutExporting() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("保留", 100L)))
        val exporter = FakeExporter(singleResult = true)
        val viewModel = RecordingsViewModel(repo, exporter = exporter)
        viewModel.refresh()
        advanceUntilIdle()
        var result: Boolean? = null

        viewModel.exportAudioByName(stubUri, "已删除.m4a") { result = it }
        advanceUntilIdle()

        assertEquals(false, result)
        assertTrue(exporter.exportedSingle.isEmpty())
        assertFalse(viewModel.exporting.value)
    }

    @Test
    fun toggleInlinePlayback_startsWithPlaceholderThenLoadsSavedWaveform() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("甲", 100L)))
        val player = FakePlayer()
        val source = FakeWaveformSource(result = listOf(0.2f, 0.8f))
        val viewModel = RecordingsViewModel(repo, player = player, waveformSource = source)
        val target = repo.items[0]

        viewModel.toggleInlinePlayback(target)

        val started = viewModel.inlinePlayback.value
        assertEquals("甲.m4a", started.fileName)
        assertTrue(started.isPlaying)
        assertFalse(started.completed)
        assertFalse(started.loadFailed)
        assertEquals("/tmp/甲.m4a", player.loadedPath)
        assertTrue(player.playing)
        assertEquals(12_000L, started.durationMs)
        assertEquals(1f, player.currentSpeed)
        assertEquals(Waveform.placeholder("甲.m4a"), started.waveform)

        runCurrent()

        assertEquals(listOf("甲.m4a"), source.requested)
        assertEquals(listOf(0.2f, 0.8f), viewModel.inlinePlayback.value.waveform)
        viewModel.stopInlinePlayback()
    }

    @Test
    fun toggleInlinePlayback_sameRecordingPausesAndResumes() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("甲", 100L)))
        val player = FakePlayer()
        val viewModel = RecordingsViewModel(repo, player = player)
        val target = repo.items[0]

        viewModel.toggleInlinePlayback(target)
        assertTrue(viewModel.inlinePlayback.value.isPlaying)

        viewModel.toggleInlinePlayback(target)
        assertFalse(viewModel.inlinePlayback.value.isPlaying)
        assertFalse(player.playing)

        viewModel.toggleInlinePlayback(target)
        assertTrue(viewModel.inlinePlayback.value.isPlaying)
        assertTrue(player.playing)
        assertTrue(player.seekCalls.isEmpty())
        viewModel.stopInlinePlayback()
    }

    @Test
    fun toggleInlinePlayback_otherRecordingSwitchesAndReleasesPlayer() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("甲", 100L), recording("乙", 200L)))
        val player = FakePlayer()
        val viewModel = RecordingsViewModel(repo, player = player)

        viewModel.toggleInlinePlayback(repo.items[0])
        runCurrent()
        viewModel.toggleInlinePlayback(repo.items[1])

        val state = viewModel.inlinePlayback.value
        assertEquals("乙.m4a", state.fileName)
        assertEquals("/tmp/乙.m4a", player.loadedPath)
        assertTrue(state.isPlaying)
        assertEquals(2, player.releaseCount, "previous session is released before loading the next file")
        viewModel.stopInlinePlayback()
    }

    @Test
    fun toggleInlinePlayback_whenCompletedRestartsFromBeginning() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("甲", 100L)))
        val player = FakePlayer()
        val viewModel = RecordingsViewModel(repo, player = player)
        val target = repo.items[0]
        viewModel.toggleInlinePlayback(target)
        runCurrent()

        player.complete()

        val completed = viewModel.inlinePlayback.value
        assertFalse(completed.isPlaying)
        assertTrue(completed.completed)
        assertEquals(12_000L, completed.positionMs)

        viewModel.toggleInlinePlayback(target)

        val restarted = viewModel.inlinePlayback.value
        assertTrue(restarted.isPlaying)
        assertFalse(restarted.completed)
        assertEquals(0L, restarted.positionMs)
        assertEquals(listOf(0L), player.seekCalls)
        assertEquals("/tmp/甲.m4a", player.loadedPath)
        viewModel.stopInlinePlayback()
    }

    @Test
    fun toggleInlinePlayback_loadFailureMarksFailedAndRetryLoadsAgain() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("甲", 100L)))
        val player = FakePlayer().apply { loadError = IllegalStateException("bad file") }
        val viewModel = RecordingsViewModel(repo, player = player)
        val target = repo.items[0]

        viewModel.toggleInlinePlayback(target)

        val failed = viewModel.inlinePlayback.value
        assertEquals("甲.m4a", failed.fileName)
        assertTrue(failed.loadFailed)
        assertFalse(failed.isPlaying)
        assertFalse(player.playing)

        player.loadError = null
        viewModel.toggleInlinePlayback(target)

        val retried = viewModel.inlinePlayback.value
        assertFalse(retried.loadFailed)
        assertTrue(retried.isPlaying)
        assertTrue(player.playing)
        viewModel.stopInlinePlayback()
    }

    @Test
    fun toggleInlinePlayback_playDeniedStaysPausedWithoutFailing() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("甲", 100L)))
        val player = FakePlayer().apply { playResult = false }
        val viewModel = RecordingsViewModel(repo, player = player)

        viewModel.toggleInlinePlayback(repo.items[0])
        runCurrent()

        val state = viewModel.inlinePlayback.value
        assertEquals("甲.m4a", state.fileName)
        assertFalse(state.isPlaying)
        assertFalse(state.loadFailed)
        assertFalse(player.playing)
        viewModel.stopInlinePlayback()
    }

    @Test
    fun toggleInlinePlayback_focusLossPausesAndRegainResumes() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("甲", 100L)))
        val player = FakePlayer()
        val viewModel = RecordingsViewModel(repo, player = player)
        val target = repo.items[0]
        viewModel.toggleInlinePlayback(target)
        runCurrent()

        player.loseFocus()
        assertFalse(viewModel.inlinePlayback.value.isPlaying)

        player.regainFocus()
        assertTrue(viewModel.inlinePlayback.value.isPlaying)
        viewModel.stopInlinePlayback()
    }

    @Test
    fun toggleInlinePlayback_withoutPlayerIsNoOp() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("甲", 100L)))
        val viewModel = RecordingsViewModel(repo)

        viewModel.toggleInlinePlayback(repo.items[0])

        assertEquals(InlinePlaybackState(), viewModel.inlinePlayback.value)
    }

    @Test
    fun inlineTicker_updatesPositionWhilePlayingAndClampsToDuration() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("甲", 100L)))
        val player = FakePlayer().apply { position = 3_500L }
        val viewModel = RecordingsViewModel(repo, player = player)
        viewModel.toggleInlinePlayback(repo.items[0])
        runCurrent()

        advanceTimeBy(RecordingsViewModel.POLL_INTERVAL_MS + 1)
        runCurrent()

        assertEquals(3_500L, viewModel.inlinePlayback.value.positionMs)

        player.position = 99_999L
        advanceTimeBy(RecordingsViewModel.POLL_INTERVAL_MS * 2)
        runCurrent()

        assertEquals(12_000L, viewModel.inlinePlayback.value.positionMs)
        viewModel.stopInlinePlayback()
    }

    @Test
    fun stopInlinePlayback_releasesPlayerAndIsIdempotent() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("甲", 100L)))
        val player = FakePlayer()
        val viewModel = RecordingsViewModel(repo, player = player)
        viewModel.stopInlinePlayback()
        assertEquals(0, player.releaseCount)

        viewModel.toggleInlinePlayback(repo.items[0])
        runCurrent()
        viewModel.stopInlinePlayback()

        assertEquals(InlinePlaybackState(), viewModel.inlinePlayback.value)
        assertEquals(2, player.releaseCount)
        assertFalse(player.playing)

        viewModel.stopInlinePlayback()
        assertEquals(2, player.releaseCount)
    }

    @Test
    fun delete_activeRecordingStopsInlinePlayback() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("甲", 100L), recording("乙", 200L)))
        val player = FakePlayer()
        val viewModel = RecordingsViewModel(repo, player = player)
        val target = repo.items[0]
        viewModel.toggleInlinePlayback(target)
        runCurrent()

        val deleted = viewModel.delete(target.fileName)

        assertTrue(deleted)
        assertEquals(InlinePlaybackState(), viewModel.inlinePlayback.value)
        assertFalse(player.playing)
        runCurrent()
        assertEquals(listOf("乙"), viewModel.recordings.value.map { it.title })
        viewModel.stopInlinePlayback()
    }

    @Test
    fun rename_activeRecordingStopsInlinePlayback() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("甲", 100L)))
        val player = FakePlayer()
        val viewModel = RecordingsViewModel(repo, player = player)
        val target = repo.items[0]
        viewModel.toggleInlinePlayback(target)
        runCurrent()

        val result = viewModel.rename(target.fileName, "改名")

        assertIs<RenameResult.Success>(result)
        assertEquals(InlinePlaybackState(), viewModel.inlinePlayback.value)
        assertFalse(player.playing)
        runCurrent()
        viewModel.stopInlinePlayback()
    }

    @Test
    fun refresh_stopsInlinePlaybackWhenFileDisappearsButKeepsItWhilePresent() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("甲", 100L)))
        val player = FakePlayer()
        val viewModel = RecordingsViewModel(repo, player = player)
        val target = repo.items[0]
        viewModel.toggleInlinePlayback(target)
        runCurrent()

        viewModel.refresh()
        runCurrent()
        assertEquals("甲.m4a", viewModel.inlinePlayback.value.fileName)
        assertTrue(viewModel.inlinePlayback.value.isPlaying)

        repo.items.clear()
        viewModel.refresh()
        runCurrent()
        assertEquals(InlinePlaybackState(), viewModel.inlinePlayback.value)
        assertFalse(player.playing)
        viewModel.stopInlinePlayback()
    }

    @Test
    fun inlinePlayback_waveformFallsBackToPlaceholderWhenSourceFails() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("甲", 100L)))
        val throwing = FakeWaveformSource(error = IllegalStateException("io"))
        val failingModel = RecordingsViewModel(repo, player = FakePlayer(), waveformSource = throwing)
        failingModel.toggleInlinePlayback(repo.items[0])
        runCurrent()
        assertEquals(Waveform.placeholder("甲.m4a"), failingModel.inlinePlayback.value.waveform)
        assertTrue(failingModel.inlinePlayback.value.isPlaying)
        failingModel.stopInlinePlayback()

        val empty = FakeWaveformSource(result = emptyList())
        val emptyModel = RecordingsViewModel(repo, player = FakePlayer(), waveformSource = empty)
        emptyModel.toggleInlinePlayback(repo.items[0])
        runCurrent()
        assertEquals(Waveform.placeholder("甲.m4a"), emptyModel.inlinePlayback.value.waveform)
        emptyModel.stopInlinePlayback()
    }

    @Test
    fun seekInlinePlayback_movesPlayingPlaybackAndKeepsPlaying() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("甲", 100L)))
        val player = FakePlayer()
        val viewModel = RecordingsViewModel(repo, player = player)
        viewModel.toggleInlinePlayback(repo.items[0])
        runCurrent()

        viewModel.seekInlinePlayback(4_000L)

        val state = viewModel.inlinePlayback.value
        assertEquals(listOf(4_000L), player.seekCalls)
        assertEquals(4_000L, player.position)
        assertEquals(4_000L, state.positionMs)
        assertTrue(state.isPlaying)
        assertTrue(player.playing)
        assertFalse(state.completed)
        viewModel.stopInlinePlayback()
    }

    @Test
    fun seekInlinePlayback_clampsPositionToDurationAndZero() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("甲", 100L)))
        val player = FakePlayer()
        val viewModel = RecordingsViewModel(repo, player = player)
        viewModel.toggleInlinePlayback(repo.items[0])
        runCurrent()

        viewModel.seekInlinePlayback(-500L)
        assertEquals(0L, viewModel.inlinePlayback.value.positionMs)

        viewModel.seekInlinePlayback(99_999L)
        assertEquals(12_000L, viewModel.inlinePlayback.value.positionMs)
        assertEquals(listOf(0L, 12_000L), player.seekCalls)
        viewModel.stopInlinePlayback()
    }

    @Test
    fun seekInlinePlayback_clearsCompletedWithoutAutoRestart() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("甲", 100L)))
        val player = FakePlayer()
        val viewModel = RecordingsViewModel(repo, player = player)
        val target = repo.items[0]
        viewModel.toggleInlinePlayback(target)
        runCurrent()
        player.complete()
        assertTrue(viewModel.inlinePlayback.value.completed)

        viewModel.seekInlinePlayback(3_000L)

        val sought = viewModel.inlinePlayback.value
        assertFalse(sought.completed)
        assertFalse(sought.isPlaying)
        assertFalse(player.playing)
        assertEquals(3_000L, sought.positionMs)
        assertEquals(listOf(3_000L), player.seekCalls)

        viewModel.toggleInlinePlayback(target)
        assertTrue(viewModel.inlinePlayback.value.isPlaying)
        assertEquals(3_000L, viewModel.inlinePlayback.value.positionMs)
        assertEquals(listOf(3_000L), player.seekCalls, "resuming from a sought position must not seek back to zero")
        viewModel.stopInlinePlayback()
    }

    @Test
    fun seekInlinePlayback_whilePausedKeepsPaused() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("甲", 100L)))
        val player = FakePlayer()
        val viewModel = RecordingsViewModel(repo, player = player)
        val target = repo.items[0]
        viewModel.toggleInlinePlayback(target)
        runCurrent()
        viewModel.toggleInlinePlayback(target)
        assertFalse(viewModel.inlinePlayback.value.isPlaying)

        viewModel.seekInlinePlayback(2_000L)

        val state = viewModel.inlinePlayback.value
        assertFalse(state.isPlaying)
        assertFalse(player.playing)
        assertEquals(2_000L, state.positionMs)
        assertEquals(listOf(2_000L), player.seekCalls)
        viewModel.stopInlinePlayback()
    }

    @Test
    fun seekInlinePlayback_ignoredWithoutActiveFailedSessionOrPlayer() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("甲", 100L)))
        val player = FakePlayer()
        val idle = RecordingsViewModel(repo, player = player)
        idle.seekInlinePlayback(1_000L)
        assertEquals(InlinePlaybackState(), idle.inlinePlayback.value)
        assertTrue(player.seekCalls.isEmpty())

        val failingPlayer = FakePlayer().apply { loadError = IllegalStateException("bad file") }
        val failing = RecordingsViewModel(repo, player = failingPlayer)
        failing.toggleInlinePlayback(repo.items[0])
        failing.seekInlinePlayback(1_000L)
        assertTrue(failingPlayer.seekCalls.isEmpty())
        assertTrue(failing.inlinePlayback.value.loadFailed)
        failing.stopInlinePlayback()

        val headless = RecordingsViewModel(repo)
        headless.seekInlinePlayback(1_000L)
        assertEquals(InlinePlaybackState(), headless.inlinePlayback.value)
    }

    private fun pendingDraft(name: String, size: Long = 128L, modified: Long = 1_000L) = PendingRecording(
        tempFileName = "$name.m4a.part",
        targetFileName = "$name.m4a",
        title = name,
        sizeBytes = size,
        modifiedAtMillis = modified,
    )

    private fun trashed(title: String, deletedAt: Long, createdAt: Long = 100L) = TrashedRecording(
        fileName = "$title.m4a",
        title = title,
        durationMs = 12_000L,
        sizeBytes = 40_000L,
        deletedAtMillis = deletedAt,
        createdAtMillis = createdAt,
    )

    @Test
    fun refresh_loadsPendingDraftsNewestFirst() = runTest(dispatcher) {
        val repo = FakeRepository(emptyList())
        repo.pending += pendingDraft("旧", modified = 1_000L)
        repo.pending += pendingDraft("新", modified = 5_000L)
        val viewModel = RecordingsViewModel(repo)

        viewModel.refresh()
        advanceUntilIdle()

        assertEquals(listOf("新.m4a.part", "旧.m4a.part"), viewModel.pendingDrafts.value.map { it.tempFileName })
        assertTrue(viewModel.loaded.value)
    }

    @Test
    fun refresh_pendingFailureKeepsPreviousDraftsAndStillLoadsLibrary() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("甲", 100L)))
        repo.pending += pendingDraft("草稿")
        val viewModel = RecordingsViewModel(repo)
        viewModel.refresh()
        advanceUntilIdle()

        repo.pendingError = IllegalStateException("scan failed")
        repo.items += recording("乙", 200L)
        viewModel.refresh()
        advanceUntilIdle()

        assertEquals(listOf("草稿.m4a.part"), viewModel.pendingDrafts.value.map { it.tempFileName })
        assertEquals(setOf("甲", "乙"), viewModel.recordings.value.map { it.title }.toSet())
        assertTrue(viewModel.loaded.value)
    }

    @Test
    fun recoverPendingDrafts_restoresAllReloadsLibraryAndClearsPending() = runTest(dispatcher) {
        val repo = FakeRepository(emptyList())
        repo.pending += pendingDraft("草稿一", modified = 1_000L)
        repo.pending += pendingDraft("草稿二", modified = 2_000L)
        val viewModel = RecordingsViewModel(repo)
        viewModel.refresh()
        advanceUntilIdle()

        val restored = viewModel.recoverPendingDrafts()
        advanceUntilIdle()

        assertEquals(2, restored)
        assertTrue(viewModel.pendingDrafts.value.isEmpty())
        assertEquals(listOf("草稿一", "草稿二"), viewModel.recordings.value.map { it.title }.sorted())
        assertTrue(repo.pending.isEmpty())
        assertTrue(viewModel.loaded.value)
    }

    @Test
    fun recoverPendingDrafts_keepsFailedDraftsForRetry() = runTest(dispatcher) {
        val repo = FakeRepository(emptyList())
        repo.pending += pendingDraft("能恢复", modified = 1_000L)
        repo.pending += pendingDraft("会失败", modified = 2_000L)
        repo.rejectRecover += "会失败.m4a.part"
        val viewModel = RecordingsViewModel(repo)
        viewModel.refresh()
        advanceUntilIdle()

        val restored = viewModel.recoverPendingDrafts()
        advanceUntilIdle()

        assertEquals(1, restored)
        assertEquals(listOf("会失败.m4a.part"), viewModel.pendingDrafts.value.map { it.tempFileName })
        assertEquals(listOf("能恢复"), viewModel.recordings.value.map { it.title })
    }

    @Test
    fun recoverPendingDrafts_repositoryThrowIsCountedAsFailure() = runTest(dispatcher) {
        val repo = FakeRepository(emptyList())
        repo.pending += pendingDraft("草稿")
        val viewModel = RecordingsViewModel(repo)
        viewModel.refresh()
        advanceUntilIdle()
        repo.recoverError = IllegalStateException("rename failed")

        assertEquals(0, viewModel.recoverPendingDrafts())
        assertEquals(listOf("草稿.m4a.part"), viewModel.pendingDrafts.value.map { it.tempFileName })
    }

    @Test
    fun discardPendingDrafts_removesDraftsAndClearsPending() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("保留", 100L)))
        repo.pending += pendingDraft("草稿一", modified = 1_000L)
        repo.pending += pendingDraft("草稿二", modified = 2_000L)
        val viewModel = RecordingsViewModel(repo)
        viewModel.refresh()
        advanceUntilIdle()

        val discarded = viewModel.discardPendingDrafts()

        assertEquals(2, discarded)
        assertTrue(viewModel.pendingDrafts.value.isEmpty())
        assertEquals(listOf("草稿一.m4a.part", "草稿二.m4a.part"), repo.discardedDrafts.map { it.tempFileName }.sorted())
        assertEquals(listOf("保留"), viewModel.recordings.value.map { it.title })
    }

    @Test
    fun discardPendingDrafts_repositoryThrowKeepsDraftAndReturnsZero() = runTest(dispatcher) {
        val repo = FakeRepository(emptyList())
        repo.pending += pendingDraft("草稿")
        val viewModel = RecordingsViewModel(repo)
        viewModel.refresh()
        advanceUntilIdle()
        repo.discardError = IllegalStateException("locked")

        assertEquals(0, viewModel.discardPendingDrafts())
        assertEquals(1, viewModel.pendingDrafts.value.size)
    }

    @Test
    fun pendingDraftActions_emptyAreNoOps() = runTest(dispatcher) {
        val repo = FakeRepository(emptyList())
        val viewModel = RecordingsViewModel(repo)

        assertEquals(0, viewModel.recoverPendingDrafts())
        assertEquals(0, viewModel.discardPendingDrafts())
        assertTrue(repo.recoveredDrafts.isEmpty())
        assertTrue(repo.discardedDrafts.isEmpty())
        assertEquals(0, repo.loadCount)
    }

    @Test
    fun startSelection_withFileName_preSelectsAndStopsInlinePlayback() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("一", 100L), recording("二", 200L)))
        val player = FakePlayer()
        val viewModel = RecordingsViewModel(repo, player = player)
        viewModel.refresh()
        advanceUntilIdle()
        viewModel.toggleInlinePlayback(viewModel.recordings.value.first())
        runCurrent()
        assertTrue(viewModel.inlinePlayback.value.isPlaying)

        viewModel.startSelection("一.m4a")

        val selection = viewModel.selection.value
        assertTrue(selection.active)
        assertEquals(setOf("一.m4a"), selection.selected)
        assertEquals(1, selection.count)
        assertEquals(InlinePlaybackState(), viewModel.inlinePlayback.value)
    }

    @Test
    fun startSelection_withoutFileName_startsEmptyAndUnknownNameIsIgnored() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("一", 100L)))
        val viewModel = RecordingsViewModel(repo)
        viewModel.refresh()
        advanceUntilIdle()

        viewModel.startSelection()
        assertTrue(viewModel.selection.value.active)
        assertTrue(viewModel.selection.value.selected.isEmpty())

        viewModel.startSelection("不存在.m4a")
        assertTrue(viewModel.selection.value.active)
        assertTrue(viewModel.selection.value.selected.isEmpty())
    }

    @Test
    fun toggleSelection_addsAndRemovesOnlyWhileActive() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("一", 100L), recording("二", 200L)))
        val viewModel = RecordingsViewModel(repo)
        viewModel.refresh()
        advanceUntilIdle()

        viewModel.toggleSelection("一.m4a")
        assertFalse(viewModel.selection.value.active)

        viewModel.startSelection()
        viewModel.toggleSelection("一.m4a")
        assertEquals(setOf("一.m4a"), viewModel.selection.value.selected)
        viewModel.toggleSelection("二.m4a")
        assertEquals(setOf("一.m4a", "二.m4a"), viewModel.selection.value.selected)
        viewModel.toggleSelection("一.m4a")
        assertEquals(setOf("二.m4a"), viewModel.selection.value.selected)
        viewModel.toggleSelection("不存在.m4a")
        assertEquals(setOf("二.m4a"), viewModel.selection.value.selected)
    }

    @Test
    fun toggleSelectAll_respectsSearchFilterAndClearsVisible() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("会议一", 100L), recording("会议二", 200L), recording("备忘", 300L)))
        val viewModel = RecordingsViewModel(repo)
        viewModel.refresh()
        advanceUntilIdle()
        viewModel.setQuery("会议")
        viewModel.startSelection()

        viewModel.toggleSelectAll()
        assertEquals(setOf("会议一.m4a", "会议二.m4a"), viewModel.selection.value.selected)

        viewModel.toggleSelectAll()
        assertTrue(viewModel.selection.value.selected.isEmpty())

        viewModel.setQuery("")
        viewModel.toggleSelectAll()
        assertEquals(setOf("会议一.m4a", "会议二.m4a", "备忘.m4a"), viewModel.selection.value.selected)
    }

    @Test
    fun toggleSelectAll_ignoredWhenSelectionInactive() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("一", 100L)))
        val viewModel = RecordingsViewModel(repo)
        viewModel.refresh()
        advanceUntilIdle()

        viewModel.toggleSelectAll()

        assertTrue(viewModel.selection.value.selected.isEmpty())
    }

    @Test
    fun deleteSelected_deletesOnlySelectedRefreshesAndExitsSelection() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("一", 100L), recording("二", 200L), recording("三", 300L)))
        val viewModel = RecordingsViewModel(repo)
        viewModel.refresh()
        advanceUntilIdle()
        viewModel.startSelection("一.m4a")
        viewModel.toggleSelection("三.m4a")

        val deleted = viewModel.deleteSelected()
        advanceUntilIdle()

        assertEquals(2, deleted)
        assertEquals(listOf("二"), viewModel.recordings.value.map { it.title })
        assertEquals(LibrarySelectionState(), viewModel.selection.value)
        assertEquals(listOf("二.m4a"), repo.items.map { it.fileName })
    }

    @Test
    fun deleteSelected_countsFailuresInsteadOfCrashing() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("一", 100L), recording("二", 200L), recording("三", 300L)))
        repo.rejectDelete += "二.m4a"
        val viewModel = RecordingsViewModel(repo)
        viewModel.refresh()
        advanceUntilIdle()
        viewModel.startSelection()
        viewModel.toggleSelectAll()

        val deleted = viewModel.deleteSelected()
        advanceUntilIdle()

        assertEquals(2, deleted)
        assertEquals(LibrarySelectionState(), viewModel.selection.value)
        assertEquals(listOf("二.m4a"), repo.items.map { it.fileName })
    }

    @Test
    fun deleteSelected_repositoryErrorCountsAsFailure() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("一", 100L)))
        val viewModel = RecordingsViewModel(repo)
        viewModel.refresh()
        advanceUntilIdle()
        viewModel.startSelection("一.m4a")
        repo.deleteError = IllegalStateException("io")

        val deleted = viewModel.deleteSelected()
        advanceUntilIdle()

        assertEquals(0, deleted)
        assertEquals(listOf("一"), viewModel.recordings.value.map { it.title })
        assertEquals(LibrarySelectionState(), viewModel.selection.value)
    }

    @Test
    fun deleteSelected_emptySelectionJustExits() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("一", 100L)))
        val viewModel = RecordingsViewModel(repo)
        viewModel.refresh()
        advanceUntilIdle()
        viewModel.startSelection()

        val deleted = viewModel.deleteSelected()
        advanceUntilIdle()

        assertEquals(0, deleted)
        assertEquals(listOf("一"), viewModel.recordings.value.map { it.title })
        assertEquals(LibrarySelectionState(), viewModel.selection.value)
    }

    @Test
    fun selection_isPrunedWhenFilesDisappearAndClearedOnRename() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("一", 100L), recording("二", 200L)))
        val viewModel = RecordingsViewModel(repo)
        viewModel.refresh()
        advanceUntilIdle()
        viewModel.startSelection("一.m4a")
        viewModel.toggleSelection("二.m4a")

        assertIs<RenameResult.Success>(viewModel.rename("一.m4a", "新名"))
        advanceUntilIdle()
        assertEquals(setOf("二.m4a"), viewModel.selection.value.selected)

        repo.items.removeAll { it.fileName == "二.m4a" }
        viewModel.refresh()
        advanceUntilIdle()
        assertTrue(viewModel.selection.value.selected.isEmpty())

        viewModel.exitSelection()
        assertEquals(LibrarySelectionState(), viewModel.selection.value)
    }

    private class FakeSortStore(var initial: RecordingSort = RecordingSort.NEWEST) : RecordingSortStore {
        var saved: RecordingSort? = null

        override fun load(): RecordingSort = initial

        override fun save(sort: RecordingSort) {
            saved = sort
        }
    }

    @Test
    fun setSort_reordersVisibleListAndPersistsChoice() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("乙", 200L), recording("甲", 100L)))
        val store = FakeSortStore()
        val viewModel = RecordingsViewModel(repo, sortStore = store)
        viewModel.refresh()
        advanceUntilIdle()
        assertEquals(RecordingSort.NEWEST, viewModel.sort.value)
        assertEquals(listOf("乙", "甲"), viewModel.recordings.value.map { it.title })

        viewModel.setSort(RecordingSort.OLDEST)
        advanceUntilIdle()

        assertEquals(RecordingSort.OLDEST, viewModel.sort.value)
        assertEquals(listOf("甲", "乙"), viewModel.recordings.value.map { it.title })
        assertEquals(RecordingSort.OLDEST, store.saved)
    }

    @Test
    fun sort_restoresPersistedChoiceOnInit() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("B", 200L), recording("A", 100L)))
        val viewModel = RecordingsViewModel(repo, sortStore = FakeSortStore(RecordingSort.TITLE))
        viewModel.refresh()
        advanceUntilIdle()

        assertEquals(RecordingSort.TITLE, viewModel.sort.value)
        assertEquals(listOf("A", "B"), viewModel.recordings.value.map { it.title })
    }

    @Test
    fun setSort_sameChoiceDoesNotRewriteStore() = runTest(dispatcher) {
        val store = FakeSortStore()
        val viewModel = RecordingsViewModel(FakeRepository(emptyList()), sortStore = store)
        viewModel.setSort(RecordingSort.NEWEST)
        assertNull(store.saved)
        viewModel.setSort(RecordingSort.SIZE)
        viewModel.setSort(RecordingSort.SIZE)
        assertEquals(RecordingSort.SIZE, store.saved)
    }

    @Test
    fun sort_appliesTogetherWithSearchAndSurvivesRefresh() = runTest(dispatcher) {
        val repo = FakeRepository(
            listOf(
                recording("会议 A", 300L).copy(durationMs = 5_000L),
                recording("会议 B", 100L).copy(durationMs = 9_000L),
                recording("备忘", 200L).copy(durationMs = 20_000L),
            ),
        )
        val viewModel = RecordingsViewModel(repo, sortStore = FakeSortStore())
        viewModel.refresh()
        advanceUntilIdle()
        viewModel.setQuery("会议")
        viewModel.setSort(RecordingSort.DURATION)
        advanceUntilIdle()

        assertEquals(listOf("会议 B", "会议 A"), viewModel.recordings.value.map { it.title })

        viewModel.refresh()
        advanceUntilIdle()
        assertEquals(RecordingSort.DURATION, viewModel.sort.value)
        assertEquals(listOf("会议 B", "会议 A"), viewModel.recordings.value.map { it.title })
    }

    private class FakeFavoriteStore(var initial: Set<String> = emptySet()) : FavoriteStore {
        var saved: Set<String>? = null
        var saveError: Throwable? = null
        var loadError: Throwable? = null

        override fun load(): Set<String> {
            loadError?.let { throw it }
            return initial
        }

        override fun save(fileNames: Set<String>) {
            saveError?.let { throw it }
            saved = fileNames
        }
    }

    @Test
    fun toggleFavorite_marksUnmarksAndPersists() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("甲", 100L), recording("乙", 200L)))
        val store = FakeFavoriteStore()
        val viewModel = RecordingsViewModel(repo, favoriteStore = store)
        viewModel.refresh()
        advanceUntilIdle()

        viewModel.toggleFavorite("甲.m4a")
        assertEquals(setOf("甲.m4a"), viewModel.favorites.value)
        assertEquals(setOf("甲.m4a"), store.saved)

        viewModel.toggleFavorite("乙.m4a")
        assertEquals(setOf("甲.m4a", "乙.m4a"), viewModel.favorites.value)

        viewModel.toggleFavorite("甲.m4a")
        assertEquals(setOf("乙.m4a"), viewModel.favorites.value)
        assertEquals(setOf("乙.m4a"), store.saved)
    }

    @Test
    fun toggleFavorite_ignoresUnknownFileNameAndSurvivesStoreFailure() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("甲", 100L)))
        val store = FakeFavoriteStore(initial = setOf("甲.m4a"))
        val viewModel = RecordingsViewModel(repo, favoriteStore = store)
        viewModel.refresh()
        advanceUntilIdle()

        viewModel.toggleFavorite("不存在.m4a")
        assertEquals(setOf("甲.m4a"), viewModel.favorites.value)
        assertNull(store.saved)

        store.saveError = IllegalStateException("disk full")
        viewModel.toggleFavorite("甲.m4a")
        assertTrue(viewModel.favorites.value.isEmpty())
    }

    @Test
    fun favorites_restorePersistedChoiceAndPruneMissingFilesOnRefresh() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("甲", 100L), recording("乙", 200L)))
        val store = FakeFavoriteStore(initial = setOf("甲.m4a", "已删除.m4a"))
        val viewModel = RecordingsViewModel(repo, favoriteStore = store)
        assertEquals(setOf("甲.m4a", "已删除.m4a"), viewModel.favorites.value)

        viewModel.refresh()
        advanceUntilIdle()
        assertEquals(setOf("甲.m4a"), viewModel.favorites.value)
        assertEquals(setOf("甲.m4a"), store.saved)
    }

    @Test
    fun favoriteStoreLoadFailureStartsEmpty() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("甲", 100L)))
        val store = FakeFavoriteStore().apply { loadError = IllegalStateException("broken") }
        val viewModel = RecordingsViewModel(repo, favoriteStore = store)
        assertTrue(viewModel.favorites.value.isEmpty())
        viewModel.refresh()
        advanceUntilIdle()
        assertEquals(listOf("甲"), viewModel.recordings.value.map { it.title })
    }

    @Test
    fun favoriteFilter_showsOnlyStarredAndCombinesWithSearchAndSort() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("甲", 100L), recording("乙", 200L), recording("丙", 300L)))
        val viewModel = RecordingsViewModel(repo, favoriteStore = FakeFavoriteStore())
        viewModel.refresh()
        advanceUntilIdle()

        viewModel.toggleFavorite("甲.m4a")
        viewModel.toggleFavorite("丙.m4a")
        viewModel.setFilter(LibraryFilter.FAVORITES)
        advanceUntilIdle()
        assertEquals(listOf("丙", "甲"), viewModel.recordings.value.map { it.title })
        assertEquals(LibraryFilter.FAVORITES, viewModel.filter.value)

        viewModel.setQuery("丙")
        advanceUntilIdle()
        assertEquals(listOf("丙"), viewModel.recordings.value.map { it.title })

        viewModel.setQuery("")
        viewModel.setSort(RecordingSort.OLDEST)
        advanceUntilIdle()
        assertEquals(listOf("甲", "丙"), viewModel.recordings.value.map { it.title })

        viewModel.setFilter(LibraryFilter.ALL)
        advanceUntilIdle()
        assertEquals(listOf("甲", "乙", "丙"), viewModel.recordings.value.map { it.title })
    }

    @Test
    fun rename_remapsFavoriteAndDeleteRemovesIt() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("甲", 100L), recording("乙", 200L)))
        val store = FakeFavoriteStore()
        val viewModel = RecordingsViewModel(repo, favoriteStore = store)
        viewModel.refresh()
        advanceUntilIdle()
        viewModel.toggleFavorite("甲.m4a")
        viewModel.toggleFavorite("乙.m4a")

        viewModel.rename("甲.m4a", "丙")
        advanceUntilIdle()
        assertEquals(setOf("丙.m4a", "乙.m4a"), viewModel.favorites.value)
        assertEquals(setOf("丙.m4a", "乙.m4a"), store.saved)

        assertTrue(viewModel.delete("乙.m4a"))
        advanceUntilIdle()
        assertEquals(setOf("丙.m4a"), viewModel.favorites.value)
        assertEquals(setOf("丙.m4a"), store.saved)
    }

    @Test
    fun deleteSelected_removesFavoritesOfDeletedItems() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("甲", 100L), recording("乙", 200L)))
        val store = FakeFavoriteStore()
        val viewModel = RecordingsViewModel(repo, favoriteStore = store)
        viewModel.refresh()
        advanceUntilIdle()
        viewModel.toggleFavorite("甲.m4a")
        viewModel.toggleFavorite("乙.m4a")
        viewModel.startSelection("甲.m4a")

        assertEquals(1, viewModel.deleteSelected())
        advanceUntilIdle()
        assertEquals(setOf("乙.m4a"), viewModel.favorites.value)
        assertEquals(setOf("乙.m4a"), store.saved)
    }

    @Test
    fun toggleSelectAll_respectsFavoriteFilter() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("甲", 100L), recording("乙", 200L)))
        val viewModel = RecordingsViewModel(repo, favoriteStore = FakeFavoriteStore())
        viewModel.refresh()
        advanceUntilIdle()
        viewModel.toggleFavorite("乙.m4a")
        viewModel.setFilter(LibraryFilter.FAVORITES)
        viewModel.startSelection()

        viewModel.toggleSelectAll()
        assertEquals(setOf("乙.m4a"), viewModel.selection.value.selected)
    }

    @Test
    fun refresh_loadsTrashAndPurgesExpiredEntries() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("甲", 100L)))
        val now = System.currentTimeMillis()
        repo.trash += trashed("过期", deletedAt = now - RecordingRepository.TRASH_RETENTION_MILLIS - 10_000L)
        repo.trash += trashed("保留", deletedAt = now)
        val viewModel = RecordingsViewModel(repo)

        viewModel.refresh()
        advanceUntilIdle()

        assertEquals(listOf("保留"), viewModel.trash.value.map { it.title })
        assertEquals(1, repo.purgeNowCalls.size)
        assertTrue(repo.purgeNowCalls.single() >= now)
        assertTrue(viewModel.loaded.value)
    }

    @Test
    fun delete_movesRecordingIntoTrash() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("甲", 100L)))
        val viewModel = RecordingsViewModel(repo)
        viewModel.refresh()
        advanceUntilIdle()

        assertTrue(viewModel.delete("甲.m4a"))
        advanceUntilIdle()

        assertTrue(viewModel.recordings.value.isEmpty())
        assertEquals(listOf("甲"), viewModel.trash.value.map { it.title })
        assertEquals(100L, viewModel.trash.value.single().createdAtMillis)
    }

    @Test
    fun deleteSelected_movesSelectedItemsIntoTrash() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("甲", 100L), recording("乙", 200L), recording("丙", 300L)))
        val viewModel = RecordingsViewModel(repo)
        viewModel.refresh()
        advanceUntilIdle()
        viewModel.startSelection("甲.m4a")
        viewModel.toggleSelection("丙.m4a")

        assertEquals(2, viewModel.deleteSelected())
        advanceUntilIdle()

        assertEquals(listOf("乙"), viewModel.recordings.value.map { it.title })
        assertEquals(setOf("甲", "丙"), viewModel.trash.value.map { it.title }.toSet())
    }

    @Test
    fun restoreFromTrash_returnsRecordingToLibraryAndRefreshesTrash() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("乙", 200L)))
        repo.trash += trashed("会议", deletedAt = System.currentTimeMillis(), createdAt = 1_000L)
        val viewModel = RecordingsViewModel(repo)
        viewModel.refresh()
        advanceUntilIdle()
        assertEquals(listOf("会议"), viewModel.trash.value.map { it.title })

        assertTrue(viewModel.restoreFromTrash("会议.m4a"))
        advanceUntilIdle()

        assertTrue(viewModel.trash.value.isEmpty())
        assertEquals(setOf("乙", "会议"), viewModel.recordings.value.map { it.title }.toSet())
        assertEquals(1_000L, repo.items.first { it.title == "会议" }.createdAtMillis)
    }

    @Test
    fun restoreFromTrash_failureKeepsTrashAndReturnsFalse() = runTest(dispatcher) {
        val repo = FakeRepository(emptyList())
        repo.trash += trashed("会议", deletedAt = System.currentTimeMillis())
        val viewModel = RecordingsViewModel(repo)
        viewModel.refresh()
        advanceUntilIdle()

        assertFalse(viewModel.restoreFromTrash("不存在.m4a"))
        repo.restoreError = IllegalStateException("rename failed")
        assertFalse(viewModel.restoreFromTrash("会议.m4a"))
        assertEquals(listOf("会议"), viewModel.trash.value.map { it.title })
    }

    @Test
    fun deleteFromTrash_removesOnlyRequestedEntry() = runTest(dispatcher) {
        val repo = FakeRepository(emptyList())
        val now = System.currentTimeMillis()
        repo.trash += trashed("一", deletedAt = now)
        repo.trash += trashed("二", deletedAt = now + 1)
        val viewModel = RecordingsViewModel(repo)
        viewModel.refresh()
        advanceUntilIdle()

        assertTrue(viewModel.deleteFromTrash("一.m4a"))
        assertEquals(listOf("二"), viewModel.trash.value.map { it.title })
        assertFalse(viewModel.deleteFromTrash("不存在.m4a"))
        repo.deleteFromTrashError = IllegalStateException("io")
        assertFalse(viewModel.deleteFromTrash("二.m4a"))
        assertEquals(listOf("二"), viewModel.trash.value.map { it.title })
    }

    @Test
    fun emptyTrash_returnsRemovedCountAndClearsTrash() = runTest(dispatcher) {
        val repo = FakeRepository(emptyList())
        val now = System.currentTimeMillis()
        repo.trash += trashed("一", deletedAt = now)
        repo.trash += trashed("二", deletedAt = now + 1)
        val viewModel = RecordingsViewModel(repo)
        viewModel.refresh()
        advanceUntilIdle()

        assertEquals(2, viewModel.emptyTrash())
        assertTrue(viewModel.trash.value.isEmpty())
        assertEquals(0, viewModel.emptyTrash())

        repo.trash += trashed("三", deletedAt = now)
        viewModel.refresh()
        advanceUntilIdle()
        repo.emptyTrashError = IllegalStateException("io")
        assertEquals(0, viewModel.emptyTrash())
        assertEquals(listOf("三"), viewModel.trash.value.map { it.title })
    }

    @Test
    fun trash_repositoryFailuresKeepPreviousListAndLibraryStillLoads() = runTest(dispatcher) {
        val repo = FakeRepository(listOf(recording("甲", 100L)))
        repo.trash += trashed("保留", deletedAt = System.currentTimeMillis())
        val viewModel = RecordingsViewModel(repo)
        viewModel.refresh()
        advanceUntilIdle()
        assertEquals(listOf("保留"), viewModel.trash.value.map { it.title })

        repo.loadTrashError = IllegalStateException("scan failed")
        repo.items += recording("乙", 200L)
        viewModel.refresh()
        advanceUntilIdle()
        assertEquals(listOf("保留"), viewModel.trash.value.map { it.title })
        assertEquals(setOf("甲", "乙"), viewModel.recordings.value.map { it.title }.toSet())
        assertTrue(viewModel.loaded.value)

        repo.loadTrashError = null
        repo.purgeError = IllegalStateException("purge failed")
        viewModel.refresh()
        advanceUntilIdle()
        assertEquals(listOf("保留"), viewModel.trash.value.map { it.title })
    }
}
