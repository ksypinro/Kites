# Build and Release Readiness Checklist

This checklist covers Phase 17 readiness for the Android Camera PPG MVP.

## 1. Required Local Toolchain

Before running release checks, the machine must have:

1. Java 17.
2. Android SDK.
3. Gradle wrapper or system Gradle.
4. Android SDK platform matching `compileSdk`.
5. A physical Android phone for manual validation.

## 2. Build Commands

Run these from the repository root:

```bash
./gradlew clean
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

If no Gradle wrapper exists but Gradle is installed:

```bash
gradle clean
gradle testDebugUnitTest
gradle assembleDebug
```

## 3. Unit Test Gate

Required passing tests:

1. Signal normalization.
2. Moving average smoothing.
3. Peak detection.
4. Heart-rate processor behavior.
5. Signal quality estimator.
6. CSV output format.

Pass criteria:

```text
All JVM unit tests pass.
No processor crash for empty, flat, or synthetic periodic samples.
CSV tests confirm header and row format.
```

## 4. Debug Build Gate

Pass criteria:

```text
Debug APK builds successfully.
App launches on a physical device.
No startup crash.
Camera permission prompt appears.
Preview and torch work on supported hardware.
```

## 5. Manual Device Gate

Run [manual_device_testing.md](manual_device_testing.md).

Pass criteria:

```text
All critical manual tests pass:
- Permission
- Preview
- Torch
- Recording
- Waveform
- CSV
- Signal processing
- Poor signal handling
- Lifecycle torch shutdown
```

## 6. Safety and Claims Review

Verify that visible app copy:

1. Includes `Research prototype only. Not for medical use.`
2. Does not claim diagnosis.
3. Does not claim clinical accuracy.
4. Does not tell users to make health decisions.
5. Tells users to stop if the phone becomes hot.

## 7. Known MVP Limitations

The MVP intentionally does not include:

1. Red-channel extraction.
2. Bandpass filtering.
3. FFT-based heart rate.
4. Saved records browser.
5. CSV share sheet.
6. Health Connect.
7. Wearable comparison.
8. Medical validation.

## 8. Final Acceptance Checklist

The MVP is ready for handoff when:

1. `testDebugUnitTest` passes.
2. `assembleDebug` passes.
3. Manual device tests pass.
4. CSV files are produced after Stop.
5. App handles short recordings safely.
6. App handles poor signal safely.
7. Torch never remains on after Stop or background.
8. No medical claims are present.
9. The working tree is clean.
10. The final implementation is committed.

