package com.zenkit.recorder.domain.recording

import java.time.Instant
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class RecordingNamingTest {

    private val shanghai = ZoneId.of("Asia/Shanghai")

    @Test
    fun defaultTitle_formatsTimestampInGivenZone() {
        val instant = Instant.parse("2026-12-28T08:30:05Z")
        assertEquals("录音_20261228_163005", RecordingNaming.defaultTitle(instant.toEpochMilli(), shanghai))
    }

    @Test
    fun defaultTitle_midnightBoundary() {
        val instant = Instant.parse("2026-12-31T16:00:00Z")
        assertEquals("录音_20270101_000000", RecordingNaming.defaultTitle(instant.toEpochMilli(), shanghai))
    }

    @Test
    fun defaultTitle_customPrefixIsUsed() {
        val instant = Instant.parse("2026-12-28T08:30:05Z")
        assertEquals("Recording_20261228_163005", RecordingNaming.defaultTitle(instant.toEpochMilli(), shanghai, prefix = "Recording"))
    }

    @Test
    fun titleFor_stripsSingleTrailingExtension() {
        assertEquals("录音_20261228_163005", RecordingNaming.titleFor("录音_20261228_163005.m4a"))
        assertEquals("plain", RecordingNaming.titleFor("plain"))
        assertEquals("a.m4a", RecordingNaming.titleFor("a.m4a.m4a"))
    }

    @Test
    fun fileNameFor_appendsExtension() {
        assertEquals("测试.m4a", RecordingNaming.fileNameFor("测试"))
    }

    @Test
    fun uniqueTitle_returnsBaseWhenFree() {
        assertEquals("录音_1", RecordingNaming.uniqueTitle("录音_1", emptySet()))
        assertEquals("录音_1", RecordingNaming.uniqueTitle("录音_1", setOf("录音_2")))
    }

    @Test
    fun uniqueTitle_appendsIncrementingIndex() {
        assertEquals("录音_1 (2)", RecordingNaming.uniqueTitle("录音_1", setOf("录音_1")))
        assertEquals(
            "录音_1 (3)",
            RecordingNaming.uniqueTitle("录音_1", setOf("录音_1", "录音_1 (2)")),
        )
    }

    @Test
    fun validate_trimsAndAcceptsChinese() {
        assertEquals(NameValidation.Valid("晨会纪要"), RecordingNaming.validate("  晨会纪要  "))
    }

    @Test
    fun validate_rejectsBlank() {
        assertEquals(NameValidation.Invalid(NameError.BLANK), RecordingNaming.validate(""))
        assertEquals(NameValidation.Invalid(NameError.BLANK), RecordingNaming.validate("   "))
    }

    @Test
    fun validate_lengthBoundary() {
        val sixty = "字".repeat(RecordingNaming.MAX_TITLE_LENGTH)
        assertEquals(NameValidation.Valid(sixty), RecordingNaming.validate(sixty))
        val sixtyOne = "字".repeat(RecordingNaming.MAX_TITLE_LENGTH + 1)
        assertEquals(NameValidation.Invalid(NameError.TOO_LONG), RecordingNaming.validate(sixtyOne))
    }

    @Test
    fun validate_rejectsIllegalCharacters() {
        val illegal = listOf("a/b", "a\\b", "a:b", "a*b", "a?b", "a\"b", "a<b", "a>b", "a|b", ".", "..", "a\u0001b", "a\nb")
        for (raw in illegal) {
            val result = RecordingNaming.validate(raw)
            assertIs<NameValidation.Invalid>(result, "expected invalid for <$raw>")
            assertEquals(NameError.ILLEGAL_CHARACTER, result.error, "wrong error for <$raw>")
        }
    }

    @Test
    fun validate_rejectsDuplicateOfOtherTitle() {
        assertEquals(
            NameValidation.Invalid(NameError.DUPLICATE),
            RecordingNaming.validate("周会", existingTitles = setOf("周会")),
        )
        assertEquals(
            NameValidation.Invalid(NameError.DUPLICATE),
            RecordingNaming.validate("  周会  ", existingTitles = setOf("周会")),
        )
    }

    @Test
    fun validate_allowsKeepingCurrentTitle() {
        assertEquals(
            NameValidation.Valid("周会"),
            RecordingNaming.validate("周会", existingTitles = setOf("周会"), currentTitle = "周会"),
        )
    }

    @Test
    fun validate_duplicateCheckRunsAfterFormatChecks() {
        assertEquals(
            NameValidation.Invalid(NameError.ILLEGAL_CHARACTER),
            RecordingNaming.validate("a/b", existingTitles = setOf("a/b")),
        )
    }
}
