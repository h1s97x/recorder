package com.zenkit.recorder.domain.recording

import java.time.Instant
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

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
        assertEquals("播客.mp3", RecordingNaming.fileNameFor("播客", ".mp3"))
    }

    @Test
    fun titleFor_stripsKnownAudioExtensionsCaseInsensitively() {
        assertEquals("语音备忘", RecordingNaming.titleFor("语音备忘.mp3"))
        assertEquals("无损", RecordingNaming.titleFor("无损.FLAC"))
        assertEquals("波形", RecordingNaming.titleFor("波形.wav"))
        assertEquals("未知.xyz", RecordingNaming.titleFor("未知.xyz"), "unknown extensions are not stripped")
    }

    @Test
    fun isAudioFile_acceptsKnownExtensionsOnly() {
        for (name in listOf("a.m4a", "b.MP3", "c.wav", "d.ogg", "e.flac", "f.aac", "g.amr", "h.opus", "i.3gp")) {
            assertEquals(true, RecordingNaming.isAudioFile(name), "expected audio: $name")
        }
        assertEquals(false, RecordingNaming.isAudioFile("note.txt"))
        assertEquals(false, RecordingNaming.isAudioFile("track.m4a.part"))
        assertEquals(false, RecordingNaming.isAudioFile("mp3"))
    }

    @Test
    fun isTrimmable_acceptsM4aAndWavOnly() {
        assertTrue(RecordingNaming.isTrimmable("录音.m4a"))
        assertTrue(RecordingNaming.isTrimmable("无损.WAV"))
        assertFalse(RecordingNaming.isTrimmable("导入.mp3"))
        assertFalse(RecordingNaming.isTrimmable("clip.flac"))
        assertFalse(RecordingNaming.isTrimmable("m4a"))
        assertFalse(RecordingNaming.isTrimmable("notes.txt"))
    }

    @Test
    fun extensionFor_resolvesKnownAndFallsBackToM4a() {
        assertEquals(".mp3", RecordingNaming.extensionFor("song.MP3"))
        assertEquals(".flac", RecordingNaming.extensionFor("无损.flac"))
        assertEquals(".m4a", RecordingNaming.extensionFor("memo"))
        assertEquals(".m4a", RecordingNaming.extensionFor("clip.xyz"))
        assertEquals(".m4a", RecordingNaming.extensionFor(null))
    }

    @Test
    fun importTitle_keepsValidSourceNameAndDeduplicates() {
        val ts = Instant.parse("2026-12-28T08:30:05Z").toEpochMilli()
        assertEquals("会议录音", RecordingNaming.importTitle("会议录音.mp3", ts, shanghai))
        assertEquals("会议录音 (2)", RecordingNaming.importTitle("会议录音.mp3", ts, shanghai, existingTitles = setOf("会议录音")))
        assertEquals("memo", RecordingNaming.importTitle("memo", ts, shanghai), "extension-less names keep the whole name")
        assertEquals("memo", RecordingNaming.importTitle("folder/memo.wav", ts, shanghai), "path prefixes are dropped")
    }

    @Test
    fun importTitle_truncatesLongNames() {
        val ts = Instant.parse("2026-12-28T08:30:05Z").toEpochMilli()
        val longName = "长".repeat(70) + ".mp3"
        val title = RecordingNaming.importTitle(longName, ts, shanghai)
        assertEquals(RecordingNaming.MAX_TITLE_LENGTH, title.length)
        assertIs<NameValidation.Valid>(RecordingNaming.validate(title))
    }

    @Test
    fun importTitle_fallsBackToLocalizedPrefixWhenNameUnusable() {
        val ts = Instant.parse("2026-12-28T08:30:05Z").toEpochMilli()
        val fallback = "Imported_20261228_163005"
        assertEquals(fallback, RecordingNaming.importTitle(null, ts, shanghai, prefix = "Imported"))
        assertEquals(fallback, RecordingNaming.importTitle("   ", ts, shanghai, prefix = "Imported"))
        assertEquals(fallback, RecordingNaming.importTitle(".mp3", ts, shanghai, prefix = "Imported"))
        assertEquals(fallback, RecordingNaming.importTitle("a:b.mp3", ts, shanghai, prefix = "Imported"))
        assertEquals("$fallback (2)", RecordingNaming.importTitle("a:b.mp3", ts, shanghai, prefix = "Imported", existingTitles = setOf(fallback)))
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
    fun uniqueTitle_trimsLongBaseSoResultStaysWithinLimit() {
        val base = "长".repeat(RecordingNaming.MAX_TITLE_LENGTH)
        val second = RecordingNaming.uniqueTitle(base, setOf(base))

        assertEquals(RecordingNaming.MAX_TITLE_LENGTH, second.length)
        assertEquals("${base.take(RecordingNaming.MAX_TITLE_LENGTH - 4)} (2)", second)
        assertIs<NameValidation.Valid>(RecordingNaming.validate(second))

        val third = RecordingNaming.uniqueTitle(base, setOf(base, second))
        assertEquals(RecordingNaming.MAX_TITLE_LENGTH, third.length)
        assertTrue(third.endsWith(" (3)"))
        assertIs<NameValidation.Valid>(RecordingNaming.validate(third))
    }

    @Test
    fun uniqueTitle_shortBaseIsUnchangedWhenTrimmed() {
        val base = "会".repeat(RecordingNaming.MAX_TITLE_LENGTH - 4)
        assertEquals("$base (2)", RecordingNaming.uniqueTitle(base, setOf(base)))
    }

    @Test
    fun importTitle_longDuplicateStaysValidAndFitsLimit() {
        val ts = Instant.parse("2026-12-28T08:30:05Z").toEpochMilli()
        val source = "长".repeat(RecordingNaming.MAX_TITLE_LENGTH) + ".mp3"
        val first = RecordingNaming.importTitle(source, ts, shanghai)
        val second = RecordingNaming.importTitle(source, ts, shanghai, existingTitles = setOf(first))

        assertEquals(RecordingNaming.MAX_TITLE_LENGTH, second.length)
        assertTrue(second.endsWith(" (2)"))
        assertIs<NameValidation.Valid>(RecordingNaming.validate(second))
    }

    @Test
    fun importTitle_stripsUppercaseAndDottedExtensions() {
        val ts = Instant.parse("2026-12-28T08:30:05Z").toEpochMilli()
        assertEquals("会议", RecordingNaming.importTitle("会议.MP3", ts, shanghai))
        assertEquals("v1.2 纪要", RecordingNaming.importTitle("v1.2 纪要.m4a", ts, shanghai))
        assertEquals("a.b", RecordingNaming.importTitle("a.b.mp3", ts, shanghai))
        assertEquals("会议", RecordingNaming.importTitle("会议.OPUS", ts, shanghai))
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

    @Test
    fun titleFor_extensionOnlyAndEmptyNamesAreUnchanged() {
        assertEquals(".m4a", RecordingNaming.titleFor(".m4a"))
        assertEquals("", RecordingNaming.titleFor(""))
        assertEquals(".MP3", RecordingNaming.titleFor(".MP3"))
    }

    @Test
    fun uniqueTitle_skipsOverAlreadyTakenSuffixes() {
        assertEquals(
            "录音 (4)",
            RecordingNaming.uniqueTitle("录音", setOf("录音", "录音 (2)", "录音 (3)")),
        )
        val taken = buildSet {
            add("会议")
            for (i in 2..10) add("会议 ($i)")
        }
        assertEquals("会议 (11)", RecordingNaming.uniqueTitle("会议", taken))
    }

    @Test
    fun importTitle_dropsWindowsPathPrefixAndTrims() {
        val ts = Instant.parse("2026-12-28T08:30:05Z").toEpochMilli()
        assertEquals("memo", RecordingNaming.importTitle("C:\\Users\\me\\memo.wav", ts, shanghai))
        assertEquals("memo", RecordingNaming.importTitle("  memo.wav  ", ts, shanghai))
    }

    @Test
    fun importTitle_handlesNameThatIsOnlyExtensionOrDots() {
        val ts = Instant.parse("2026-12-28T08:30:05Z").toEpochMilli()
        val fallback = "Imported_20261228_163005"
        assertEquals(fallback, RecordingNaming.importTitle(".m4a", ts, shanghai, prefix = "Imported"))
        assertEquals(fallback, RecordingNaming.importTitle("..", ts, shanghai, prefix = "Imported"))
        assertEquals(fallback, RecordingNaming.importTitle("...", ts, shanghai, prefix = "Imported"))
    }

    @Test
    fun defaultTitle_epochZeroInUtc() {
        assertEquals("录音_19700101_000000", RecordingNaming.defaultTitle(0L, ZoneId.of("UTC")))
    }

    @Test
    fun uniqueTitle_trimsTrailingSpacesBeforeSuffix() {
        val base = "会".repeat(RecordingNaming.MAX_TITLE_LENGTH - 3) + "   "
        assertEquals(RecordingNaming.MAX_TITLE_LENGTH, base.length)

        val result = RecordingNaming.uniqueTitle(base, setOf(base))

        assertEquals("会".repeat(RecordingNaming.MAX_TITLE_LENGTH - 4) + " (2)", result)
        assertEquals(RecordingNaming.MAX_TITLE_LENGTH, result.length)
        assertIs<NameValidation.Valid>(RecordingNaming.validate(result))
    }

    @Test
    fun validate_currentTitleIgnoresSurroundingSpaces() {
        assertEquals(
            NameValidation.Valid("周会"),
            RecordingNaming.validate("  周会  ", existingTitles = setOf("周会"), currentTitle = "周会"),
        )
    }

    @Test
    fun validate_trimsBeforeMeasuringLength() {
        val trimmed = "字".repeat(RecordingNaming.MAX_TITLE_LENGTH - 2)
        val padded = " $trimmed  "

        val result = RecordingNaming.validate(padded)

        assertIs<NameValidation.Valid>(result)
        assertEquals(trimmed, result.title)
        assertTrue(padded.length > RecordingNaming.MAX_TITLE_LENGTH, "raw input exceeds the limit before trimming")
    }

    @Test
    fun importTitle_stripsNonAudioTrailingDotSegment() {
        val ts = Instant.parse("2026-12-28T08:30:05Z").toEpochMilli()
        assertEquals("meeting", RecordingNaming.importTitle("meeting.v2", ts, shanghai))
        assertEquals("meeting", RecordingNaming.importTitle("meeting.", ts, shanghai))
    }

    @Test
    fun importTitle_trimsOuterSpacesAndKeepsInnerSpaces() {
        val ts = Instant.parse("2026-12-28T08:30:05Z").toEpochMilli()
        assertEquals("周会 纪要", RecordingNaming.importTitle("  周会 纪要 .mp3  ", ts, shanghai))
    }

    @Test
    fun importTitle_fallsBackForControlCharactersInName() {
        val ts = Instant.parse("2026-12-28T08:30:05Z").toEpochMilli()
        val fallback = "Imported_20261228_163005"
        assertEquals(fallback, RecordingNaming.importTitle("会议\n纪要.mp3", ts, shanghai, prefix = "Imported"))
        assertEquals(fallback, RecordingNaming.importTitle("CON?.mp3", ts, shanghai, prefix = "Imported"))
    }

    @Test
    fun trimTitle_usesSuffixAndNumbersDuplicates() {
        assertEquals("会议 (剪辑)", RecordingNaming.trimTitle("会议", "剪辑", emptySet()))
        assertEquals("会议 (剪辑 2)", RecordingNaming.trimTitle("会议", "剪辑", setOf("会议 (剪辑)")))
        assertEquals(
            "会议 (剪辑 3)",
            RecordingNaming.trimTitle("会议", "剪辑", setOf("会议 (剪辑)", "会议 (剪辑 2)")),
        )
        assertEquals("Meeting (Trimmed)", RecordingNaming.trimTitle("Meeting", "Trimmed", setOf("Meeting")))
    }

    @Test
    fun trimTitle_keepsResultWithinMaximumLength() {
        val base = "长".repeat(RecordingNaming.MAX_TITLE_LENGTH)
        val first = RecordingNaming.trimTitle(base, "剪辑", emptySet())
        assertTrue(first.length <= RecordingNaming.MAX_TITLE_LENGTH)
        assertTrue(first.endsWith(" (剪辑)"))

        val second = RecordingNaming.trimTitle(base, "剪辑", setOf(first))
        assertTrue(second.length <= RecordingNaming.MAX_TITLE_LENGTH)
        assertTrue(second.endsWith(" (剪辑 2)"))
        assertTrue(second != first)
    }
}
