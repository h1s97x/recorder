package com.zenkit.recorder.domain.recording

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Chinese formatting helpers for durations, file sizes and recording dates. */
object RecordingFormatter {
    private val TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
    private val MONTH_DAY_TIME = DateTimeFormatter.ofPattern("M月d日 HH:mm", Locale.CHINA)
    private val FULL_DATE_TIME = DateTimeFormatter.ofPattern("yyyy年M月d日 HH:mm", Locale.CHINA)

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
        val kb = value / 1024.0
        if (kb < 1024.0) return oneDecimal(kb) + " KB"
        val mb = kb / 1024.0
        if (mb < 1024.0) return oneDecimal(mb) + " MB"
        return oneDecimal(mb / 1024.0) + " GB"
    }

    /** `今天 16:30` / `昨天 16:30` / `12月27日 16:30` / `2025年12月27日 16:30`. */
    fun formatDate(timestampMillis: Long, nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val dateTime = Instant.ofEpochMilli(timestampMillis).atZone(zone)
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val time = TIME_FORMAT.format(dateTime)
        return when (dateTime.toLocalDate()) {
            today -> "今天 $time"
            today.minusDays(1) -> "昨天 $time"
            else -> if (dateTime.year == today.year) {
                MONTH_DAY_TIME.format(dateTime)
            } else {
                FULL_DATE_TIME.format(dateTime)
            }
        }
    }

    private fun oneDecimal(value: Double): String = String.format(Locale.ROOT, "%.1f", value)
}
