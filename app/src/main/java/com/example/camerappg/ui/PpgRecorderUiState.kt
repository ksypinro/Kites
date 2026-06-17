package com.example.camerappg.ui

import com.example.camerappg.model.PpgResult

enum class PermissionState {
    Unknown,
    Required,
    Granted,
    Denied
}

enum class CameraState {
    Idle,
    Starting,
    Ready,
    Error
}

data class PpgRecorderUiState(
    val permissionState: PermissionState = PermissionState.Unknown,
    val cameraState: CameraState = CameraState.Idle,
    val isRecording: Boolean = false,
    val isProcessing: Boolean = false,
    val elapsedMs: Long = 0L,
    val sampleCount: Int = 0,
    val waveformSamples: List<Double> = emptyList(),
    val result: PpgResult? = null,
    val savedFileName: String? = null,
    val message: String? = null,
    val cameraError: String? = null,
    val hasFlashUnit: Boolean? = null
)
