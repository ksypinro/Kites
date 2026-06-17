package com.example.camerappg.camera

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy

class PpgFrameAnalyzer : ImageAnalysis.Analyzer {
    override fun analyze(imageProxy: ImageProxy) {
        try {
            // Phase 3 will extract Y-plane brightness here.
        } finally {
            imageProxy.close()
        }
    }
}

