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
- **Status:** show vehicle, Wi-Fi and communication state.

## Firmware and communication contract

- BLE is used for device discovery and Wi-Fi provisioning.
- HTTP over Wi-Fi is used for vehicle control.
- `GET /status` retrieves connection and firmware information.
- `POST /keepalive` sends `DRIVE=0|1,ARM=0|1,BUCKET=0|1` at a target interval of 200 ms while connected.
- `POST /command` sends complete command frames such as `<DRIVE:left,right>`, `<STOP>`, `<ARM_MOVE:UP>` and `<ARM_STOP>`.

Keepalive renews existing control leases; it must never be used to start movement. The app sends a control command on activation and a matching STOP on release. The firmware's independent 600 ms control leases and global phone timeout remain the final safety mechanism.

HTTP requests must be coordinated to prevent overlap and stale command queues. Safety STOP must take priority over obsolete movement requests. Do not change firmware behaviour merely to accommodate the app without an explicit, separately agreed firmware task.

## Current development baseline

This first foundation step creates a minimal Android application structure using Kotlin and Jetpack Compose. It does not yet implement vehicle controls, BLE, Wi-Fi, or HTTP communication.

### Technology baseline

- Android application module: `app`
- Language: Kotlin
- UI toolkit: Jetpack Compose with Material 3
- Minimum Android version: API 26 (Android 8.0)
- Compile SDK: API 36
- Target SDK: API 36
- Compose BOM: `2026.04.01` (Compose 1.11.x line, compatible with compile SDK 36)
- Gradle Wrapper: 9.6.0
- Android Gradle Plugin: 9.4.0
- JDK: 17

The Compose BOM was deliberately pinned to the April 2026 release because the newer Compose 1.12 line requires compile SDK 37. This project is configured for the API 36 platform available in the Codespace; it must not require Android SDK Platform 37.

### Open in Android Studio

Open this `Android_Studio` directory as an existing Android Studio project and allow Gradle sync to complete. Ensure Android SDK Platform 36 and the matching Build Tools are installed.

On Windows, build from the project directory with:

```powershell
.\gradlew.bat :app:assembleDebug
```

The debug APK is produced at `app/build/outputs/apk/debug/app-debug.apk`.

## Development approach

1. Establish and verify the clean Android Studio project foundation.
2. Build the Compose control-screen layout.
3. Implement and test joystick interaction and drive-value mapping without connecting motors.
4. Implement a coordinated HTTP request scheduler and keepalive.
5. Integrate BLE discovery and Wi-Fi provisioning.
6. Connect ARM and BUCKET press-and-hold controls.
7. Test progressively with the vehicle safely raised and motor output limited.

Work incrementally: inspect, agree, implement, test. Preserve the existing firmware and unrelated repository branches. Do not claim physical validation until it has been performed on the hardware.
