package com.zenkit.recorder.data

import com.zenkit.recorder.domain.recording.NameError
import com.zenkit.recorder.domain.recording.NameValidation
import com.zenkit.recorder.domain.recording.RecordingNaming
import com.zenkit.recorder.domain.recording.RenameResult
import kotlinx.coroutines.test.runTest
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class FileRecordingStoreTest {

    private lateinit var dir: File

    @BeforeTest
    fun setUp() {
        dir = Files.createTempDirectory("recorder-store-test").toFile()
    }

    @AfterTest
    fun tearDown() {
        dir.deleteRecursively()
    }

    private fun writeRecording(name: String, bytes: Int = 16, modified: Long = 1_000L): File =
        File(dir, name).apply {
            writeBytes(ByteArray(bytes) { 1 })
            setLastModified(modified)
        }

    private fun store(probe: (File) -> Long = { 2_500L }) = FileRecordingStore(dir, durationProbe = probe)

    @Test
    fun loadAll_missingDirectory_returnsEmpty() = runTest {
        val missing = File(dir, "nope")
        assertTrue(FileRecordingStore(missing).loadAll().isEmpty())
    }

    @Test
    fun loadAll_mapsMetadataAndSortsNewestFirst() = runTest {
        writeRecording("旧录音.m4a", bytes = 10, modified = 1_000L)
        writeRecording("新录音.m4a", bytes = 20, modified = 3_000L)
        writeRecording("中间.m4a", bytes = 30, modified = 2_000L)

        val recordings = store { 4_200L }.loadAll()

        assertEquals(listOf("新录音", "中间", "旧录音"), recordings.map { it.title })
        val newest = recordings.first()
        assertEquals("新录音.m4a", newest.fileName)
        assertEquals(4_200L, newest.durationMs)
        assertEquals(20L, newest.sizeBytes)
        assertEquals(3_000L, newest.createdAtMillis)
        assertEquals(File(dir, "新录音.m4a").absolutePath, newest.filePath)
    }

    @Test
    fun loadAll_ignoresTempZeroByteAndForeignFiles() = runTest {
        writeRecording("有效.m4a", modified = 1_000L)
        writeRecording("空的.m4a", bytes = 0, modified = 2_000L)
        writeRecording("进行中.m4a.part", bytes = 32, modified = 3_000L)
        File(dir, "说明.txt").writeText("hello")

        assertEquals(listOf("有效"), store().loadAll().map { it.title })
    }

    @Test
    fun loadAll_probeFailureOrNegativeFallsBackToZero() = runTest {
        writeRecording("a.m4a", modified = 2_000L)
        writeRecording("b.m4a", modified = 1_000L)

        val failing = FileRecordingStore(dir) { throw IllegalStateException("broken") }.loadAll()
        assertEquals(2, failing.size)
        assertTrue(failing.all { it.durationMs == 0L })

        val negative = FileRecordingStore(dir) { -50L }.loadAll()
        assertTrue(negative.all { it.durationMs == 0L })
    }

    @Test
    fun createDraft_usesDefaultTitleAndPartTempFile() = runTest {
        val timestamp = 1_700_000_000_000L
        val expectedTitle = RecordingNaming.defaultTitle(timestamp)
        val draft = store().createDraft(timestamp)

        assertEquals(expectedTitle, draft.title)
        assertEquals("$expectedTitle.m4a", draft.fileName)
        assertEquals(File(dir, "$expectedTitle.m4a").absolutePath, draft.filePath)
        assertEquals("${draft.filePath}.part", draft.tempFilePath)
        assertTrue(File(draft.filePath).parentFile?.isDirectory == true)
    }

    @Test
    fun createDraft_deduplicatesExistingTitles() = runTest {
        val timestamp = 1_700_000_000_000L
        val base = RecordingNaming.defaultTitle(timestamp)
        writeRecording("$base.m4a", modified = 1_000L)
        writeRecording("$base (2).m4a", modified = 1_100L)

        val draft = store().createDraft(timestamp)
        assertEquals("$base (3)", draft.title)
        assertEquals("$base (3).m4a", draft.fileName)
    }

    @Test
    fun createDraft_usesCustomTitlePrefix() = runTest {
        val timestamp = 1_700_000_000_000L
        val expected = RecordingNaming.defaultTitle(timestamp, prefix = "Recording")
        val draft = FileRecordingStore(dir, titlePrefix = "Recording", durationProbe = { 0L }).createDraft(timestamp)

        assertEquals(expected, draft.title)
        assertEquals("$expected.m4a", draft.fileName)
        assertTrue(File(draft.filePath).parentFile?.isDirectory == true)
    }

    @Test
    fun createDraft_createsDirectoryOnDemand() = runTest {
        val nested = File(dir, "a/b")
        val draft = FileRecordingStore(nested).createDraft(1_700_000_000_000L)
        assertTrue(nested.isDirectory)
        assertEquals(nested.absolutePath, File(draft.filePath).parentFile?.absolutePath)
    }

    @Test
    fun rename_successMovesFileAndKeepsContent() = runTest {
        val source = writeRecording("录音_旧.m4a", bytes = 12, modified = 5_000L)
        val result = store { 9_000L }.rename("录音_旧.m4a", "  新名字  ")

        val success = assertIs<RenameResult.Success>(result)
        assertEquals("新名字", success.recording.title)
        assertEquals("新名字.m4a", success.recording.fileName)
        assertEquals(12L, success.recording.sizeBytes)
        assertEquals(9_000L, success.recording.durationMs)
        assertFalse(source.exists())
        assertTrue(File(dir, "新名字.m4a").isFile)
        assertEquals("新名字.m4a", store().loadAll().single().fileName)
    }

    @Test
    fun rename_sameTitleIsSuccessNoOp() = runTest {
        writeRecording("同一个.m4a", modified = 1_000L)
        val result = store().rename("同一个.m4a", " 同一个 ")
        val success = assertIs<RenameResult.Success>(result)
        assertEquals("同一个", success.recording.title)
        assertEquals(listOf("同一个.m4a"), dir.list()!!.toList())
    }

    @Test
    fun rename_validationErrors() = runTest {
        writeRecording("目标.m4a", modified = 2_000L)
        writeRecording("来源.m4a", modified = 1_000L)
        val store = store()

        assertInvalid(NameError.BLANK, store.rename("来源.m4a", "   "))
        assertInvalid(NameError.TOO_LONG, store.rename("来源.m4a", "长".repeat(61)))
        assertInvalid(NameError.ILLEGAL_CHARACTER, store.rename("来源.m4a", "a/b"))
        assertInvalid(NameError.DUPLICATE, store.rename("来源.m4a", "目标"))
        assertTrue(File(dir, "来源.m4a").isFile, "source must stay untouched after failed rename")
    }

    @Test
    fun rename_notFoundWhenMissingOrTemp() = runTest {
        writeRecording("进行中.m4a.part", bytes = 8)
        assertEquals(RenameResult.NotFound, store().rename("不存在.m4a", "新名字"))
        assertEquals(RenameResult.NotFound, store().rename("进行中.m4a.part", "新名字"))
    }

    @Test
    fun delete_removesExistingAndReportsMissing() = runTest {
        writeRecording("删我.m4a", modified = 1_000L)
        writeRecording("留着.m4a", modified = 2_000L)
        val store = store()

        assertTrue(store.delete("删我.m4a"))
        assertFalse(File(dir, "删我.m4a").exists())
        assertFalse(store.delete("删我.m4a"))
        assertFalse(store.delete("进行中.m4a.part"))
        assertEquals(listOf("留着.m4a"), dir.list()!!.toList())
    }

    @Test
    fun loadAll_durationProbeIsOnlyCalledForRealRecordings() = runTest {
        writeRecording("一.m4a", modified = 1_000L)
        writeRecording("二.m4a", modified = 2_000L)
        writeRecording("空.m4a", bytes = 0, modified = 3_000L)
        val probed = mutableListOf<String>()
        val recordings = FileRecordingStore(dir) { file ->
            probed += file.name
            100L
        }.loadAll()

        assertEquals(listOf("二", "一"), recordings.map { it.title })
        assertContentEquals(listOf("二.m4a", "一.m4a"), probed.sortedDescending(), "probe should skip empty files")
    }

    private fun assertInvalid(expected: NameError, result: RenameResult) {
        val invalid = assertIs<RenameResult.Invalid>(result, "expected Invalid($expected) but was $result")
        val validation = NameValidation.Invalid(expected)
        assertEquals(validation, NameValidation.Invalid(invalid.error))
    }
}
