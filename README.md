# MINI SKIDSTER

## LAST FULLY WORKING VERSION — COMPLETE VEHICLE CONTROL BASELINE

This repository's current `main` baseline is marked as the **last fully working Mini-Skidster version** for the current hardware and mechanical setup.

| Function | Status in this baseline |
|---|---|
| 1. DRIVE — left/right track control | Working |
| 2. ARM SERVO — arm movement | Working |
| 3. BUCKET SERVO — bucket movement | Working |

This baseline includes the matching native Android application and ESP32-C3 firmware. The current arm and bucket angle settings are specific to the present mechanical assembly; they are not universal servo limits.

This is a functional-baseline marker, not a claim that the previously documented startup motor-activation safety concern has been investigated and eliminated. See the safety warning below and retain the stated precautions.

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
- Current firmware identifier: `1.0.0-dev.25-esp32c3-arm-reversed`
- BLE: device discovery and Wi-Fi provisioning
- Wi-Fi: HTTP vehicle control and keepalive
- DRV8833 PWM: 20 kHz, 8-bit
- Servo PWM: 50 Hz

### Current servo calibration — mechanical setup specific

The following values reflect the **current Mini-Skidster mechanical assembly only**. They are not generic limits for the servos and must be recalibrated if the linkage, mounting, geometry or servo installation changes.

| Servo | Parameter | Configured value |
|---|---|---:|
| Arm | Logical electrical zero / reference | 90° |
| Arm | Lower logical travel limit | 50° |
| Arm | Upper logical travel limit | 125° |
| Bucket | Lower travel limit | 15° |
| Bucket | Upper travel limit | 156° |

**Arm direction:** the arm's logical direction is reversed in firmware. Logical arm angles are mirrored around the 90° reference before being sent to the servo. Therefore, the configured logical range of 50–125° maps to servo output angles of 130–55°.

**Bucket direction:** unchanged; its commanded angle is used directly as the servo output angle.

These are software command-angle limits, not measured physical feedback. The firmware does not read the actual servo shaft position. Check that the mechanism moves freely and does not press against a hard stop throughout the configured range. Recheck the limits after any mechanical adjustment.

The arm servo logical direction has been reversed in firmware. The current angle limits are recorded above for the present mechanical setup.

See [Firmware documentation](Firmware/MiniSkidster/README.md) for the API, control behavior, wiring notes and staged test procedure.

## Safety warning: unexpected motor activation

**An unresolved safety issue has been observed on the ESP32-C3 hardware:** after a firmware upload/reset, the drive motors may briefly behave erratically. Similar unexpected motor activity has also been observed when the first servo movement command is issued after startup; subsequent operation appeared normal in the reported test.

- Treat this behaviour as a safety-critical fault. Do not operate the vehicle on the floor or continue normal motor testing until the cause has been identified and the fix verified.
- During firmware uploads and initial investigation, disconnect motor power where practical. If powered tests are necessary, raise and securely restrain the vehicle so the wheels cannot touch the ground.
- Inspect the DRV8833 `nSLEEP` connection and the motor driver's default state during ESP32 reset/boot. Do not leave `nSLEEP` floating; confirm the exact driver module circuit and pinout before changing wiring.
- Investigate the interaction between motor PWM initialization and the first-time servo PWM attachment, as well as possible power/reset transients.
- The root cause has **not** been confirmed. Do not assume that `nSLEEP`, PWM allocation or any single suspected factor is the explanation.
- A software stop command alone is not a substitute for a hardware-safe motor-driver state during reset and startup.

Record the investigation and verified corrective action before marking this issue resolved.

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
- Arm and bucket angle limits: updated in firmware for the current mechanical setup; values are documented above.
- Firmware build and final end-to-end hardware validation of this exact milestone: pending.
- Unexpected motor activation during startup/first servo initialization: **unresolved; investigate before further powered operation.**

Use the staged procedure in the firmware README before running the vehicle under power. Test servo travel with the linkage unloaded and the vehicle safely raised and restrained.

## Repository structure

- `Android App/` — native Android Studio project and standalone HTML preview.
- `Firmware/MiniSkidster/` — official ESP32-C3 firmware, tests and test reports.
- `docs/` — project documentation.
- `shared/` — shared project assets and references.
