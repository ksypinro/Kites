package com.example.camerappg.processing

import com.example.camerappg.model.Peak
import com.example.camerappg.model.PpgResult
import com.example.camerappg.model.PpgSample
import com.example.camerappg.model.SignalChannel

class PpgProcessor {
    fun process(
        samples: List<PpgSample>,
        signalChannel: SignalChannel = SignalChannel.Brightness
    ): PpgResult {
        val times = samples.map { sample -> sample.timeMs }
        val raw = samples.map { sample -> signalChannel.valueFrom(sample) }
        val normalized = SignalFilters.normalize(raw)
        val smoothed = SignalFilters.movingAverage(
            values = normalized,
            windowSize = SMOOTHING_WINDOW_SIZE
        )
        val peaks = PeakDetector.detectPeaks(
            signal = smoothed,
            timesMs = times
        )
        val heartRateBpm = calculateHeartRate(peaks)
        val qualityScore = SignalQualityEstimator.estimate(
            signal = smoothed,
            peaks = peaks
        )

        return PpgResult(
            heartRateBpm = heartRateBpm,
            rawSignal = raw,
            normalizedSignal = normalized,
            smoothedSignal = smoothed,
            peaks = peaks,
            qualityScore = qualityScore,
            signalChannel = signalChannel
        )
    }

    private fun calculateHeartRate(peaks: List<Peak>): Double? {
        if (peaks.size < MIN_PEAKS_FOR_HEART_RATE) return null

        val validIntervals = peaks
            .zipWithNext { previous, next -> next.timeMs - previous.timeMs }
            .filter { interval -> interval in MIN_INTERVAL_MS..MAX_INTERVAL_MS }

        if (validIntervals.size < MIN_VALID_INTERVALS) return null

        val averageIntervalMs = validIntervals.average()
        if (averageIntervalMs <= 0.0) return null

        return MILLIS_PER_MINUTE / averageIntervalMs
    }

    private companion object {
        const val SMOOTHING_WINDOW_SIZE = 5
        const val MIN_PEAKS_FOR_HEART_RATE = 3
        const val MIN_VALID_INTERVALS = 2
        const val MIN_INTERVAL_MS = 333L
        const val MAX_INTERVAL_MS = 1_500L
        const val MILLIS_PER_MINUTE = 60_000.0
    }
}
