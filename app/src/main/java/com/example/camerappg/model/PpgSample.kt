package com.example.camerappg.model

data class PpgSample(
    val timeMs: Long,
    val brightness: Double,
    val red: Double = 0.0,
    val green: Double = 0.0,
    val blue: Double = 0.0
)

