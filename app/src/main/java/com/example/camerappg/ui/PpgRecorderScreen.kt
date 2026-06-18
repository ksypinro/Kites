package com.example.camerappg.ui

import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.camerappg.camera.CameraPpgController
import com.example.camerappg.model.PpgResult
import com.example.camerappg.model.PpgSample
import com.example.camerappg.model.RecordingMode
import com.example.camerappg.model.RecordingPhase
import com.example.camerappg.model.SignalChannel

@Composable
fun PermissionScreen(
    permissionState: PermissionState,
    message: String?,
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Camera PPG Recorder",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Camera access is needed to show the rear preview and prepare the phone-camera PPG recording flow.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (permissionState == PermissionState.Denied && message != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Button(onClick = onRequestPermission) {
            Text(text = "Grant Camera Permission")
        }
    }
}

@Composable
fun PpgRecorderScreen(
    uiState: PpgRecorderUiState,
    onStartRecording: () -> Unit,
    onStopRecording: () -> Unit,
    onSelectRecordingMode: (RecordingMode) -> Unit,
    onSelectRecordingPhase: (RecordingPhase) -> Unit,
    onSelectSignalChannel: (SignalChannel) -> Unit,
    onOpenSavedRecords: () -> Unit,
    onCameraStarting: () -> Unit,
    onCameraReady: (hasFlashUnit: Boolean) -> Unit,
    onCameraError: (String) -> Unit,
    onSample: (PpgSample) -> Unit,
    onAppPaused: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                onAppPaused()
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Header(
            savedRecordCount = uiState.savedSessions.size,
            onOpenSavedRecords = onOpenSavedRecords
        )

        Spacer(modifier = Modifier.height(16.dp))

        CameraPreviewPanel(
            isRecording = uiState.isRecording,
            onCameraStarting = onCameraStarting,
            onCameraReady = onCameraReady,
            onCameraError = onCameraError,
            onSample = onSample
        )

        Spacer(modifier = Modifier.height(16.dp))

        RecordingOptionsPanel(
            uiState = uiState,
            onSelectRecordingMode = onSelectRecordingMode,
            onSelectRecordingPhase = onSelectRecordingPhase,
            onSelectSignalChannel = onSelectSignalChannel
        )

        Spacer(modifier = Modifier.height(16.dp))

        InstructionPanel()

        Spacer(modifier = Modifier.height(16.dp))

        StatusPanel(uiState = uiState)

        Spacer(modifier = Modifier.height(16.dp))

        WaveformPanel(uiState = uiState)

        Spacer(modifier = Modifier.height(16.dp))

        RecordingControls(
            uiState = uiState,
            onStart = onStartRecording,
            onStop = onStopRecording
        )

        Spacer(modifier = Modifier.height(16.dp))

        ResultPanel(uiState = uiState)
    }
}

@Composable
private fun Header(
    savedRecordCount: Int,
    onOpenSavedRecords: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Camera PPG Recorder",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Research prototype only. Not for medical use.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        OutlinedButton(onClick = onOpenSavedRecords) {
            Text(text = "Records ($savedRecordCount)")
        }
    }
}

@Composable
private fun RecordingOptionsPanel(
    uiState: PpgRecorderUiState,
    onSelectRecordingMode: (RecordingMode) -> Unit,
    onSelectRecordingPhase: (RecordingPhase) -> Unit,
    onSelectSignalChannel: (SignalChannel) -> Unit
) {
    val controlsEnabled = !uiState.isRecording && !uiState.isProcessing

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "Recording options",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(10.dp))
            OptionRow(
                label = "Mode",
                options = RecordingMode.entries,
                selected = uiState.selectedRecordingMode,
                enabled = controlsEnabled,
                optionLabel = { mode -> mode.displayName },
                onSelect = onSelectRecordingMode
            )
            Spacer(modifier = Modifier.height(10.dp))
            OptionRow(
                label = "Phase",
                options = RecordingPhase.entries,
                selected = uiState.selectedRecordingPhase,
                enabled = controlsEnabled,
                optionLabel = { phase -> phase.displayName },
                onSelect = onSelectRecordingPhase
            )
            Spacer(modifier = Modifier.height(10.dp))
            OptionRow(
                label = "Signal",
                options = SignalChannel.entries,
                selected = uiState.selectedSignalChannel,
                enabled = controlsEnabled,
                optionLabel = { channel -> channel.displayName },
                onSelect = onSelectSignalChannel
            )
        }
    }
}

@Composable
private fun <T> OptionRow(
    label: String,
    options: List<T>,
    selected: T,
    enabled: Boolean,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit
) {
    Text(
        text = label,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(modifier = Modifier.height(4.dp))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.chunked(2).forEach { rowOptions ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowOptions.forEach { option ->
                    val isSelected = option == selected
                    if (isSelected) {
                        Button(
                            onClick = { onSelect(option) },
                            enabled = enabled,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(text = optionLabel(option))
                        }
                    } else {
                        OutlinedButton(
                            onClick = { onSelect(option) },
                            enabled = enabled,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(text = optionLabel(option))
                        }
                    }
                }
                if (rowOptions.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun CameraPreviewPanel(
    isRecording: Boolean,
    onCameraStarting: () -> Unit,
    onCameraReady: (hasFlashUnit: Boolean) -> Unit,
    onCameraError: (String) -> Unit,
    onSample: (PpgSample) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
        color = Color.Black
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
                .clip(RoundedCornerShape(8.dp))
        ) {
            CameraPreview(
                isRecording = isRecording,
                onCameraStarting = onCameraStarting,
                onCameraReady = onCameraReady,
                onCameraError = onCameraError,
                onSample = onSample,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun CameraPreview(
    isRecording: Boolean,
    onCameraStarting: () -> Unit,
    onCameraReady: (hasFlashUnit: Boolean) -> Unit,
    onCameraError: (String) -> Unit,
    onSample: (PpgSample) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestIsRecording = rememberUpdatedState(isRecording)
    val latestOnSample = rememberUpdatedState(onSample)
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    val cameraController = remember {
        CameraPpgController(
            context = context,
            isRecording = { latestIsRecording.value },
            onSample = { sample -> latestOnSample.value(sample) }
        )
    }

    DisposableEffect(lifecycleOwner, previewView) {
        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                cameraController.enableTorch(false)
            }
        }

        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        onCameraStarting()
        cameraController.startCamera(
            lifecycleOwner = lifecycleOwner,
            previewView = previewView,
            onReady = onCameraReady,
            onError = { throwable ->
                onCameraError(throwable.message ?: "Unable to start camera.")
            }
        )

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            cameraController.shutdown()
        }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            cameraController.resetRecordingSession()
        }
        cameraController.enableTorch(isRecording)
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier
    )
}

@Composable
private fun InstructionPanel() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "Recording setup",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Cover the rear camera and flash with your fingertip. Hold still with light-to-medium pressure. Stop if the phone becomes hot.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun StatusPanel(uiState: PpgRecorderUiState) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            StatusRow(
                label = "Permission",
                value = when (uiState.permissionState) {
                    PermissionState.Unknown -> "Checking"
                    PermissionState.Required -> "Required"
                    PermissionState.Granted -> "Granted"
                    PermissionState.Denied -> "Denied"
                },
                indicatorColor = when (uiState.permissionState) {
                    PermissionState.Unknown -> Color(0xFFCA8A04)
                    PermissionState.Required -> Color(0xFFCA8A04)
                    PermissionState.Granted -> MaterialTheme.colorScheme.primary
                    PermissionState.Denied -> MaterialTheme.colorScheme.error
                }
            )
            Spacer(modifier = Modifier.height(8.dp))
            StatusRow(
                label = "Camera",
                value = when (uiState.cameraState) {
                    CameraState.Idle -> "Idle"
                    CameraState.Starting -> "Starting"
                    CameraState.Ready -> "Ready"
                    CameraState.Error -> "Error"
                },
                indicatorColor = when (uiState.cameraState) {
                    CameraState.Idle -> Color(0xFF64748B)
                    CameraState.Starting -> Color(0xFFCA8A04)
                    CameraState.Ready -> MaterialTheme.colorScheme.primary
                    CameraState.Error -> MaterialTheme.colorScheme.error
                }
            )
            Spacer(modifier = Modifier.height(8.dp))
            StatusRow(
                label = "Recording",
                value = if (uiState.isRecording) "Active" else "Stopped",
                indicatorColor = if (uiState.isRecording) MaterialTheme.colorScheme.primary else Color(0xFF64748B)
            )
            Spacer(modifier = Modifier.height(8.dp))
            StatusRow(
                label = "Mode",
                value = uiState.selectedRecordingMode.displayName,
                indicatorColor = Color(0xFF64748B)
            )
            Spacer(modifier = Modifier.height(8.dp))
            StatusRow(
                label = "Phase",
                value = uiState.selectedRecordingPhase.displayName,
                indicatorColor = Color(0xFF64748B)
            )
            Spacer(modifier = Modifier.height(8.dp))
            StatusRow(
                label = "Signal",
                value = uiState.selectedSignalChannel.displayName,
                indicatorColor = Color(0xFF64748B)
            )
            Spacer(modifier = Modifier.height(8.dp))
            StatusRow(
                label = "Flash",
                value = when (uiState.hasFlashUnit) {
                    true -> if (uiState.isRecording) "Torch on" else "Available"
                    false -> "Not available"
                    null -> "Checking"
                },
                indicatorColor = when (uiState.hasFlashUnit) {
                    true -> if (uiState.isRecording) Color(0xFFF97316) else MaterialTheme.colorScheme.primary
                    false -> MaterialTheme.colorScheme.error
                    null -> Color(0xFFCA8A04)
                }
            )
            Spacer(modifier = Modifier.height(8.dp))
            StatusRow(
                label = "Elapsed",
                value = formatElapsed(uiState.elapsedMs),
                indicatorColor = Color(0xFF64748B)
            )
            if (uiState.remainingMs != null) {
                Spacer(modifier = Modifier.height(8.dp))
                StatusRow(
                    label = "Remaining",
                    value = formatElapsed(uiState.remainingMs),
                    indicatorColor = Color(0xFFCA8A04)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            StatusRow(
                label = "Samples",
                value = uiState.sampleCount.toString(),
                indicatorColor = Color(0xFF64748B)
            )
            Spacer(modifier = Modifier.height(8.dp))
            StatusRow(
                label = "CSV",
                value = when {
                    uiState.isProcessing -> "Saving"
                    uiState.savedFileName != null -> uiState.savedFileName
                    else -> "Not saved"
                },
                indicatorColor = if (uiState.savedFileName != null) {
                    MaterialTheme.colorScheme.primary
                } else {
                    Color(0xFF64748B)
                }
            )
            if (uiState.message != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = uiState.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (uiState.cameraState == CameraState.Error || uiState.permissionState == PermissionState.Denied) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
            if (uiState.cameraError != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = uiState.cameraError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun WaveformPanel(uiState: PpgRecorderUiState) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "Live waveform",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(10.dp))
            WaveformView(
                values = uiState.waveformSamples,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
            )
        }
    }
}

@Composable
private fun WaveformView(
    values: List<Double>,
    modifier: Modifier = Modifier
) {
    val lineColor = MaterialTheme.colorScheme.primary
    val baselineColor = Color(0xFFCBD5E1)
    val backgroundColor = Color(0xFFF1F5F9)

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(backgroundColor),
        contentAlignment = Alignment.Center
    ) {
        if (values.isEmpty()) {
            Text(
                text = "Waiting for brightness samples",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val centerY = size.height / 2f
                drawLine(
                    color = baselineColor,
                    start = androidx.compose.ui.geometry.Offset(0f, centerY),
                    end = androidx.compose.ui.geometry.Offset(size.width, centerY),
                    strokeWidth = 1.dp.toPx()
                )

                val sanitizedValues = values.map { value ->
                    if (value.isFinite()) value else 0.0
                }
                val min = sanitizedValues.minOrNull() ?: return@Canvas
                val max = sanitizedValues.maxOrNull() ?: return@Canvas
                val range = (max - min).takeIf { it > 0.0 } ?: 1.0

                if (sanitizedValues.size == 1) {
                    drawCircle(
                        color = lineColor,
                        radius = 3.dp.toPx(),
                        center = androidx.compose.ui.geometry.Offset(size.width / 2f, centerY)
                    )
                    return@Canvas
                }

                val path = Path()
                sanitizedValues.forEachIndexed { index, value ->
                    val x = size.width * index.toFloat() / sanitizedValues.lastIndex.toFloat()
                    val normalized = ((value - min) / range).coerceIn(0.0, 1.0)
                    val y = size.height - (normalized.toFloat() * size.height)

                    if (index == 0) {
                        path.moveTo(x, y)
                    } else {
                        path.lineTo(x, y)
                    }
                }

                drawPath(
                    path = path,
                    color = lineColor,
                    style = Stroke(
                        width = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                )
            }
        }
    }
}

@Composable
private fun StatusRow(
    label: String,
    value: String,
    indicatorColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(indicatorColor)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun RecordingControls(
    uiState: PpgRecorderUiState,
    onStart: () -> Unit,
    onStop: () -> Unit
) {
    val canStart = uiState.cameraState == CameraState.Ready &&
        !uiState.isRecording &&
        !uiState.isProcessing

    Row(modifier = Modifier.fillMaxWidth()) {
        Button(
            onClick = onStart,
            enabled = canStart,
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = when (uiState.selectedRecordingMode) {
                    RecordingMode.Manual -> "Start Recording"
                    RecordingMode.TimedThirtySeconds -> "Start 30 sec"
                }
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        OutlinedButton(
            onClick = onStop,
            enabled = uiState.isRecording,
            modifier = Modifier.weight(1f)
        ) {
            Text(text = "Stop Recording")
        }
    }
}

@Composable
private fun ResultPanel(uiState: PpgRecorderUiState) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "Result",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(10.dp))
            if (uiState.result == null) {
                Text(
                    text = if (uiState.savedFileName == null) {
                        "No processed result yet."
                    } else {
                        "CSV saved."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (uiState.savedFileName == null) {
                        "Start a recording when the camera is ready. Heart rate, quality score, peak count, and saved CSV details will appear here after a complete recording."
                    } else {
                        "Saved file: ${uiState.savedFileName}."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                ResultDetails(result = uiState.result)
            }
        }
    }
}

@Composable
private fun ResultDetails(result: PpgResult) {
    val resultWarning = resultWarning(result)

    StatusRow(
        label = "Heart rate",
        value = result.heartRateBpm?.let { heartRate ->
            "${heartRate.toInt()} bpm"
        } ?: "Unable to estimate",
        indicatorColor = when {
            result.heartRateBpm == null -> Color(0xFFCA8A04)
            result.qualityScore < 0.5 -> Color(0xFFCA8A04)
            else -> MaterialTheme.colorScheme.primary
        }
    )
    Spacer(modifier = Modifier.height(8.dp))
    StatusRow(
        label = "Quality",
        value = "${"%.2f".format(result.qualityScore)} (${qualityLabel(result.qualityScore)})",
        indicatorColor = if (result.qualityScore >= 0.5) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
    )
    Spacer(modifier = Modifier.height(8.dp))
    StatusRow(
        label = "Samples",
        value = result.rawSignal.size.toString(),
        indicatorColor = Color(0xFF64748B)
    )
    Spacer(modifier = Modifier.height(8.dp))
    StatusRow(
        label = "Peaks",
        value = result.peaks.size.toString(),
        indicatorColor = Color(0xFF64748B)
    )
    Spacer(modifier = Modifier.height(8.dp))
    StatusRow(
        label = "Signal",
        value = result.signalChannel.displayName,
        indicatorColor = Color(0xFF64748B)
    )
    Spacer(modifier = Modifier.height(8.dp))
    StatusRow(
        label = "CSV",
        value = result.savedFileName ?: "Not saved",
        indicatorColor = Color(0xFF64748B)
    )
    if (resultWarning != null) {
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = resultWarning,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error
        )
    }
}

private fun formatElapsed(elapsedMs: Long): String {
    val totalSeconds = elapsedMs / 1_000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%d:%02d".format(minutes, seconds)
}

private fun qualityLabel(score: Double): String {
    return when {
        score >= 0.8 -> "Good"
        score >= 0.5 -> "Usable"
        score >= 0.2 -> "Poor"
        else -> "Reject"
    }
}

private fun resultWarning(result: PpgResult): String? {
    return when {
        result.rawSignal.isEmpty() ->
            "No samples were captured. Start again and keep the fingertip over the rear camera and flash."

        result.rawSignal.size < 300 ->
            "This recording is short. Record for about 30 seconds for a more stable estimate."

        result.heartRateBpm == null ->
            "Unable to estimate heart rate. Hold still, fully cover camera and flash, and use light-to-medium pressure."

        result.qualityScore < 0.5 ->
            "Signal quality is poor. Consider this estimate unreliable and record again."

        else -> null
    }
}
