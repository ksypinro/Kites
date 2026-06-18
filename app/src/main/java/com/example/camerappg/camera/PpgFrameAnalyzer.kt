package com.example.camerappg.camera

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.example.camerappg.model.PpgSample
import kotlin.math.roundToInt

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

            val channels = extractChannelMeans(imageProxy) ?: return
            val timeMs = (timeNs - recordingStartTimeNs) / NANOS_PER_MILLI

            onSample(
                PpgSample(
                    timeMs = timeMs,
                    brightness = channels.brightness,
                    red = channels.red,
                    green = channels.green,
                    blue = channels.blue
                )
            )
        } finally {
            imageProxy.close()
        }
    }

    private fun extractChannelMeans(imageProxy: ImageProxy): ChannelMeans? {
        val yPlane = imageProxy.planes.getOrNull(Y_PLANE_INDEX) ?: return null
        val uPlane = imageProxy.planes.getOrNull(U_PLANE_INDEX)
        val vPlane = imageProxy.planes.getOrNull(V_PLANE_INDEX)
        val yBuffer = yPlane.buffer.duplicate()
        val uBuffer = uPlane?.buffer?.duplicate()
        val vBuffer = vPlane?.buffer?.duplicate()
        val width = imageProxy.width
        val height = imageProxy.height

        if (width <= 0 || height <= 0 || yPlane.pixelStride <= 0) return null

        val sampleStep = maxOf(1, minOf(width, height) / RGB_SAMPLE_TARGET)
        val yLimit = yBuffer.limit()
        val uLimit = uBuffer?.limit() ?: 0
        val vLimit = vBuffer?.limit() ?: 0
        var brightnessSum = 0L
        var brightnessCount = 0
        var redSum = 0L
        var greenSum = 0L
        var blueSum = 0L
        var rgbCount = 0

        var row = 0
        while (row < height) {
            val yRowStart = row * yPlane.rowStride
            var col = 0
            while (col < width) {
                val yIndex = yRowStart + col * yPlane.pixelStride
                if (yIndex < yLimit) {
                    val yValue = yBuffer.get(yIndex).toInt() and 0xFF
                    brightnessSum += yValue
                    brightnessCount++

                    if (
                        uPlane != null &&
                        vPlane != null &&
                        uBuffer != null &&
                        vBuffer != null &&
                        uPlane.pixelStride > 0 &&
                        vPlane.pixelStride > 0
                    ) {
                        val uvRow = row / 2
                        val uvCol = col / 2
                        val uIndex = uvRow * uPlane.rowStride + uvCol * uPlane.pixelStride
                        val vIndex = uvRow * vPlane.rowStride + uvCol * vPlane.pixelStride
                        if (uIndex < uLimit && vIndex < vLimit) {
                            val uValue = (uBuffer.get(uIndex).toInt() and 0xFF) - 128
                            val vValue = (vBuffer.get(vIndex).toInt() and 0xFF) - 128
                            val rgb = yuvToRgb(
                                y = yValue,
                                u = uValue,
                                v = vValue
                            )
                            redSum += rgb.red
                            greenSum += rgb.green
                            blueSum += rgb.blue
                            rgbCount++
                        }
                    }
                }

                col += sampleStep
            }
            row += sampleStep
        }

        if (brightnessCount == 0) return null

        val brightness = brightnessSum.toDouble() / brightnessCount.toDouble()
        return ChannelMeans(
            brightness = brightness,
            red = if (rgbCount > 0) redSum.toDouble() / rgbCount.toDouble() else brightness,
            green = if (rgbCount > 0) greenSum.toDouble() / rgbCount.toDouble() else brightness,
            blue = if (rgbCount > 0) blueSum.toDouble() / rgbCount.toDouble() else brightness
        )
    }

    private fun yuvToRgb(
        y: Int,
        u: Int,
        v: Int
    ): Rgb {
        val red = (y + RED_V_FACTOR * v).roundToInt().coerceIn(RGB_MIN, RGB_MAX)
        val green = (y - GREEN_U_FACTOR * u - GREEN_V_FACTOR * v).roundToInt().coerceIn(RGB_MIN, RGB_MAX)
        val blue = (y + BLUE_U_FACTOR * u).roundToInt().coerceIn(RGB_MIN, RGB_MAX)

        return Rgb(
            red = red,
            green = green,
            blue = blue
        )
    }

    private data class ChannelMeans(
        val brightness: Double,
        val red: Double,
        val green: Double,
        val blue: Double
    )

    private data class Rgb(
        val red: Int,
        val green: Int,
        val blue: Int
    )

    private companion object {
        const val NANOS_PER_MILLI = 1_000_000L
        const val Y_PLANE_INDEX = 0
        const val U_PLANE_INDEX = 1
        const val V_PLANE_INDEX = 2
        const val RGB_SAMPLE_TARGET = 160
        const val RGB_MIN = 0
        const val RGB_MAX = 255
        const val RED_V_FACTOR = 1.402
        const val GREEN_U_FACTOR = 0.344136
        const val GREEN_V_FACTOR = 0.714136
        const val BLUE_U_FACTOR = 1.772
    }
}
