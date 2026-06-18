package com.example.camerappg

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.camerappg.model.PpgSession
import com.example.camerappg.ui.PermissionScreen
import com.example.camerappg.ui.PpgRecorderScreen
import com.example.camerappg.ui.PpgRecorderViewModel
import com.example.camerappg.ui.SavedRecordsScreen
import com.example.camerappg.ui.theme.CameraPpgTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            CameraPpgTheme {
                Surface {
                    CameraPpgApp()
                }
            }
        }
    }
}

@Composable
private fun CameraPpgApp() {
    val context = LocalContext.current
    val viewModel: PpgRecorderViewModel = viewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var currentScreen by remember { mutableStateOf(CameraPpgScreen.Recorder) }
    var pendingExportSessionId by remember { mutableStateOf<String?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        viewModel.onPermissionChanged(isGranted)
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val sessionId = pendingExportSessionId
        pendingExportSessionId = null
        if (sessionId != null) {
            viewModel.exportSessionCsv(sessionId, uri)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.onPermissionChanged(
            granted = context.hasCameraPermission(),
            wasRequested = false
        )
    }

    if (context.hasCameraPermission()) {
        when (currentScreen) {
            CameraPpgScreen.Recorder -> {
                PpgRecorderScreen(
                    uiState = uiState,
                    onStartRecording = viewModel::startRecording,
                    onStopRecording = viewModel::stopRecording,
                    onSelectRecordingMode = viewModel::selectRecordingMode,
                    onSelectRecordingPhase = viewModel::selectRecordingPhase,
                    onSelectSignalChannel = viewModel::selectSignalChannel,
                    onOpenSavedRecords = { currentScreen = CameraPpgScreen.SavedRecords },
                    onCameraStarting = viewModel::onCameraStarting,
                    onCameraReady = viewModel::onCameraReady,
                    onCameraError = viewModel::onCameraError,
                    onSample = viewModel::onSample,
                    onAppPaused = {
                        viewModel.cancelRecording(
                            reason = "Recording stopped because the app moved to the background."
                        )
                    }
                )
            }

            CameraPpgScreen.SavedRecords -> {
                SavedRecordsScreen(
                    sessions = uiState.savedSessions,
                    message = uiState.message,
                    onBack = { currentScreen = CameraPpgScreen.Recorder },
                    onShare = { session ->
                        shareCsv(
                            context = context,
                            viewModel = viewModel,
                            session = session
                        )
                    },
                    onExport = { session ->
                        pendingExportSessionId = session.id
                        exportLauncher.launch(session.csvFileName)
                    },
                    onDelete = viewModel::deleteSession
                )
            }
        }
    } else {
        PermissionScreen(
            permissionState = uiState.permissionState,
            message = uiState.message,
            onRequestPermission = {
                permissionLauncher.launch(Manifest.permission.CAMERA)
            }
        )
    }
}

private fun shareCsv(
    context: Context,
    viewModel: PpgRecorderViewModel,
    session: PpgSession
) {
    val file = viewModel.csvFileFor(session)
    if (file == null) {
        viewModel.showMessage("CSV file was not found.")
        return
    }

    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file
    )
    val intent = Intent(Intent.ACTION_SEND)
        .setType("text/csv")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

    context.startActivity(
        Intent.createChooser(
            intent,
            "Share CSV"
        )
    )
}

private enum class CameraPpgScreen {
    Recorder,
    SavedRecords
}

private fun Context.hasCameraPermission(): Boolean {
    return ContextCompat.checkSelfPermission(
        this,
        Manifest.permission.CAMERA
    ) == PackageManager.PERMISSION_GRANTED
}
