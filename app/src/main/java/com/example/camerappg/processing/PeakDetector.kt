package com.example.camerappg.processing

import com.example.camerappg.model.Peak

object PeakDetector {
    fun detectPeaks(
        signal: List<Double>,
        timesMs: List<Long>,
        threshold: Double = DEFAULT_THRESHOLD,
        minDistanceMs: Long = DEFAULT_MIN_DISTANCE_MS
    ): List<Peak> {
        if (signal.size < 3 || signal.size != timesMs.size) return emptyList()

        val peaks = mutableListOf<Peak>()

        for (i in 1 until signal.lastIndex) {
            val isLocalMax = signal[i] > signal[i - 1] && signal[i] > signal[i + 1]
            val isAboveThreshold = signal[i] > threshold

            if (!isLocalMax || !isAboveThreshold) continue

            val candidate = Peak(
                index = i,
                timeMs = timesMs[i],
                value = signal[i]
            )

            if (peaks.isEmpty()) {
                peaks.add(candidate)
                continue
            }

            val lastPeak = peaks.last()
            if (candidate.timeMs - lastPeak.timeMs >= minDistanceMs) {
                peaks.add(candidate)
            } else if (candidate.value > lastPeak.value) {
                peaks[peaks.lastIndex] = candidate
            }
        }

        return peaks
    }

    const val DEFAULT_THRESHOLD = 0.5
    const val DEFAULT_MIN_DISTANCE_MS = 300L
}

