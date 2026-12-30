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

/** Output container/codec for new recordings; [extension] is used for the reserved file name. */
enum class RecordingFormat(val extension: String) {
    /** AAC in an MPEG-4 container: compact and broadly compatible. */
    M4A(".m4a"),

    /** Uncompressed 16-bit PCM WAV: lossless and much larger. */
    WAV(".wav");

    companion object {
        /** Looks up a persisted format by its enum name, falling back to [M4A]. */
        fun fromName(name: String?): RecordingFormat = entries.firstOrNull { it.name == name } ?: M4A
    }
}

/** Sample-rate choices applied to new recordings. */
enum class RecordingSampleRate(val hz: Int) {
    HZ_44100(44_100),
    HZ_48000(48_000);

    companion object {
        /** Looks up a persisted sample rate by its frequency, falling back to [HZ_44100]. */
        fun fromHz(hz: Int?): RecordingSampleRate = entries.firstOrNull { it.hz == hz } ?: HZ_44100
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
    val format: RecordingFormat = RecordingFormat.M4A,
    val sampleRate: RecordingSampleRate = RecordingSampleRate.HZ_44100,
)
