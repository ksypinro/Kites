package com.example.camerappg.ui

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.camerappg.model.PpgResult
import com.example.camerappg.model.PpgSample
import com.example.camerappg.model.PpgSession
import com.example.camerappg.model.RecordingMode
import com.example.camerappg.model.RecordingPhase
import com.example.camerappg.model.SignalChannel
import com.example.camerappg.processing.PpgProcessor
import com.example.camerappg.storage.CsvPpgStorage
import com.example.camerappg.storage.PpgSessionStore
import java.io.File
import java.util.UUID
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
    private val sessionStore = PpgSessionStore(application.applicationContext)
    private val ppgProcessor = PpgProcessor()
    private val samples = mutableListOf<PpgSample>()
    private val samplesLock = Any()
    private var acceptsSamples = false
    private var timerJob: Job? = null
    private var recordingStartedAtMs: Long = 0L
    private var recordingStartedAtEpochMs: Long = 0L
    private var activeSessionId: String = ""
    private var activeRecordingMode: RecordingMode = RecordingMode.Manual
    private var activeRecordingPhase: RecordingPhase = RecordingPhase.Unlabeled
    private var activeSignalChannel: SignalChannel = SignalChannel.Brightness
    private var lastWaveformUpdateMs: Long = 0L

    init {
        refreshSavedSessions()
    }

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
                remainingMs = null,
                message = "Unable to start the camera preview."
            )
        }
        synchronized(samplesLock) {
            acceptsSamples = false
        }
        stopTimer()
    }

    fun selectRecordingMode(recordingMode: RecordingMode) {
        if (_uiState.value.isRecording || _uiState.value.isProcessing) return

        _uiState.update { state ->
            state.copy(
                selectedRecordingMode = recordingMode,
                remainingMs = recordingMode.targetDurationMs
            )
        }
    }

    fun selectRecordingPhase(recordingPhase: RecordingPhase) {
        if (_uiState.value.isRecording || _uiState.value.isProcessing) return

        _uiState.update { state ->
            state.copy(selectedRecordingPhase = recordingPhase)
        }
    }

    fun selectSignalChannel(signalChannel: SignalChannel) {
        if (_uiState.value.isRecording || _uiState.value.isProcessing) return

        _uiState.update { state ->
            val updatedWaveform = state.result?.rawSignal ?: state.waveformSamples
            state.copy(
                selectedSignalChannel = signalChannel,
                waveformSamples = updatedWaveform
            )
        }
    }

    fun startRecording() {
        val state = _uiState.value
        if (state.isRecording || state.isProcessing || state.cameraState != CameraState.Ready) return

        activeSessionId = UUID.randomUUID().toString()
        activeRecordingMode = state.selectedRecordingMode
        activeRecordingPhase = state.selectedRecordingPhase
        activeSignalChannel = state.selectedSignalChannel

        synchronized(samplesLock) {
            samples.clear()
            acceptsSamples = true
        }
        recordingStartedAtMs = SystemClock.elapsedRealtime()
        recordingStartedAtEpochMs = System.currentTimeMillis()
        lastWaveformUpdateMs = 0L

        _uiState.update {
            it.copy(
                isRecording = true,
                isProcessing = false,
                elapsedMs = 0L,
                remainingMs = activeRecordingMode.targetDurationMs,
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
            .map { sample -> activeSignalChannel.valueFrom(sample) }

        _uiState.update { current ->
            current.copy(
                isRecording = false,
                isProcessing = true,
                elapsedMs = stoppedElapsedMs,
                remainingMs = null,
                sampleCount = recordedSamples.size,
                waveformSamples = finalWaveformValues,
                message = if (recordedSamples.isEmpty()) {
                    "Recording stopped. Saving an empty CSV header and checking signal."
                } else {
                    "Recording stopped. Saving CSV and processing signal..."
                }
            )
        }

        saveRecording(
            recordedSamples = recordedSamples,
            sessionId = activeSessionId,
            startedAtEpochMs = recordingStartedAtEpochMs,
            durationMs = stoppedElapsedMs,
            recordingMode = activeRecordingMode,
            recordingPhase = activeRecordingPhase,
            signalChannel = activeSignalChannel
        )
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
                remainingMs = null,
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
                .map { recentSample -> activeSignalChannel.valueFrom(recentSample) }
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

    fun deleteSession(sessionId: String) {
        viewModelScope.launch {
            val sessions = withContext(Dispatchers.IO) {
                sessionStore.delete(
                    sessionId = sessionId,
                    csvStorage = csvStorage
                )
            }

            _uiState.update { state ->
                state.copy(
                    savedSessions = sessions,
                    message = "Saved recording deleted."
                )
            }
        }
    }

    fun exportSessionCsv(
        sessionId: String,
        destinationUri: Uri?
    ) {
        if (destinationUri == null) {
            _uiState.update { state ->
                state.copy(message = "CSV export cancelled.")
            }
            return
        }

        viewModelScope.launch {
            val exportMessage = withContext(Dispatchers.IO) {
                val session = sessionStore.findSession(sessionId)
                    ?: return@withContext "Saved recording was not found."
                val source = csvStorage.fileFor(session.csvFileName)
                if (!source.exists()) {
                    return@withContext "CSV file was not found."
                }

                getApplication<Application>().contentResolver.openOutputStream(destinationUri)?.use { outputStream ->
                    source.inputStream().use { inputStream ->
                        inputStream.copyTo(outputStream)
                    }
                } ?: return@withContext "Unable to open export destination."

                "CSV exported: ${session.csvFileName}."
            }

            _uiState.update { state ->
                state.copy(message = exportMessage)
            }
        }
    }

    fun showMessage(message: String) {
        _uiState.update { state ->
            state.copy(message = message)
        }
    }

    fun csvFileFor(session: PpgSession): File? {
        val file = csvStorage.fileFor(session.csvFileName)
        return file.takeIf { it.exists() }
    }

    override fun onCleared() {
        synchronized(samplesLock) {
            acceptsSamples = false
        }
        stopTimer()
        super.onCleared()
    }

    private fun refreshSavedSessions() {
        viewModelScope.launch {
            val sessions = withContext(Dispatchers.IO) {
                sessionStore.loadSessions()
            }

            _uiState.update { state ->
                state.copy(savedSessions = sessions)
            }
        }
    }

    private fun startTimer() {
        stopTimer()
        timerJob = viewModelScope.launch {
            while (isActive) {
                var shouldAutoStop = false
                _uiState.update { state ->
                    if (state.isRecording) {
                        val elapsedMs = currentElapsedMs()
                        val targetDurationMs = activeRecordingMode.targetDurationMs
                        val remainingMs = targetDurationMs?.let { target ->
                            (target - elapsedMs).coerceAtLeast(0L)
                        }
                        shouldAutoStop = targetDurationMs != null && elapsedMs >= targetDurationMs

                        state.copy(
                            elapsedMs = elapsedMs,
                            remainingMs = remainingMs
                        )
                    } else {
                        state
                    }
                }

                if (shouldAutoStop) {
                    stopRecording()
                    return@launch
                }

                delay(TIMER_TICK_MS)
            }
        }
    }

    private fun stopTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    private fun saveRecording(
        recordedSamples: List<PpgSample>,
        sessionId: String,
        startedAtEpochMs: Long,
        durationMs: Long,
        recordingMode: RecordingMode,
        recordingPhase: RecordingPhase,
        signalChannel: SignalChannel
    ) {
        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.Default) {
                    ppgProcessor.process(
                        samples = recordedSamples,
                        signalChannel = signalChannel
                    )
                }
                val fileName = withContext(Dispatchers.IO) {
                    csvStorage.save(
                        samples = recordedSamples,
                        sessionId = sessionId,
                        recordingPhase = recordingPhase,
                        signalChannel = signalChannel,
                        startedAtEpochMs = startedAtEpochMs
                    )
                }
                val savedResult = result.copy(savedFileName = fileName)
                val session = PpgSession(
                    id = sessionId,
                    startedAtEpochMs = startedAtEpochMs,
                    durationMs = durationMs,
                    sampleCount = recordedSamples.size,
                    heartRateBpm = savedResult.heartRateBpm,
                    qualityScore = savedResult.qualityScore,
                    qualityLabel = qualityLabel(savedResult.qualityScore),
                    peakCount = savedResult.peaks.size,
                    csvFileName = fileName,
                    recordingMode = recordingMode,
                    recordingPhase = recordingPhase,
                    signalChannel = signalChannel
                )
                val sessions = withContext(Dispatchers.IO) {
                    sessionStore.upsert(session)
                }

                _uiState.update { state ->
                    state.copy(
                        isProcessing = false,
                        result = savedResult,
                        savedFileName = savedResult.savedFileName,
                        savedSessions = sessions,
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

    private fun qualityLabel(score: Double): String {
        return when {
            score >= 0.8 -> "Good"
            score >= 0.5 -> "Usable"
            score >= 0.2 -> "Poor"
            else -> "Reject"
        }
    }

    private companion object {
        const val TIMER_TICK_MS = 250L
        const val MAX_WAVEFORM_SAMPLES = 300
        const val WAVEFORM_UPDATE_INTERVAL_MS = 100L
        const val MIN_RECOMMENDED_SAMPLE_COUNT = 300
        const val POOR_SIGNAL_THRESHOLD = 0.5
    }
}
