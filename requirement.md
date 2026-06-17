# Android Camera PPG Project Requirements

## 1. Document Purpose

This document defines the detailed product, functional, technical, data, UI, safety, and testing requirements for an Android phone-camera PPG prototype.

The project must build a working Android app that estimates a PPG-like waveform from camera frame brightness when a user covers the rear camera and flash with a fingertip. The app is intended for research, prototyping, and signal acquisition experiments only.

The app must not present itself as a medical device, diagnostic tool, emergency tool, clinical heart monitor, or replacement for a certified wearable or clinical sensor.

## 2. Product Summary

The app records a fingertip optical signal using the rear phone camera and flash.

The intended MVP flow is:

```text
User grants camera permission
User covers rear camera and flash with fingertip
User starts recording
App enables torch
CameraX ImageAnalysis receives frames
Analyzer extracts mean Y-plane brightness per frame
App stores timestamped samples
App displays a live waveform
User stops recording
App disables torch
App saves CSV in app storage
App processes signal
App displays heart rate estimate and signal quality
```

## 3. Goals

### 3.1 Primary Goals

1. Open the rear Android camera using CameraX.
2. Enable the torch during recording.
3. Capture camera frames through `ImageAnalysis`.
4. Extract a simple brightness signal from each frame using the Y plane.
5. Store timestamped PPG samples in memory during recording.
6. Show a live waveform while recording.
7. Save raw samples to CSV after recording.
8. Process the recorded signal after stopping.
9. Estimate heart rate from detected peaks.
10. Calculate and display a simple signal quality score.
11. Safely handle short, flat, noisy, and poor-quality recordings.
12. Keep the implementation simple enough to validate the camera PPG concept before adding advanced DSP or ML.

### 3.2 Secondary Goals

1. Make the user interaction clear enough for repeatable recordings.
2. Provide useful feedback when the signal is poor.
3. Keep modules separated so future versions can add red-channel extraction, bandpass filtering, FFT, and odor-reaction experiment labels.
4. Persist enough raw data to allow offline analysis in Python, spreadsheets, or other tools.

## 4. Non-Goals for MVP

The MVP must not include:

1. ML model training or inference.
2. Cloud upload.
3. User accounts.
4. Health Connect or Google Fit integration.
5. BLE wearable integration.
6. Medical claims.
7. Diagnosis, treatment, or risk classification.
8. Continuous background monitoring.
9. Advanced clinical-grade signal processing.
10. Odor-reaction classification.
11. Public external storage export as a required feature.

## 5. Target Users

### 5.1 Prototype User

A developer, researcher, student, or experimenter who wants to test whether a phone camera can generate a usable pulse-like waveform.

### 5.2 Testing User

A person performing controlled recordings with instructions such as:

```text
Cover the rear camera and flash with your fingertip.
Hold still.
Use light-to-medium pressure.
Record for at least 30 seconds.
Stop if the phone becomes hot.
```

### 5.3 Future Experiment User

A participant in an odor-reaction experiment where baseline, exposure, and recovery phases are recorded. This is future scope and must not block the MVP.

## 6. Platform Requirements

### 6.1 Android Requirements

1. Language: Kotlin.
2. UI: Jetpack Compose preferred.
3. Camera: CameraX.
4. Minimum SDK: 26 or higher.
5. Target SDK: latest stable target supported by the project environment.
6. Architecture: simple MVVM-style separation.
7. Runtime device testing: required for final validation because camera, flash, and fingertip PPG cannot be meaningfully verified on an emulator.

### 6.2 CameraX Dependencies

The app must use CameraX dependencies equivalent to:

```gradle
implementation "androidx.camera:camera-core:<stable-version>"
implementation "androidx.camera:camera-camera2:<stable-version>"
implementation "androidx.camera:camera-lifecycle:<stable-version>"
implementation "androidx.camera:camera-view:<stable-version>"
```

If the project uses Version Catalog, these dependencies must be declared in `libs.versions.toml`.

### 6.3 Permissions and Features

The Android manifest must declare:

```xml
<uses-permission android:name="android.permission.CAMERA" />

<uses-feature
    android:name="android.hardware.camera"
    android:required="true" />

<uses-feature
    android:name="android.hardware.camera.flash"
    android:required="false" />
```

The app must request camera permission at runtime.

## 7. User Experience Requirements

### 7.1 Main Screen

The MVP may use a single screen named "Camera PPG Recorder".

The screen must contain:

1. Title.
2. Camera preview.
3. Clear fingertip placement instructions.
4. Live waveform.
5. Recording status.
6. Current sample count.
7. Elapsed recording time.
8. Start Recording button.
9. Stop Recording button.
10. Result area shown after stop.
11. Heart rate estimate or unable-to-estimate message.
12. Quality score.
13. Quality label.
14. Peak count.
15. Saved CSV file name or path.
16. Poor signal warning when quality is low.

### 7.2 Recommended Instruction Copy

The app should show concise instructions before and during recording:

```text
Cover the rear camera and flash with your fingertip.
Hold still with light-to-medium pressure.
Record for at least 30 seconds.
Stop if the phone becomes hot.
```

### 7.3 Screen States

The screen must support these states:

1. Permission required.
2. Permission denied.
3. Camera starting.
4. Ready to record.
5. Recording.
6. Processing.
7. Result available.
8. Error.

### 7.4 Permission Required State

When camera permission is missing, the app must:

1. Explain that the camera is needed to record the optical signal.
2. Show a button to request permission.
3. Avoid starting CameraX until permission is granted.

### 7.5 Permission Denied State

When the user denies permission, the app must:

1. Show a clear message.
2. Allow retry if Android allows another permission request.
3. Optionally guide the user to settings if permission is permanently denied.
4. Avoid crashing.

### 7.6 Ready State

When permission is granted and camera preview is active, the app must:

1. Show the camera preview.
2. Show Start Recording enabled.
3. Show Stop Recording disabled.
4. Show sample count as zero or previous result if applicable.
5. Show an empty waveform before the first recording.

### 7.7 Recording State

While recording, the app must:

1. Enable the torch when possible.
2. Disable Start Recording.
3. Enable Stop Recording.
4. Update elapsed time.
5. Update sample count.
6. Update waveform at a throttled rate.
7. Store samples in memory.
8. Show a reminder to keep the finger still.

### 7.8 Processing State

After Stop is tapped, the app must:

1. Disable recording.
2. Turn off the torch.
3. Stop the elapsed timer.
4. Process the signal.
5. Save the CSV.
6. Prevent duplicate stop processing.
7. Show a short processing indicator if needed.

### 7.9 Result State

After processing, the app must show:

1. Heart rate in bpm when available.
2. "Unable to estimate" when not enough reliable peaks exist.
3. Quality score from 0.0 to 1.0.
4. Quality label.
5. Peak count.
6. Sample count.
7. Recording duration.
8. Saved CSV file name.
9. Warning text for poor or rejected signal.

### 7.10 Result Quality Labels

Quality score interpretation:

```text
0.80 to 1.00 = Good
0.50 to 0.79 = Usable
0.20 to 0.49 = Poor
0.00 to 0.19 = Reject
```

If quality is below 0.50, the app must avoid presenting the heart rate as reliable.

## 8. Functional Requirements

### FR-1 Camera Permission

1. The app must check camera permission on launch.
2. The app must request camera permission if missing.
3. The app must handle denial without crash.
4. Camera initialization must only happen when permission is granted.

### FR-2 Camera Preview

1. The app must bind CameraX `Preview`.
2. The app must use `CameraSelector.DEFAULT_BACK_CAMERA`.
3. The preview must be visible on the main screen.
4. The app must unbind old use cases before rebinding.
5. The app must handle camera startup errors gracefully.

### FR-3 Image Analysis

1. The app must bind CameraX `ImageAnalysis`.
2. The analyzer must use `ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST`.
3. The analyzer must run on a background single-thread executor.
4. The analyzer must be fast and must not block the camera pipeline.
5. The analyzer must close every `ImageProxy` in a `finally` block.

Required analyzer pattern:

```kotlin
try {
    if (!isRecording) return
    // Analyze frame
} finally {
    imageProxy.close()
}
```

### FR-4 Torch Control

1. The torch must turn on when recording starts.
2. The torch must turn off when recording stops.
3. The torch must turn off when the app pauses or recording is cancelled.
4. If no flash unit exists, the app must continue running and warn that quality may be poor.

### FR-5 Recording Start

When the user taps Start Recording, the app must:

1. Clear previous samples.
2. Reset the recording start timestamp.
3. Reset elapsed time.
4. Reset previous results.
5. Set recording state to active.
6. Enable torch if available.
7. Begin storing samples from analyzed frames.

### FR-6 Recording Stop

When the user taps Stop Recording, the app must:

1. Set recording state to inactive.
2. Disable torch.
3. Stop elapsed timer.
4. Copy or freeze samples for processing.
5. Save CSV.
6. Process the signal.
7. Display results.
8. Handle empty or short recordings without crash.

### FR-7 Recording Duration

1. Manual Start and Stop are required.
2. Recommended recording duration is 30 seconds.
3. The app must tolerate recordings shorter than 30 seconds.
4. The app should show "not enough data" for very short recordings.
5. Automatic 30-second recording is optional and future scope.

### FR-8 Brightness Extraction

For each recorded frame, the analyzer must:

1. Read `imageProxy.imageInfo.timestamp`.
2. Initialize `recordingStartTimeNs` from the first recorded frame.
3. Calculate relative `timeMs`.
4. Read the Y plane from `imageProxy.planes[0]`.
5. Calculate mean brightness from unsigned Y bytes.
6. Create a `PpgSample`.
7. Append the sample to the active session.
8. Send a throttled update to the live waveform.

### FR-9 Live Waveform

1. The waveform must be drawn with Compose Canvas or a similarly lightweight custom view.
2. The waveform must show recent samples, recommended last 300 samples.
3. Visible samples must be normalized for display.
4. The waveform must update during recording.
5. The waveform must remain visible after recording stops.
6. UI updates should be throttled to about 10 frames per second or lower if needed.

### FR-10 CSV Saving

1. The app must save a CSV file after recording stops.
2. The CSV must be saved in app internal storage.
3. The file name must include a timestamp.
4. The app must display the saved file name.
5. CSV saving must not happen inside the frame analyzer.

### FR-11 Signal Processing

The app must process the signal after recording stops using:

1. Raw brightness extraction.
2. Normalization.
3. Moving average smoothing.
4. Peak detection.
5. Heart rate calculation.
6. Signal quality estimation.

The app must not run the full heart-rate processor on every frame in the MVP.

### FR-12 Heart Rate Estimate

1. Heart rate must be calculated from intervals between detected peaks.
2. At least 3 peaks are required before estimating heart rate.
3. Valid peak intervals must be between 333 ms and 1500 ms.
4. If fewer than 2 valid intervals exist, HR must be null.
5. Null HR must display as "Unable to estimate".

### FR-13 Signal Quality

The quality score must consider:

1. Sample count.
2. Peak count.
3. Signal amplitude.
4. Peak interval consistency.

The score must be clamped to 0.0 through 1.0.

### FR-14 Poor Signal Handling

The app must safely handle:

1. No finger on camera.
2. Finger movement.
3. Too much pressure.
4. Weak flash.
5. No flash.
6. Saturated brightness.
7. Flat signal.
8. Very short recording.
9. Empty sample list.
10. Irregular frame timestamps.

### FR-15 Lifecycle Handling

The app must:

1. Turn off the torch in `onPause` or equivalent lifecycle event.
2. Stop recording or pause recording when app goes to background.
3. Release the analyzer executor when the screen or activity is destroyed.
4. Avoid camera resource leaks.

## 9. Data Model Requirements

### 9.1 PpgSample

```kotlin
data class PpgSample(
    val timeMs: Long,
    val brightness: Double,
    val red: Double = 0.0,
    val green: Double = 0.0,
    val blue: Double = 0.0
)
```

Requirements:

1. `timeMs` is relative to the first recorded frame.
2. `brightness` is the mean Y-plane brightness.
3. `red`, `green`, and `blue` are reserved for future RGB extraction and may remain `0.0` in the MVP.

### 9.2 Peak

```kotlin
data class Peak(
    val index: Int,
    val timeMs: Long,
    val value: Double
)
```

Requirements:

1. `index` points to the sample index in the processed signal.
2. `timeMs` matches the original sample timestamp.
3. `value` is the processed signal value at that peak.

### 9.3 PpgResult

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

Requirements:

1. `heartRateBpm` must be nullable.
2. `rawSignal` must contain brightness values.
3. `normalizedSignal` must preserve the raw sample count.
4. `smoothedSignal` must preserve the raw sample count.
5. `peaks` must be detected from the smoothed signal.
6. `qualityScore` must be 0.0 through 1.0.
7. `savedFileName` must be attached after CSV saving.

## 10. Signal Processing Requirements

### 10.1 Normalization

The app must normalize values using z-score normalization:

```text
normalized = (value - mean) / standardDeviation
```

If standard deviation is zero, the function must return a list of zeros.

### 10.2 Smoothing

The app must use moving average smoothing for the MVP.

Recommended window:

```text
windowSize = 5
```

The output list must be the same length as the input list.

### 10.3 Peak Detection

A sample must be considered a peak when:

```text
signal[i] > signal[i - 1]
signal[i] > signal[i + 1]
signal[i] > threshold
time since previous peak >= minDistanceMs
```

Recommended MVP values:

```text
threshold = 0.5
minDistanceMs = 300
```

If two peaks are too close, keep the higher-value peak.

### 10.4 Heart Rate Calculation

The processor must:

1. Calculate intervals between consecutive peaks.
2. Keep only intervals from 333 ms to 1500 ms.
3. Average valid intervals.
4. Calculate bpm as `60_000.0 / averageIntervalMs`.
5. Return null if the signal has too few valid intervals.

### 10.5 Signal Quality Calculation

The MVP quality estimator must:

1. Return `0.0` when sample count is below 300.
2. Return `0.0` when peak count is below 5.
3. Return a low score when signal amplitude is too small.
4. Calculate interval consistency from peak interval standard deviation.
5. Return a score clamped from 0.0 to 1.0.

## 11. CSV Requirements

### 11.1 CSV Header

The CSV header must be:

```csv
time_ms,brightness,red,green,blue
```

### 11.2 CSV Rows

Each row must contain:

1. Relative timestamp in milliseconds.
2. Mean brightness.
3. Red value, currently `0.0`.
4. Green value, currently `0.0`.
5. Blue value, currently `0.0`.

Example:

```csv
time_ms,brightness,red,green,blue
0,123.4,0.0,0.0,0.0
33,124.1,0.0,0.0,0.0
66,125.0,0.0,0.0,0.0
```

### 11.3 Save Location

The CSV must be saved using app internal storage:

```kotlin
File(context.filesDir, fileName)
```

### 11.4 File Naming

Recommended format:

```text
ppg_<epoch_ms>.csv
```

## 12. Non-Functional Requirements

### 12.1 Performance

1. Frame analysis must be lightweight.
2. Heavy processing must happen after recording stops.
3. Analyzer must not write files.
4. Analyzer must not update Compose state for every frame if that causes lag.
5. Use latest-frame backpressure.
6. UI waveform updates must be throttled.

### 12.2 Reliability

1. No unclosed `ImageProxy` objects.
2. No crash for empty recordings.
3. No crash for denied permission.
4. No crash for no-flash devices.
5. No crash for repeated Start and Stop.
6. Torch must not remain on after stopping or backgrounding the app.

### 12.3 Privacy

1. Raw samples must remain local in app storage.
2. No network upload in MVP.
3. No account or identity requirement.
4. Camera frames must not be stored as images or video.
5. Only derived numeric samples are saved.

### 12.4 Safety and Claims

1. The app must include a non-medical prototype disclaimer.
2. The app must not use phrases such as "diagnosis", "medical grade", "clinical", or "detect disease".
3. The app should tell users to stop if the phone becomes hot.
4. The app should not encourage long flash-on sessions.

### 12.5 Accessibility

1. Buttons must have clear labels.
2. Important status text must be readable.
3. Color must not be the only signal quality indicator.
4. Result labels must be text-based as well as visual.
5. Touch targets should follow Android accessibility guidance.

## 13. Suggested Project Structure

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

The implementation may combine small files if appropriate, but camera, processing, storage, and UI responsibilities must remain conceptually separated.

## 14. Acceptance Criteria

The MVP is complete when:

1. The app builds successfully.
2. The app requests camera permission properly.
3. Permission denial is handled without crash.
4. Rear camera preview works.
5. Torch turns on during recording.
6. Torch turns off after recording and app backgrounding.
7. App extracts brightness samples from camera frames.
8. Sample count increases while recording.
9. Sample count stops increasing after Stop.
10. Live waveform is displayed.
11. User can start and stop recording.
12. CSV file is saved after stop.
13. CSV has the correct header.
14. CSV rows contain increasing timestamps and numeric brightness.
15. App estimates HR from detected peaks when possible.
16. App displays "Unable to estimate" when HR is not reliable.
17. App calculates and displays signal quality.
18. App handles poor signal and short recordings safely.
19. App makes no medical claims.
20. App remains responsive during recording.

## 15. Manual Test Requirements

### 15.1 Permission Test

1. Fresh install.
2. Launch app.
3. Verify permission prompt appears.
4. Deny permission.
5. Verify explanation appears.
6. Grant permission.
7. Verify camera starts.

### 15.2 Camera and Torch Test

1. Launch app on a physical Android phone with flash.
2. Start recording.
3. Verify rear preview appears.
4. Verify torch turns on.
5. Stop recording.
6. Verify torch turns off.

### 15.3 No Finger Test

1. Start recording without covering camera.
2. Record 20 to 30 seconds.
3. Stop recording.
4. Verify quality is poor or rejected.
5. Verify HR is null or presented as unreliable.

### 15.4 Finger and Flash Test

1. Cover rear camera and flash with fingertip.
2. Use light-to-medium pressure.
3. Hold still.
4. Record for 30 seconds.
5. Stop recording.
6. Verify waveform appears periodic.
7. Verify HR is estimated.
8. Verify quality is usable or good.
9. Verify CSV is saved.

### 15.5 Movement Test

1. Start recording.
2. Cover camera with finger.
3. Move finger slightly during recording.
4. Stop after 30 seconds.
5. Verify quality drops.
6. Verify app warns about poor signal.

### 15.6 Pressure Test

1. Record with light pressure.
2. Record with medium pressure.
3. Record with hard pressure.
4. Compare waveform and quality.
5. Verify hard pressure can reduce quality or flatten signal.

### 15.7 CSV Validation Test

1. Record 30 seconds.
2. Stop recording.
3. Locate saved CSV in app internal storage.
4. Verify header.
5. Verify numeric values.
6. Verify `time_ms` increases.
7. Verify brightness is not all zero.

## 16. Future Requirements

These are intentionally outside MVP:

1. YUV to RGB conversion.
2. Red-channel signal extraction.
3. Green-channel extraction comparison.
4. Bandpass filter from 0.7 Hz to 3.0 Hz.
5. FFT-based HR estimate.
6. Automatic 30-second recording mode.
7. Saved records screen.
8. CSV sharing through Android share sheet.
9. MediaStore export to Downloads.
10. Session metadata.
11. Odor labels.
12. Baseline, exposure, and recovery phases.
13. ML feature extraction.
14. Dataset export for offline model training.

