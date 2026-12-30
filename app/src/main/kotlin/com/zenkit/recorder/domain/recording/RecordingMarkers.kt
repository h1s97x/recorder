package com.zenkit.recorder.domain.recording

/**
 * Marker (bookmark) timestamps in milliseconds from the start of a recording. Markers are kept
 * sorted and de-duplicated, and persist as comma-separated longs in a `.marks` sidecar.
 */
object RecordingMarkers {
    /** Inserts [positionMs] keeping the list sorted; returns the same list when already present. */
    fun add(markers: List<Long>, positionMs: Long): List<Long> {
        val clamped = positionMs.coerceAtLeast(0L)
        if (clamped in markers) return markers
        return (markers + clamped).sorted()
    }

    fun encode(markers: List<Long>): String =
        markers.filter { it >= 0L }.distinct().sorted().joinToString(",")

    fun decode(text: String?): List<Long> {
        if (text.isNullOrBlank()) return emptyList()
        return text
            .split(',', '\n', '\r', ' ', '\t')
            .mapNotNull { it.trim().toLongOrNull() }
            .filter { it >= 0L }
            .distinct()
            .sorted()
    }

    /** Moves every marker by [deltaMs] (negative shifts toward zero), dropping negatives. */
    fun shift(markers: List<Long>, deltaMs: Long): List<Long> =
        markers.map { it + deltaMs }.filter { it >= 0L }.distinct().sorted()

    /** Markers inside `[startMs, endMs]`, re-based so [startMs] becomes zero. */
    fun within(markers: List<Long>, startMs: Long, endMs: Long): List<Long> =
        markers.filter { it in startMs..endMs }.map { it - startMs }.distinct().sorted()
}
