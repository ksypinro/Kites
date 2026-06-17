package com.example.camerappg.processing

import com.example.camerappg.model.Peak
import kotlin.math.sqrt

object SignalQualityEstimator {
    fun estimate(
        signal: List<Double>,
        peaks: List<Peak>
    ): Double {
        if (signal.size < MIN_SAMPLE_COUNT) return 0.0
        if (peaks.size < MIN_PEAK_COUNT) return 0.0

        val max = signal.maxOrNull() ?: return 0.0
        val min = signal.minOrNull() ?: return 0.0
        val amplitude = max - min

        if (amplitude < MIN_AMPLITUDE) return 0.1

        val intervals = peaks
            .zipWithNext { previous, next -> next.timeMs - previous.timeMs }

        if (intervals.size < MIN_INTERVAL_COUNT) return 0.2

        val mean = intervals.average()
        if (mean <= 0.0) return 0.0

        val variance = intervals
            .map { interval ->
                val delta = interval.toDouble() - mean
                delta * delta
            }
            .average()
        val std = sqrt(variance)
        val consistency = 1.0 - (std / mean).coerceIn(0.0, 1.0)

        return consistency.coerceIn(0.0, 1.0)
    }

    private const val MIN_SAMPLE_COUNT = 300
    private const val MIN_PEAK_COUNT = 5
    private const val MIN_INTERVAL_COUNT = 3
    private const val MIN_AMPLITUDE = 0.2
}
