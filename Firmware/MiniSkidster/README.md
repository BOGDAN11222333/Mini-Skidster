# Mini-Skidster Firmware — Official ESP32-C3 build

This is the official firmware baseline for the **ESP32-C3 Super Mini**. The matching official mobile controller is the native Android application in the repository's `Android App/` directory.

## LAST FULLY WORKING VERSION — ESP32-C3 CONTROL BASELINE

This firmware is part of the last fully working Mini-Skidster baseline for the current hardware and mechanical setup.

| Function | Status in this baseline |
|---|---|
| 1. DRIVE — left/right track control | Working |
| 2. ARM SERVO — arm movement | Working |
| 3. BUCKET SERVO — bucket movement | Working |

The matching Android application is documented in [Android App README](../../Android%20App/README.md). Servo angle settings below are specific to the current mechanical assembly.

This functional-baseline marker does not mean the separately documented startup motor-activation safety concern has been resolved. Keep the safety precautions in the repository README and test procedure.

## Build target

- Arduino IDE 2.x
- ESP32 Arduino Core 3.x
- Board selection: **ESP32C3 Dev Module**
- Serial Monitor: 115200 baud
- Firmware version: `1.0.0-dev.25-esp32c3-arm-reversed`

### GPIO mapping

| Function | ESP32-C3 GPIO |
|---|---:|
| DRV8833 AIN1 — left motor | 3 |
| DRV8833 AIN2 — left motor | 4 |
| DRV8833 BIN1 — right motor | 5 |
| DRV8833 BIN2 — right motor | 6 |
| Arm servo signal | 7 |
| Bucket servo signal | 10 |

Motor PWM is 20 kHz / 8-bit. Servo PWM is 50 Hz / 14-bit, using the configured 500–2400 µs pulse range. The four motor pins use ESP32 Arduino Core 3.x pin-based LEDC calls.

Power the ESP32-C3 and servos from suitable regulated supplies and the motors through the DRV8833 and motor supply. Join all grounds. Never power motors or servos from ESP32 GPIO pins. Verify the pin labels against the actual board before wiring.

## Current servo calibration — specific to this mechanical setup

The values below describe the **current Mini-Skidster mechanical assembly only**. They are not universal servo limits. Recalibrate them if the servo mounting, linkage, geometry or mechanical assembly changes.

| Servo | Parameter | Configured value |
|---|---|---:|
| Arm | Logical electrical zero / reference | 90° |
| Arm | Lower logical travel limit | 50° |
| Arm | Upper logical travel limit | 125° |
| Bucket | Lower travel limit | 15° |
| Bucket | Upper travel limit | 156° |

### Arm direction and angle mapping

The arm logical direction is reversed in `src/Vehicle/ServoControl.cpp`. Logical arm angles are mirrored around the 90° electrical reference before being sent to the servo:

`servo output angle = 180° − logical arm angle`

For the current limits, logical 50–125° maps to servo output 130–55°. The Android app continues to use logical arm angles; the firmware performs the reversal.

### Bucket direction and limits

The bucket direction is unchanged. Its commanded angle is used directly as the servo output angle. Incremental UP/DOWN movement is constrained by the configured 15–156° limits.

### Calibration and safety notes

- These values are software command angles, not measured physical feedback. The firmware does not read the actual servo shaft position.
- Confirm that the mechanism moves freely throughout the configured range and does not press against a hard mechanical stop.
- Use short movements during checks. Stop immediately if a servo or linkage binds, strains, or contacts an obstruction.
- Recheck calibration after any mechanical adjustment.

## Communication architecture

1. **BLE** is used for device discovery and Wi-Fi provisioning.
2. **Wi-Fi station mode** connects the ESP32-C3 to the selected network.
3. **HTTP** carries vehicle commands, keepalive and status information.
4. **CommandProcessor / VehicleControl** validate commands and control the motors and servos.

The BLE service and characteristic UUIDs remain in `src/Config/Config.h`. The Android app uses the same BLE provisioning protocol and HTTP interface.

## HTTP API

All endpoints are served on port 80 after Wi-Fi connects.

### POST /command

- Content-Type: `text/plain`
- Body: one complete angle-bracket command frame.

Examples:

| Body | Purpose |
|---|---|
| `<PING>` | Connection test; returns `PONG` |
| `<DRIVE:50>` | Both tracks forward at 50% |
| `<DRIVE:-50>` | Both tracks reverse at 50% |
| `<DRIVE:50,-30>` | Independent left/right track speeds |
| `<DRIVE:0>` | Stop both tracks |
| `<STOP>` | Stop both tracks |
| `<ARM:90>` | Set arm logical angle, subject to configured limits |
| `<BUCKET:120>` | Set bucket angle |
| `<ARM_MOVE:UP>` / `<ARM_MOVE:DOWN>` | Start arm movement |
| `<ARM_STOP>` | Freeze arm movement |
| `<BUCKET_MOVE:UP>` / `<BUCKET_MOVE:DOWN>` | Start bucket movement |
| `<BUCKET_STOP>` | Freeze bucket movement |

### POST /keepalive

The Android app sends the current held-control state as three comma-separated flags:

`DRIVE=0|1,ARM=0|1,BUCKET=0|1`

The values are ordered and must be exactly `DRIVE`, `ARM`, `BUCKET`, each followed by `=0` or `=1`. A zero flag releases/stops that control. If any control remains active, the firmware refreshes the active-control safety timers. The app periodically sends keepalive while connected, including when no control is held.

### GET /status

Returns Wi-Fi connection information, IP address, RSSI and firmware version.

### POST /debug-log

Accepts bounded diagnostic text from the app. It does not execute commands.

## Control and safety behavior

- Drive commands time out after 600 ms without a renewed command.
- Servo movement commands time out after 600 ms without a renewed command.
- Keepalive release flags stop the corresponding movement.
- Drive zero and STOP commands stop the motors.
- Servo stop commands freeze the current position.

Do not rely on the app alone as a safety mechanism. Keep the vehicle raised and restrained during initial tests, and keep hands clear of tracks, gears, arm and bucket.

## Recommended staged test

1. Select **ESP32C3 Dev Module** and compile the firmware.
2. Initially disconnect motor power and servo power. Upload and confirm the startup banner and firmware version at 115200 baud.
3. Confirm BLE discovery, Wi-Fi scan and provisioning from the Android app.
4. Confirm Wi-Fi connection, `<PING>` / `PONG`, and `GET /status`.
5. With the vehicle safely raised, test each track at low speed and confirm STOP behavior.
6. With the arm linkage unloaded, verify the reversed arm direction and current mechanical travel limits using short press-and-hold commands.
7. Test bucket movement, release behavior, keepalive and the 600 ms command timeouts.
8. Only after these checks, reconnect the mechanism and test the complete vehicle under close supervision.

## Historical test reports

The `TEST_REPORTS` directory includes earlier development records. Reports explicitly referring to the classic ESP32 DevKit are historical records only; their GPIO mappings and board instructions do not apply to this ESP32-C3 firmware.
