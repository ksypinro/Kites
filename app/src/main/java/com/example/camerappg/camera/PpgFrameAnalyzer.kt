package com.example.camerappg.camera

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.example.camerappg.model.PpgSample

class PpgFrameAnalyzer(
    private val isRecording: () -> Boolean,
    private val onSample: (PpgSample) -> Unit
) : ImageAnalysis.Analyzer {
    @Volatile
    private var recordingStartTimeNs: Long = 0L

    fun resetSession() {
        recordingStartTimeNs = 0L
    }

    override fun analyze(imageProxy: ImageProxy) {
        try {
            if (!isRecording()) return

            val timeNs = imageProxy.imageInfo.timestamp
            if (recordingStartTimeNs == 0L) {
                recordingStartTimeNs = timeNs
            }

            val brightness = extractMeanBrightness(imageProxy) ?: return
            val timeMs = (timeNs - recordingStartTimeNs) / NANOS_PER_MILLI

            onSample(
                PpgSample(
                    timeMs = timeMs,
                    brightness = brightness
                )
            )
        } finally {
            imageProxy.close()
        }
    }

    private fun extractMeanBrightness(imageProxy: ImageProxy): Double? {
        val yPlane = imageProxy.planes.firstOrNull() ?: return null
        val buffer = yPlane.buffer.duplicate()
        val rowStride = yPlane.rowStride
        val pixelStride = yPlane.pixelStride
        val width = imageProxy.width
        val height = imageProxy.height

        if (width <= 0 || height <= 0 || pixelStride <= 0) return null

        var sum = 0L
        var count = 0
        val limit = buffer.limit()

        for (row in 0 until height) {
            val rowStart = row * rowStride
            for (col in 0 until width) {
                val index = rowStart + col * pixelStride
                if (index >= limit) break

                sum += buffer.get(index).toInt() and 0xFF
                count++
            }
        }

        if (count == 0) return null
        return sum.toDouble() / count.toDouble()
    }

    private companion object {
        const val NANOS_PER_MILLI = 1_000_000L
    }
}

