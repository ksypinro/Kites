package com.example.camerappg.ui

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.camerappg.model.PpgResult
import com.example.camerappg.model.PpgSample
import com.example.camerappg.processing.PpgProcessor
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
    private val ppgProcessor = PpgProcessor()
    private val samples = mutableListOf<PpgSample>()
    private val samplesLock = Any()
    private var acceptsSamples = false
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
                isProcessing = false,
                message = "Unable to start the camera preview."
            )
        }
        synchronized(samplesLock) {
            acceptsSamples = false
        }
        stopTimer()
    }

    fun startRecording() {
        val state = _uiState.value
        if (state.isRecording || state.isProcessing || state.cameraState != CameraState.Ready) return

        synchronized(samplesLock) {
            samples.clear()
            acceptsSamples = true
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
            acceptsSamples = false
            samples.toList()
        }
        val finalWaveformValues = recordedSamples
            .takeLast(MAX_WAVEFORM_SAMPLES)
            .map { sample -> sample.brightness }

        _uiState.update { state ->
            state.copy(
                isRecording = false,
                isProcessing = true,
                elapsedMs = stoppedElapsedMs,
                sampleCount = recordedSamples.size,
                waveformSamples = finalWaveformValues,
                message = if (recordedSamples.isEmpty()) {
                    "Recording stopped. Saving an empty CSV header and checking signal."
                } else {
                    "Recording stopped. Saving CSV and processing signal..."
                }
            )
        }

        saveRecording(recordedSamples)
    }

    fun cancelRecording(reason: String? = null) {
        if (!_uiState.value.isRecording) return

        stopTimer()
        synchronized(samplesLock) {
            acceptsSamples = false
        }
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
        val sampleUpdate = synchronized(samplesLock) {
            if (!acceptsSamples) return

            samples.add(sample)
            samples.size to samples
                .takeLast(MAX_WAVEFORM_SAMPLES)
                .map { it.brightness }
        }
        val (sampleCount, recentValues) = sampleUpdate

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
        synchronized(samplesLock) {
            acceptsSamples = false
        }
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
            try {
                val result = withContext(Dispatchers.Default) {
                    ppgProcessor.process(recordedSamples)
                }
                val fileName = withContext(Dispatchers.IO) {
                    csvStorage.save(recordedSamples)
                }
                val savedResult = result.copy(savedFileName = fileName)

                _uiState.update { state ->
                    state.copy(
                        isProcessing = false,
                        result = savedResult,
                        savedFileName = savedResult.savedFileName,
                        sampleCount = recordedSamples.size,
                        message = resultMessage(savedResult)
                    )
                }
            } catch (throwable: Throwable) {
                _uiState.update { state ->
                    state.copy(
                        isProcessing = false,
                        message = throwable.message ?: "Unable to save CSV or process signal."
                    )
                }
            }
        }
    }

    private fun resultMessage(result: PpgResult): String {
        return when {
            result.rawSignal.isEmpty() ->
                "CSV saved with header only. Record longer to capture signal samples."

            result.rawSignal.size < MIN_RECOMMENDED_SAMPLE_COUNT ->
                "CSV saved: ${result.savedFileName}. Not enough data for a reliable estimate."

            result.heartRateBpm == null ->
                "CSV saved: ${result.savedFileName}. Unable to estimate heart rate from this signal."

            result.qualityScore < POOR_SIGNAL_THRESHOLD ->
                "CSV saved: ${result.savedFileName}. Poor signal quality. Try holding still with light-to-medium pressure."

            else ->
                "CSV saved: ${result.savedFileName}. Result ready."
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
        const val MIN_RECOMMENDED_SAMPLE_COUNT = 300
        const val POOR_SIGNAL_THRESHOLD = 0.5
    }
}
