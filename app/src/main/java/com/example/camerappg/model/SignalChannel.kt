package com.example.camerappg.model

import kotlinx.serialization.Serializable

@Serializable
enum class SignalChannel(
    val displayName: String,
    val csvValue: String
) {
    Brightness(
        displayName = "Brightness",
        csvValue = "brightness"
    ),
    Red(
        displayName = "Red",
        csvValue = "red"
    ),
    Green(
        displayName = "Green",
        csvValue = "green"
    ),
    Blue(
        displayName = "Blue",
        csvValue = "blue"
    );

    fun valueFrom(sample: PpgSample): Double {
        return when (this) {
            Brightness -> sample.brightness
            Red -> sample.red
            Green -> sample.green
            Blue -> sample.blue
        }
    }
}
