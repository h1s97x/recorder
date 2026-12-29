package com.zenkit.recorder.domain.recording

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RecordingQueryTest {

    private fun recording(title: String, createdAt: Long) = Recording(
        fileName = "$title.m4a",
        title = title,
        durationMs = 1_000L,
        sizeBytes = 2_000L,
        createdAtMillis = createdAt,
        filePath = "/tmp/$title.m4a",
    )

    private val list = listOf(
        recording("晨会", 300L),
        recording("Morning Meeting", 100L),
        recording("周会", 300L),
        recording("语音备忘", 200L),
    )

    @Test
    fun sortByNewest_ordersByCreatedAtDescThenTitleDesc() {
        val sorted = RecordingQuery.sortByNewest(list)
        assertEquals(listOf("晨会", "周会", "语音备忘", "Morning Meeting"), sorted.map { it.title })
    }

    @Test
    fun filter_blankReturnsAllSorted() {
        assertEquals(
            listOf("晨会", "周会", "语音备忘", "Morning Meeting"),
            RecordingQuery.filter(list, "").map { it.title },
        )
        assertEquals(
            RecordingQuery.filter(list, "   ").map { it.title },
            RecordingQuery.filter(list, "").map { it.title },
        )
    }

    @Test
    fun filter_matchesTitleSubstring() {
        assertEquals(listOf("周会"), RecordingQuery.filter(list, "周").map { it.title })
        assertEquals(listOf("晨会", "周会"), RecordingQuery.filter(list, "会").map { it.title })
    }

    @Test
    fun filter_isCaseInsensitiveAndTrimsQuery() {
        assertEquals(listOf("Morning Meeting"), RecordingQuery.filter(list, "  meeting  ").map { it.title })
    }

    @Test
    fun filter_matchesFileNameToo() {
        val target = recording("备注", 400L).copy(fileName = "note_2026.m4a")
        val result = RecordingQuery.filter(list + target, "2026")
        assertEquals(listOf("备注"), result.map { it.title })
    }

    @Test
    fun filter_returnsEmptyWhenNothingMatches() {
        assertTrue(RecordingQuery.filter(list, "不存在").isEmpty())
    }

    @Test
    fun filter_emptyListReturnsEmptyForAnyQuery() {
        assertTrue(RecordingQuery.filter(emptyList(), "").isEmpty())
        assertTrue(RecordingQuery.filter(emptyList(), "会").isEmpty())
    }

    @Test
    fun filter_matchesFileNameCaseInsensitively() {
        val target = recording("备注", 400L).copy(fileName = "NOTE_2026.M4A")
        assertEquals(listOf("备注"), RecordingQuery.filter(list + target, "note_2026").map { it.title })
        assertEquals(listOf("备注"), RecordingQuery.filter(list + target, "  NOTE  ").map { it.title })
    }

    @Test
    fun sortAndFilter_doNotMutateInputOrder() {
        val original = list.toList()
        RecordingQuery.sortByNewest(list)
        RecordingQuery.filter(list, "会")
        assertEquals(original.map { it.title }, list.map { it.title })
    }

    @Test
    fun sortByNewest_equalTimestampsAndTitlesStayStable() {
        val same = listOf(
            recording("同名", 100L),
            recording("同名", 100L),
        )
        val sorted = RecordingQuery.sortByNewest(same)
        assertEquals(listOf("同名", "同名"), sorted.map { it.title })
        assertEquals(2, sorted.size)
    }
}
