package com.zenkit.recorder.domain.recording

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StorageAdvisoryTest {

    @Test
    fun from_rejectsMissingOrNegativeEstimates() {
        assertNull(StorageAdvisory.from(null))
        assertNull(StorageAdvisory.from(-1L))
        assertNull(StorageAdvisory.from(Long.MIN_VALUE))
    }

    @Test
    fun from_keepsNonNegativeEstimates() {
        assertEquals(0L, StorageAdvisory.from(0L)?.usableBytes)
        assertEquals(123_456_789L, StorageAdvisory.from(123_456_789L)?.usableBytes)
    }

    @Test
    fun lowSpace_isTrueStrictlyBelowThreshold() {
        val threshold = StorageAdvisory.LOW_SPACE_THRESHOLD_BYTES
        assertTrue(StorageAdvisory.from(0L)!!.lowSpace)
        assertTrue(StorageAdvisory.from(threshold - 1L)!!.lowSpace)
        assertFalse(StorageAdvisory.from(threshold)!!.lowSpace)
        assertFalse(StorageAdvisory.from(threshold * 4L)!!.lowSpace)
    }
}
