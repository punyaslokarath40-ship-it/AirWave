# AirWave — Hand Gesture Phone Controller

AirWave is an offline, on-device Android app built with **Kotlin**, **Jetpack Compose**, **CameraX**, and **MediaPipe Hand Landmarker** that tracks your hand via the front camera and controls your phone system-wide using Android's `AccessibilityService`.

## Features

- **100% On-Device Tracking**: Bundled `hand_landmarker.task` model — no internet connection required and no camera frames leave your phone.
- **System-Wide Control**: Runs inside a foreground camera service (`HandTrackingService`) so gestures work across other apps.
- **4 Air Swipes** (instant motion): Swipe Up (Scroll Down), Swipe Down (Scroll Up), Swipe Left (Back), Swipe Right (Swipe Right).
- **8 Hand Poses** (hold-to-confirm to avoid accidental triggers): Open Palm (Play/Pause), Closed Fist (Home), Thumbs Up (Volume Up), Thumbs Down (Volume Down), Peace Sign (Recents), Three Fingers (Notifications), Index Point (Screenshot), Pinch (optional).
- **Air Cursor Mode**: Point your index finger to glide a floating cursor across any app and pinch thumb + index to tap.
- **Floating Mini-HUD**: Draggable translucent pill showing live status, hold progress bar, pause/resume, and stop controls.
- **Quick Settings Tile**: Pause, resume, or start tracking from the Android notification shade.
- **Fully Customizable**: Remap any gesture to 15 phone actions, adjust swipe sensitivity, hold confirmation duration, and cooldown.

## Build & Install

```bash
# Run JVM unit tests & build debug APK
gradle testDebugUnitTest assembleDebug

# Install to a connected Android device (Android 8.0+ / API 26+)
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## First-Time Setup on Phone

1. Open **AirWave** and grant **Front Camera** (and **Notifications** on Android 13+) permission.
2. Tap **Accessibility Service → Enable** and turn on **AirWave Gesture Control** (required for scrolling, swiping, Back/Home/Recents, screenshots, and air-cursor taps).
3. *(Optional)* Tap **Display Over Other Apps → Enable** to show the floating mini-HUD pill and Air Cursor dot over other apps.
4. *(Optional)* Edit your Android Quick Settings shade and add the **AirWave** tile.
