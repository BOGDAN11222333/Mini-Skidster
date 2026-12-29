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

## Current UI milestone

The first controller-screen milestone follows the visual language and overall three-column arrangement of `/shared/index.html`. The left directional pad is replaced by a two-axis joystick. The left-side auxiliary controls and speed-limit slider remain; the centre console, right-side control groups, status row, dark panels and red accents are retained in the new layout.

Two visual implementations are maintained together:

- Native Android UI in Jetpack Compose.
- `index.html` in this directory for browser review in Chrome.

The browser page supports pointer/touch joystick movement and spring return, plus an adjustable speed-limit slider. Both are **visual previews only**: neither implementation sends commands to the vehicle at this stage. The original `/shared/index.html` reference is not modified. The controller is landscape-first; portrait displays a rotate-device notice.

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
- Compose BOM: `2026.04.01` (Compose 1.11.x line, compatible with compile SDK 36)
- Gradle Wrapper: 9.6.0
- Android Gradle Plugin: 9.4.0
- JDK: 17

The Compose BOM is deliberately pinned to the April 2026 release because the newer Compose 1.12 line requires compile SDK 37. This project is configured for Android SDK Platform 36 and must not require SDK Platform 37.

## Build and preview

Open this `Android_Studio` directory as an existing Android Studio project and allow Gradle sync to complete. Ensure Android SDK Platform 36 and matching Build Tools are installed.

On Windows, build from the project directory:

```powershell
.\\gradlew.bat :app:assembleDebug
```

The debug APK is produced at `app/build/outputs/apk/debug/app-debug.apk`.

Open `index.html` directly in Chrome to review the browser preview. On a phone or tablet, use landscape orientation.

## Development approach

1. Establish and verify the clean Android Studio project foundation.
2. Build and review the Compose control-screen layout and matching browser preview.
3. Implement and test joystick interaction and drive-value mapping without connecting motors.
4. Implement a coordinated HTTP request scheduler and keepalive.
5. Integrate BLE discovery and Wi-Fi provisioning.
6. Connect ARM and BUCKET press-and-hold controls.
7. Test progressively with the vehicle safely raised and motor output limited.

Work incrementally: inspect, agree, implement, test. Preserve the existing firmware and unrelated repository branches. Do not claim physical validation until it has been performed on the hardware.
