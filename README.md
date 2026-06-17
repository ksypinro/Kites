# Android Camera PPG Recorder

An Android prototype application that estimates a photoplethysmogram (PPG) signal from a smartphone's rear camera and flash. 

**Disclaimer: This application is a research prototype only. It is NOT for medical use. It is not intended to diagnose, treat, cure, or prevent any disease. It is not a replacement for a clinical heart monitor or a certified wearable sensor.**

## Detailed Project Description

Most Android smartphones do not possess dedicated optical PPG sensors. However, the standard rear camera, when paired with the device's flash (torch), can serve as a rough PPG signal source. 

When a user places a fingertip over both the rear camera and the active flash, the intense light illuminates the tissue of the finger. With each heartbeat, the volume of blood in the fingertip changes slightly. Because blood absorbs light differently than surrounding tissue, these volumetric changes cause subtle variations in the intensity of light that reflects back into the camera sensor. 

By capturing camera frames at a high rate and tracking the average brightness of each frame over time, this application can extract a pulse-like waveform. The application focuses on acquiring this signal, displaying a live waveform during the recording process, saving the raw data (timestamps and brightness values) to a CSV file for subsequent offline analysis, and providing a rudimentary heart rate estimation alongside a signal quality score.

This is a Minimum Viable Product (MVP) specifically designed to validate the core capability of extracting a reliable PPG-like signal using Android's CameraX API without introducing the complexity of Machine Learning, cloud synchronization, or medical diagnostic claims.

## Features

*   **Real-Time Frame Analysis:** Leverages the AndroidX CameraX `ImageAnalysis` use case to rapidly extract mean Y-plane brightness from incoming camera frames without blocking the main UI thread.
*   **Live Waveform Visualization:** Renders a smooth, throttled, and normalized live waveform utilizing Jetpack Compose Canvas.
*   **Local Data Export:** Automatically saves raw, timestamped brightness samples to a comma-separated values (CSV) file within the application's isolated internal storage after every recording session.
*   **Post-Recording Signal Processing:** Analyzes the captured signal upon completion, performing:
    *   Z-score normalization
    *   Moving average smoothing (to reduce high-frequency noise)
    *   Peak detection (identifying systolic peaks)
    *   Heart rate estimation (calculated from peak-to-peak intervals)
*   **Signal Quality Estimation:** Generates a confidence score (from 0.0 to 1.0) and assigns a qualitative label (Good, Usable, Poor, Reject) based on factors such as total sample count, peak count, signal amplitude, and interval consistency.
*   **Robust Error Handling:** Designed to gracefully handle non-ideal scenarios, including poor signal quality, excessive finger movement, missing hardware flash units, and prematurely terminated recordings.

## High-Level Architecture

For full architectural details, see the complete [architecture.md](./architecture.md) documentation.

The application is structured to strictly separate the UI, camera control, background processing, and storage. It emphasizes fast camera frame analysis and delays heavy computational signal processing until after the recording has stopped.

### System Context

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

### Application Container Architecture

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

## Tech Stack

*   **Language:** Kotlin
*   **UI Framework:** Jetpack Compose (Material 3)
*   **Camera Integration:** AndroidX CameraX (Core, Camera2, Lifecycle, View)
*   **Architecture:** MVVM (Model-View-ViewModel) with Unidirectional Data Flow.

## Requirements

*   **OS:** Android 8.0 (API level 26) or higher.
*   **Hardware:** An Android phone equipped with a rear camera. A flash/torch unit is highly recommended; without it, signal quality will likely be insufficient for reliable peak detection.
*   *Testing Note: Full testing of the core functionality requires a physical Android device. Emulators cannot accurately simulate rear camera flash behavior, fingertip tissue coverage, or realistic optical PPG signals.*

## How to Run This Project on a Different PC

If you are cloning this repository to a new computer, follow these steps to build and run the application.

### Prerequisites

Ensure the new computer has the following installed:
1.  **Git:** To clone the repository.
2.  **Java Development Kit (JDK):** JDK 17 is required. You can install it via [Adoptium](https://adoptium.net/) or use the JDK bundled with Android Studio.
3.  **Android Studio:** The recommended IDE for Android development. Download the latest stable version from the [Android Developer website](https://developer.android.com/studio).
4.  **Android SDK:** Installed automatically with Android Studio. Ensure you have the SDK Platform for API 35 installed (can be managed via Android Studio's SDK Manager).

### Setup and Build Instructions

1.  **Clone the Repository:**
    Open a terminal or command prompt and run:
    ```bash
    git clone <repository-url>
    cd <repository-directory>
    ```

2.  **Open in Android Studio:**
    *   Launch Android Studio.
    *   Select **Open** and navigate to the directory where you cloned the repository.
    *   Allow Android Studio time to index the project and sync the Gradle files. It will automatically download the necessary dependencies (like CameraX and Jetpack Compose) defined in the `build.gradle.kts` files.

3.  **Build from the Command Line (Optional):**
    If you prefer using the command line without Android Studio, you can use the included Gradle wrapper.
    On macOS/Linux:
    ```bash
    ./gradlew clean assembleDebug
    ```
    On Windows:
    ```cmd
    gradlew.bat clean assembleDebug
    ```
    This will generate an APK located at `app/build/outputs/apk/debug/app-debug.apk`.

### Deploying to a Physical Device

1.  **Enable Developer Options & USB Debugging:**
    *   On your Android phone, go to **Settings > About phone**.
    *   Tap **Build number** 7 times to enable Developer Options.
    *   Go back to **Settings > System > Developer options** (or search for Developer options).
    *   Enable **USB debugging**.
2.  **Connect the Device:** Connect your phone to the PC using a USB cable. Allow the USB debugging prompt that appears on your phone's screen.
3.  **Run the App:**
    *   In Android Studio, select your physical device from the device dropdown menu in the toolbar.
    *   Click the green **Run 'app'** button (or press `Shift + F10`).
    *   The app will compile, install, and launch on your phone.

## Usage Instructions

1.  **Preparation:** Open the app and grant the requested Camera permission. Wait for the camera preview to become ready.
2.  **Placement:** Fully cover the rear camera lens and the flash/torch with the pad of your fingertip. 
3.  **Pressure:** Apply **light-to-medium pressure**. Pressing too hard may restrict blood flow and flatten the signal.
4.  **Recording:** Tap the **Start Recording** button. The torch will illuminate.
5.  **Hold Still:** Keep your finger and hand as still as possible. Movement will severely degrade the signal quality.
6.  **Duration:** Record for at least **30 seconds** for a stable heart rate estimate.
7.  **Stop:** Tap **Stop Recording**. The torch will turn off, the app will save a CSV file, and process the signal.
8.  **Results:** Review the estimated heart rate, signal quality score, and the name of the saved CSV file on the screen.

*Safety Note: Stop recording and remove your finger immediately if the phone's flash or camera area becomes uncomfortably hot.*

## Storage and CSV Format

Recorded samples are saved locally in the app's internal storage directory (`context.filesDir`). The file is named using the format `ppg_<epoch_ms>.csv`.

The CSV structure is as follows:
```csv
time_ms,brightness,red,green,blue
0,123.4,0.0,0.0,0.0
33,124.1,0.0,0.0,0.0
...
```
*(Note: The red, green, and blue channels are reserved for future RGB extraction and default to 0.0 in this MVP).*

To retrieve the CSV files for offline analysis, you can use Android Studio's **Device File Explorer** (View > Tool Windows > Device File Explorer) and navigate to `data/data/com.example.camerappg/files/`.

## Future Scope

This MVP intentionally excludes advanced features to focus strictly on core signal acquisition. Future additions may include:
*   YUV to RGB conversion and specific red-channel extraction.
*   Advanced filtering (e.g., Bandpass filters) and FFT-based heart rate estimation.
*   An in-app interface to browse, plot, and share saved CSV records.
*   Offline dataset export functionality to facilitate Machine Learning model training.
