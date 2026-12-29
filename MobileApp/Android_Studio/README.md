# Mini-Skidster — Android Studio application

## Project decision

The active Mini-Skidster mobile application is being developed from a clean project in **Android Studio using Kotlin and Jetpack Compose**. MIT App Inventor is retained only as a legacy reference and is no longer the development platform. The earlier ZIP-based starting point has been explicitly abandoned; this project does not depend on it.

The application targets the classic ESP32 DevKit firmware on branch `Miniskidster-v2.0`. The firmware documentation is the source of truth for all communication details. Firmware changes are out of scope unless separately discussed and explicitly approved.

## Agreed control layout

- **Drive:** one two-axis, spring-return analog virtual joystick.
  - Forward/backward controls speed and direction.
  - Left/right controls differential steering.
  - Diagonal movement combines both axes.
  - Releasing the joystick returns it to centre and requests an immediate STOP.
- **Arm and bucket:** separate press-and-hold controls.
- **Speed limit:** retain an adjustable speed limit and apply it to joystick output.
- **Connection dashboard:** three upper panels for Bluetooth, general vehicle information, and Wi-Fi provisioning.
  - Bluetooth: scan, discovered-device dropdown, connect, and connection status.
  - General information: vehicle identity, communication mode, ESP32 IP and firmware information, plus PING and STATUS visual controls.
  - Wi-Fi: scan, network dropdown, password field, connect, and connection status.
- **Main control deck:** preserve the original three-column visual language, including auxiliary controls, centre power/branding/speed/operate display, arm and bucket controls, RPM indicators, speed limit, and diagnostics footer.

## Current UI milestone

The revised landscape-first screen combines the original Mini-Skidster visual identity with the useful three-panel connection dashboard inspected in the separate Alpha repository. The joystick remains the drive control; the Alpha directional drive buttons are not used.

Two visual implementations are maintained together:

- Native Android UI in Jetpack Compose.
- `index.html` in this directory for browser review in Chrome.

The browser page supports pointer/touch joystick movement and spring return, plus an adjustable speed-limit slider. The Compose dropdowns and password field are visual UI elements only. Scan, connect, PING, STATUS, operate, auxiliary, arm, bucket, and other controls do not yet communicate with the ESP32. **This milestone is a UI preview only, not a functional vehicle controller.** The original `/shared/index.html` reference is not modified.

## Firmware and communication contract

- BLE is used for device discovery and Wi-Fi provisioning.
- HTTP over Wi-Fi is used for vehicle control.
- `GET /status` retrieves connection and firmware information.
- `POST /keepalive` sends `DRIVE=0|1,ARM=0|1,BUCKET=0|1` at a target interval of 200 ms while connected.
- `POST /command` sends complete command frames such as `<DRIVE:left,right>`, `<STOP>`, `<ARM_MOVE:UP>` and `<ARM_STOP>`.

Keepalive renews existing control leases; it must never be used to start movement. The app sends a control command on activation and a matching STOP on release. The firmware's independent 600 ms control leases and global phone timeout remain the final safety mechanism.

HTTP requests must be coordinated to prevent overlap and stale command queues. Safety STOP must take priority over obsolete movement requests. Do not change firmware behaviour merely to accommodate the app without an explicit, separately agreed firmware task.

## Technology baseline

- Android application module: `app`
- Language: Kotlin
- UI toolkit: Jetpack Compose with Material 3
- Minimum Android version: API 26 (Android 8.0)
- Compile SDK: API 36
- Target SDK: API 36
- Compose BOM: `2026.04.01`
- Gradle Wrapper: 9.6.0
- Android Gradle Plugin: 9.4.0
- JDK: 17

## Build and preview

Open this `Android_Studio` directory as an existing Android Studio project and allow Gradle sync to complete. Ensure Android SDK Platform 36 and matching Build Tools are installed.

In the Codespace terminal, from this directory:

```bash
bash ./gradlew clean assembleDebug
```

The debug APK is produced at `app/build/outputs/apk/debug/app-debug.apk`.

Open `index.html` directly in Chrome to review the browser preview. On a phone or tablet, use landscape orientation.

## Development approach

1. Establish and verify the clean Android Studio project foundation.
2. Review and approve the combined Compose controller screen and matching browser preview.
3. Implement and test joystick interaction and drive-value mapping without connecting motors.
4. Implement a coordinated HTTP request scheduler and keepalive.
5. Integrate BLE discovery and Wi-Fi provisioning.
6. Connect ARM and BUCKET press-and-hold controls.
7. Test progressively with the vehicle safely raised and motor output limited.

Work incrementally: inspect, agree, implement, test. Preserve the existing firmware and unrelated repository branches. Do not claim physical validation until it has been performed on the hardware.
