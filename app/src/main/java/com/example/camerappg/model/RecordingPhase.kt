package com.example.camerappg.model

import kotlinx.serialization.Serializable

@Serializable
enum class RecordingPhase(
    val displayName: String,
    val csvValue: String
) {
    Unlabeled(
        displayName = "Unlabeled",
        csvValue = "unlabeled"
    ),
    Baseline(
        displayName = "Baseline",
        csvValue = "baseline"
    ),
    Exposure(
        displayName = "Exposure",
        csvValue = "exposure"
    ),
    Recovery(
        displayName = "Recovery",
        csvValue = "recovery"
    )
}
