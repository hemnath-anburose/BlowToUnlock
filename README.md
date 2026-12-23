# Blow2Unlock — Android prototype v1.0

A native Kotlin prototype for the candle-and-blow interaction.

## What is included
- Full-screen dark candle interface with a flame and smoke animation.
- Microphone permission flow.
- Basic real-time audio heuristic (RMS + zero-crossing rate) to detect a sustained puff while the app is open.
- Tap the candle to relight it; a demo button tests the animation without microphone input.

## Important limitations
- This is a **prototype**, not the complete lock-screen product.
- The audio detector is a simple heuristic and can produce false positives/negatives. It must be tuned on real devices and tested with speech, music, fans, wind, and different microphone positions.
- It does not implement a true airflow sensor. A real independent airflow signal would require external hardware (for example, a BLE accessory).
- It does not listen while the screen is off, wake the phone, or invoke face unlock. Android restricts background microphone use and secure lock-screen control; these need a separate feasibility phase.

## Build with Android Studio
1. Install a current Android Studio release with Android SDK Platform 35 and a compatible JDK (17).
2. Open this folder (`Blow2Unlock`) as an existing project.
3. Let Android Studio sync Gradle. If prompted, install the required Android Gradle Plugin/SDK components.
4. Connect an Android phone with USB debugging enabled, or use an emulator with microphone input.
5. Choose **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
6. The debug APK will be at `app/build/outputs/apk/debug/app-debug.apk`.

Alternatively, from a terminal with Gradle installed:

```bash
gradle assembleDebug
```

## First test
- Launch Blow2Unlock.
- Tap **TRY THE ANIMATION** to verify the flame/smoke visuals.
- Tap **START LISTENING**, grant microphone permission, and blow gently toward the phone's microphone.
- If it triggers too easily or not easily enough, the thresholds in `BlowDetector` need device-specific tuning.
