package com.example.camerappg.model

import kotlinx.serialization.Serializable

@Serializable
data class PpgSession(
    val id: String,
    val startedAtEpochMs: Long,
    val durationMs: Long,
    val sampleCount: Int,
    val heartRateBpm: Double?,
    val qualityScore: Double,
    val qualityLabel: String,
    val peakCount: Int,
    val csvFileName: String,
    val recordingMode: RecordingMode,
    val recordingPhase: RecordingPhase,
    val signalChannel: SignalChannel
)
