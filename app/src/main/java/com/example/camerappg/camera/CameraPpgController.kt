package com.example.camerappg.camera

import android.content.Context
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.example.camerappg.model.PpgSample
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class CameraPpgController(
    private val context: Context,
    isRecording: () -> Boolean,
    onSample: (PpgSample) -> Unit
) {
    private val cameraExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val frameAnalyzer = PpgFrameAnalyzer(
        isRecording = isRecording,
        onSample = onSample
    )

    private var camera: Camera? = null
    private var cameraProvider: ProcessCameraProvider? = null
    private var pendingTorchEnabled: Boolean = false
    private var isReleased: Boolean = false

    fun startCamera(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        onReady: (hasFlashUnit: Boolean) -> Unit,
        onError: (Throwable) -> Unit
    ) {
        isReleased = false
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)

        cameraProviderFuture.addListener(
            {
                try {
                    val provider = cameraProviderFuture.get()
                    if (isReleased) {
                        provider.unbindAll()
                        return@addListener
                    }

                    cameraProvider = provider

                    val preview = Preview.Builder()
                        .build()
                        .also { preview ->
                            preview.setSurfaceProvider(previewView.surfaceProvider)
                        }

                    val imageAnalysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                        .also { analysis ->
                            analysis.setAnalyzer(cameraExecutor, frameAnalyzer)
                        }

                    provider.unbindAll()

                    camera = provider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        imageAnalysis
                    )

                    val hasFlashUnit = camera?.cameraInfo?.hasFlashUnit() == true
                    if (pendingTorchEnabled && hasFlashUnit) {
                        camera?.cameraControl?.enableTorch(true)
                    }

                    onReady(hasFlashUnit)
                } catch (throwable: Throwable) {
                    onError(throwable)
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    fun enableTorch(enabled: Boolean) {
        if (isReleased) return

        pendingTorchEnabled = enabled

        val boundCamera = camera ?: return
        if (!boundCamera.cameraInfo.hasFlashUnit()) return

        boundCamera.cameraControl.enableTorch(enabled)
    }

    fun resetRecordingSession() {
        if (isReleased) return

        frameAnalyzer.resetSession()
    }

    fun shutdown() {
        enableTorch(false)
        isReleased = true
        pendingTorchEnabled = false
        cameraProvider?.unbindAll()
        camera = null
        cameraProvider = null
        cameraExecutor.shutdown()
    }
}
