package com.zenkit.recorder.domain.recording

import kotlin.test.Test
import kotlin.test.assertEquals

class RecordingSettingsTest {

    @Test
    fun quality_carriesBitRateAndFallsBackToStandard() {
        assertEquals(128_000, RecordingQuality.STANDARD.bitRate)
        assertEquals(192_000, RecordingQuality.HIGH.bitRate)
        assertEquals(RecordingQuality.STANDARD, RecordingQuality.fromName(null))
        assertEquals(RecordingQuality.STANDARD, RecordingQuality.fromName("LOW"))
        for (quality in RecordingQuality.entries) {
            assertEquals(quality, RecordingQuality.fromName(quality.name))
        }
    }

    @Test
    fun qualityBitRates_areDistinctAndAscending() {
        val bitRates = RecordingQuality.entries.map { it.bitRate }
        assertEquals(bitRates.sorted(), bitRates)
        assertEquals(bitRates.size, bitRates.toSet().size)
    }

    @Test
    fun durationLimit_mapsMinutesToDurationAndFallsBackToUnlimited() {
        assertEquals(0L, RecordingDurationLimit.UNLIMITED.durationMs)
        assertEquals(5 * 60_000L, RecordingDurationLimit.MIN_5.durationMs)
        assertEquals(10 * 60_000L, RecordingDurationLimit.MIN_10.durationMs)
        assertEquals(30 * 60_000L, RecordingDurationLimit.MIN_30.durationMs)
        assertEquals(60 * 60_000L, RecordingDurationLimit.MIN_60.durationMs)
        assertEquals(RecordingDurationLimit.UNLIMITED, RecordingDurationLimit.fromMinutes(null))
        assertEquals(RecordingDurationLimit.UNLIMITED, RecordingDurationLimit.fromMinutes(7))
        assertEquals(RecordingDurationLimit.UNLIMITED, RecordingDurationLimit.fromMinutes(-5))
        for (limit in RecordingDurationLimit.entries) {
            assertEquals(limit, RecordingDurationLimit.fromMinutes(limit.minutes))
        }
    }

    @Test
    fun defaults_areStandardQualityWithoutDurationLimit() {
        val settings = RecordingSettings()
        assertEquals(RecordingQuality.STANDARD, settings.quality)
        assertEquals(RecordingDurationLimit.UNLIMITED, settings.durationLimit)
        assertEquals(5, RecordingDurationLimit.entries.size)
    }
}
