# Android Camera PPG Implementation Plan

## 1. Plan Purpose

This document breaks the Android Camera PPG project into detailed, modular implementation processes and subprocesses.

The plan assumes the project may start from an empty workspace or from a newly created Android Studio project. Each process should be implemented and verified independently before moving to the next one.

## 2. Delivery Strategy

Build the MVP in vertical slices:

1. Create a buildable Android app.
2. Add permission handling.
3. Add camera preview.
4. Add torch and recording state.
5. Add frame brightness extraction.
6. Add live waveform.
7. Add CSV saving.
8. Add signal processing.
9. Add result and quality feedback.
10. Harden lifecycle and edge cases.
11. Validate on a physical Android phone.

## 3. Process 0: Project Decisions and Setup Inputs

### 0.1 Confirm Project Mode

Tasks:

1. Decide whether to create a new Android project or use an existing one.
2. If creating a new project, choose:
   - App name: `Camera PPG Recorder`
   - Package name: `com.example.camerappg` or project-specific package
   - Language: Kotlin
   - UI: Jetpack Compose
   - Minimum SDK: 26
3. If using an existing project, identify existing:
   - Package name
   - Gradle structure
   - Compose setup
   - Version catalog usage
   - Existing app theme

Output:

```text
Known project structure and package naming.
```

Done when:

```text
The implementation target is clear and the package/dependency strategy is chosen.
```

### 0.2 Define MVP Scope Lock

Tasks:

1. Mark the following as required:
   - Camera permission
   - CameraX preview
   - ImageAnalysis
   - Torch on/off
   - Brightness samples
   - Live waveform
   - CSV save
   - HR estimate
   - Quality score
2. Mark the following as out of scope:
   - ML
   - Cloud
   - Accounts
   - Health integrations
   - Advanced DSP
   - Odor experiment labels

Output:

```text
Stable MVP boundary.
```

Done when:

```text
Implementation avoids optional features until MVP works.
```

## 4. Process 1: Android Project Scaffold

### 1.1 Create or Open Android Project

Tasks:

1. Create a Kotlin Android application if no app exists.
2. Enable Jetpack Compose.
3. Confirm `MainActivity` launches.
4. Confirm Gradle sync succeeds.
5. Confirm app builds on command line or Android Studio.

Output:

```text
Buildable Android project.
```

Done when:

```text
The default app launches on an emulator or device.
```

### 1.2 Configure Gradle

Tasks:

1. Add CameraX dependencies:
   - `camera-core`
   - `camera-camera2`
   - `camera-lifecycle`
   - `camera-view`
2. Add Compose dependencies if not already present.
3. Add lifecycle ViewModel dependencies if using ViewModel.
4. Use Version Catalog if the project already uses it.
5. Avoid introducing chart libraries for MVP.

Output:

```text
CameraX and Compose dependencies available.
```

Done when:

```text
Gradle sync and build pass.
```

### 1.3 Configure Manifest

Tasks:

1. Add `CAMERA` permission.
2. Add camera hardware feature as required.
3. Add flash hardware feature as not required.
4. Confirm no storage permission is needed for internal storage.

Output:

```text
Manifest supports camera and optional flash.
```

Done when:

```text
App installs and permission can be requested at runtime.
```

## 5. Process 2: Core Models

### 2.1 Implement `PpgSample`

Tasks:

1. Create `model/PpgSample.kt`.
2. Add fields:
   - `timeMs: Long`
   - `brightness: Double`
   - `red: Double = 0.0`
   - `green: Double = 0.0`
   - `blue: Double = 0.0`

Done when:

```text
The sample model compiles and can represent one camera frame measurement.
```

### 2.2 Implement `Peak`

Tasks:

1. Create `model/Peak.kt`.
2. Add fields:
   - `index: Int`
   - `timeMs: Long`
   - `value: Double`

Done when:

```text
Detected peaks can be represented independently of the processor.
```

### 2.3 Implement `PpgResult`

Tasks:

1. Create `model/PpgResult.kt`.
2. Add:
   - `heartRateBpm: Double?`
   - `rawSignal: List<Double>`
   - `normalizedSignal: List<Double>`
   - `smoothedSignal: List<Double>`
   - `peaks: List<Peak>`
   - `qualityScore: Double`
   - `savedFileName: String? = null`

Done when:

```text
Signal processing can return all information needed by the result UI.
```

## 6. Process 3: UI State and ViewModel

### 3.1 Define UI State Model

Tasks:

1. Create a `PpgRecorderUiState`.
2. Include:
   - permission status
   - camera status
   - `isRecording`
   - elapsed time
   - sample count
   - waveform values
   - result
   - saved file name
   - error or warning message
   - flash availability warning
3. Keep UI state immutable.

Done when:

```text
The UI can render from one state object.
```

### 3.2 Implement ViewModel Skeleton

Tasks:

1. Create `PpgRecorderViewModel`.
2. Add private mutable sample list.
3. Add public UI state flow or Compose state.
4. Add command functions:
   - `startRecording()`
   - `stopRecording()`
   - `onSample(sample)`
   - `onCameraReady()`
   - `onCameraError(error)`
   - `onPermissionChanged(granted)`
5. Keep camera-specific implementation outside the ViewModel where possible.

Done when:

```text
Buttons can call ViewModel methods even before camera is connected.
```

### 3.3 Add Recording Timer

Tasks:

1. Start elapsed timer on `startRecording()`.
2. Stop elapsed timer on `stopRecording()`.
3. Update elapsed time every 250 ms or 500 ms.
4. Reset elapsed time on new recording.
5. Avoid timer leaks when ViewModel clears.

Done when:

```text
Elapsed time updates during recording and stops after recording.
```

## 7. Process 4: Permission UI

### 4.1 Runtime Permission Launcher

Tasks:

1. Use Android runtime permission API.
2. Check camera permission on app launch.
3. Request permission when missing.
4. Update UI state based on permission result.

Done when:

```text
Permission prompt appears on fresh install.
```

### 4.2 Permission Screen

Tasks:

1. Create `PermissionScreen`.
2. Explain why camera access is needed.
3. Add retry/request button.
4. Handle denied state.
5. Avoid medical claims in copy.

Done when:

```text
User can grant permission or see clear denied-state guidance.
```

## 8. Process 5: Main Recorder Screen

### 5.1 Build Static Screen Layout

Tasks:

1. Create `PpgRecorderScreen`.
2. Add title: `Camera PPG Recorder`.
3. Add instruction text.
4. Add preview area placeholder.
5. Add waveform placeholder.
6. Add sample count.
7. Add elapsed time.
8. Add Start and Stop buttons.
9. Add result area.

Done when:

```text
The main screen renders without camera integration.
```

### 5.2 Add Button State Logic

Tasks:

1. Enable Start only when permission and camera are ready and not recording.
2. Enable Stop only when recording.
3. Disable both while processing if needed.
4. Clear old result on new Start.

Done when:

```text
Controls match current state and prevent duplicate actions.
```

### 5.3 Add Result Display

Tasks:

1. Show HR when `heartRateBpm` is non-null.
2. Show `Unable to estimate` when HR is null.
3. Show quality score.
4. Show quality label.
5. Show peak count.
6. Show saved CSV file name.
7. Show poor signal warning when quality is low.

Done when:

```text
Result area clearly explains what happened after Stop.
```

## 9. Process 6: Camera Preview and Controller

### 6.1 Create `CameraPpgController`

Tasks:

1. Create controller class in `camera/`.
2. Hold references to:
   - context
   - lifecycle owner
   - camera provider
   - camera
   - analyzer executor
3. Expose methods:
   - `startCamera(...)`
   - `enableTorch(enabled)`
   - `hasFlashUnit()`
   - `stopCamera()`
   - `shutdown()`

Done when:

```text
Camera responsibilities are isolated from UI code.
```

### 6.2 Bind CameraX Preview

Tasks:

1. Use `ProcessCameraProvider.getInstance(context)`.
2. Build `Preview`.
3. Connect preview to `PreviewView.surfaceProvider`.
4. Use `CameraSelector.DEFAULT_BACK_CAMERA`.
5. Call `unbindAll()` before binding.
6. Bind preview to lifecycle.

Done when:

```text
Rear camera preview appears on the screen.
```

### 6.3 Add Android View Interop for Preview

Tasks:

1. Use `AndroidView` in Compose.
2. Create `PreviewView`.
3. Pass it to camera controller.
4. Preserve stable preview sizing.

Done when:

```text
Compose screen displays the CameraX preview.
```

### 6.4 Handle Camera Errors

Tasks:

1. Catch camera provider and binding exceptions.
2. Surface error to UI state.
3. Show retry option.
4. Avoid crash if camera is unavailable.

Done when:

```text
Camera failure produces a readable UI error instead of a crash.
```

## 10. Process 7: Torch Control

### 7.1 Enable Torch on Start

Tasks:

1. In `startRecording()`, call camera controller `enableTorch(true)`.
2. Check `cameraInfo.hasFlashUnit()`.
3. If no flash, keep recording and show warning.

Done when:

```text
Torch turns on when recording starts on supported devices.
```

### 7.2 Disable Torch on Stop

Tasks:

1. In `stopRecording()`, call `enableTorch(false)`.
2. Also disable torch on cancellation and app pause.
3. Handle failed torch control gracefully.

Done when:

```text
Torch reliably turns off after recording.
```

## 11. Process 8: Frame Analyzer

### 8.1 Create `PpgFrameAnalyzer`

Tasks:

1. Create `camera/PpgFrameAnalyzer.kt`.
2. Accept:
   - recording state accessor
   - sample callback
   - optional session timestamp reset hook
3. Store `recordingStartTimeNs`.
4. Add `reset()` method for new recordings.

Done when:

```text
Analyzer can be connected to ImageAnalysis.
```

### 8.2 Implement Safe `ImageProxy` Handling

Tasks:

1. Wrap analysis in `try/finally`.
2. Return early when not recording.
3. Always close `imageProxy` in `finally`.
4. Avoid duplicate `close()` calls.

Done when:

```text
CameraX analysis does not freeze from unclosed frames.
```

### 8.3 Extract Mean Brightness

Tasks:

1. Read `imageProxy.planes[0]`.
2. Read buffer bytes.
3. Convert bytes with `byte.toInt() and 0xFF`.
4. Sum values.
5. Divide by byte count.
6. Guard against empty buffer.

Done when:

```text
Each analyzed frame can produce a numeric brightness value.
```

### 8.4 Attach Timestamp

Tasks:

1. Read `imageProxy.imageInfo.timestamp`.
2. If `recordingStartTimeNs == 0L`, initialize it.
3. Calculate relative `timeMs`.
4. Create `PpgSample`.
5. Emit sample.

Done when:

```text
Recorded samples have increasing relative timestamps.
```

### 8.5 Connect Analyzer to CameraX

Tasks:

1. Build `ImageAnalysis`.
2. Set backpressure strategy to `STRATEGY_KEEP_ONLY_LATEST`.
3. Set analyzer on a single-thread executor.
4. Pass samples to ViewModel.

Done when:

```text
Sample count increases while recording.
```

## 12. Process 9: Recording Session Logic

### 9.1 Implement Start Recording

Tasks:

1. Clear samples.
2. Reset analyzer timestamp.
3. Reset waveform.
4. Reset result.
5. Reset warning messages.
6. Set `isRecording = true`.
7. Enable torch.
8. Start timer.

Done when:

```text
New recording starts cleanly with no old samples or old results.
```

### 9.2 Implement Sample Append

Tasks:

1. Ignore samples if not recording.
2. Append sample to in-memory list.
3. Update sample count.
4. Update waveform only at a throttled cadence.
5. Keep only last 300 samples in waveform state.

Done when:

```text
Recording captures many samples without overloading the UI.
```

### 9.3 Implement Stop Recording

Tasks:

1. Ignore duplicate Stop if already stopped.
2. Set `isRecording = false`.
3. Disable torch.
4. Stop timer.
5. Snapshot current samples.
6. Move UI into processing state.
7. Trigger CSV save and processing.

Done when:

```text
Stop reliably ends capture and begins result generation.
```

### 9.4 Handle Immediate Stop

Tasks:

1. Allow Stop after very few samples.
2. Save CSV if samples exist.
3. Return null HR for short recordings.
4. Show not enough data message.

Done when:

```text
Start then immediate Stop does not crash.
```

## 13. Process 10: Live Waveform

### 10.1 Create `WaveformView`

Tasks:

1. Create Compose Canvas component.
2. Accept `List<Double>`.
3. Handle empty list by drawing neutral baseline or empty state.
4. Normalize visible values.
5. Map sample index to x-coordinate.
6. Map normalized value to y-coordinate.
7. Draw line path.

Done when:

```text
Waveform component renders test data correctly.
```

### 10.2 Integrate Live Samples

Tasks:

1. Pass latest waveform values from UI state.
2. Show last 300 samples.
3. Update around 10 times per second or less.
4. Keep waveform stable after Stop.

Done when:

```text
Waveform moves during recording and remains after Stop.
```

### 10.3 Waveform Robustness

Tasks:

1. Handle all-equal values.
2. Handle one sample.
3. Handle NaN or infinite values defensively.
4. Avoid layout shifts.

Done when:

```text
Waveform never crashes on bad input.
```

## 14. Process 11: CSV Storage

### 11.1 Create `CsvPpgStorage`

Tasks:

1. Create `storage/CsvPpgStorage.kt`.
2. Accept Android `Context`.
3. Generate file name `ppg_<epoch_ms>.csv`.
4. Use `context.filesDir`.

Done when:

```text
Storage class can identify where files should be written.
```

### 11.2 Write CSV

Tasks:

1. Add header:
   - `time_ms,brightness,red,green,blue`
2. Write one row per sample.
3. Use numeric values as strings.
4. Return saved file name.
5. Surface file write failures.

Done when:

```text
CSV file is created after Stop.
```

### 11.3 Connect Storage to Stop Flow

Tasks:

1. Save samples after Stop.
2. Do not save in analyzer.
3. Attach saved file name to result.
4. Display saved file name in UI.

Done when:

```text
User can see the CSV file name after each recording.
```

## 15. Process 12: Signal Processing

### 12.1 Implement `SignalFilters.normalize`

Tasks:

1. Return empty list for empty input.
2. Calculate mean.
3. Calculate variance.
4. Calculate standard deviation.
5. Return zeros if standard deviation is zero.
6. Return z-score list otherwise.

Done when:

```text
Flat and normal signals normalize safely.
```

### 12.2 Implement `SignalFilters.movingAverage`

Tasks:

1. Return empty list for empty input.
2. Return original values if window size is 1 or less.
3. Use centered moving average.
4. Handle edges with partial windows.
5. Preserve input length.

Done when:

```text
Smoothed signal has the same number of samples as input.
```

### 12.3 Implement `PeakDetector.detectPeaks`

Tasks:

1. Iterate from index 1 to size - 2.
2. Check local maximum.
3. Check threshold.
4. Check minimum time distance.
5. Replace previous peak if candidate is closer but higher.
6. Return list of `Peak`.

Done when:

```text
Synthetic wave-like test data produces expected peak positions.
```

### 12.4 Implement Heart Rate Calculation

Tasks:

1. Require at least 3 peaks.
2. Calculate intervals.
3. Filter valid intervals from 333 ms to 1500 ms.
4. Require at least 2 valid intervals.
5. Return `60_000.0 / averageIntervalMs`.
6. Return null when not enough valid intervals exist.

Done when:

```text
Known interval samples produce expected bpm.
```

### 12.5 Implement `SignalQualityEstimator`

Tasks:

1. Return 0.0 for fewer than 300 signal samples.
2. Return 0.0 for fewer than 5 peaks.
3. Calculate amplitude.
4. Return low score for flat signal.
5. Calculate interval consistency.
6. Clamp result to 0.0 through 1.0.

Done when:

```text
Flat, short, noisy, and regular synthetic signals receive sensible scores.
```

### 12.6 Implement `PpgProcessor`

Tasks:

1. Extract `times`.
2. Extract raw brightness.
3. Normalize raw brightness.
4. Smooth normalized signal.
5. Detect peaks.
6. Calculate HR.
7. Calculate quality.
8. Return `PpgResult`.

Done when:

```text
One function converts recorded samples into a full result object.
```

## 16. Process 13: Result and Feedback Polish

### 13.1 Result Formatting

Tasks:

1. Format HR to whole bpm or one decimal place.
2. Format quality score to two decimals.
3. Add quality label.
4. Show peak count.
5. Show sample count.
6. Show recording duration.

Done when:

```text
Result is understandable to a non-developer test user.
```

### 13.2 Poor Signal Feedback

Tasks:

1. Show warning if quality below 0.50.
2. Show not enough data if sample count below threshold.
3. Show unable-to-estimate if HR is null.
4. Suggest:
   - cover camera and flash
   - hold still
   - use light-to-medium pressure
   - record for 30 seconds

Done when:

```text
Poor recordings guide the user toward better technique.
```

### 13.3 Non-Medical Disclaimer

Tasks:

1. Add concise disclaimer on screen or about area.
2. Avoid medical claims.
3. Use wording such as:
   - `Research prototype only. Not for medical use.`

Done when:

```text
The app clearly avoids clinical positioning.
```

## 17. Process 14: Lifecycle and Resource Safety

### 14.1 App Pause Handling

Tasks:

1. Observe lifecycle.
2. If app pauses during recording:
   - stop recording or cancel recording
   - turn off torch
3. Update UI state.
4. Avoid leaving torch on.

Done when:

```text
Backgrounding the app does not leave flash active.
```

### 14.2 Destroy Handling

Tasks:

1. Shutdown analyzer executor.
2. Unbind camera use cases if needed.
3. Release references.

Done when:

```text
No camera or executor resources leak after closing app.
```

### 14.3 Repeated Start and Stop

Tasks:

1. Start and stop recording multiple times.
2. Ensure each session clears previous samples.
3. Ensure each session creates a new CSV.
4. Ensure old results do not contaminate new results.

Done when:

```text
Repeated sessions behave consistently.
```

## 18. Process 15: Unit Tests

### 15.1 Test Signal Filters

Tests:

1. Empty normalize returns empty.
2. Flat normalize returns zeros.
3. Normal values produce near-zero mean.
4. Moving average preserves length.
5. Moving average handles edges.

Done when:

```text
Filter tests pass locally.
```

### 15.2 Test Peak Detector

Tests:

1. Empty signal returns no peaks.
2. Flat signal returns no peaks.
3. Simple periodic signal returns expected peaks.
4. Peaks below threshold are ignored.
5. Too-close peaks keep the higher peak.

Done when:

```text
Peak detector behavior is predictable.
```

### 15.3 Test Heart Rate Calculation

Tests:

1. Peaks every 1000 ms produce 60 bpm.
2. Peaks every 800 ms produce 75 bpm.
3. Fewer than 3 peaks returns null.
4. Invalid intervals are filtered.
5. Too few valid intervals returns null.

Done when:

```text
HR tests pass with known synthetic peak data.
```

### 15.4 Test Quality Estimator

Tests:

1. Short signal returns 0.0.
2. Too few peaks returns 0.0.
3. Flat signal returns low score.
4. Regular intervals return higher score.
5. Irregular intervals return lower score.

Done when:

```text
Quality estimator catches common bad signals.
```

### 15.5 Test CSV Storage

Tests:

1. Header is correct.
2. Rows match sample count.
3. File name uses expected prefix and suffix.
4. Values are written in correct column order.

Done when:

```text
CSV output can be parsed by common tools.
```

## 19. Process 16: Manual Device Testing

### 16.1 Permission Test

Steps:

1. Install fresh app.
2. Launch app.
3. Deny permission.
4. Verify denied UI.
5. Grant permission.
6. Verify camera preview starts.

Done when:

```text
No crash in permission states.
```

### 16.2 Camera and Torch Test

Steps:

1. Use a physical phone with flash.
2. Launch app.
3. Start recording.
4. Verify torch on.
5. Stop recording.
6. Verify torch off.
7. Background app while recording.
8. Verify torch off.

Done when:

```text
Torch is controlled safely.
```

### 16.3 Finger PPG Test

Steps:

1. Cover rear camera and flash with fingertip.
2. Hold still with light-to-medium pressure.
3. Record for 30 seconds.
4. Stop.
5. Check waveform.
6. Check HR.
7. Check quality.
8. Check saved CSV.

Done when:

```text
The app captures a periodic waveform and produces a plausible result.
```

### 16.4 Poor Signal Tests

Scenarios:

1. No finger.
2. Finger but flash not covered well.
3. Finger movement.
4. Hard pressure.
5. Short recording under 3 seconds.

Done when:

```text
Poor signals are rejected or marked low quality.
```

### 16.5 HR Comparison Test

Steps:

1. Record app PPG for 30 seconds.
2. Compare with manual pulse count or wearable.
3. Manual method:
   - count beats for 30 seconds
   - multiply by 2
4. Compare app HR.

Expected:

```text
Good recording is roughly within 5 to 10 bpm of reference.
Poor recording shows low quality or unable to estimate.
```

## 20. Process 17: Build and Release Readiness

### 17.1 Final Build Check

Tasks:

1. Run Gradle build.
2. Run unit tests.
3. Fix lint issues that affect correctness.
4. Confirm no forbidden medical claims.

Done when:

```text
App builds and tests pass.
```

### 17.2 Final Acceptance Checklist

Checklist:

1. Camera permission works.
2. Permission denied state works.
3. Rear preview works.
4. Torch on/off works.
5. Samples are captured.
6. Waveform updates.
7. Start/Stop works.
8. CSV saves.
9. HR estimate works when signal is good.
10. Quality score appears.
11. Poor signal is handled.
12. Short recording is handled.
13. Torch turns off on pause.
14. App makes no medical claims.

Done when:

```text
All acceptance items are manually verified.
```

## 21. Suggested Implementation Order Summary

```text
1. Project scaffold
2. Manifest and dependencies
3. Models
4. Static Compose UI
5. Permission flow
6. Camera preview
7. ImageAnalysis binding
8. Torch control
9. Frame analyzer
10. Recording state
11. Live waveform
12. CSV storage
13. Signal processor
14. Result UI
15. Lifecycle hardening
16. Unit tests
17. Physical device testing
```

## 22. Future V2 Plan

After the MVP works reliably:

### 22.1 Better Signal Extraction

1. Convert YUV to RGB.
2. Extract red channel.
3. Compare red, green, and brightness channels.
4. Store selected channel metadata.

### 22.2 Better DSP

1. Add bandpass filter from 0.7 Hz to 3.0 Hz.
2. Add detrending.
3. Add adaptive peak thresholding.
4. Add FFT-based HR estimate.
5. Compare peak-based and FFT-based estimates.

### 22.3 Recording Protocols

1. Add automatic 30-second mode.
2. Add baseline, exposure, and recovery phases.
3. Add odor labels.
4. Add session IDs.

### 22.4 Data Management

1. Add saved records screen.
2. Add CSV share sheet.
3. Add export to Downloads.
4. Add offline analysis helpers.

### 22.5 Experiment and ML Dataset

1. Save raw and filtered signals.
2. Extract features:
   - mean HR
   - HR change from baseline
   - interval variability
   - signal amplitude
   - recovery speed
3. Export labeled datasets for offline model training.

