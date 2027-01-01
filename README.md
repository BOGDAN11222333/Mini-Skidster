# MINI SKIDSTER

## Project milestone

**Official hardware target:** ESP32-C3 Super Mini  
**Official mobile application:** Native Android app (Kotlin + Jetpack Compose)  
**Repository baseline:** `main`

This milestone establishes the ESP32-C3 firmware and the native Android application as the official Mini-Skidster platform. The previous Classic ESP32 DevKit firmware is no longer the active firmware in `main`.

## Hardware

- ESP32-C3 Super Mini
- DRV8833 dual motor driver
- Two N20 DC drive motors
- Arm servo and bucket servo
- 2S rechargeable battery system with regulated supplies

### ESP32-C3 pin map

| Function | GPIO |
|---|---:|
| DRV8833 left motor IN1 (AIN1) | 3 |
| DRV8833 left motor IN2 (AIN2) | 4 |
| DRV8833 right motor IN1 (BIN1) | 5 |
| DRV8833 right motor IN2 (BIN2) | 6 |
| Arm servo signal | 7 |
| Bucket servo signal | 10 |

Check the physical board labels and wiring before applying power. Motors and servos require suitable external supplies; all grounds must be common. Do not power motors or servos from ESP32 GPIO pins.

## Firmware

Firmware source: `Firmware/MiniSkidster/`

- Arduino IDE 2.x
- ESP32 Arduino Core 3.x
- Board selection: **ESP32C3 Dev Module**
- Current firmware identifier: `1.0.0-dev.24-esp32c3-arm-reversed`
- BLE: device discovery and Wi-Fi provisioning
- Wi-Fi: HTTP vehicle control and keepalive
- DRV8833 PWM: 20 kHz, 8-bit
- Servo PWM: 50 Hz

The arm servo logical direction has been reversed in firmware while preserving its configured logical travel limits. The latest arm-direction change still requires a physical confirmation test; see the firmware README for safe test guidance.

See [Firmware documentation](Firmware/MiniSkidster/README.md) for the API, control behavior, wiring notes and staged test procedure.

## Android application

The official controller is the native Android application in `Android App/`, built with Kotlin and Jetpack Compose. It communicates with the ESP32-C3 using:

1. BLE for device discovery and Wi-Fi provisioning.
2. HTTP over Wi-Fi for vehicle commands, status and keepalive supervision.

The app includes the vehicle driving interface and press-and-hold arm and bucket controls. The app source and Gradle project are maintained independently of the firmware.

### Browser preview

`Android App/preview.html` is a standalone visual preview for Chrome or another desktop browser. It is for reviewing the interface only; it is not the Android application, does not use the Android runtime and does not communicate with the vehicle. Changes to the preview do not change the native app.

MIT App Inventor projects on older branches are historical references; the native Android app is the official mobile application.

## Operational status

- Native Android app: user-tested on a physical Android tablet; retained as the official app.
- ESP32-C3 BLE discovery and Wi-Fi provisioning: user-tested.
- Android-to-ESP32-C3 Wi-Fi control connection: user-tested.
- C3 arm servo direction reversal: implemented in firmware; physical confirmation is still pending.
- Firmware build and final end-to-end hardware validation of this exact milestone: pending.

Use the staged procedure in the firmware README before running the vehicle under power. Test servo travel with the linkage unloaded and the vehicle safely raised and restrained.

## Repository structure

- `Android App/` — native Android Studio project and standalone HTML preview.
- `Firmware/MiniSkidster/` — official ESP32-C3 firmware, tests and test reports.
- `docs/` — project documentation.
- `shared/` — shared project assets and references.
