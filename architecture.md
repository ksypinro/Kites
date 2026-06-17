# Android Camera PPG Architecture

## 1. Architecture Purpose

This document describes the high-level and low-level architecture for the Android Camera PPG prototype.

The architecture is optimized for:

1. Fast camera frame analysis.
2. Clear separation between camera, recording state, UI, processing, and storage.
3. Safe lifecycle handling for camera and torch resources.
4. Simple MVP implementation that can later grow into advanced signal processing and odor-reaction experiments.

## 2. Architectural Principles

1. Keep camera frame analysis fast.
2. Close every `ImageProxy` in `finally`.
3. Store raw numeric samples, not images or video.
4. Process heart rate only after recording stops.
5. Keep UI updates throttled.
6. Treat signal quality as first-class output.
7. Avoid medical claims.
8. Design modules so advanced DSP can be added without rewriting the camera layer.

## 3. High-Level System Context

```mermaid
flowchart LR
    User["User"]
    Phone["Android Phone"]
    App["Camera PPG App"]
    Camera["Rear Camera"]
    Flash["Torch / Flash"]
    Storage["Internal App Storage"]
    Offline["Optional Offline Analysis"]

    User -->|"covers camera and flash"| Phone
    User -->|"starts and stops recording"| App
    App -->|"opens preview and analysis"| Camera
    App -->|"enables during recording"| Flash
    Camera -->|"YUV frames"| App
    App -->|"CSV samples"| Storage
    Storage -->|"optional adb pull or export later"| Offline
    App -->|"waveform, HR, quality"| User
```

## 4. Application Container Architecture

```mermaid
flowchart TB
    subgraph Android["Android Runtime"]
        Lifecycle["Activity / Lifecycle"]
        Permission["Runtime Permission System"]
        CameraX["CameraX"]
        FileSystem["App Internal Storage"]
    end

    subgraph App["Camera PPG App"]
        UI["Compose UI"]
        ViewModel["PpgRecorderViewModel"]
        CameraController["CameraPpgController"]
        Analyzer["PpgFrameAnalyzer"]
        Processor["PpgProcessor"]
        CsvStorage["CsvPpgStorage"]
        Models["PpgSample / Peak / PpgResult"]
    end

    Permission --> UI
    Lifecycle --> UI
    UI --> ViewModel
    ViewModel --> CameraController
    CameraController --> CameraX
    CameraX --> Analyzer
    Analyzer -->|"PpgSample"| ViewModel
    ViewModel --> Processor
    ViewModel --> CsvStorage
    CsvStorage --> FileSystem
    Processor --> Models
    CsvStorage --> Models
    ViewModel -->|"UiState"| UI
```

## 5. Recommended Package Layout

```text
com.example.camerappg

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
  PermissionScreen.kt
  WaveformView.kt
  PpgRecorderUiState.kt
```

## 6. Core Components

| Component | Layer | Responsibility |
| --- | --- | --- |
| `MainActivity` | Android entry | Hosts Compose, permission launcher, lifecycle hooks, and camera preview container. |
| `PpgRecorderScreen` | UI | Shows preview, instructions, waveform, controls, status, and result. |
| `PermissionScreen` | UI | Explains missing permission and triggers permission request. |
| `WaveformView` | UI | Draws recent normalized brightness samples using Canvas. |
| `PpgRecorderViewModel` | State | Owns recording state, samples, elapsed time, UI state, result, and commands. |
| `CameraPpgController` | Camera | Binds CameraX Preview and ImageAnalysis, controls torch, handles no-flash devices. |
| `PpgFrameAnalyzer` | Camera analysis | Converts an `ImageProxy` frame into a `PpgSample` when recording is active. |
| `CsvPpgStorage` | Storage | Saves recorded samples to internal app storage as CSV. |
| `PpgProcessor` | Processing | Runs normalize, smoothing, peak detection, HR, and quality estimation. |
| `SignalFilters` | Processing | Contains normalization and moving average functions. |
| `PeakDetector` | Processing | Detects local maxima with threshold and minimum distance. |
| `SignalQualityEstimator` | Processing | Scores sample count, peak count, amplitude, and interval consistency. |
| `PpgSample` | Model | Timestamped brightness sample. |
| `Peak` | Model | Detected pulse peak. |
| `PpgResult` | Model | Processing result and saved file metadata. |

## 7. Data Flow Architecture

```mermaid
flowchart LR
    Frame["Camera ImageProxy"]
    YPlane["Y Plane Buffer"]
    Brightness["Mean Brightness"]
    Sample["PpgSample(timeMs, brightness)"]
    Memory["In-Memory Session Samples"]
    Waveform["Live Waveform Buffer"]
    Csv["CSV File"]
    Processing["Signal Processing"]
    Result["PpgResult"]
    UI["Result UI"]

    Frame --> YPlane
    YPlane --> Brightness
    Brightness --> Sample
    Sample --> Memory
    Sample --> Waveform
    Memory --> Csv
    Memory --> Processing
    Processing --> Result
    Csv --> Result
    Result --> UI
```

## 8. Recording State Machine

```mermaid
stateDiagram-v2
    [*] --> PermissionCheck
    PermissionCheck --> PermissionDenied: camera permission denied
    PermissionCheck --> CameraStarting: camera permission granted
    PermissionDenied --> PermissionCheck: retry permission
    CameraStarting --> Ready: preview bound
    CameraStarting --> Error: camera bind failed
    Ready --> Recording: Start Recording
    Recording --> Processing: Stop Recording
    Recording --> Ready: app paused or cancelled
    Processing --> Result: CSV saved and signal processed
    Result --> Recording: Start Recording again
    Result --> Ready: reset
    Error --> CameraStarting: retry
```

## 9. Main User Flow

```mermaid
sequenceDiagram
    participant U as User
    participant UI as Compose UI
    participant VM as PpgRecorderViewModel
    participant CC as CameraPpgController
    participant CX as CameraX
    participant AN as PpgFrameAnalyzer
    participant PR as PpgProcessor
    participant CS as CsvPpgStorage

    U->>UI: Grant camera permission
    UI->>CC: Start camera preview and analysis
    CC->>CX: Bind Preview and ImageAnalysis
    CX-->>UI: Preview displayed

    U->>UI: Tap Start Recording
    UI->>VM: startRecording()
    VM->>CC: enableTorch(true)
    VM->>VM: clear samples and reset state

    CX->>AN: Analyze ImageProxy
    AN->>AN: Extract mean Y brightness
    AN-->>VM: Emit PpgSample
    VM-->>UI: Throttled waveform state

    U->>UI: Tap Stop Recording
    UI->>VM: stopRecording()
    VM->>CC: enableTorch(false)
    VM->>CS: save(samples)
    CS-->>VM: fileName
    VM->>PR: process(samples)
    PR-->>VM: PpgResult
    VM-->>UI: Show HR, quality, CSV file
```

## 10. Camera Binding Flow

```mermaid
flowchart TD
    Start["Permission granted"]
    Provider["Get ProcessCameraProvider"]
    Preview["Build Preview"]
    Analysis["Build ImageAnalysis"]
    Strategy["Set STRATEGY_KEEP_ONLY_LATEST"]
    Executor["Set analyzer on single-thread executor"]
    Selector["Use DEFAULT_BACK_CAMERA"]
    Unbind["Unbind existing use cases"]
    Bind["Bind to lifecycle"]
    Ready["Camera ready"]
    Error["Show camera error"]

    Start --> Provider
    Provider --> Preview
    Provider --> Analysis
    Analysis --> Strategy
    Strategy --> Executor
    Executor --> Selector
    Selector --> Unbind
    Unbind --> Bind
    Bind --> Ready
    Bind --> Error
```

## 11. Analyzer Flow

```mermaid
flowchart TD
    A["ImageProxy arrives"]
    B["try block starts"]
    C{"Is recording?"}
    D["Return without sample"]
    E["Read image timestamp"]
    F{"First frame?"}
    G["Set recordingStartTimeNs"]
    H["Compute relative timeMs"]
    I["Read Y plane buffer"]
    J["Calculate unsigned byte mean"]
    K["Create PpgSample"]
    L["Emit sample callback"]
    M["finally: close ImageProxy"]

    A --> B
    B --> C
    C -->|"no"| D
    C -->|"yes"| E
    E --> F
    F -->|"yes"| G
    F -->|"no"| H
    G --> H
    H --> I
    I --> J
    J --> K
    K --> L
    D --> M
    L --> M
```

## 12. Signal Processing Flow

```mermaid
flowchart LR
    Samples["List<PpgSample>"]
    Times["timeMs list"]
    Raw["brightness list"]
    Norm["Normalize"]
    Smooth["Moving average"]
    Peaks["Detect peaks"]
    Intervals["Peak intervals"]
    HR["Heart rate bpm"]
    Quality["Quality score"]
    Result["PpgResult"]

    Samples --> Times
    Samples --> Raw
    Raw --> Norm
    Norm --> Smooth
    Smooth --> Peaks
    Times --> Peaks
    Peaks --> Intervals
    Intervals --> HR
    Smooth --> Quality
    Peaks --> Quality
    Raw --> Result
    Norm --> Result
    Smooth --> Result
    Peaks --> Result
    HR --> Result
    Quality --> Result
```

## 13. Threading Model

| Work | Thread / Context | Notes |
| --- | --- | --- |
| Compose rendering | Main thread | Receives immutable UI state. |
| Permission request | Main thread | Uses Android runtime permission APIs. |
| Camera binding | Main thread callback | CameraX provider listener uses main executor. |
| Frame analysis | Single background executor | Must be fast. Must close `ImageProxy`. |
| Sample collection | ViewModel scope or synchronized state | Avoid concurrent mutation bugs. |
| CSV saving | Background coroutine preferred | Not inside analyzer. |
| Signal processing | Background coroutine preferred | Runs after recording stops. |
| UI state update | Main-safe state flow | Throttle waveform updates. |

## 14. Data Ownership

### 14.1 Session Samples

The active recording samples are owned by `PpgRecorderViewModel`.

The analyzer must not directly own long-lived session data. It should emit samples through a callback such as:

```kotlin
onSample(sample: PpgSample)
```

The ViewModel decides whether to append, ignore, throttle, or snapshot samples.

### 14.2 Recording Start Timestamp

The analyzer may own `recordingStartTimeNs` because it is derived from frame timestamps. It must be reset when a recording starts.

### 14.3 UI State

The UI receives a state object such as:

```kotlin
data class PpgRecorderUiState(
    val permissionState: PermissionState,
    val cameraState: CameraState,
    val isRecording: Boolean,
    val elapsedMs: Long,
    val sampleCount: Int,
    val waveformSamples: List<Double>,
    val result: PpgResult?,
    val message: String?
)
```

The UI must not directly mutate camera, processing, or storage components.

## 15. Low-Level Component Details

### 15.1 `CameraPpgController`

Responsibilities:

1. Initialize CameraX.
2. Bind `Preview`.
3. Bind `ImageAnalysis`.
4. Provide preview surface to Compose/Android view interop.
5. Store `Camera` reference.
6. Enable and disable torch.
7. Report flash availability.
8. Unbind camera use cases.
9. Shut down analyzer executor.

Public operations:

```text
startCamera(lifecycleOwner, previewView, analyzer)
enableTorch(enabled)
hasFlashUnit()
stopCamera()
shutdown()
```

### 15.2 `PpgFrameAnalyzer`

Responsibilities:

1. Ignore frames when recording is false.
2. Reset session timestamp on new recording.
3. Extract mean brightness from Y plane.
4. Build `PpgSample`.
5. Emit sample callback.
6. Close `ImageProxy` in `finally`.

The analyzer must avoid:

1. Compose state mutation.
2. File I/O.
3. Signal processing.
4. Expensive YUV to RGB conversion in MVP.

### 15.3 `PpgRecorderViewModel`

Responsibilities:

1. Own recording state.
2. Start and stop sessions.
3. Keep sample list.
4. Track elapsed time.
5. Throttle waveform updates.
6. Trigger torch control.
7. Trigger CSV save.
8. Trigger post-recording processing.
9. Expose result state.
10. Handle error messages.

### 15.4 `PpgProcessor`

Responsibilities:

1. Convert samples to raw brightness list.
2. Normalize raw signal.
3. Smooth normalized signal.
4. Detect peaks.
5. Calculate heart rate.
6. Calculate signal quality.
7. Return `PpgResult`.

### 15.5 `CsvPpgStorage`

Responsibilities:

1. Generate timestamped file name.
2. Write CSV header.
3. Write all sample rows.
4. Return saved file name.
5. Surface write errors to caller.

### 15.6 `WaveformView`

Responsibilities:

1. Accept recent brightness or normalized values.
2. Normalize visible values for display.
3. Draw a stable line graph.
4. Handle empty data.
5. Avoid layout jumps.

## 16. Error and Edge Case Architecture

```mermaid
flowchart TD
    Event["Runtime Event"]
    PermissionDenied["Permission denied"]
    NoFlash["No flash unit"]
    CameraFail["Camera bind failure"]
    Short["Short recording"]
    Flat["Flat signal"]
    NoPeaks["Too few peaks"]
    Background["App backgrounded"]

    Event --> PermissionDenied
    Event --> NoFlash
    Event --> CameraFail
    Event --> Short
    Event --> Flat
    Event --> NoPeaks
    Event --> Background

    PermissionDenied --> Msg1["Show permission UI"]
    NoFlash --> Msg2["Warn quality may be poor"]
    CameraFail --> Msg3["Show retryable camera error"]
    Short --> Msg4["Show not enough data"]
    Flat --> Msg5["Show poor signal"]
    NoPeaks --> Msg6["Show unable to estimate"]
    Background --> Action1["Stop recording and turn off torch"]
```

## 17. Storage Architecture

```mermaid
flowchart LR
    Samples["Recorded Samples"]
    Builder["CSV String Builder"]
    FileName["ppg_<epoch_ms>.csv"]
    FilesDir["context.filesDir"]
    File["Internal CSV File"]
    UI["Saved file label"]

    Samples --> Builder
    Builder --> File
    FileName --> File
    FilesDir --> File
    File --> UI
```

## 18. Future Extension Architecture

The MVP should leave room for these future additions:

```mermaid
flowchart TB
    YPlane["Y-Plane Brightness MVP"]
    RGB["YUV to RGB Conversion"]
    Red["Red Channel Extraction"]
    Bandpass["Bandpass Filter 0.7-3.0 Hz"]
    FFT["FFT HR Estimation"]
    Phases["Baseline / Exposure / Recovery Labels"]
    Features["Feature Extraction"]
    ML["Offline ML Dataset"]

    YPlane --> RGB
    RGB --> Red
    Red --> Bandpass
    Bandpass --> FFT
    Bandpass --> Phases
    Phases --> Features
    Features --> ML
```

Future components should plug into the processing and storage layers without requiring changes to CameraX binding.

## 19. Key Architectural Decisions

### 19.1 Use Y Plane First

The MVP uses Y-plane brightness because it is simple, fast, and avoids expensive per-frame YUV to RGB conversion.

### 19.2 Process After Recording

Heart rate and quality are calculated after Stop because the MVP prioritizes reliable capture and UI responsiveness over continuous HR updates.

### 19.3 Store CSV Locally

Internal app storage is used because it is private, simple, and does not require extra storage permissions.

### 19.4 Single Screen MVP

A single screen reduces navigation complexity and keeps the first deliverable focused on proving signal acquisition.

### 19.5 Quality Score Required

Camera PPG is fragile. The quality score is required so the app does not present noisy recordings as trustworthy.

## 20. Implementation Boundaries

The MVP architecture ends at:

1. Camera acquisition.
2. Brightness sample capture.
3. Live waveform.
4. CSV saving.
5. Basic peak-based HR estimation.
6. Basic signal quality scoring.

The MVP architecture does not include:

1. Cloud sync.
2. User accounts.
3. Long-term database.
4. Medical interpretation.
5. ML.
6. Odor classification.

