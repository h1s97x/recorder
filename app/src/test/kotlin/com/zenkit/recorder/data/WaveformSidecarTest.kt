package com.zenkit.recorder.data

import kotlinx.coroutines.test.runTest
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WaveformSidecarTest {

    private lateinit var dir: File

    @BeforeTest
    fun setUp() {
        dir = Files.createTempDirectory("recorder-wave-test").toFile()
    }

    @AfterTest
    fun tearDown() {
        dir.deleteRecursively()
    }

    @Test
    fun writeAndRead_roundTripsLevels() {
        val levels = listOf(0f, 0.25f, 0.5f, 1f)
        assertTrue(WaveformSidecar.write(dir, "会议.m4a", levels))
        val file = WaveformSidecar.fileFor(dir, "会议.m4a")
        assertTrue(file.isFile)
        assertEquals("会议.m4a.wave", file.name)
        assertEquals(levels, WaveformSidecar.read(dir, "会议.m4a"))
        assertFalse(File(dir, "会议.m4a.wave.part").exists(), "temp file must be renamed away")
    }

    @Test
    fun read_returnsNullWhenMissingOrCorrupt() {
        assertNull(WaveformSidecar.read(dir, "不存在.m4a"))
        File(dir, "坏的.m4a.wave").writeText("garbage")
        assertNull(WaveformSidecar.read(dir, "坏的.m4a"))
    }

    @Test
    fun write_emptyLevelsDeletesExistingSidecar() {
        WaveformSidecar.write(dir, "会议.m4a", listOf(0.5f))
        assertFalse(WaveformSidecar.write(dir, "会议.m4a", emptyList()))
        assertFalse(WaveformSidecar.fileFor(dir, "会议.m4a").exists())
    }

    @Test
    fun delete_removesSidecarAndIgnoresMissing() {
        WaveformSidecar.write(dir, "会议.m4a", listOf(0.5f))
        WaveformSidecar.delete(dir, "会议.m4a")
        assertFalse(WaveformSidecar.fileFor(dir, "会议.m4a").exists())
        WaveformSidecar.delete(dir, "不存在.m4a")
    }

    @Test
    fun rename_movesSidecarAlongsideAudio() {
        WaveformSidecar.write(dir, "旧.m4a", listOf(0.2f, 0.8f))
        WaveformSidecar.rename(dir, "旧.m4a", "新.m4a")
        assertNull(WaveformSidecar.read(dir, "旧.m4a"))
        assertEquals(listOf(0.2f, 0.8f), WaveformSidecar.read(dir, "新.m4a"))
    }

    @Test
    fun rename_withoutSidecarOrSameNameIsHarmless() {
        WaveformSidecar.rename(dir, "不存在.m4a", "新.m4a")
        WaveformSidecar.write(dir, "同.m4a", listOf(0.4f))
        WaveformSidecar.rename(dir, "同.m4a", "同.m4a")
        assertEquals(listOf(0.4f), WaveformSidecar.read(dir, "同.m4a"))
    }

    @Test
    fun fileWaveformSource_loadsSavedSidecarAndReturnsNullWhenAbsent() = runTest {
        WaveformSidecar.write(dir, "会议.m4a", listOf(0.3f, 0.7f))
        val source = FileWaveformSource(dir)
        assertEquals(listOf(0.3f, 0.7f), source.load("会议.m4a"))
        assertNull(source.load("没有.m4a"))
    }
}
