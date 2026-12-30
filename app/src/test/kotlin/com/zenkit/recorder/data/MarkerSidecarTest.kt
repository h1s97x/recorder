package com.zenkit.recorder.data

import kotlinx.coroutines.test.runTest
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MarkerSidecarTest {

    private lateinit var dir: File

    @BeforeTest
    fun setUp() {
        dir = Files.createTempDirectory("recorder-marker-test").toFile()
    }

    @AfterTest
    fun tearDown() {
        dir.deleteRecursively()
    }

    @Test
    fun writeAndRead_roundTripsSortedMarkers() {
        assertTrue(MarkerSidecar.write(dir, "会议.m4a", listOf(3_000L, 500L, 3_000L)))

        assertEquals(listOf(500L, 3_000L), MarkerSidecar.read(dir, "会议.m4a"))
        assertEquals("500,3000", MarkerSidecar.fileFor(dir, "会议.m4a").readText())
        assertEquals(listOf("会议.m4a.marks"), dir.listFiles()!!.map { it.name }, "no temp file left behind")
    }

    @Test
    fun write_emptyListDeletesExistingSidecar() {
        assertTrue(MarkerSidecar.write(dir, "会议.m4a", listOf(1_000L)))

        assertFalse(MarkerSidecar.write(dir, "会议.m4a", emptyList()))

        assertFalse(MarkerSidecar.fileFor(dir, "会议.m4a").exists())
        assertTrue(MarkerSidecar.read(dir, "会议.m4a").isEmpty())
    }

    @Test
    fun read_missingOrGarbageReturnsEmpty() {
        assertTrue(MarkerSidecar.read(dir, "缺失.m4a").isEmpty())
        MarkerSidecar.fileFor(dir, "坏.m4a").writeText("not,numbers")
        assertTrue(MarkerSidecar.read(dir, "坏.m4a").isEmpty())
    }

    @Test
    fun delete_removesSidecarAndIgnoresMissing() {
        MarkerSidecar.write(dir, "会议.m4a", listOf(1_000L))

        MarkerSidecar.delete(dir, "会议.m4a")
        MarkerSidecar.delete(dir, "缺失.m4a")

        assertFalse(MarkerSidecar.fileFor(dir, "会议.m4a").exists())
    }

    @Test
    fun rename_movesSidecarAndReplacesTarget() {
        MarkerSidecar.write(dir, "旧.m4a", listOf(2_000L))
        MarkerSidecar.write(dir, "新.m4a", listOf(9_000L))

        MarkerSidecar.rename(dir, "旧.m4a", "新.m4a")

        assertFalse(MarkerSidecar.fileFor(dir, "旧.m4a").exists())
        assertEquals(listOf(2_000L), MarkerSidecar.read(dir, "新.m4a"))
    }

    @Test
    fun rename_missingSourceOrSameNameIsNoOp() {
        MarkerSidecar.rename(dir, "缺失.m4a", "目标.m4a")
        assertFalse(MarkerSidecar.fileFor(dir, "目标.m4a").exists())

        MarkerSidecar.write(dir, "同名.m4a", listOf(700L))
        MarkerSidecar.rename(dir, "同名.m4a", "同名.m4a")
        assertEquals(listOf(700L), MarkerSidecar.read(dir, "同名.m4a"))
    }

    @Test
    fun fileMarkerSource_loadsFromDirectory() = runTest {
        MarkerSidecar.write(dir, "会议.m4a", listOf(1_000L, 4_000L))
        val source = FileMarkerSource(dir)

        assertEquals(listOf(1_000L, 4_000L), source.load("会议.m4a"))
        assertTrue(source.load("其他.m4a").isEmpty())
    }
}
