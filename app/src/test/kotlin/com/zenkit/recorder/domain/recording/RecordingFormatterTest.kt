package com.zenkit.recorder.domain.recording

import java.time.ZoneId
import java.util.Locale
import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertEquals

class RecordingFormatterTest {

    private val zone = ZoneId.of("Asia/Shanghai")

    private fun millis(year: Int, month: Int, day: Int, hour: Int, minute: Int, second: Int = 0): Long =
        ZonedDateTime.of(year, month, day, hour, minute, second, 0, zone).toInstant().toEpochMilli()

    @Test
    fun formatDuration_zeroAndSubSecond() {
        assertEquals("00:00", RecordingFormatter.formatDuration(0L))
        assertEquals("00:00", RecordingFormatter.formatDuration(999L))
        assertEquals("00:00", RecordingFormatter.formatDuration(-500L))
    }

    @Test
    fun formatDuration_minutesAndSeconds() {
        assertEquals("00:01", RecordingFormatter.formatDuration(1_000L))
        assertEquals("01:01", RecordingFormatter.formatDuration(61_000L))
        assertEquals("00:59", RecordingFormatter.formatDuration(59_999L))
        assertEquals("59:59", RecordingFormatter.formatDuration(3_599_000L))
    }

    @Test
    fun formatDuration_hoursUseLongForm() {
        assertEquals("1:00:00", RecordingFormatter.formatDuration(3_600_000L))
        assertEquals("1:01:01", RecordingFormatter.formatDuration(3_661_000L))
        assertEquals("10:00:00", RecordingFormatter.formatDuration(36_000_000L))
    }

    @Test
    fun formatSize_bytes() {
        assertEquals("0 B", RecordingFormatter.formatSize(0L))
        assertEquals("512 B", RecordingFormatter.formatSize(512L))
        assertEquals("1023 B", RecordingFormatter.formatSize(1023L))
        assertEquals("0 B", RecordingFormatter.formatSize(-10L))
    }

    @Test
    fun formatSize_binaryUnits() {
        assertEquals("1.0 KB", RecordingFormatter.formatSize(1024L))
        assertEquals("1.5 KB", RecordingFormatter.formatSize(1536L))
        assertEquals("1.0 MB", RecordingFormatter.formatSize(1024L * 1024L))
        assertEquals("3.4 MB", RecordingFormatter.formatSize(3_565_158L))
        assertEquals("1.0 GB", RecordingFormatter.formatSize(1024L * 1024L * 1024L))
        assertEquals("2.5 GB", RecordingFormatter.formatSize(2_684_354_560L))
    }

    @Test
    fun formatDuration_largeHoursAndExtremeInput() {
        assertEquals("60:00:00", RecordingFormatter.formatDuration(216_000_000L))
        assertEquals("100:00:00", RecordingFormatter.formatDuration(360_000_000L))
        assertEquals("00:00", RecordingFormatter.formatDuration(Long.MIN_VALUE))
    }

    @Test
    fun formatSize_promotesUnitInsteadOfRoundingUpTo1024() {
        assertEquals("1023 B", RecordingFormatter.formatSize(1023L))
        assertEquals("1023.5 KB", RecordingFormatter.formatSize(1024L * 1024L - 512L))
        assertEquals("1.0 MB", RecordingFormatter.formatSize(1024L * 1024L - 1L))
        assertEquals("1023.5 MB", RecordingFormatter.formatSize(1024L * 1024L * 1024L - 512L * 1024L))
        assertEquals("1.0 GB", RecordingFormatter.formatSize(1024L * 1024L * 1024L - 1L))
    }

    @Test
    fun formatSize_extremeValuesStaySafe() {
        assertEquals("0 B", RecordingFormatter.formatSize(Long.MIN_VALUE))
        assertEquals("8192.0 GB", RecordingFormatter.formatSize(8L * 1024L * 1024L * 1024L * 1024L))
    }

    @Test
    fun formatDate_leapDayAndYearBoundary() {
        assertEquals(
            "昨天 23:59",
            RecordingFormatter.formatDate(millis(2024, 2, 29, 23, 59), millis(2024, 3, 1, 0, 5), zone),
        )
        assertEquals(
            "2月29日 08:00",
            RecordingFormatter.formatDate(millis(2024, 2, 29, 8, 0), millis(2024, 3, 2, 12, 0), zone),
        )
        assertEquals(
            "Feb 29, 2024 08:00",
            RecordingFormatter.formatDate(millis(2024, 2, 29, 8, 0), millis(2025, 3, 2, 12, 0), zone, Locale.US),
        )
    }

    @Test
    fun formatDate_englishYesterdayAcrossYearBoundary() {
        val now = millis(2026, 1, 1, 0, 30)
        assertEquals(
            "Yesterday 23:45",
            RecordingFormatter.formatDate(millis(2025, 12, 31, 23, 45), now, zone, Locale.US),
        )
    }

    @Test
    fun formatDate_today() {
        val now = millis(2026, 12, 28, 16, 30)
        assertEquals("今天 09:05", RecordingFormatter.formatDate(millis(2026, 12, 28, 9, 5), now, zone))
        assertEquals("今天 16:30", RecordingFormatter.formatDate(now, now, zone))
    }

    @Test
    fun formatDate_yesterdayAcrossMidnight() {
        val now = millis(2026, 12, 28, 0, 10)
        assertEquals("昨天 23:59", RecordingFormatter.formatDate(millis(2026, 12, 27, 23, 59), now, zone))
    }

    @Test
    fun formatDate_earlierThisYear() {
        val now = millis(2026, 12, 28, 16, 30)
        assertEquals("3月5日 08:07", RecordingFormatter.formatDate(millis(2026, 3, 5, 8, 7), now, zone))
    }

    @Test
    fun formatDate_previousYearIncludesYear() {
        val now = millis(2026, 1, 2, 12, 0)
        assertEquals("2025年12月31日 12:00", RecordingFormatter.formatDate(millis(2025, 12, 31, 12, 0), now, zone))
    }

    @Test
    fun formatDate_futureTimestampStillFormatsAsMonthDay() {
        val now = millis(2026, 12, 28, 16, 30)
        assertEquals("12月29日 08:00", RecordingFormatter.formatDate(millis(2026, 12, 29, 8, 0), now, zone))
    }

    @Test
    fun formatDate_englishTodayAndYesterday() {
        val now = millis(2026, 12, 28, 16, 30)
        assertEquals("Today 09:05", RecordingFormatter.formatDate(millis(2026, 12, 28, 9, 5), now, zone, Locale.US))
        assertEquals("Yesterday 23:59", RecordingFormatter.formatDate(millis(2026, 12, 27, 23, 59), now, zone, Locale.ENGLISH))
    }

    @Test
    fun formatDate_englishSameYearAndPreviousYear() {
        val now = millis(2026, 12, 28, 16, 30)
        assertEquals("Mar 5 08:07", RecordingFormatter.formatDate(millis(2026, 3, 5, 8, 7), now, zone, Locale.US))
        assertEquals("Dec 31, 2025 12:00", RecordingFormatter.formatDate(millis(2025, 12, 31, 12, 0), now, zone, Locale.UK))
        assertEquals("Dec 29 08:00", RecordingFormatter.formatDate(millis(2026, 12, 29, 8, 0), now, zone, Locale.US))
    }

    @Test
    fun formatDate_zhLocaleKeepsChineseStyle() {
        val now = millis(2026, 12, 28, 16, 30)
        assertEquals("今天 09:05", RecordingFormatter.formatDate(millis(2026, 12, 28, 9, 5), now, zone, Locale.SIMPLIFIED_CHINESE))
    }

    @Test
    fun formatSize_roundUpBoundaryAt1023Point95() {
        // 1023.95 * 1024 = 1_048_524.8 -> 1_048_525 bytes is the first value that would print 1024.0 KB.
        assertEquals("1.0 MB", RecordingFormatter.formatSize(1_048_525L))
        assertEquals("1023.9 KB", RecordingFormatter.formatSize(1_048_524L))
        // 1023.95 * 1024 * 1024 = 1_073_689_395.2 -> 1_073_689_396 bytes is the first that would print 1024.0 MB.
        assertEquals("1.0 GB", RecordingFormatter.formatSize(1_073_689_396L))
        assertEquals("1023.9 MB", RecordingFormatter.formatSize(1_073_689_395L))
    }

    @Test
    fun formatDuration_millisecondBoundaryBeforeHour() {
        assertEquals("59:59", RecordingFormatter.formatDuration(3_599_999L))
        assertEquals("1:00:00", RecordingFormatter.formatDuration(3_600_000L))
    }

    @Test
    fun formatDate_unknownLocaleFallsBackToEnglishStyle() {
        val now = millis(2026, 12, 28, 16, 30)
        assertEquals("Today 09:05", RecordingFormatter.formatDate(millis(2026, 12, 28, 9, 5), now, zone, Locale.ROOT))
        assertEquals("Mar 5 08:07", RecordingFormatter.formatDate(millis(2026, 3, 5, 8, 7), now, zone, Locale.ROOT))
    }

    @Test
    fun formatSize_promotesOnlyOnceThresholdIsReached() {
        assertEquals("1023.0 KB", RecordingFormatter.formatSize(1023L * 1024L))
        assertEquals("1.0 MB", RecordingFormatter.formatSize(1025L * 1024L))
        assertEquals("1023.0 MB", RecordingFormatter.formatSize(1023L * 1024L * 1024L))
        assertEquals("1.0 GB", RecordingFormatter.formatSize(1025L * 1024L * 1024L))
    }

    @Test
    fun formatDate_chineseYesterdayAcrossYearBoundary() {
        val now = millis(2026, 1, 1, 0, 30)
        assertEquals("昨天 23:45", RecordingFormatter.formatDate(millis(2025, 12, 31, 23, 45), now, zone))
    }

    @Test
    fun formatDate_firstDayOfYearWithinSameYearShowsMonthDay() {
        val now = millis(2026, 1, 3, 9, 0)
        assertEquals("1月1日 23:59", RecordingFormatter.formatDate(millis(2026, 1, 1, 23, 59), now, zone))
        assertEquals("Jan 1 23:59", RecordingFormatter.formatDate(millis(2026, 1, 1, 23, 59), now, zone, Locale.US))
    }
}
