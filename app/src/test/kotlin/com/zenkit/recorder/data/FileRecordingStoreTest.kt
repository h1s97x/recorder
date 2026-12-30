package com.zenkit.recorder.data

import com.zenkit.recorder.domain.recording.AudioTrimmer
import com.zenkit.recorder.domain.recording.NameError
import com.zenkit.recorder.domain.recording.NameValidation
import com.zenkit.recorder.domain.recording.PendingRecording
import com.zenkit.recorder.domain.recording.RecordingNaming
import com.zenkit.recorder.domain.recording.RecordingRepository
import com.zenkit.recorder.domain.recording.RenameResult
import com.zenkit.recorder.domain.recording.TrimError
import com.zenkit.recorder.domain.recording.TrimResult
import com.zenkit.recorder.domain.recording.WavFormat
import com.zenkit.recorder.domain.recording.Waveform
import kotlinx.coroutines.test.runTest
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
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

        val failing = FileRecordingStore(dir, durationProbe = { throw IllegalStateException("broken") }).loadAll()
        assertEquals(2, failing.size)
        assertTrue(failing.all { it.durationMs == 0L })

        val negative = FileRecordingStore(dir, durationProbe = { -50L }).loadAll()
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
    fun createDraft_withExtension_usesThatExtensionForTargetAndPart() = runTest {
        val timestamp = 1_700_000_000_000L
        val base = RecordingNaming.defaultTitle(timestamp)
        writeRecording("$base.m4a", modified = 1_000L)

        val draft = store().createDraft(timestamp, ".wav")

        assertEquals("$base (2)", draft.title)
        assertEquals("$base (2).wav", draft.fileName)
        assertEquals(File(dir, "$base (2).wav").absolutePath, draft.filePath)
        assertEquals("$base (2).wav.part", File(draft.tempFilePath).name)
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
        assertEquals(listOf("留着.m4a"), dir.list()!!.filterNot { it == FileRecordingStore.TRASH_DIR_NAME })
        assertTrue(File(dir, FileRecordingStore.TRASH_DIR_NAME).isDirectory, "deleted audio is moved to the trash folder")
    }

    @Test
    fun loadAll_durationProbeIsOnlyCalledForRealRecordings() = runTest {
        writeRecording("一.m4a", modified = 1_000L)
        writeRecording("二.m4a", modified = 2_000L)
        writeRecording("空.m4a", bytes = 0, modified = 3_000L)
        val probed = mutableListOf<String>()
        val recordings = FileRecordingStore(dir, durationProbe = { file ->
            probed += file.name
            100L
        }).loadAll()

        assertEquals(listOf("二", "一"), recordings.map { it.title })
        assertContentEquals(listOf("二.m4a", "一.m4a"), probed.sortedDescending(), "probe should skip empty files")
    }

    @Test
    fun importAudio_copiesBytesWithSourceNameAndExtension() = runTest {
        val payload = byteArrayOf(1, 2, 3, 4, 5)
        val result = store().importAudio("会议录音.mp3", { ByteArrayInputStream(payload) }, 5_000L)

        val imported = assertNotNull(result)
        assertEquals("会议录音", imported.title)
        assertEquals("会议录音.mp3", imported.fileName)
        assertEquals(5L, imported.sizeBytes)
        assertContentEquals(payload, File(dir, "会议录音.mp3").readBytes())
        assertTrue(dir.list()!!.none { it.endsWith(FileRecordingStore.TEMP_SUFFIX) })
        assertEquals(listOf("会议录音.mp3"), store().loadAll().map { it.fileName })
    }

    @Test
    fun importAudio_deduplicatesTitlesAcrossExtensions() = runTest {
        writeRecording("会议.m4a", modified = 1_000L)

        val result = store().importAudio("会议.mp3", { ByteArrayInputStream(byteArrayOf(7)) }, 5_000L)

        val imported = assertNotNull(result)
        assertEquals("会议 (2)", imported.title)
        assertEquals("会议 (2).mp3", imported.fileName)
        assertTrue(File(dir, "会议.m4a").isFile)
    }

    @Test
    fun importAudio_fallsBackToLocalizedImportPrefix() = runTest {
        val ts = 1_700_000_000_000L
        val expected = RecordingNaming.defaultTitle(ts, prefix = "Imported")

        val result = FileRecordingStore(dir, importPrefix = "Imported")
            .importAudio(null, { ByteArrayInputStream(byteArrayOf(1)) }, ts)

        val imported = assertNotNull(result)
        assertEquals(expected, imported.title)
        assertEquals("$expected.m4a", imported.fileName)
    }

    @Test
    fun importAudio_failuresLeaveNoFilesBehind() = runTest {
        val store = store()
        assertNull(store.importAudio("空.mp3", { ByteArrayInputStream(ByteArray(0)) }, 1_000L))
        assertNull(store.importAudio("坏.mp3", { throw IOException("cannot open") }, 1_000L))
        val halfRead = object : InputStream() {
            private var served = 0
            override fun read(): Int = if (served++ == 0) 1 else throw IOException("broken mid-stream")
        }
        assertNull(store.importAudio("半截.wav", { halfRead }, 1_000L))
        assertTrue(dir.list()!!.isEmpty(), "no partial or target files should remain: ${dir.list()?.toList()}")
    }

    @Test
    fun loadAll_includesImportedExtensionsAndSkipsForeignFiles() = runTest {
        writeRecording("语音.mp3", modified = 2_000L)
        writeRecording("无损.flac", modified = 1_000L)
        writeRecording("备忘.txt", modified = 3_000L)

        assertEquals(listOf("语音", "无损"), store().loadAll().map { it.title })
    }

    @Test
    fun rename_preservesImportedExtension() = runTest {
        writeRecording("播客.mp3", modified = 1_000L)

        val result = store().rename("播客.mp3", "新播客")

        val success = assertIs<RenameResult.Success>(result)
        assertEquals("新播客", success.recording.title)
        assertEquals("新播客.mp3", success.recording.fileName)
        assertTrue(File(dir, "新播客.mp3").isFile)
        assertFalse(File(dir, "新播客.m4a").exists())
    }

    @Test
    fun delete_ignoresForeignTempAndTraversalNames() = runTest {
        writeRecording("可以删.m4a", modified = 1_000L)
        File(dir, "说明.txt").writeText("keep me")
        writeRecording("进行中.m4a.part", bytes = 8)
        val outside = File(dir.parentFile, "recorder-outside-${dir.name}.m4a").apply { writeBytes(byteArrayOf(1)) }
        try {
            val store = store()
            assertFalse(store.delete("说明.txt"))
            assertFalse(store.delete("进行中.m4a.part"))
            assertFalse(store.delete("../${outside.name}"))
            assertFalse(store.delete(outside.name))
            assertFalse(store.delete(""))
            assertTrue(File(dir, "说明.txt").isFile)
            assertTrue(File(dir, "进行中.m4a.part").isFile)
            assertTrue(outside.isFile, "file outside the library directory must never be deleted")
            assertTrue(store.delete("可以删.m4a"))
            assertFalse(File(dir, "可以删.m4a").exists())
        } finally {
            outside.delete()
        }
    }

    @Test
    fun rename_ignoresForeignFiles() = runTest {
        File(dir, "说明.txt").writeText("hello")
        assertEquals(RenameResult.NotFound, store().rename("说明.txt", "新名字"))
        assertTrue(File(dir, "说明.txt").isFile)
    }

    @Test
    fun importAudio_normalizesUppercaseExtensionAndIncrementsDedupe() = runTest {
        writeRecording("备忘.m4a", modified = 1_000L)
        val store = store()

        val first = assertNotNull(store.importAudio("备忘.MP3", { ByteArrayInputStream(byteArrayOf(1)) }, 2_000L))
        assertEquals("备忘 (2)", first.title)
        assertEquals("备忘 (2).mp3", first.fileName)

        val second = assertNotNull(store.importAudio("备忘.mp3", { ByteArrayInputStream(byteArrayOf(2)) }, 3_000L))
        assertEquals("备忘 (3)", second.title)
        assertEquals("备忘 (3).mp3", second.fileName)
        assertEquals(setOf("备忘.m4a", "备忘 (2).mp3", "备忘 (3).mp3"), dir.list()!!.toSet())
    }

    @Test
    fun loadAll_directoryPathIsRegularFile_returnsEmpty() = runTest {
        val plain = File(dir, "not-a-dir").apply { writeText("file, not a folder") }
        assertTrue(FileRecordingStore(plain).loadAll().isEmpty())
    }

    @Test
    fun loadAll_ignoresSubdirectoryNamedLikeAudio() = runTest {
        File(dir, "folder.m4a").mkdirs()
        writeRecording("真实.m4a", modified = 1_000L)
        assertEquals(listOf("真实"), store().loadAll().map { it.title })
    }

    @Test
    fun createDraft_reservesTitleOfZeroByteLeftover() = runTest {
        val timestamp = 1_700_000_000_000L
        val base = RecordingNaming.defaultTitle(timestamp)
        writeRecording("$base.m4a", bytes = 0, modified = 1_000L)

        val draft = store().createDraft(timestamp)

        assertEquals("$base (2)", draft.title)
        assertEquals("$base (2).m4a", draft.fileName)
    }

    @Test
    fun importAudio_dropsPathPrefixFromDisplayName() = runTest {
        val imported = assertNotNull(
            store().importAudio("dir/sub/会议.mp3", { ByteArrayInputStream(byteArrayOf(1, 2)) }, 5_000L),
        )
        assertEquals("会议", imported.title)
        assertEquals("会议.mp3", imported.fileName)
        assertTrue(File(dir, "会议.mp3").isFile)
    }

    @Test
    fun importAudio_replacesStalePartFileFromPreviousRun() = runTest {
        File(dir, "会议.mp3${FileRecordingStore.TEMP_SUFFIX}").writeBytes(byteArrayOf(9, 9, 9, 9))
        val payload = byteArrayOf(1, 2, 3)

        val imported = assertNotNull(store().importAudio("会议.mp3", { ByteArrayInputStream(payload) }, 5_000L))

        assertEquals("会议", imported.title)
        assertEquals(3L, imported.sizeBytes)
        assertContentEquals(payload, File(dir, "会议.mp3").readBytes())
        assertTrue(dir.list()!!.none { it.endsWith(FileRecordingStore.TEMP_SUFFIX) })
    }

    @Test
    fun importAudio_reservesTitleOfZeroByteLeftover() = runTest {
        writeRecording("残留.mp3", bytes = 0, modified = 1_000L)

        val imported = assertNotNull(store().importAudio("残留.mp3", { ByteArrayInputStream(byteArrayOf(1)) }, 2_000L))

        assertEquals("残留 (2)", imported.title)
        assertEquals("残留 (2).mp3", imported.fileName)
        assertEquals(0L, File(dir, "残留.mp3").length(), "the zero-byte leftover must stay untouched")
    }

    @Test
    fun importAudio_extensionOnlyDisplayNameFallsBackToDefaultTitleKeepingExtension() = runTest {
        val ts = 1_700_000_000_000L
        val expectedTitle = RecordingNaming.defaultTitle(ts, prefix = RecordingNaming.DEFAULT_IMPORT_PREFIX)

        val imported = assertNotNull(store().importAudio(".mp3", { ByteArrayInputStream(byteArrayOf(4, 5)) }, ts))

        assertEquals(expectedTitle, imported.title)
        assertEquals("$expectedTitle.mp3", imported.fileName)
        assertTrue(File(dir, "$expectedTitle.mp3").isFile)
        assertEquals(2L, imported.sizeBytes)
    }

    @Test
    fun rename_preservesLastModifiedTime() = runTest {
        writeRecording("原录音.m4a", bytes = 10, modified = 5_000L)

        val result = store { 9_000L }.rename("原录音.m4a", "改名后")

        val success = assertIs<RenameResult.Success>(result)
        assertEquals(5_000L, success.recording.createdAtMillis)
        assertEquals(5_000L, File(dir, "改名后.m4a").lastModified())
    }

    @Test
    fun loadAll_runsDurationProbeOffCallerThread() = runTest {
        writeRecording("探测.m4a", modified = 1_000L)
        val callerThread = Thread.currentThread().name
        var probeThread: String? = null
        val recordings = FileRecordingStore(dir, durationProbe = { file ->
            probeThread = Thread.currentThread().name
            10L
        }).loadAll()

        assertEquals(listOf("探测"), recordings.map { it.title })
        assertNotNull(probeThread)
        assertNotEquals(callerThread, probeThread, "blocking duration probing must not run on the caller thread")
    }

    @Test
    fun importAudio_runsCopyOffCallerThread() = runTest {
        val callerThread = Thread.currentThread().name
        var openThread: String? = null

        val imported = store().importAudio("会议.mp3", {
            openThread = Thread.currentThread().name
            ByteArrayInputStream(byteArrayOf(1, 2))
        }, 5_000L)

        assertNotNull(imported)
        assertNotNull(openThread)
        assertNotEquals(callerThread, openThread, "blocking stream copy must not run on the caller thread")
    }

    @Test
    fun delete_removesSidecarAndKeepsAudioLibraryClean() = runTest {
        writeRecording("带波形.m4a")
        WaveformSidecar.write(dir, "带波形.m4a", listOf(0.2f, 0.8f))

        assertTrue(store().delete("带波形.m4a"))

        assertFalse(File(dir, "带波形.m4a").exists())
        assertFalse(WaveformSidecar.fileFor(dir, "带波形.m4a").exists())
    }

    @Test
    fun rename_movesWaveformSidecarAlongsideAudio() = runTest {
        writeRecording("旧名.m4a")
        WaveformSidecar.write(dir, "旧名.m4a", listOf(0.4f, 0.9f))

        val result = store().rename("旧名.m4a", "新名")

        assertIs<RenameResult.Success>(result)
        assertNull(WaveformSidecar.read(dir, "旧名.m4a"))
        assertEquals(listOf(0.4f, 0.9f), WaveformSidecar.read(dir, "新名.m4a"))
    }

    @Test
    fun pendingDrafts_listsNonEmptyDraftsNewestFirstAndSkipsEmptyOrForeign() = runTest {
        writeRecording("正常.m4a", modified = 9_000L)
        writeRecording("录音_旧.m4a.part", bytes = 20, modified = 1_000L)
        writeRecording("导入_新.mp3.part", bytes = 10, modified = 3_000L)
        writeRecording("空草稿.m4a.part", bytes = 0, modified = 5_000L)
        writeRecording("说明.txt.part", bytes = 5, modified = 6_000L)
        File(dir, "说明2.txt").writeText("keep")

        val drafts = store().pendingDrafts()

        assertEquals(listOf("导入_新.mp3.part", "录音_旧.m4a.part"), drafts.map { it.tempFileName })
        assertEquals(listOf("导入_新.mp3", "录音_旧.m4a"), drafts.map { it.targetFileName })
        assertEquals(listOf("导入_新", "录音_旧"), drafts.map { it.title })
        assertEquals(listOf(10L, 20L), drafts.map { it.sizeBytes })
        assertEquals(listOf(3_000L, 1_000L), drafts.map { it.modifiedAtMillis })
    }

    @Test
    fun pendingDrafts_missingOrEmptyDirectoryReturnsEmpty() = runTest {
        assertTrue(FileRecordingStore(File(dir, "nope")).pendingDrafts().isEmpty())
        assertTrue(store().pendingDrafts().isEmpty())
    }

    @Test
    fun recoverDraft_promotesToUniqueTitleMovesWaveformAndKeepsContent() = runTest {
        writeRecording("录音_1.m4a", bytes = 6, modified = 1_000L)
        writeRecording("录音_1.m4a.part", bytes = 24, modified = 2_000L)
        WaveformSidecar.write(dir, "录音_1.m4a.part", listOf(0.25f, 0.75f))
        val draft = store().pendingDrafts().single()

        val restored = assertNotNull(store { 7_500L }.recoverDraft(draft))

        assertEquals("录音_1 (2)", restored.title)
        assertEquals("录音_1 (2).m4a", restored.fileName)
        assertEquals(7_500L, restored.durationMs)
        assertEquals(24L, restored.sizeBytes)
        assertFalse(File(dir, "录音_1.m4a.part").exists())
        assertEquals(24L, File(dir, "录音_1 (2).m4a").length())
        assertNull(WaveformSidecar.read(dir, "录音_1.m4a.part"))
        assertEquals(listOf(0.25f, 0.75f), WaveformSidecar.read(dir, "录音_1 (2).m4a"))
        assertTrue(File(dir, "录音_1.m4a").isFile, "existing recording stays untouched")
        assertTrue(store().pendingDrafts().isEmpty())
    }

    @Test
    fun recoverDraft_rejectsInvalidMissingEmptyAndForeignDrafts() = runTest {
        val store = store()
        assertNull(store.recoverDraft(PendingRecording("a.m4a.part", "a.m4a", "a", 10L, 1L)))
        assertNull(store.recoverDraft(PendingRecording("../x.m4a.part", "../x.m4a", "x", 1L, 1L)))
        writeRecording("空.m4a.part", bytes = 0)
        assertNull(store.recoverDraft(PendingRecording("空.m4a.part", "空.m4a", "空", 0L, 1L)))
        writeRecording("说明.txt.part", bytes = 4)
        assertNull(store.recoverDraft(PendingRecording("说明.txt.part", "说明.txt", "说明", 4L, 1L)))
        assertTrue(File(dir, "说明.txt.part").isFile, "foreign file must not be touched")
    }

    @Test
    fun discardDraft_deletesTempAndWaveformButKeepsLibraryAudio() = runTest {
        writeRecording("要清理.m4a", bytes = 8, modified = 1_000L)
        writeRecording("要清理.m4a.part", bytes = 16, modified = 2_000L)
        WaveformSidecar.write(dir, "要清理.m4a.part", listOf(0.1f))
        val draft = store().pendingDrafts().single()

        assertTrue(store().discardDraft(draft))

        assertFalse(File(dir, "要清理.m4a.part").exists())
        assertNull(WaveformSidecar.read(dir, "要清理.m4a.part"))
        assertTrue(File(dir, "要清理.m4a").isFile, "library audio stays untouched")
        assertFalse(store().discardDraft(draft), "second discard reports nothing left")
        writeRecording("说明.txt.part", bytes = 4)
        assertFalse(store().discardDraft(PendingRecording("说明.txt.part", "说明.txt", "说明", 4L, 1L)))
        assertTrue(File(dir, "说明.txt.part").isFile)
    }

    @Test
    fun createDraft_avoidsTitleReservedByPendingDraft() = runTest {
        val timestamp = 1_700_000_000_000L
        val base = RecordingNaming.defaultTitle(timestamp)
        writeRecording("$base.m4a.part", bytes = 12, modified = 1_000L)

        val draft = store().createDraft(timestamp)

        assertEquals("$base (2)", draft.title)
        assertEquals("$base (2).m4a", draft.fileName)
        assertTrue(File(dir, "$base.m4a.part").isFile, "leftover draft stays available for recovery")
    }

    @Test
    fun rename_movesMarkerSidecarAlongsideAudio() = runTest {
        writeRecording("旧名.m4a")
        MarkerSidecar.write(dir, "旧名.m4a", listOf(1_000L, 4_500L))

        val result = store().rename("旧名.m4a", "新名")

        assertIs<RenameResult.Success>(result)
        assertTrue(MarkerSidecar.read(dir, "旧名.m4a").isEmpty())
        assertEquals(listOf(1_000L, 4_500L), MarkerSidecar.read(dir, "新名.m4a"))
    }

    @Test
    fun delete_removesMarkerSidecar() = runTest {
        writeRecording("有标记.m4a")
        MarkerSidecar.write(dir, "有标记.m4a", listOf(2_000L))

        assertTrue(store().delete("有标记.m4a"))

        assertFalse(MarkerSidecar.fileFor(dir, "有标记.m4a").exists())
    }

    @Test
    fun recoverDraft_movesMarkerSidecarAlongsideRecoveredAudio() = runTest {
        writeRecording("录音_9.m4a.part", bytes = 20, modified = 2_000L)
        MarkerSidecar.write(dir, "录音_9.m4a.part", listOf(500L, 2_500L))
        val draft = store().pendingDrafts().single()

        val restored = assertNotNull(store().recoverDraft(draft))

        assertEquals("录音_9.m4a", restored.fileName)
        assertTrue(MarkerSidecar.read(dir, "录音_9.m4a.part").isEmpty())
        assertEquals(listOf(500L, 2_500L), MarkerSidecar.read(dir, "录音_9.m4a"))
    }

    @Test
    fun discardDraft_deletesMarkerSidecarButKeepsLibraryMarkers() = runTest {
        writeRecording("要清理.m4a", bytes = 8, modified = 1_000L)
        MarkerSidecar.write(dir, "要清理.m4a", listOf(1_500L))
        writeRecording("要清理.m4a.part", bytes = 16, modified = 2_000L)
        MarkerSidecar.write(dir, "要清理.m4a.part", listOf(700L))
        val draft = store().pendingDrafts().single()

        assertTrue(store().discardDraft(draft))

        assertFalse(MarkerSidecar.fileFor(dir, "要清理.m4a.part").exists())
        assertEquals(listOf(1_500L), MarkerSidecar.read(dir, "要清理.m4a"))
    }

    private class FakeTrimmer(
        var succeed: Boolean = true,
        var error: Throwable? = null,
        var bytes: Int = 24,
    ) : AudioTrimmer {
        val calls = mutableListOf<Triple<String, Long, Long>>()
        val targets = mutableListOf<File>()

        override fun trim(source: File, startMs: Long, endMs: Long, target: File): Boolean {
            calls += Triple(source.name, startMs, endMs)
            targets += target
            error?.let { throw it }
            if (!succeed) return false
            target.writeBytes(ByteArray(bytes) { 2 })
            return true
        }
    }

    private fun trimStore(
        trimmer: AudioTrimmer?,
        probe: (File) -> Long = { 10_000L },
        suffix: String = FileRecordingStore.DEFAULT_TRIM_SUFFIX,
    ) = FileRecordingStore(dir, durationProbe = probe, trimmer = trimmer, trimSuffix = suffix)

    @Test
    fun trim_createsNamedCopyKeepsOriginalAndCleansTempFile() = runTest {
        writeRecording("会议.m4a", bytes = 100, modified = 5_000L)
        val levels = List(100) { it / 100f }
        WaveformSidecar.write(dir, "会议.m4a", levels)
        MarkerSidecar.write(dir, "会议.m4a", listOf(1_000L, 3_000L, 8_000L, 12_000L))
        val trimmer = FakeTrimmer()

        val result = trimStore(trimmer).trim("会议.m4a", 2_000L, 9_000L)

        val success = assertIs<TrimResult.Success>(result)
        assertEquals("会议 (剪辑)", success.recording.title)
        assertEquals("会议 (剪辑).m4a", success.recording.fileName)
        assertEquals(24L, success.recording.sizeBytes)
        assertEquals(10_000L, success.recording.durationMs)
        assertEquals(listOf(Triple("会议.m4a", 2_000L, 9_000L)), trimmer.calls)
        assertEquals("会议 (剪辑).m4a.part", trimmer.targets.single().name)
        assertFalse(trimmer.targets.single().exists(), "temp file is renamed into place")
        assertTrue(File(dir, "会议.m4a").isFile, "original recording is preserved")
        assertEquals(100L, File(dir, "会议.m4a").length())
        val stored = Waveform.downsample(levels)
        assertEquals(
            Waveform.encode(stored),
            Waveform.encode(WaveformSidecar.read(dir, "会议.m4a").orEmpty()),
        )
        assertEquals(listOf(1_000L, 3_000L, 8_000L, 12_000L), MarkerSidecar.read(dir, "会议.m4a"))
        assertEquals(
            Waveform.encode(Waveform.sliceRange(stored, 2_000L, 9_000L, 10_000L)),
            Waveform.encode(WaveformSidecar.read(dir, "会议 (剪辑).m4a").orEmpty()),
        )
        assertEquals(listOf(1_000L, 6_000L), MarkerSidecar.read(dir, "会议 (剪辑).m4a"))
    }

    @Test
    fun trim_usesNumberedTitlesAndLocalizedSuffix() = runTest {
        writeRecording("会议.m4a")
        writeRecording("会议 (剪辑).m4a")
        val trimmed = trimStore(FakeTrimmer(), suffix = "剪辑").trim("会议.m4a", 0L, 4_000L)
        assertEquals("会议 (剪辑 2)", assertIs<TrimResult.Success>(trimmed).recording.title)

        writeRecording("备忘.m4a")
        val english = trimStore(FakeTrimmer(), suffix = "Trimmed").trim("备忘.m4a", 0L, 4_000L)
        assertEquals("备忘 (Trimmed)", assertIs<TrimResult.Success>(english).recording.title)
        assertTrue(File(dir, "备忘 (Trimmed).m4a").isFile)
    }

    @Test
    fun trim_withoutSidecarsCreatesNoSidecarFiles() = runTest {
        writeRecording("无波形.m4a")

        val result = trimStore(FakeTrimmer()).trim("无波形.m4a", 1_000L, 5_000L)

        assertIs<TrimResult.Success>(result)
        assertNull(WaveformSidecar.read(dir, "无波形 (剪辑).m4a"))
        assertFalse(MarkerSidecar.fileFor(dir, "无波形 (剪辑).m4a").exists())
    }

    @Test
    fun trim_rejectsUnsupportedShortMissingAndForeignRequests() = runTest {
        writeRecording("旧.mp3")
        writeRecording("短.m4a")
        writeRecording("说明.txt")
        val trimmer = FakeTrimmer()
        val store = trimStore(trimmer)

        assertEquals(TrimResult.Invalid(TrimError.UNSUPPORTED_FORMAT), store.trim("旧.mp3", 0L, 2_000L))
        assertEquals(TrimResult.Invalid(TrimError.NOT_FOUND), store.trim("缺失.m4a", 0L, 2_000L))
        assertEquals(TrimResult.Invalid(TrimError.NOT_FOUND), store.trim("../短.m4a", 0L, 2_000L))
        assertEquals(TrimResult.Invalid(TrimError.NOT_FOUND), store.trim("说明.txt", 0L, 2_000L))
        assertEquals(TrimResult.Invalid(TrimError.TOO_SHORT), store.trim("短.m4a", 0L, 500L))
        assertEquals(TrimResult.Invalid(TrimError.TOO_SHORT), store.trim("短.m4a", 3_500L, 3_000L))
        assertTrue(trimmer.calls.isEmpty(), "invalid requests never invoke the cutter")

        val tooShortTrack = trimStore(FakeTrimmer(), probe = { 800L }).trim("短.m4a", 0L, 800L)
        assertEquals(TrimResult.Invalid(TrimError.TOO_SHORT), tooShortTrack)
    }

    @Test
    fun trim_failuresCleanUpAndKeepLibraryUntouched() = runTest {
        writeRecording("会议.m4a")
        assertEquals(TrimResult.Failed, trimStore(FakeTrimmer(succeed = false)).trim("会议.m4a", 0L, 3_000L))
        assertEquals(
            TrimResult.Failed,
            trimStore(FakeTrimmer(error = IllegalStateException("muxer broke"))).trim("会议.m4a", 0L, 3_000L),
        )
        assertEquals(TrimResult.Failed, trimStore(FakeTrimmer(bytes = 0)).trim("会议.m4a", 0L, 3_000L))
        assertEquals(TrimResult.Failed, trimStore(trimmer = null).trim("会议.m4a", 0L, 3_000L))
        assertEquals(TrimResult.Failed, trimStore(FakeTrimmer(), probe = { 0L }).trim("会议.m4a", 0L, 3_000L))

        assertFalse(File(dir, "会议 (剪辑).m4a").exists())
        assertFalse(File(dir, "会议 (剪辑).m4a.part").exists())
        assertTrue(File(dir, "会议.m4a").isFile)
        assertEquals(listOf("会议.m4a"), dir.listFiles()!!.map { it.name })
    }

    @Test
    fun trim_wav_slicesPcmWithRealCutterAndKeepsExtension() = runTest {
        val data = ByteArray(176_400) { (it % 251).toByte() }
        File(dir, "录音.wav").writeBytes(WavFormat.header(data.size.toLong(), 44_100) + data)
        val cutter = AudioTrimmer { source, startMs, endMs, target ->
            WavFormat.slice(source, startMs, endMs, target)
        }
        val store = FileRecordingStore(
            dir,
            durationProbe = { WavFormat.durationMs(it) },
            trimmer = cutter,
        )

        val result = store.trim("录音.wav", 500L, 1_500L)

        val success = assertIs<TrimResult.Success>(result)
        assertEquals("录音 (剪辑)", success.recording.title)
        assertEquals("录音 (剪辑).wav", success.recording.fileName)
        assertEquals(44L + 88_200L, success.recording.sizeBytes)
        assertEquals(1_000L, success.recording.durationMs)
        val output = File(dir, "录音 (剪辑).wav")
        val info = WavFormat.parse(output)
        assertEquals(44_100, info?.sampleRate)
        assertEquals(88_200L, info?.dataSize)
        assertEquals(1_000L, info?.durationMs())
        assertContentEquals(
            data.copyOfRange(44_100, 44_100 + 88_200),
            output.readBytes().copyOfRange(44, output.length().toInt()),
        )
        assertFalse(File(dir, "录音 (剪辑).wav.part").exists())
        assertEquals(44L + 176_400L, File(dir, "录音.wav").length(), "original is kept")
    }

    @Test
    fun trim_pcmWav_acceptsUppercaseExtensionAndRejectsOtherImportedFormats() = runTest {
        writeRecording("备份.WAV", bytes = 100)

        val success = assertIs<TrimResult.Success>(trimStore(FakeTrimmer()).trim("备份.WAV", 1_000L, 5_000L))

        assertEquals("备份 (剪辑)", success.recording.title)
        assertEquals("备份 (剪辑).wav", success.recording.fileName)
        assertTrue(File(dir, "备份 (剪辑).wav").isFile)
        assertTrue(File(dir, "备份.WAV").isFile, "original is preserved")

        writeRecording("旧.flac")
        assertEquals(
            TrimResult.Invalid(TrimError.UNSUPPORTED_FORMAT),
            trimStore(FakeTrimmer()).trim("旧.flac", 0L, 2_000L),
        )
    }

    @Test
    fun trim_runsCutterOffCallerThread() = runTest {
        writeRecording("线程.m4a")
        var threadName: String? = null
        val trimmer = AudioTrimmer { _, _, _, target ->
            threadName = Thread.currentThread().name
            target.writeBytes(ByteArray(8) { 1 })
            true
        }

        assertIs<TrimResult.Success>(trimStore(trimmer).trim("线程.m4a", 0L, 2_000L))
        assertTrue(threadName != null && threadName != Thread.currentThread().name)
    }

    private fun trashDir() = File(dir, FileRecordingStore.TRASH_DIR_NAME)

    @Test
    fun delete_movesAudioSidecarsAndMetaIntoTrash() = runTest {
        writeRecording("会议.m4a", bytes = 16, modified = 5_000L)
        WaveformSidecar.write(dir, "会议.m4a", listOf(0.2f, 0.8f))
        MarkerSidecar.write(dir, "会议.m4a", listOf(1_000L, 2_000L))
        val before = System.currentTimeMillis()

        assertTrue(store().delete("会议.m4a"))

        assertFalse(File(dir, "会议.m4a").exists())
        assertNull(WaveformSidecar.read(dir, "会议.m4a"))
        assertTrue(MarkerSidecar.read(dir, "会议.m4a").isEmpty())
        assertTrue(File(trashDir(), "会议.m4a").isFile)
        assertEquals(listOf(0.2f, 0.8f), WaveformSidecar.read(trashDir(), "会议.m4a"))
        assertEquals(listOf(1_000L, 2_000L), MarkerSidecar.read(trashDir(), "会议.m4a"))
        assertTrue(File(trashDir(), "会议.m4a${FileRecordingStore.TRASH_META_SUFFIX}").isFile)
        assertTrue(File(trashDir(), "会议.m4a").lastModified() >= before - 1_000L)
        assertTrue(store().loadAll().isEmpty(), "trashed audio is no longer part of the library")
    }

    @Test
    fun loadTrash_reportsTitleDurationSizeAndTimesSortedByDeletedAt() = runTest {
        writeRecording("旧录音.m4a", bytes = 10, modified = 1_000L)
        writeRecording("新录音.m4a", bytes = 20, modified = 2_000L)
        val store = store { 4_200L }
        assertTrue(store.delete("旧录音.m4a"))
        assertTrue(File(trashDir(), "旧录音.m4a").setLastModified(10_000L))
        assertTrue(store.delete("新录音.m4a"))
        assertTrue(File(trashDir(), "新录音.m4a").setLastModified(20_000L))

        val trashed = store.loadTrash()

        assertEquals(listOf("新录音", "旧录音"), trashed.map { it.title })
        val newest = trashed.first()
        assertEquals("新录音.m4a", newest.fileName)
        assertEquals(4_200L, newest.durationMs)
        assertEquals(20L, newest.sizeBytes)
        assertEquals(20_000L, newest.deletedAtMillis)
        assertEquals(2_000L, newest.createdAtMillis)
        assertEquals(1_000L, trashed.last().createdAtMillis)
    }

    @Test
    fun delete_sameTitleTwiceUsesUniqueTrashNameAndRestoreKeepsOriginalTitle() = runTest {
        writeRecording("会议.m4a", modified = 1_000L)
        val store = store()
        assertTrue(store.delete("会议.m4a"))
        writeRecording("会议.m4a", modified = 2_000L)
        assertTrue(store.delete("会议.m4a"))

        assertEquals(
            setOf("会议.m4a", "会议 (2).m4a"),
            trashDir().listFiles()!!.filter { it.isFile && it.name.endsWith(".m4a") }.map { it.name }.toSet(),
        )
        assertEquals(listOf("会议", "会议"), store.loadTrash().map { it.title })

        assertTrue(store.restoreFromTrash("会议 (2).m4a"))
        assertEquals(listOf("会议.m4a"), dir.list()!!.filterNot { it == FileRecordingStore.TRASH_DIR_NAME })
        assertEquals(2_000L, File(dir, "会议.m4a").lastModified())
        assertEquals(listOf("会议.m4a"), store.loadTrash().map { it.fileName })
    }

    @Test
    fun restoreFromTrash_restoresTimeSidecarsAndRemovesTrashMeta() = runTest {
        writeRecording("会议.m4a", bytes = 16, modified = 5_000L)
        WaveformSidecar.write(dir, "会议.m4a", listOf(0.3f, 0.7f))
        MarkerSidecar.write(dir, "会议.m4a", listOf(1_500L))
        val store = store()
        assertTrue(store.delete("会议.m4a"))

        assertTrue(store.restoreFromTrash("会议.m4a"))

        assertTrue(File(dir, "会议.m4a").isFile)
        assertEquals(5_000L, File(dir, "会议.m4a").lastModified())
        assertEquals(listOf(0.3f, 0.7f), WaveformSidecar.read(dir, "会议.m4a"))
        assertEquals(listOf(1_500L), MarkerSidecar.read(dir, "会议.m4a"))
        assertTrue(store.loadTrash().isEmpty())
        assertEquals(emptyList(), trashDir().list()!!.toList())
        val library = store.loadAll().single()
        assertEquals("会议", library.title)
        assertEquals(5_000L, library.createdAtMillis)
    }

    @Test
    fun restoreFromTrash_usesUniqueTitleWhenOriginalNameIsTaken() = runTest {
        writeRecording("会议.m4a", modified = 1_000L)
        val store = store()
        assertTrue(store.delete("会议.m4a"))
        writeRecording("会议.m4a", modified = 2_000L)

        assertTrue(store.restoreFromTrash("会议.m4a"))

        assertEquals(setOf("会议.m4a", "会议 (2).m4a"), dir.listFiles()!!.filter { it.isFile }.map { it.name }.toSet())
        assertEquals(1_000L, File(dir, "会议 (2).m4a").lastModified())
        assertEquals(2_000L, File(dir, "会议.m4a").lastModified(), "existing library file stays untouched")
        assertTrue(store.loadTrash().isEmpty())
    }

    @Test
    fun restoreFromTrash_rejectsMissingForeignTempAndTraversalNames() = runTest {
        val store = store()
        assertFalse(store.restoreFromTrash("不存在.m4a"))
        assertFalse(store.restoreFromTrash(""))
        assertFalse(store.restoreFromTrash("../会议.m4a"))
        assertFalse(store.restoreFromTrash("说明.txt"))
        writeRecording("进行中.m4a.part", bytes = 8)
        assertFalse(store.restoreFromTrash("进行中.m4a.part"))
        val outside = File(dir.parentFile, "recorder-trash-outside-${dir.name}.m4a").apply { writeBytes(byteArrayOf(1)) }
        try {
            assertFalse(store.delete("../${outside.name}"))
            assertTrue(outside.isFile)
        } finally {
            outside.delete()
        }
    }

    @Test
    fun deleteFromTrash_removesAudioSidecarsAndMetaPermanently() = runTest {
        writeRecording("会议.m4a")
        WaveformSidecar.write(dir, "会议.m4a", listOf(0.5f))
        MarkerSidecar.write(dir, "会议.m4a", listOf(900L))
        val store = store()
        assertTrue(store.delete("会议.m4a"))

        assertTrue(store.deleteFromTrash("会议.m4a"))

        assertTrue(store.loadTrash().isEmpty())
        assertEquals(emptyList(), trashDir().list()!!.toList())
        assertFalse(store.deleteFromTrash("会议.m4a"))
        assertFalse(store.deleteFromTrash("../会议.m4a"))
        assertFalse(store.deleteFromTrash("说明.txt"))
    }

    @Test
    fun emptyTrash_removesAllEntriesAndKeepsForeignFiles() = runTest {
        writeRecording("一.m4a")
        writeRecording("二.m4a")
        val store = store()
        assertTrue(store.delete("一.m4a"))
        assertTrue(store.delete("二.m4a"))
        File(trashDir(), "说明.txt").writeText("keep")

        assertEquals(2, store.emptyTrash())

        assertTrue(store.loadTrash().isEmpty())
        assertEquals(listOf("说明.txt"), trashDir().list()!!.toList())
        assertEquals(0, store.emptyTrash())
        assertEquals(0, FileRecordingStore(File(dir, "nope")).emptyTrash())
    }

    @Test
    fun purgeTrash_removesOnlyEntriesOlderThanRetention() = runTest {
        writeRecording("过期.m4a")
        writeRecording("保留.m4a")
        val store = store()
        assertTrue(store.delete("过期.m4a"))
        assertTrue(store.delete("保留.m4a"))
        val now = 100L * 24 * 60 * 60 * 1000
        val retention = RecordingRepository.TRASH_RETENTION_MILLIS
        assertTrue(File(trashDir(), "过期.m4a").setLastModified(now - retention - 1_000L))
        assertTrue(File(trashDir(), "保留.m4a").setLastModified(now - retention + 1_000L))

        assertEquals(1, store.purgeTrash(now, retention))

        assertEquals(listOf("保留.m4a"), store.loadTrash().map { it.fileName })
        assertFalse(File(trashDir(), "过期.m4a").exists())
        assertFalse(File(trashDir(), "过期.m4a${FileRecordingStore.TRASH_META_SUFFIX}").exists())
        assertEquals(0, store.purgeTrash(now, 0L))
        assertEquals(0, store.purgeTrash(now, retention))
        assertEquals(0, FileRecordingStore(File(dir, "nope")).purgeTrash(now, retention))
    }

    @Test
    fun purgeTrash_usesRepositoryDefaultRetention() = runTest {
        writeRecording("旧.m4a")
        val store: RecordingRepository = store()
        assertTrue(store.delete("旧.m4a"))
        val now = 100L * 24 * 60 * 60 * 1000
        assertTrue(File(trashDir(), "旧.m4a").setLastModified(now - RecordingRepository.TRASH_RETENTION_MILLIS - 1L))

        assertEquals(1, store.purgeTrash(now))
        assertTrue(store.loadTrash().isEmpty())
    }

    @Test
    fun delete_whenTrashFolderCannotBeCreatedKeepsLibraryFile() = runTest {
        writeRecording("会议.m4a", modified = 1_000L)
        File(dir, FileRecordingStore.TRASH_DIR_NAME).writeText("not a folder")

        assertFalse(store().delete("会议.m4a"), "delete keeps the library file while the trash path is a plain file")
        assertTrue(File(dir, "会议.m4a").isFile)
    }

    private fun assertInvalid(expected: NameError, result: RenameResult) {
        val invalid = assertIs<RenameResult.Invalid>(result, "expected Invalid($expected) but was $result")
        val validation = NameValidation.Invalid(expected)
        assertEquals(validation, NameValidation.Invalid(invalid.error))
    }
}
