package com.zenkit.recorder.files

import com.zenkit.recorder.domain.recording.NameError
import com.zenkit.recorder.domain.recording.Recording
import com.zenkit.recorder.domain.recording.RecordingDraft
import com.zenkit.recorder.domain.recording.RecordingRepository
import com.zenkit.recorder.domain.recording.RenameResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import java.io.InputStream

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
        var loadError: Throwable? = null
        var renameError: Throwable? = null
        var deleteError: Throwable? = null

        override suspend fun loadAll(): List<Recording> {
            loadCount++
            loadError?.let { throw it }
            return items.toList()
        }

        override fun createDraft(timestampMillis: Long): RecordingDraft = error("not used")

        override suspend fun rename(fileName: String, newTitle: String): RenameResult {
            renameError?.let { throw it }
            return renameHandler(fileName, newTitle)
        }

        override suspend fun delete(fileName: String): Boolean {
            deleteError?.let { throw it }
            deleteResult?.let { return it }
            return items.removeAll { it.fileName == fileName }
        }

        override suspend fun importAudio(displayName: String?, open: () -> InputStream, timestampMillis: Long): Recording? =
            error("not used")
    }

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
}
