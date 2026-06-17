package com.example.camerappg.processing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SignalFiltersTest {
    @Test
    fun normalize_emptyInput_returnsEmptyList() {
        assertTrue(SignalFilters.normalize(emptyList()).isEmpty())
    }

    @Test
    fun normalize_flatSignal_returnsZeros() {
        val normalized = SignalFilters.normalize(listOf(4.0, 4.0, 4.0))

        assertEquals(listOf(0.0, 0.0, 0.0), normalized)
    }

    @Test
    fun normalize_regularSignal_hasNearZeroMean() {
        val normalized = SignalFilters.normalize(listOf(1.0, 2.0, 3.0, 4.0))

        assertEquals(0.0, normalized.average(), 0.000001)
    }

    @Test
    fun movingAverage_preservesInputLengthAndHandlesEdges() {
        val smoothed = SignalFilters.movingAverage(
            values = listOf(1.0, 2.0, 3.0),
            windowSize = 3
        )

        assertEquals(3, smoothed.size)
        assertEquals(1.5, smoothed.first(), 0.000001)
        assertEquals(2.0, smoothed[1], 0.000001)
        assertEquals(2.5, smoothed.last(), 0.000001)
    }
}

