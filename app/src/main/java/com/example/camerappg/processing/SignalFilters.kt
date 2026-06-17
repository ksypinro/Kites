package com.example.camerappg.processing

import kotlin.math.sqrt

object SignalFilters {
    fun normalize(values: List<Double>): List<Double> {
        if (values.isEmpty()) return emptyList()

        val mean = values.average()
        val variance = values
            .map { value -> (value - mean) * (value - mean) }
            .average()
        val std = sqrt(variance)

        if (std == 0.0 || std.isNaN()) {
            return values.map { 0.0 }
        }

        return values.map { value -> (value - mean) / std }
    }

    fun movingAverage(
        values: List<Double>,
        windowSize: Int
    ): List<Double> {
        if (values.isEmpty()) return emptyList()
        if (windowSize <= 1) return values

        val output = MutableList(values.size) { 0.0 }
        val halfWindow = windowSize / 2

        for (i in values.indices) {
            val start = maxOf(0, i - halfWindow)
            val end = minOf(values.lastIndex, i + halfWindow)

            var sum = 0.0
            var count = 0
            for (j in start..end) {
                sum += values[j]
                count++
            }

            output[i] = if (count == 0) 0.0 else sum / count
        }

        return output
    }
}

