package com.example.camerappg.model

import kotlinx.serialization.Serializable

@Serializable
enum class RecordingMode(
    val displayName: String,
    val targetDurationMs: Long?
) {
    Manual(
        displayName = "Manual",
        targetDurationMs = null
    ),
    TimedThirtySeconds(
        displayName = "30 sec",
        targetDurationMs = 30_000L
    )
}
