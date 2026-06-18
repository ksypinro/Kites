package com.example.camerappg.processing

import com.example.camerappg.model.PpgSample
import com.example.camerappg.model.SignalChannel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class PpgProcessorTest {
    private val processor = PpgProcessor()

    @Test
    fun process_emptySamples_returnsSafeEmptyResult() {
        val result = processor.process(emptyList())

        assertNull(result.heartRateBpm)
        assertTrue(result.rawSignal.isEmpty())
        assertTrue(result.normalizedSignal.isEmpty())
        assertTrue(result.smoothedSignal.isEmpty())
        assertTrue(result.peaks.isEmpty())
        assertEquals(0.0, result.qualityScore, 0.000001)
    }

    @Test
    fun process_flatSamples_returnsNoHeartRateAndLowQuality() {
        val samples = List(300) { index ->
            PpgSample(
                timeMs = index * 33L,
                brightness = 100.0
            )
        }

        val result = processor.process(samples)

        assertNull(result.heartRateBpm)
        assertTrue(result.peaks.isEmpty())
        assertEquals(0.0, result.qualityScore, 0.000001)
    }

    @Test
    fun process_periodicSamples_estimatesPlausibleHeartRate() {
        val samples = List(900) { index ->
            val timeMs = index * 33L
            val seconds = timeMs / 1_000.0
            val brightness = 100.0 + 10.0 * sin(2.0 * PI * 1.25 * seconds)
            PpgSample(
                timeMs = timeMs,
                brightness = brightness
            )
        }

        val result = processor.process(samples)

        assertTrue(result.peaks.size >= 20)
        assertTrue(result.heartRateBpm != null)
        assertEquals(75.0, result.heartRateBpm ?: 0.0, 5.0)
        assertTrue(result.qualityScore > 0.5)
    }

    @Test
    fun process_selectedChannel_usesRequestedSampleValue() {
        val samples = listOf(
            PpgSample(timeMs = 0L, brightness = 1.0, red = 10.0, green = 20.0, blue = 30.0),
            PpgSample(timeMs = 33L, brightness = 2.0, red = 11.0, green = 21.0, blue = 31.0)
        )

        val result = processor.process(
            samples = samples,
            signalChannel = SignalChannel.Green
        )

        assertEquals(SignalChannel.Green, result.signalChannel)
        assertEquals(listOf(20.0, 21.0), result.rawSignal)
    }
}
