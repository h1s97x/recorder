package com.zenkit.recorder.domain.recording

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Formatting helpers for durations, file sizes and recording dates (Chinese and English). */
object RecordingFormatter {
    private val TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
    private val MONTH_DAY_TIME_ZH = DateTimeFormatter.ofPattern("M月d日 HH:mm", Locale.CHINA)
    private val FULL_DATE_TIME_ZH = DateTimeFormatter.ofPattern("yyyy年M月d日 HH:mm", Locale.CHINA)
    private val MONTH_DAY_TIME_EN = DateTimeFormatter.ofPattern("MMM d HH:mm", Locale.ENGLISH)
    private val FULL_DATE_TIME_EN = DateTimeFormatter.ofPattern("MMM d, yyyy HH:mm", Locale.ENGLISH)

    /** `mm:ss`, or `h:mm:ss` once the duration reaches one hour. Whole seconds, floored. */
    fun formatDuration(millis: Long): String {
        val totalSeconds = millis.coerceAtLeast(0L) / 1000L
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
        }
    }

    /** Binary units with one decimal place: `512 B`, `12.3 KB`, `3.4 MB`, `1.2 GB`. */
    fun formatSize(bytes: Long): String {
        val value = bytes.coerceAtLeast(0L)
        if (value < 1024L) return "$value B"
        var scaled = value / 1024.0
        var index = 0
        // Promote a unit early when one decimal place would round the value up to `1024.0`.
        while (index < SIZE_UNITS.lastIndex && scaled >= UNIT_ROUND_UP) {
            scaled /= 1024.0
            index++
        }
        return oneDecimal(scaled) + " " + SIZE_UNITS[index]
    }

    /**
     * Chinese (`今天 16:30` / `昨天 16:30` / `12月27日 16:30` / `2025年12月27日 16:30`) for `zh`
     * locales, English (`Today 16:30` / `Yesterday 16:30` / `Dec 27 16:30` / `Dec 27, 2025 16:30`)
     * otherwise.
     */
    fun formatDate(
        timestampMillis: Long,
        nowMillis: Long,
        zone: ZoneId = ZoneId.systemDefault(),
        locale: Locale = Locale.CHINA,
    ): String {
        val dateTime = Instant.ofEpochMilli(timestampMillis).atZone(zone)
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val time = TIME_FORMAT.format(dateTime)
        val chinese = locale.language == "zh"
        val sameYear = dateTime.year == today.year
        return when (dateTime.toLocalDate()) {
            today -> if (chinese) "今天 $time" else "Today $time"
            today.minusDays(1) -> if (chinese) "昨天 $time" else "Yesterday $time"
            else -> when {
                chinese && sameYear -> MONTH_DAY_TIME_ZH.format(dateTime)
                chinese -> FULL_DATE_TIME_ZH.format(dateTime)
                sameYear -> MONTH_DAY_TIME_EN.format(dateTime)
                else -> FULL_DATE_TIME_EN.format(dateTime)
            }
        }
    }

    private const val UNIT_ROUND_UP = 1023.95
    private val SIZE_UNITS = listOf("KB", "MB", "GB")

    private fun oneDecimal(value: Double): String = String.format(Locale.ROOT, "%.1f", value)
}
