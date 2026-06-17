package com.example.camerappg.ui

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.camerappg.model.PpgSample
import com.example.camerappg.storage.CsvPpgStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PpgRecorderViewModel(
    application: Application
) : AndroidViewModel(application) {
    private val _uiState = MutableStateFlow(PpgRecorderUiState())
    val uiState: StateFlow<PpgRecorderUiState> = _uiState.asStateFlow()

    private val csvStorage = CsvPpgStorage(application.applicationContext)
    private val samples = mutableListOf<PpgSample>()
    private val samplesLock = Any()
    private var timerJob: Job? = null
    private var recordingStartedAtMs: Long = 0L
    private var lastWaveformUpdateMs: Long = 0L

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

        synchronized(samplesLock) {
            samples.clear()
        }
        recordingStartedAtMs = SystemClock.elapsedRealtime()
        lastWaveformUpdateMs = 0L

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
        val state = _uiState.value
        if (!state.isRecording || state.isProcessing) return

        stopTimer()
        val stoppedElapsedMs = currentElapsedMs()
        val recordedSamples = synchronized(samplesLock) {
            samples.toList()
        }

        _uiState.update { state ->
            state.copy(
                isRecording = false,
                isProcessing = true,
                elapsedMs = stoppedElapsedMs,
                message = if (recordedSamples.isEmpty()) {
                    "Recording stopped. Saving an empty CSV header for this short session."
                } else {
                    "Recording stopped. Saving CSV..."
                }
            )
        }

        saveRecording(recordedSamples)
    }

    fun cancelRecording(reason: String? = null) {
        if (!_uiState.value.isRecording) return

        stopTimer()
        _uiState.update { state ->
            state.copy(
                isRecording = false,
                isProcessing = false,
                elapsedMs = currentElapsedMs(),
                message = reason ?: "Recording stopped."
            )
        }
    }

    fun onSample(sample: PpgSample) {
        if (!_uiState.value.isRecording) return

        val (sampleCount, recentValues) = synchronized(samplesLock) {
            samples.add(sample)
            samples.size to samples
                .takeLast(MAX_WAVEFORM_SAMPLES)
                .map { it.brightness }
        }

        val now = SystemClock.elapsedRealtime()
        val shouldPublish = sampleCount == 1 || now - lastWaveformUpdateMs >= WAVEFORM_UPDATE_INTERVAL_MS
        if (!shouldPublish) return

        lastWaveformUpdateMs = now
        _uiState.update { state ->
            state.copy(
                sampleCount = sampleCount,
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

    private fun saveRecording(recordedSamples: List<PpgSample>) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    csvStorage.save(recordedSamples)
                }
            }.onSuccess { fileName ->
                _uiState.update { state ->
                    state.copy(
                        isProcessing = false,
                        savedFileName = fileName,
                        sampleCount = recordedSamples.size,
                        message = if (recordedSamples.isEmpty()) {
                            "CSV saved with header only. Record longer to capture signal samples."
                        } else {
                            "CSV saved: $fileName"
                        }
                    )
                }
            }.onFailure { throwable ->
                _uiState.update { state ->
                    state.copy(
                        isProcessing = false,
                        message = throwable.message ?: "Unable to save CSV."
                    )
                }
            }
        }
    }

    private fun currentElapsedMs(): Long {
        if (recordingStartedAtMs == 0L) return 0L
        return SystemClock.elapsedRealtime() - recordingStartedAtMs
    }

    private companion object {
        const val TIMER_TICK_MS = 250L
        const val MAX_WAVEFORM_SAMPLES = 300
        const val WAVEFORM_UPDATE_INTERVAL_MS = 100L
    }
}
