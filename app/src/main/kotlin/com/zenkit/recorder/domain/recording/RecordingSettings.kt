package com.zenkit.recorder.domain.recording

/** AAC bit-rate choices offered on the settings page; applied to new recordings only. */
enum class RecordingQuality(val bitRate: Int) {
    STANDARD(128_000),
    HIGH(192_000);

    companion object {
        /** Looks up a persisted quality by its enum name, falling back to [STANDARD]. */
        fun fromName(name: String?): RecordingQuality = entries.firstOrNull { it.name == name } ?: STANDARD
    }
}

/** Upper bound for a single recording; [UNLIMITED] never auto-stops. */
enum class RecordingDurationLimit(val minutes: Int) {
    UNLIMITED(0),
    MIN_5(5),
    MIN_10(10),
    MIN_30(30),
    MIN_60(60);

    val durationMs: Long get() = minutes * 60_000L

    companion object {
        /** Looks up a persisted limit by its minutes, falling back to [UNLIMITED]. */
        fun fromMinutes(minutes: Int?): RecordingDurationLimit =
            entries.firstOrNull { it.minutes == minutes } ?: UNLIMITED
    }
}

/** User preferences that change how new recordings are captured. */
data class RecordingSettings(
    val quality: RecordingQuality = RecordingQuality.STANDARD,
    val durationLimit: RecordingDurationLimit = RecordingDurationLimit.UNLIMITED,
)
