package com.example.camerappg

import android.Manifest
import android.content.Context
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
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.camerappg.ui.PermissionScreen
import com.example.camerappg.ui.PpgRecorderScreen
import com.example.camerappg.ui.PpgRecorderViewModel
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

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        viewModel.onPermissionChanged(isGranted)
    }

    LaunchedEffect(Unit) {
        viewModel.onPermissionChanged(
            granted = context.hasCameraPermission(),
            wasRequested = false
        )
    }

    if (context.hasCameraPermission()) {
        PpgRecorderScreen(
            uiState = uiState,
            onStartRecording = viewModel::startRecording,
            onStopRecording = viewModel::stopRecording,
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

private fun Context.hasCameraPermission(): Boolean {
    return ContextCompat.checkSelfPermission(
        this,
        Manifest.permission.CAMERA
    ) == PackageManager.PERMISSION_GRANTED
}
