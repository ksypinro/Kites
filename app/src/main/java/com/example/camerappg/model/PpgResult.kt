package com.example.camerappg.model

data class PpgResult(
    val heartRateBpm: Double?,
    val rawSignal: List<Double>,
    val normalizedSignal: List<Double>,
    val smoothedSignal: List<Double>,
    val peaks: List<Peak>,
    val qualityScore: Double,
    val savedFileName: String? = null
)

