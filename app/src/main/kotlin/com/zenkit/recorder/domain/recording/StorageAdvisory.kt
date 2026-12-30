package com.zenkit.recorder.domain.recording

/**
 * Available space in the recordings directory plus whether the device is running low, so the
 * recorder screen can warn before a long recording fills the remaining storage.
 */
data class StorageAdvisory(val usableBytes: Long) {
    val lowSpace: Boolean get() = usableBytes < LOW_SPACE_THRESHOLD_BYTES

    companion object {
        /** Below this much free space the recorder screen shows a warning instead of a plain hint. */
        const val LOW_SPACE_THRESHOLD_BYTES = 500L * 1024L * 1024L

        /** Builds an advisory from a raw byte estimate; unknown or negative values yield null. */
        fun from(usableBytes: Long?): StorageAdvisory? =
            if (usableBytes == null || usableBytes < 0L) null else StorageAdvisory(usableBytes)
    }
}
