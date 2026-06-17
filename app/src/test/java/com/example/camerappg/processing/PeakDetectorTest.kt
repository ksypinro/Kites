package com.example.camerappg.processing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PeakDetectorTest {
    @Test
    fun detectPeaks_flatSignal_returnsEmptyList() {
        val peaks = PeakDetector.detectPeaks(
            signal = listOf(0.0, 0.0, 0.0),
            timesMs = listOf(0L, 100L, 200L)
        )

        assertTrue(peaks.isEmpty())
    }

    @Test
    fun detectPeaks_simpleSignal_returnsExpectedPeaks() {
        val peaks = PeakDetector.detectPeaks(
            signal = listOf(0.0, 1.0, 0.0, 0.0, 1.2, 0.0),
            timesMs = listOf(0L, 400L, 800L, 1_200L, 1_600L, 2_000L),
            threshold = 0.5,
            minDistanceMs = 300L
        )

        assertEquals(2, peaks.size)
        assertEquals(1, peaks[0].index)
        assertEquals(4, peaks[1].index)
    }

    @Test
    fun detectPeaks_tooClosePeaks_keepsHigherPeak() {
        val peaks = PeakDetector.detectPeaks(
            signal = listOf(0.0, 1.0, 0.0, 1.4, 0.0),
            timesMs = listOf(0L, 400L, 500L, 550L, 700L),
            threshold = 0.5,
            minDistanceMs = 300L
        )

        assertEquals(1, peaks.size)
        assertEquals(3, peaks.first().index)
        assertEquals(1.4, peaks.first().value, 0.000001)
    }
}

