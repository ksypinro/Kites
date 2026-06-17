# Manual Device Testing Checklist

This checklist covers Phase 16 manual validation for the Android Camera PPG MVP.

Camera PPG must be validated on a physical Android phone. An emulator cannot verify rear camera flash behavior, fingertip coverage, optical signal quality, or real camera frame timing.

## 1. Test Setup

Required:

1. Physical Android phone with rear camera.
2. Flash/torch device if available.
3. Fresh app install.
4. Optional reference heart-rate source:
   - Manual pulse count.
   - Smartwatch.
   - Pulse oximeter.

Recommended conditions:

1. Phone battery above 30%.
2. Normal room temperature.
3. User seated and still.
4. Rear camera and flash lens clean.
5. No case blocking flash or camera.

## 2. Permission Test

Steps:

1. Fresh install the app.
2. Launch the app.
3. Confirm the permission screen appears.
4. Tap `Grant Camera Permission`.
5. Deny permission.
6. Confirm the app shows denied-state guidance.
7. Relaunch or request permission again if Android allows.
8. Grant permission.

Expected result:

```text
No crash.
Permission denied state is readable.
Permission granted state opens the recorder screen.
```

## 3. Camera Preview Test

Steps:

1. Grant camera permission.
2. Wait for the main recorder screen.
3. Confirm the rear camera preview is visible.
4. Move the phone and confirm preview updates.

Expected result:

```text
Rear preview appears.
Camera status becomes Ready.
No camera resource crash.
```

## 4. Torch Test

Steps:

1. Tap `Start Recording`.
2. Confirm the torch turns on.
3. Tap `Stop Recording`.
4. Confirm the torch turns off.
5. Tap `Start Recording` again.
6. Background the app.
7. Confirm the torch turns off.

Expected result:

```text
Torch turns on only while recording.
Torch turns off on Stop.
Torch turns off when app moves to background.
```

## 5. No Finger Test

Steps:

1. Start recording without covering the camera.
2. Record 20 to 30 seconds.
3. Stop recording.

Expected result:

```text
Samples are captured.
CSV is saved.
Signal quality is poor or reject.
Heart rate is unavailable or marked unreliable.
```

## 6. Finger and Flash Test

Steps:

1. Cover the rear camera and flash with a fingertip.
2. Use light-to-medium pressure.
3. Hold still.
4. Tap `Start Recording`.
5. Record for at least 30 seconds.
6. Tap `Stop Recording`.

Expected result:

```text
Torch is on during recording.
Sample count increases.
Waveform moves during recording.
CSV is saved.
Peak count is reasonable.
Heart rate is estimated when signal is usable.
Quality is usable or good for a clean recording.
```

## 7. Short Recording Test

Steps:

1. Tap `Start Recording`.
2. Stop within 1 to 3 seconds.

Expected result:

```text
No crash.
CSV is saved.
App reports short or insufficient data.
Heart rate is unavailable.
Quality score is low.
```

## 8. Movement Test

Steps:

1. Cover camera and flash.
2. Start recording.
3. Move the finger slightly during recording.
4. Stop after 30 seconds.

Expected result:

```text
Waveform becomes unstable.
Peak intervals become inconsistent.
Quality score drops.
Poor signal warning appears when quality is low.
```

## 9. Pressure Test

Steps:

1. Record 30 seconds with light pressure.
2. Record 30 seconds with medium pressure.
3. Record 30 seconds with hard pressure.

Expected result:

```text
Medium pressure often gives the best waveform.
Hard pressure may flatten the signal.
Flat or weak recordings should receive low quality.
```

## 10. Heart Rate Comparison Test

Steps:

1. Cover camera and flash.
2. Start a 30-second recording.
3. During the same 30 seconds, count manual pulse beats or compare with a wearable.
4. Stop recording.
5. Compare app result with reference.

Manual reference:

```text
Count beats for 30 seconds.
Multiply by 2.
```

Expected result:

```text
Good signal: roughly within 5 to 10 bpm of reference.
Poor signal: quality is low or heart rate is unavailable.
```

## 11. CSV Validation Test

Steps:

1. Record 30 seconds.
2. Stop recording.
3. Note the saved CSV file name in the UI.
4. Pull or inspect the file from app internal storage using Android Studio Device Explorer or adb.
5. Open the CSV.

Expected result:

```text
Header is time_ms,brightness,red,green,blue.
Rows contain numeric values.
time_ms increases over time.
brightness is not all zero.
Row count is close to recording duration times camera analysis frame rate.
```

## 12. Repeated Session Test

Steps:

1. Start and stop recording 5 times.
2. Use a mix of short and 30-second recordings.

Expected result:

```text
No crash.
Each session resets sample count.
Each Stop creates a new CSV file.
Old results do not contaminate new sessions.
Torch state remains correct.
```

## 13. Pass Criteria

The MVP manual device test pass requires:

1. Permission flow works.
2. Preview works.
3. Torch behavior is safe.
4. Recording sample count increases.
5. Waveform updates.
6. CSV saves.
7. Signal processing does not crash.
8. Poor recordings are marked poor or unavailable.
9. Good fingertip recordings produce plausible heart rate.
10. No medical claims are shown.

