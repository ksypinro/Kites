# Android Phone-Camera PPG Project Specification for Codex

## 0. Purpose of this Markdown File

This file is intended to be given directly to Codex as the implementation brief for an Android project that estimates a PPG-like signal from a phone camera.

The goal is to build a working Android prototype that:

1. Opens the rear camera.
2. Turns on the flash/torch.
3. Asks the user to cover the rear camera and flash with a fingertip.
4. Extracts a brightness-based PPG signal from camera frames.
5. Shows a live waveform.
6. Records samples for a fixed/manual duration.
7. Saves raw samples to CSV inside app storage.
8. Processes the signal to estimate heart rate.
9. Calculates a simple signal quality score.
10. Shows the result after recording.

This is not a medical device. The app is only a research/demo prototype for signal acquisition and experimentation.

---

## 1. Full Problem Statement

Most Android phones do not expose raw PPG sensor data from a dedicated optical sensor. However, a phone camera can be used as a rough PPG signal source.

When the user places a fingertip over the rear camera and flash, the flash illuminates the finger tissue. With each heartbeat, blood volume in the fingertip changes slightly. These blood volume changes cause small changes in light intensity captured by the camera sensor. By analyzing frame brightness over time, the app can generate a PPG-like waveform.

The project must implement a camera-based PPG recorder on Android.

### 1.1 Main Functional Goal

Create an Android app that can:

```text
Finger covers rear camera + flash
        ↓
Camera frames captured through CameraX ImageAnalysis
        ↓
Mean brightness extracted from each frame
        ↓
Brightness values stored as timestamped samples
        ↓
Signal normalized and smoothed
        ↓
Peaks detected
        ↓
Heart rate estimated
        ↓
CSV saved and result displayed
```

### 1.2 Target MVP

The first version should do only this:

```text
Open rear camera
Turn flash on
Record brightness samples
Show live graph
Stop after 30 seconds or manual Stop
Save CSV
Estimate HR from peaks
Show quality score
```

Do not implement ML in the MVP. First prove that the phone can produce a usable pulse waveform.

---

## 2. Solving Strategy

The solution should be implemented in layered phases.

### 2.1 Use CameraX ImageAnalysis

Use CameraX for camera access and frame analysis.

Use cases:

```text
Preview      -> User can see camera is active
ImageAnalysis -> App receives frames for signal extraction
```

Configuration:

```text
Camera: rear camera
Torch: ON during recording
Frame analysis: use latest frame only
Analyzer thread: background single-thread executor
UI updates: throttle to avoid excessive recomposition/drawing
```

Important requirement:

Every `ImageProxy` must be closed after analysis. Use a `try/finally` block.

```kotlin
try {
    // analyze frame
} finally {
    imageProxy.close()
}
```

### 2.2 Extract a Simple Brightness Signal First

For the MVP, do not convert YUV to RGB. Use the Y plane from `ImageProxy` as brightness.

For each frame:

1. Read the Y plane buffer.
2. Compute mean brightness.
3. Attach a timestamp.
4. Append it to an in-memory list while recording.
5. Push it to the live graph.

Sample model:

```kotlin
data class PpgSample(
    val timeMs: Long,
    val brightness: Double,
    val red: Double = 0.0,
    val green: Double = 0.0,
    val blue: Double = 0.0
)
```

The red/green/blue fields are kept for future versions but can remain `0.0` in MVP.

### 2.3 Process the Signal After Recording

After the user stops recording:

1. Extract brightness values.
2. Normalize the signal.
3. Smooth using moving average.
4. Detect peaks.
5. Calculate heart rate from peak intervals.
6. Calculate signal quality.
7. Save CSV.
8. Navigate/show result screen.

### 2.4 Do Not Overcomplicate MVP

Avoid in MVP:

```text
ML model
Cloud upload
User account
Health Connect
Google Fit
BLE wearable integration
Advanced DSP library
Medical claims
```

Add these only after the raw camera PPG waveform is reliable.

---

## 3. Recommended Tech Stack

### 3.1 Language and Platform

```text
Language: Kotlin
UI: Jetpack Compose preferred
Camera: CameraX
Minimum SDK: 26 or higher
Target SDK: latest stable available in project environment
Architecture: simple MVVM-style separation
```

### 3.2 Dependencies

Use CameraX dependencies. The exact version should be the latest stable available in the Android project setup.

Example dependency block:

```gradle
dependencies {
    def camerax_version = "1.4.2"

    implementation "androidx.camera:camera-core:$camerax_version"
    implementation "androidx.camera:camera-camera2:$camerax_version"
    implementation "androidx.camera:camera-lifecycle:$camerax_version"
    implementation "androidx.camera:camera-view:$camerax_version"
}
```

If the project uses Version Catalog, place these in `libs.versions.toml` instead.

### 3.3 Graphing

For MVP, use a custom Compose `Canvas` waveform view.

Avoid adding MPAndroidChart unless needed. A simple graph is enough.

---

## 4. Android Permissions and Manifest

Add camera permission:

```xml
<uses-permission android:name="android.permission.CAMERA" />
```

Add camera and flash features:

```xml
<uses-feature
    android:name="android.hardware.camera"
    android:required="true" />

<uses-feature
    android:name="android.hardware.camera.flash"
    android:required="false" />
```

Runtime permission flow:

1. On app launch, check camera permission.
2. If permission is missing, request camera permission.
3. If permission is granted, start camera.
4. If permission is denied, show a clear message and a retry button.

---

## 5. App Screens

### 5.1 MVP Screen: PPG Recorder

This can be one screen for the first version.

Required UI elements:

```text
Title: Camera PPG Recorder
Camera preview
Instruction text
Live waveform
Current sample count
Elapsed recording time
Start Recording button
Stop Recording button
Estimated HR after stop
Quality score after stop
Saved CSV file name/path after stop
```

Suggested instruction text:

```text
Cover the rear camera and flash with your fingertip.
Hold still with light-to-medium pressure.
Record for at least 30 seconds.
Stop if the phone becomes hot.
```

### 5.2 Optional Later Screen: Saved Records

Not required for MVP, but useful later.

```text
List CSV files from app internal storage
Open record details
Plot saved signal
Delete record
```

---

## 6. Suggested Project Structure

Use a clean structure that Codex can implement quickly.

```text
app/src/main/java/com/example/camerappg/

MainActivity.kt

camera/
  CameraPpgController.kt
  PpgFrameAnalyzer.kt

model/
  PpgSample.kt
  Peak.kt
  PpgResult.kt

processing/
  PpgProcessor.kt
  SignalFilters.kt
  PeakDetector.kt
  SignalQualityEstimator.kt

storage/
  CsvPpgStorage.kt

ui/
  PpgRecorderScreen.kt
  WaveformView.kt
  PermissionScreen.kt
```

If Codex creates a smaller app, it may combine files, but the logic should remain separated.

---

## 7. Data Models

### 7.1 PpgSample

```kotlin
data class PpgSample(
    val timeMs: Long,
    val brightness: Double,
    val red: Double = 0.0,
    val green: Double = 0.0,
    val blue: Double = 0.0
)
```

### 7.2 Peak

```kotlin
data class Peak(
    val index: Int,
    val timeMs: Long,
    val value: Double
)
```

### 7.3 PpgResult

```kotlin
data class PpgResult(
    val heartRateBpm: Double?,
    val rawSignal: List<Double>,
    val normalizedSignal: List<Double>,
    val smoothedSignal: List<Double>,
    val peaks: List<Peak>,
    val qualityScore: Double,
    val savedFileName: String? = null
)
```

---

## 8. Camera Implementation Requirements

### 8.1 Camera Setup

Use CameraX with:

```text
ProcessCameraProvider
Preview
ImageAnalysis
CameraSelector.DEFAULT_BACK_CAMERA
ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST
Single-thread executor for analyzer
```

Pseudo-implementation:

```kotlin
private fun startCamera() {
    val cameraProviderFuture = ProcessCameraProvider.getInstance(context)

    cameraProviderFuture.addListener({
        val cameraProvider = cameraProviderFuture.get()

        val preview = Preview.Builder()
            .build()
            .also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }

        val analyzer = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()

        analyzer.setAnalyzer(cameraExecutor) { imageProxy ->
            ppgFrameAnalyzer.analyze(imageProxy)
        }

        val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

        cameraProvider.unbindAll()

        camera = cameraProvider.bindToLifecycle(
            lifecycleOwner,
            cameraSelector,
            preview,
            analyzer
        )
    }, ContextCompat.getMainExecutor(context))
}
```

### 8.2 Torch Control

When recording starts:

```kotlin
camera?.cameraControl?.enableTorch(true)
```

When recording stops:

```kotlin
camera?.cameraControl?.enableTorch(false)
```

If the phone has no flash unit, the app should still run but warn the user that signal quality may be poor.

### 8.3 Frame Analyzer

The analyzer must:

1. Ignore frames when not recording.
2. Initialize start timestamp on the first recorded frame.
3. Extract mean brightness from Y plane.
4. Add the sample to the current session.
5. Close `ImageProxy` in `finally`.

Pseudo-code:

```kotlin
fun analyzeFrame(imageProxy: ImageProxy) {
    try {
        if (!isRecording) return

        val timeNs = imageProxy.imageInfo.timestamp

        if (recordingStartTimeNs == 0L) {
            recordingStartTimeNs = timeNs
        }

        val timeMs = (timeNs - recordingStartTimeNs) / 1_000_000L

        val yPlane = imageProxy.planes[0]
        val buffer = yPlane.buffer

        val data = ByteArray(buffer.remaining())
        buffer.get(data)

        var sum = 0L
        for (byte in data) {
            sum += byte.toInt() and 0xFF
        }

        val meanBrightness = sum.toDouble() / data.size.toDouble()

        val sample = PpgSample(
            timeMs = timeMs,
            brightness = meanBrightness
        )

        onSample(sample)
    } finally {
        imageProxy.close()
    }
}
```

### 8.4 Performance Rules

Analyzer must be fast.

Rules:

```text
Do not perform heavy UI work inside analyzer
Do not save file inside analyzer
Do not run heart-rate processing on every frame
Do not update UI for every single frame if it causes lag
Use latest-frame backpressure strategy
Close every ImageProxy
```

---

## 9. Recording Logic

### 9.1 Start Recording

When user taps Start:

```text
Clear previous samples
Set recordingStartTimeNs = 0
Set isRecording = true
Turn torch on
Start elapsed timer
Reset result display
```

Pseudo-code:

```kotlin
fun startRecording() {
    samples.clear()
    recordingStartTimeNs = 0L
    isRecording = true
    camera?.cameraControl?.enableTorch(true)
}
```

### 9.2 Stop Recording

When user taps Stop:

```text
Set isRecording = false
Turn torch off
Stop elapsed timer
Process samples
Save CSV
Display result
```

Pseudo-code:

```kotlin
fun stopRecording() {
    isRecording = false
    camera?.cameraControl?.enableTorch(false)

    val result = ppgProcessor.process(samples)
    val fileName = csvStorage.save(samples)

    display(result.copy(savedFileName = fileName))
}
```

### 9.3 Recording Duration

MVP should support manual Start/Stop.

Recommended recording time:

```text
Minimum: 20 seconds
Recommended: 30 seconds
Better: 30–60 seconds
```

Reason:

```text
At 75 bpm, a 5-second recording has only around 6 beats.
A 30-second recording has around 37 beats.
More beats give a more stable HR estimate.
```

Optional: add an automatic 30-second mode later.

---

## 10. Signal Processing Implementation

### 10.1 Processing Pipeline

```text
Raw brightness samples
        ↓
Normalize
        ↓
Smooth with moving average
        ↓
Detect peaks
        ↓
Calculate peak intervals
        ↓
Estimate HR
        ↓
Estimate signal quality
```

### 10.2 Normalize Signal

```kotlin
fun normalize(values: List<Double>): List<Double> {
    if (values.isEmpty()) return emptyList()

    val mean = values.average()
    val variance = values.map { (it - mean) * (it - mean) }.average()
    val std = kotlin.math.sqrt(variance)

    if (std == 0.0) return values.map { 0.0 }

    return values.map { (it - mean) / std }
}
```

### 10.3 Moving Average

```kotlin
fun movingAverage(values: List<Double>, windowSize: Int): List<Double> {
    if (values.isEmpty()) return emptyList()
    if (windowSize <= 1) return values

    val output = MutableList(values.size) { 0.0 }

    for (i in values.indices) {
        var sum = 0.0
        var count = 0

        val start = maxOf(0, i - windowSize / 2)
        val end = minOf(values.size - 1, i + windowSize / 2)

        for (j in start..end) {
            sum += values[j]
            count++
        }

        output[i] = sum / count
    }

    return output
}
```

Recommended MVP value:

```text
windowSize = 5
```

### 10.4 Peak Detection

A sample is a peak when:

```text
signal[i] > signal[i - 1]
signal[i] > signal[i + 1]
signal[i] > threshold
time since previous peak >= minDistanceMs
```

Recommended values:

```text
threshold = 0.5
minDistanceMs = 300
```

Why 300 ms?

```text
180 bpm = 3 beats per second
1 / 3 second = 333 ms
Peaks closer than around 300 ms are likely noise for this MVP
```

Implementation:

```kotlin
fun detectPeaks(
    signal: List<Double>,
    timesMs: List<Long>,
    threshold: Double = 0.5,
    minDistanceMs: Long = 300L
): List<Peak> {
    val peaks = mutableListOf<Peak>()

    for (i in 1 until signal.size - 1) {
        val isLocalMax = signal[i] > signal[i - 1] && signal[i] > signal[i + 1]
        val isAboveThreshold = signal[i] > threshold

        if (isLocalMax && isAboveThreshold) {
            val currentTime = timesMs[i]

            if (peaks.isEmpty()) {
                peaks.add(Peak(i, currentTime, signal[i]))
            } else {
                val lastPeak = peaks.last()

                if (currentTime - lastPeak.timeMs >= minDistanceMs) {
                    peaks.add(Peak(i, currentTime, signal[i]))
                } else {
                    if (signal[i] > lastPeak.value) {
                        peaks.removeAt(peaks.lastIndex)
                        peaks.add(Peak(i, currentTime, signal[i]))
                    }
                }
            }
        }
    }

    return peaks
}
```

### 10.5 Heart Rate Calculation

Peak interval method:

```text
Peak times:
1000 ms, 1800 ms, 2600 ms, 3400 ms

Intervals:
800 ms, 800 ms, 800 ms

Average interval:
800 ms = 0.8 seconds

Heart rate:
60 / 0.8 = 75 bpm
```

Implementation:

```kotlin
fun calculateHeartRate(peaks: List<Peak>): Double? {
    if (peaks.size < 3) return null

    val intervalsMs = mutableListOf<Long>()

    for (i in 1 until peaks.size) {
        intervalsMs.add(peaks[i].timeMs - peaks[i - 1].timeMs)
    }

    val validIntervals = intervalsMs.filter {
        it in 333L..1500L
    }

    if (validIntervals.size < 2) return null

    val averageIntervalMs = validIntervals.average()

    return 60_000.0 / averageIntervalMs
}
```

Valid interval meaning:

```text
333 ms ≈ 180 bpm
1500 ms ≈ 40 bpm
```

### 10.6 Signal Quality Score

Simple signal quality rules:

```text
Good signal:
- Enough samples
- Enough peaks
- Signal is not flat
- Peak intervals are reasonably consistent
```

Implementation:

```kotlin
fun estimateSignalQuality(
    signal: List<Double>,
    peaks: List<Peak>
): Double {
    if (signal.size < 300) return 0.0
    if (peaks.size < 5) return 0.0

    val max = signal.maxOrNull() ?: return 0.0
    val min = signal.minOrNull() ?: return 0.0
    val amplitude = max - min

    if (amplitude < 0.2) return 0.1

    val intervals = mutableListOf<Long>()

    for (i in 1 until peaks.size) {
        intervals.add(peaks[i].timeMs - peaks[i - 1].timeMs)
    }

    if (intervals.size < 3) return 0.2

    val mean = intervals.average()
    val std = kotlin.math.sqrt(
        intervals.map { (it - mean) * (it - mean) }.average()
    )

    val consistency = 1.0 - (std / mean).coerceIn(0.0, 1.0)

    return consistency.coerceIn(0.0, 1.0)
}
```

Interpretation:

```text
0.8–1.0 = good
0.5–0.8 = usable
0.2–0.5 = poor
0.0–0.2 = reject
```

### 10.7 Full Processor

```kotlin
fun processPpgSignal(samples: List<PpgSample>): PpgResult {
    val times = samples.map { it.timeMs }
    val raw = samples.map { it.brightness }

    val normalized = normalize(raw)
    val smoothed = movingAverage(normalized, windowSize = 5)

    val peaks = detectPeaks(
        signal = smoothed,
        timesMs = times,
        threshold = 0.5,
        minDistanceMs = 300L
    )

    val hr = calculateHeartRate(peaks)

    val quality = estimateSignalQuality(
        signal = smoothed,
        peaks = peaks
    )

    return PpgResult(
        heartRateBpm = hr,
        rawSignal = raw,
        normalizedSignal = normalized,
        smoothedSignal = smoothed,
        peaks = peaks,
        qualityScore = quality
    )
}
```

---

## 11. CSV Storage

### 11.1 File Format

CSV columns:

```csv
time_ms,brightness,red,green,blue
0,123.4,0,0,0
33,124.1,0,0,0
66,125.0,0,0,0
```

### 11.2 Save Location

Use app internal storage:

```kotlin
val file = File(context.filesDir, fileName)
```

### 11.3 Save Implementation

```kotlin
fun saveSamplesToCsv(context: Context, samples: List<PpgSample>): String {
    val fileName = "ppg_${System.currentTimeMillis()}.csv"
    val file = File(context.filesDir, fileName)

    val builder = StringBuilder()
    builder.append("time_ms,brightness,red,green,blue\n")

    for (sample in samples) {
        builder.append(
            "${sample.timeMs}," +
            "${sample.brightness}," +
            "${sample.red}," +
            "${sample.green}," +
            "${sample.blue}\n"
        )
    }

    file.writeText(builder.toString())
    return fileName
}
```

### 11.4 Debug Export

For development builds, add a simple way to share the CSV later.

Possible later options:

```text
Share sheet
Save to Downloads using MediaStore
Upload to test server
ADB pull from app data if debug/device allows
```

For MVP, displaying the saved file name is enough.

---

## 12. Live Waveform UI

### 12.1 Data Shown

The live waveform should show the latest samples only.

Recommended:

```text
Show last 300 samples
Normalize visible samples for display
Draw as a line using Compose Canvas
```

### 12.2 Waveform Behavior

```text
Before recording: empty waveform
During recording: live signal updates
After recording: final signal remains visible
```

### 12.3 Do Not Update Too Often

Update UI every few frames, not necessarily every frame.

Example:

```text
Analyzer receives ~30 fps
UI graph updates ~10 fps
```

This prevents unnecessary UI load.

---

## 13. Implementation Phases

### Phase 1: Project Setup

Tasks:

```text
Create Android Kotlin project
Add CameraX dependencies
Add CAMERA permission
Set up runtime permission handling
Create basic Compose screen
Add Start and Stop buttons
```

Acceptance criteria:

```text
App opens successfully
Camera permission is requested
Permission denied state is handled
Main screen shows controls
```

### Phase 2: Camera Preview and Torch

Tasks:

```text
Add CameraX preview
Bind rear camera
Add ImageAnalysis use case
Enable torch on Start Recording
Disable torch on Stop Recording
Handle no-flash devices gracefully
```

Acceptance criteria:

```text
Rear camera preview appears
Torch turns on during recording
Torch turns off after recording
App does not crash if flash is unavailable
```

### Phase 3: Frame Brightness Extraction

Tasks:

```text
Implement PpgFrameAnalyzer
Read Y plane from ImageProxy
Calculate mean brightness
Timestamp each sample
Store samples only while recording
Close ImageProxy in finally
```

Acceptance criteria:

```text
Sample count increases during recording
Sample count stops increasing after Stop
No CameraX frame freeze due to unclosed ImageProxy
Brightness values are non-empty and changing
```

### Phase 4: Live Waveform

Tasks:

```text
Create WaveformView using Compose Canvas
Display last 300 samples
Normalize visible samples for graph display
Throttle UI updates
```

Acceptance criteria:

```text
Waveform appears during recording
No major UI lag
Waveform changes when finger covers camera
```

### Phase 5: CSV Saving

Tasks:

```text
Create CsvPpgStorage
Save samples to internal storage
Use timestamped file names
Show saved file name in UI
```

Acceptance criteria:

```text
CSV is created after Stop
CSV has correct header
CSV has many rows for a 30-second recording
CSV includes time_ms and brightness columns
```

### Phase 6: Signal Processing

Tasks:

```text
Implement normalize
Implement movingAverage
Implement detectPeaks
Implement calculateHeartRate
Implement estimateSignalQuality
Connect result to UI
```

Acceptance criteria:

```text
After Stop, app shows HR or 'Unable to estimate'
App shows quality score
No crash for empty/short recordings
No crash for flat signal
```

### Phase 7: Result Improvements

Tasks:

```text
Show result labels clearly
Show warning for poor signal
Show recording duration
Show peak count
Show sample count
```

Acceptance criteria:

```text
User can understand whether recording was good or poor
Poor signal recordings are not presented as reliable
```

### Phase 8: Optional Enhancements

Only after MVP works:

```text
YUV to RGB conversion
Red-channel extraction
Bandpass filter 0.7–3.0 Hz
FFT-based HR estimation
30-second auto-record mode
Saved records screen
CSV sharing
Odor experiment labels: baseline, exposure, recovery
```

---

## 14. Testing Phases

### Testing Phase 1: Permission Test

Test cases:

```text
Fresh install → permission prompt appears
Allow permission → camera starts
Deny permission → app shows permission explanation
Reopen app after denial → app can request again or guide user to settings
```

Expected result:

```text
No crash in any permission state
```

### Testing Phase 2: Camera and Torch Test

Test cases:

```text
Start app on phone with flash
Start recording
Stop recording
Rotate phone if supported
Background and foreground app
```

Expected result:

```text
Preview appears
Torch turns on during recording
Torch turns off after stop/background
No camera resource crash
```

### Testing Phase 3: No Finger Test

Steps:

```text
Start recording without covering camera
Record for 20–30 seconds
Stop recording
```

Expected result:

```text
Signal is noisy or unstable
Quality score should be low
HR may be null/unavailable
App should not falsely claim high confidence
```

### Testing Phase 4: Finger + Flash Test

Steps:

```text
Cover rear camera and flash with fingertip
Use light-to-medium pressure
Hold still
Record for 30 seconds
Stop recording
```

Expected result:

```text
Periodic waveform appears
Peak count is reasonable
HR is estimated
Quality score is medium or high
CSV is saved
```

### Testing Phase 5: Flash Off / Weak Signal Test

If app has a debug option to disable torch:

```text
Record with finger but flash off
```

Expected result:

```text
Signal quality is usually weaker
Quality score should be lower than flash-on test
```

### Testing Phase 6: Movement Test

Steps:

```text
Start recording
Cover camera with finger
Move finger slightly during recording
Stop after 30 seconds
```

Expected result:

```text
Waveform becomes unstable
Peak intervals become inconsistent
Quality score drops
App warns poor signal
```

### Testing Phase 7: Pressure Test

Steps:

```text
Record with light pressure
Record with medium pressure
Record with hard pressure
Compare quality scores
```

Expected result:

```text
Medium pressure should often be best
Hard pressure may flatten the signal
Quality score should reflect poor/flat recordings
```

### Testing Phase 8: HR Comparison Test

Use a reference device or manual pulse.

Manual method:

```text
Count pulse beats for 30 seconds
Multiply by 2
Compare with app HR
```

Example:

```text
Manual count: 38 beats in 30 sec
Manual HR: 76 bpm
Camera PPG: 78 bpm
Difference: 2 bpm
```

Expected prototype tolerance:

```text
Good recording: within roughly 5–10 bpm of reference
Poor recording: app should show low quality or unable to estimate
```

### Testing Phase 9: CSV Validation

Steps:

```text
Record for 30 seconds
Save CSV
Open CSV
Check row count and timestamps
```

Expected result:

```text
Header is correct
Rows contain numeric values
time_ms increases over time
brightness is not all zero
Approximate row count is close to recording duration × camera FPS
```

### Testing Phase 10: Edge Case Tests

Test cases:

```text
Stop immediately after Start
Record for less than 3 seconds
Record with no flash device
Put app in background while recording
Start/Stop repeatedly
Deny camera permission
Low battery mode
Device gets warm
```

Expected result:

```text
No crash
Torch is always turned off when recording stops or app pauses
Short recordings show 'not enough data'
```

---

## 15. Acceptance Criteria for Completed MVP

The MVP is complete when:

```text
1. App builds successfully.
2. App requests camera permission properly.
3. Rear camera preview works.
4. Torch turns on during recording and off after recording.
5. App extracts brightness samples from frames.
6. Live waveform is displayed.
7. User can start and stop recording.
8. CSV file is saved after stop.
9. App estimates HR from detected peaks.
10. App calculates signal quality.
11. App handles poor signal and short recordings safely.
12. App makes no medical claims.
```

---

## 16. Important Failure Cases

Camera PPG can fail when:

```text
Finger does not fully cover camera
Flash does not illuminate the finger well
Finger moves
User presses too hard and blocks blood flow
Auto exposure changes during recording
Frame rate is unstable
Signal is saturated
Phone overheats from long flash use
Camera pipeline drops frames
Lighting leaks around finger
```

The app should instruct the user:

```text
Cover both camera and flash with fingertip.
Hold still.
Use light-to-medium pressure.
Record for at least 30 seconds.
Stop if phone becomes hot.
```

---

## 17. Future Version for Odor-Reaction Experiment

After the MVP works, extend the CSV format for odor reaction classification.

Suggested protocol:

```text
30 sec baseline
30 sec odor exposure
30 sec recovery
```

Extended CSV:

```csv
session_id,timestamp_ms,brightness,filtered_ppg,odor_label,event_phase
001,0,123.4,0.04,coffee,baseline
001,1000,124.1,0.08,coffee,baseline
001,30000,126.2,0.11,coffee,odor_exposure
001,60000,124.8,0.05,coffee,recovery
```

Possible features for ML later:

```text
Mean HR
HR change from baseline
Peak interval variability
Signal amplitude
Recovery speed
Baseline-to-exposure slope
Exposure-to-recovery slope
```

Do not implement this in MVP unless explicitly requested.

---

## 18. Codex Implementation Instructions

When implementing this project, Codex should:

```text
Implement the MVP first.
Prefer simple readable Kotlin code.
Keep frame analysis fast.
Always close ImageProxy in finally.
Avoid medical claims.
Avoid ML in first version.
Make the app robust against short/empty recordings.
Use internal storage CSV saving.
Use custom Compose Canvas for waveform if possible.
Show clear user instructions and quality warnings.
```

Recommended first deliverable:

```text
A complete Android Studio project that builds and runs.
MainActivity opens the PPG recorder screen.
The screen supports camera permission, preview, torch, recording, waveform, CSV saving, HR estimation, and quality score.
```

---

# Appendix A: Detailed Explanation from Previous Response

## A.1 Practical Way to Implement Phone-Camera PPG on Android

The idea is simple:

```text
Finger covers rear camera + flash
↓
Camera frames become slightly brighter/darker with blood volume changes
↓
Extract average color intensity per frame
↓
Build signal over time
↓
Filter signal
↓
Detect peaks
↓
Calculate heart rate
```

Android implementation should use CameraX ImageAnalysis for frame-by-frame processing. CameraX is the recommended high-level camera library for most Android camera app development. The analyzer should process frames quickly and release every `ImageProxy` after analysis.

---

## A.2 App Structure

For the first version, make 3 screens:

```text
1. PPGRecordActivity / Fragment
   - Shows camera preview
   - Start / Stop button
   - Live waveform
   - Current heart rate

2. PPGResultActivity / Fragment
   - Shows saved PPG waveform
   - Shows estimated HR
   - Shows quality score

3. SavedRecordsActivity / Fragment
   - Lists previous recordings
```

For testing, start with only one screen:

```text
Start Recording
Stop Recording
Live PPG graph
Save CSV
```

---

## A.3 Required Permissions

In `AndroidManifest.xml`:

```xml
<uses-permission android:name="android.permission.CAMERA" />

<uses-feature
    android:name="android.hardware.camera"
    android:required="true" />

<uses-feature
    android:name="android.hardware.camera.flash"
    android:required="false" />
```

At runtime, ask for camera permission before opening CameraX.

---

## A.4 Add CameraX Dependencies

In `build.gradle`:

```gradle
dependencies {
    def camerax_version = "1.4.2"

    implementation "androidx.camera:camera-core:$camerax_version"
    implementation "androidx.camera:camera-camera2:$camerax_version"
    implementation "androidx.camera:camera-lifecycle:$camerax_version"
    implementation "androidx.camera:camera-view:$camerax_version"
}
```

The exact version may change, so check the latest stable CameraX version in Android Studio when creating the project.

---

## A.5 Camera Setup

Use the back camera and enable torch/flash.

CameraX pipeline:

```text
Preview
+ ImageAnalysis
+ Back camera
+ Torch ON
```

Important points:

```text
Use rear camera
Use 30 fps if possible
Keep image analysis fast
Close every ImageProxy
Turn torch off when recording stops
```

Example Kotlin structure:

```kotlin
class PpgActivity : AppCompatActivity() {

    private lateinit var previewView: PreviewView

    private var camera: Camera? = null
    private val ppgSamples = mutableListOf<PpgSample>()

    private var isRecording = false
    private var recordingStartTimeNs: Long = 0L

    data class PpgSample(
        val timeMs: Long,
        val red: Double,
        val green: Double,
        val blue: Double,
        val brightness: Double
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        previewView = PreviewView(this)
        setContentView(previewView)

        startCamera()
    }

    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)

        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()

            val preview = Preview.Builder()
                .build()
                .also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }

            val analyzer = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()

            analyzer.setAnalyzer(
                Executors.newSingleThreadExecutor()
            ) { imageProxy ->
                analyzeFrame(imageProxy)
            }

            val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

            cameraProvider.unbindAll()

            camera = cameraProvider.bindToLifecycle(
                this,
                cameraSelector,
                preview,
                analyzer
            )

            camera?.cameraControl?.enableTorch(true)

        }, ContextCompat.getMainExecutor(this))
    }
}
```

---

## A.6 Extract PPG Signal from Camera Frames

The camera image arrives in YUV format. For a simple first version, use the Y plane as brightness.

For better PPG later, convert YUV to RGB and inspect red/green channel intensity. In many camera-PPG setups, the red channel is useful because the finger is illuminated by the phone flash and appears red. Green can also work depending on camera behavior.

For first prototype:

```text
Option A: Use Y/brightness plane
Easier and faster

Option B: Convert YUV to RGB and average red channel
Better PPG signal, more work
```

Start with brightness, then improve to red channel later.

Simple brightness extraction:

```kotlin
private fun analyzeFrame(imageProxy: ImageProxy) {
    try {
        if (!isRecording) {
            imageProxy.close()
            return
        }

        val timeNs = imageProxy.imageInfo.timestamp

        if (recordingStartTimeNs == 0L) {
            recordingStartTimeNs = timeNs
        }

        val timeMs = (timeNs - recordingStartTimeNs) / 1_000_000L

        val yPlane = imageProxy.planes[0]
        val buffer = yPlane.buffer

        val data = ByteArray(buffer.remaining())
        buffer.get(data)

        var sum = 0L

        for (byte in data) {
            sum += byte.toInt() and 0xFF
        }

        val meanBrightness = sum.toDouble() / data.size.toDouble()

        val sample = PpgSample(
            timeMs = timeMs,
            red = 0.0,
            green = 0.0,
            blue = 0.0,
            brightness = meanBrightness
        )

        ppgSamples.add(sample)

        if (ppgSamples.size % 10 == 0) {
            updateUiWithLatestSignal()
        }

    } finally {
        imageProxy.close()
    }
}
```

Implementation note: do not call `imageProxy.close()` both inside the early return and inside `finally` in final production code. Prefer this pattern:

```kotlin
private fun analyzeFrame(imageProxy: ImageProxy) {
    try {
        if (!isRecording) return
        // analyze frame
    } finally {
        imageProxy.close()
    }
}
```

---

## A.7 Start and Stop Recording

```kotlin
private fun startPpgRecording() {
    ppgSamples.clear()
    recordingStartTimeNs = 0L
    isRecording = true

    camera?.cameraControl?.enableTorch(true)
}

private fun stopPpgRecording() {
    isRecording = false

    camera?.cameraControl?.enableTorch(false)

    val processed = processPpgSignal(ppgSamples)
    saveSamplesToCsv(ppgSamples)
}
```

---

## A.8 Recommended Recording Duration

For first testing:

```text
Minimum: 20 seconds
Better: 30–60 seconds
Frame rate target: around 30 fps
Expected samples: around 600–1800 samples
```

Why not 5 seconds?

Because heart rate needs several beats. If user heart rate is 75 bpm:

```text
75 bpm = 1.25 beats/second

In 5 seconds:
around 6 beats only

In 30 seconds:
around 37 beats
```

So 30 seconds gives a much more stable result.

---

## A.9 Clean the Raw Signal

Raw camera brightness will contain:

```text
PPG pulse wave
+ finger movement
+ pressure changes
+ auto exposure changes
+ noise
```

Processing steps:

```text
1. Remove invalid samples
2. Normalize signal
3. Smooth signal
4. Bandpass filter later
5. Detect peaks
6. Calculate HR
```

For heart rate, a useful frequency range is roughly:

```text
0.7 Hz to 3.0 Hz
= 42 bpm to 180 bpm
```

For a simple first implementation, use moving average smoothing.

```kotlin
private fun movingAverage(values: List<Double>, windowSize: Int): List<Double> {
    if (values.isEmpty()) return emptyList()

    val output = MutableList(values.size) { 0.0 }

    for (i in values.indices) {
        var sum = 0.0
        var count = 0

        val start = maxOf(0, i - windowSize / 2)
        val end = minOf(values.size - 1, i + windowSize / 2)

        for (j in start..end) {
            sum += values[j]
            count++
        }

        output[i] = sum / count
    }

    return output
}
```

Normalize:

```kotlin
private fun normalize(values: List<Double>): List<Double> {
    val mean = values.average()
    val std = kotlin.math.sqrt(values.map { (it - mean) * (it - mean) }.average())

    if (std == 0.0) return values.map { 0.0 }

    return values.map { (it - mean) / std }
}
```

---

## A.10 Peak Detection

After smoothing and normalization, detect local maxima.

Basic logic:

```text
A sample is a peak if:
signal[i] > signal[i - 1]
signal[i] > signal[i + 1]
signal[i] > threshold
distance from previous peak is reasonable
```

For heart rate, reject peaks too close together.

Example:

```text
Maximum realistic HR = 180 bpm
180 bpm = 3 beats/sec
Minimum peak distance = 1 / 3 sec = 333 ms
```

So if two peaks are closer than around 300 ms, treat one as noise.

Kotlin example:

```kotlin
data class Peak(
    val index: Int,
    val timeMs: Long,
    val value: Double
)

private fun detectPeaks(
    signal: List<Double>,
    timesMs: List<Long>,
    threshold: Double = 0.5,
    minDistanceMs: Long = 300L
): List<Peak> {
    val peaks = mutableListOf<Peak>()

    for (i in 1 until signal.size - 1) {
        val isLocalMax = signal[i] > signal[i - 1] && signal[i] > signal[i + 1]
        val isAboveThreshold = signal[i] > threshold

        if (isLocalMax && isAboveThreshold) {
            val currentTime = timesMs[i]

            if (peaks.isEmpty()) {
                peaks.add(Peak(i, currentTime, signal[i]))
            } else {
                val lastPeak = peaks.last()

                if (currentTime - lastPeak.timeMs >= minDistanceMs) {
                    peaks.add(Peak(i, currentTime, signal[i]))
                } else {
                    if (signal[i] > lastPeak.value) {
                        peaks.removeAt(peaks.lastIndex)
                        peaks.add(Peak(i, currentTime, signal[i]))
                    }
                }
            }
        }
    }

    return peaks
}
```

---

## A.11 Heart Rate Calculation

Calculate intervals between peaks:

```text
Peak times:
1000 ms, 1800 ms, 2600 ms, 3400 ms

Intervals:
800 ms, 800 ms, 800 ms

Average interval:
800 ms = 0.8 sec

HR:
60 / 0.8 = 75 bpm
```

Kotlin:

```kotlin
private fun calculateHeartRate(peaks: List<Peak>): Double? {
    if (peaks.size < 3) return null

    val intervalsMs = mutableListOf<Long>()

    for (i in 1 until peaks.size) {
        intervalsMs.add(peaks[i].timeMs - peaks[i - 1].timeMs)
    }

    val validIntervals = intervalsMs.filter {
        it in 333L..1500L
    }

    if (validIntervals.size < 2) return null

    val averageIntervalMs = validIntervals.average()

    return 60_000.0 / averageIntervalMs
}
```

---

## A.12 Full Processing Function

```kotlin
data class PpgResult(
    val heartRateBpm: Double?,
    val rawSignal: List<Double>,
    val normalizedSignal: List<Double>,
    val smoothedSignal: List<Double>,
    val peaks: List<Peak>,
    val qualityScore: Double
)

private fun processPpgSignal(samples: List<PpgSample>): PpgResult {
    val times = samples.map { it.timeMs }
    val raw = samples.map { it.brightness }

    val normalized = normalize(raw)
    val smoothed = movingAverage(normalized, windowSize = 5)

    val peaks = detectPeaks(
        signal = smoothed,
        timesMs = times,
        threshold = 0.5,
        minDistanceMs = 300L
    )

    val hr = calculateHeartRate(peaks)

    val quality = estimateSignalQuality(
        signal = smoothed,
        peaks = peaks
    )

    return PpgResult(
        heartRateBpm = hr,
        rawSignal = raw,
        normalizedSignal = normalized,
        smoothedSignal = smoothed,
        peaks = peaks,
        qualityScore = quality
    )
}
```

---

## A.13 Signal Quality Check

Do not trust every recording. Add a quality score.

Simple quality rules:

```text
Good signal:
- Enough samples
- Enough peaks
- Peak intervals are consistent
- Signal amplitude is not flat
- No huge sudden jumps
```

Example:

```kotlin
private fun estimateSignalQuality(
    signal: List<Double>,
    peaks: List<Peak>
): Double {
    if (signal.size < 300) return 0.0
    if (peaks.size < 5) return 0.0

    val amplitude = signal.maxOrNull()!! - signal.minOrNull()!!

    if (amplitude < 0.2) return 0.1

    val intervals = mutableListOf<Long>()

    for (i in 1 until peaks.size) {
        intervals.add(peaks[i].timeMs - peaks[i - 1].timeMs)
    }

    if (intervals.size < 3) return 0.2

    val mean = intervals.average()
    val std = kotlin.math.sqrt(
        intervals.map { (it - mean) * (it - mean) }.average()
    )

    val consistency = 1.0 - (std / mean).coerceIn(0.0, 1.0)

    return consistency.coerceIn(0.0, 1.0)
}
```

Interpretation:

```text
0.8–1.0 = good
0.5–0.8 = usable
0.2–0.5 = poor
0.0–0.2 = reject
```

---

## A.14 Save Raw Data to CSV

Save everything, even if processing is not perfect yet.

CSV format:

```csv
time_ms,brightness,red,green,blue
0,123.4,0,0,0
33,124.1,0,0,0
66,125.0,0,0,0
```

Kotlin:

```kotlin
private fun saveSamplesToCsv(samples: List<PpgSample>) {
    val fileName = "ppg_${System.currentTimeMillis()}.csv"
    val file = File(filesDir, fileName)

    val builder = StringBuilder()
    builder.append("time_ms,brightness,red,green,blue\n")

    for (sample in samples) {
        builder.append(
            "${sample.timeMs}," +
            "${sample.brightness}," +
            "${sample.red}," +
            "${sample.green}," +
            "${sample.blue}\n"
        )
    }

    file.writeText(builder.toString())
}
```

---

## A.15 Plotting in Android

For quick plotting, use:

```text
MPAndroidChart
or
custom Canvas View
```

For a first version, use custom Canvas.

Graph logic:

```text
Take last 300 samples
Normalize them
Map x = index
Map y = signal value
Draw line
```

You do not need a perfect graph library at the beginning. The goal is just to see whether a pulse wave appears.

---

## A.16 Testing Plan

### Test 1: No finger

Expected result:

```text
Flat/noisy signal
Poor quality score
No reliable HR
```

### Test 2: Finger on camera, flash off

Expected result:

```text
Usually weak signal
May fail
Quality score low or medium
```

### Test 3: Finger on camera, flash on

Expected result:

```text
Clear periodic waveform
HR close to real heart rate
Quality score higher
```

### Test 4: Compare with watch/manual HR

Record 30 seconds.

At same time, compare with:

```text
Galaxy Watch / Apple Watch HR
or
manual pulse count
```

Manual method:

```text
Count beats for 30 seconds
Multiply by 2
```

Example:

```text
Manual count: 38 beats in 30 sec
Manual HR: 76 bpm

Camera PPG: 78 bpm

Difference: 2 bpm
```

That is acceptable for prototype.

### Test 5: Movement test

Ask user to slightly move finger.

Expected:

```text
Signal quality drops
Peak detection becomes unstable
App should warn: "Poor signal, keep finger still"
```

### Test 6: Finger pressure test

Too much pressure can reduce blood flow and flatten the PPG waveform.

Test:

```text
Light pressure
Medium pressure
Hard pressure
```

Expected:

```text
Medium pressure gives best signal
Hard pressure may reduce pulse amplitude
```

---

## A.17 How to Verify in Python

Export CSV and inspect.

Simple Python test:

```python
import pandas as pd
import matplotlib.pyplot as plt

df = pd.read_csv("ppg.csv")

plt.plot(df["time_ms"], df["brightness"])
plt.xlabel("Time (ms)")
plt.ylabel("Brightness")
plt.title("Raw Camera PPG Signal")
plt.show()
```

Then normalize:

```python
signal = df["brightness"].values
signal = (signal - signal.mean()) / signal.std()

plt.plot(df["time_ms"], signal)
plt.xlabel("Time (ms)")
plt.ylabel("Normalized signal")
plt.title("Normalized PPG Signal")
plt.show()
```

You should see a repeating wave. It may look inverted depending on camera exposure and channel choice.

---

## A.18 Main Failure Cases

Camera PPG fails or becomes unstable when:

```text
Finger does not fully cover camera
Flash is not close enough to camera
Finger moves
Too much pressure blocks blood flow
Auto exposure keeps changing
Frame rate is unstable
Skin/camera/flash combination gives weak signal
Phone overheats from long flash use
Camera pipeline drops frames
```

For the app, show user instructions:

```text
Cover both camera and flash with fingertip.
Hold still.
Use light-to-medium pressure.
Record for at least 30 seconds.
Stop if phone becomes hot.
```

---

## A.19 Better Version After Prototype

Once the brightness version works, improve it:

```text
1. Convert YUV to RGB
2. Extract red-channel average
3. Add real bandpass filter: 0.7–3.0 Hz
4. Add FFT-based HR estimation
5. Add motion/quality detection
6. Save raw + filtered signal
7. Compare against watch HR
8. Build dataset for odor-reaction experiment
```

For odor-reaction project, save data like this:

```csv
session_id,timestamp_ms,brightness,filtered_ppg,odor_label,event_phase
001,0,123.4,0.04,coffee,baseline
001,1000,124.1,0.08,coffee,baseline
001,30000,126.2,0.11,coffee,odor_exposure
001,60000,124.8,0.05,coffee,recovery
```

Suggested protocol:

```text
30 sec baseline
30 sec odor exposure
30 sec recovery
```

Then extract features:

```text
Mean HR
HR change from baseline
Peak interval variability
Signal amplitude
Recovery speed
```

---

# Appendix B: Official Reference Links

Use these as implementation references:

1. CameraX ImageAnalysis: https://developer.android.com/media/camera/camerax/analyze
2. CameraControl enableTorch API: https://developer.android.com/reference/androidx/camera/core/CameraControl
3. Declare app permissions: https://developer.android.com/training/permissions/declaring
4. Request runtime permissions: https://developer.android.com/training/permissions/requesting
5. Android Sensor API reference: https://developer.android.com/reference/android/hardware/Sensor

