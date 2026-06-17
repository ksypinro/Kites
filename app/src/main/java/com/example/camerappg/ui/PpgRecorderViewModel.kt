package com.example.camerappg.ui

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.camerappg.model.PpgSample
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class PpgRecorderViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(PpgRecorderUiState())
    val uiState: StateFlow<PpgRecorderUiState> = _uiState.asStateFlow()

    private val samples = mutableListOf<PpgSample>()
    private var timerJob: Job? = null
    private var recordingStartedAtMs: Long = 0L

    fun onPermissionChanged(
        granted: Boolean,
        wasRequested: Boolean = true
    ) {
        _uiState.update { state ->
            state.copy(
                permissionState = when {
                    granted -> PermissionState.Granted
                    wasRequested -> PermissionState.Denied
                    else -> PermissionState.Required
                },
                message = when {
                    granted -> null
                    wasRequested -> "Camera permission is required to open the rear camera."
                    else -> null
                }
            )
        }
    }

    fun onCameraStarting() {
        _uiState.update { state ->
            state.copy(
                cameraState = CameraState.Starting,
                cameraError = null
            )
        }
    }

    fun onCameraReady(hasFlashUnit: Boolean) {
        _uiState.update { state ->
            state.copy(
                cameraState = CameraState.Ready,
                hasFlashUnit = hasFlashUnit,
                cameraError = null,
                message = if (hasFlashUnit) {
                    state.message
                } else {
                    "No flash was detected. The app can still open the camera, but signal quality may be poor."
                }
            )
        }
    }

    fun onCameraError(error: String) {
        _uiState.update { state ->
            state.copy(
                cameraState = CameraState.Error,
                cameraError = error,
                isRecording = false,
                message = "Unable to start the camera preview."
            )
        }
        stopTimer()
    }

    fun startRecording() {
        val state = _uiState.value
        if (state.isRecording || state.cameraState != CameraState.Ready) return

        samples.clear()
        recordingStartedAtMs = SystemClock.elapsedRealtime()

        _uiState.update {
            it.copy(
                isRecording = true,
                isProcessing = false,
                elapsedMs = 0L,
                sampleCount = 0,
                waveformSamples = emptyList(),
                result = null,
                savedFileName = null,
                message = if (state.hasFlashUnit == false) {
                    "No flash was detected. The app can still open the camera, but signal quality may be poor."
                } else {
                    null
                }
            )
        }

        startTimer()
    }

    fun stopRecording() {
        if (!_uiState.value.isRecording) return

        stopTimer()
        _uiState.update { state ->
            state.copy(
                isRecording = false,
                elapsedMs = currentElapsedMs(),
                message = if (samples.isEmpty()) {
                    "Recording stopped. No signal samples are available yet."
                } else {
                    "Recording stopped."
                }
            )
        }
    }

    fun cancelRecording(reason: String? = null) {
        if (!_uiState.value.isRecording) return

        stopTimer()
        _uiState.update { state ->
            state.copy(
                isRecording = false,
                elapsedMs = currentElapsedMs(),
                message = reason ?: "Recording stopped."
            )
        }
    }

    fun onSample(sample: PpgSample) {
        if (!_uiState.value.isRecording) return

        samples.add(sample)
        val recentValues = samples
            .takeLast(MAX_WAVEFORM_SAMPLES)
            .map { it.brightness }

        _uiState.update { state ->
            state.copy(
                sampleCount = samples.size,
                waveformSamples = recentValues
            )
        }
    }

    override fun onCleared() {
        stopTimer()
        super.onCleared()
    }

    private fun startTimer() {
        stopTimer()
        timerJob = viewModelScope.launch {
            while (isActive) {
                _uiState.update { state ->
                    if (state.isRecording) {
                        state.copy(elapsedMs = currentElapsedMs())
                    } else {
                        state
                    }
                }
                delay(TIMER_TICK_MS)
            }
        }
    }

    private fun stopTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    private fun currentElapsedMs(): Long {
        if (recordingStartedAtMs == 0L) return 0L
        return SystemClock.elapsedRealtime() - recordingStartedAtMs
    }

    private companion object {
        const val TIMER_TICK_MS = 250L
        const val MAX_WAVEFORM_SAMPLES = 300
    }
}
