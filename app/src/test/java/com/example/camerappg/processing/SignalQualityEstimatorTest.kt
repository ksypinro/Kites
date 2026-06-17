package com.example.camerappg.processing

import com.example.camerappg.model.Peak
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SignalQualityEstimatorTest {
    @Test
    fun estimate_shortSignal_returnsZero() {
        val score = SignalQualityEstimator.estimate(
            signal = List(20) { 0.0 },
            peaks = emptyList()
        )

        assertEquals(0.0, score, 0.000001)
    }

    @Test
    fun estimate_tooFewPeaks_returnsZero() {
        val score = SignalQualityEstimator.estimate(
            signal = List(300) { index -> if (index % 2 == 0) 1.0 else -1.0 },
            peaks = listOf(Peak(10, 100L, 1.0))
        )

        assertEquals(0.0, score, 0.000001)
    }

    @Test
    fun estimate_regularIntervals_returnsHighScore() {
        val signal = List(300) { index -> if (index % 20 == 0) 1.0 else -1.0 }
        val peaks = listOf(
            Peak(20, 1_000L, 1.0),
            Peak(40, 1_800L, 1.0),
            Peak(60, 2_600L, 1.0),
            Peak(80, 3_400L, 1.0),
            Peak(100, 4_200L, 1.0)
        )

        val score = SignalQualityEstimator.estimate(signal, peaks)

        assertTrue(score > 0.9)
    }
}

