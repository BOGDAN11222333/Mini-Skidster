# MiniSkidster Firmware

Firmware for the MiniSkidster RC skid-steer vehicle.

## Current development target

**ESP32 DevKit, ESP32-D0WD-V3, 4 MB flash, no PSRAM**

Development firmware: **1.0.0-dev.19**

This branch adapts the existing Mini-Skidster firmware to the 30-pin classic ESP32 DevKit. The C3 configuration and the main branch are not changed by this work.

## Arduino IDE configuration

- Board package: ESP32 by Espressif Systems, 3.x
- Board: **ESP32 Dev Module**
- Flash size: **4 MB**
- PSRAM: **Disabled / not present**
- Serial Monitor: 115200 baud
- USB-to-serial: CH340
- Select the COM port assigned to the DevKit.

If compilation reports that the application does not fit, select a suitable larger-application partition scheme for the 4 MB flash. Do not erase or change partition settings on another board as a substitute.

## Confirmed board identification

The user's board diagnostic reported:

| Parameter | Result |
|---|---|
| Chip | ESP32-D0WD-V3 |
| Revision | 3.1 |
| CPU | Dual-core, 240 MHz |
| Flash | 4 MB |
| PSRAM | None |
| Free heap during diagnostic | 286,580 bytes |
| Wi-Fi scan | 10 networks detected |
| ESP32 Arduino core | 3.3.12 |

The Wi-Fi scan confirms station receive operation. The standalone AP test was also visible from a phone, confirming AP operation on this comparison board.

## GPIO mapping — ESP32 DevKit

| Function | GPIO |
|---|---:|
| DRV8833 left motor IN1 | 25 |
| DRV8833 left motor IN2 | 26 |
| DRV8833 right motor IN1 | 27 |
| DRV8833 right motor IN2 | 14 |
| Arm servo signal | 18 |
| Bucket servo signal | 19 |

These are the proposed DevKit assignments for this development branch. Verify the physical board labels before wiring. Do not connect motor supply voltage to ESP32 GPIO pins.

GPIO 34–39 are input-only and must not be used for motor or servo outputs. Avoid boot-strapping pins and flash-connected pins for these outputs.

## Power and wiring precautions

- Keep the DRV8833 motor supply separate from the ESP32 logic supply as designed.
- Connect all grounds together (ESP32, DRV8833 and servo supply).
- Power servos from the regulated external servo supply, not from an ESP32 GPIO or 3.3 V output.
- Initially test with motors disconnected and servo horns/linkages removed.
- Keep the vehicle raised or wheels clear of the surface during first motor tests.
- Confirm the motor driver input mapping before connecting the motors.

## Communication architecture — unchanged

1. **BLEManager** handles BLE discovery, Wi-Fi scanning/provisioning and BLE notifications.
2. **WiFiManager** handles station connection and asynchronous scanning.
3. **HttpCommandServer** exposes the HTTP API used by the MIT App Inventor Wi-Fi control screen.
4. **CommandProcessor** parses and dispatches validated vehicle commands.
5. **VehicleControl** coordinates left/right drive and servo commands.
6. **MotorDriver** controls the four DRV8833 input pins using LEDC PWM.
7. **ServoControl** generates independent arm and bucket PWM signals.

BLE remains for discovery and Wi-Fi provisioning only. Vehicle control remains HTTP over Wi-Fi. The BLE UUIDs, framing, command syntax, HTTP routes, app protocol and safety timeouts are intentionally unchanged.

## HTTP API

### POST /command

- URL: `http://<ESP32-IP>/command`
- Method: `POST`
- Content-Type: `text/plain`
- Body: one complete angle-bracket frame, e.g. `<DRIVE:50>`

Examples:

| Request body | Expected response |
|---|---|
| `<PING>` | `PONG` |
| `<DRIVE:50>` | `PARSED|DRIVE|50|50` |
| `<DRIVE:-50>` | `PARSED|DRIVE|-50|-50` |
| `<DRIVE:50,-30>` | `PARSED|DRIVE|50|-30` |
| `<DRIVE:0>` | `PARSED|DRIVE|0|0` |
| `<STOP>` | `PARSED|STOP` |
| `<ARM_MOVE:UP>` | `PARSED|ARM_MOVE|UP` |
| `<ARM_STOP>` | `PARSED|ARM_STOP` |
| `<BUCKET_MOVE:UP>` | `PARSED|BUCKET_MOVE|UP` |
| `<BUCKET_STOP>` | `PARSED|BUCKET_STOP` |

### GET /status

- URL: `http://<ESP32-IP>/status`
- Returns plain text containing Wi-Fi state, IP address, RSSI and firmware version.

## Drive behavior

- `<DRIVE:50>`: left +50%, right +50%.
- `<DRIVE:-50>`: left -50%, right -50%.
- `<DRIVE:50,-30>`: left +50%, right -30%.
- `<DRIVE:0>` and `<STOP>`: stop both motors immediately.
- Valid motor speed range: -100 to +100%.
- PWM: 20 kHz, 8-bit.
- Drive command timeout: 600 ms.

The MIT app repeats the active drive command while a button is held and sends STOP on release. The firmware timeout is an independent safety fallback.

## Servo behavior

- Arm: GPIO 18.
- Bucket: GPIO 19.
- PWM: 50 Hz.
- Initial pulse range: 500–2400 µs (provisional; verify against each servo).
- Movement step: 1 degree every 20 ms.
- Provisional software angle bounds: 20–160 degrees.
- Servo keepalive timeout: 600 ms.
- Commands: `<ARM_MOVE:UP>`, `<ARM_MOVE:DOWN>`, `<ARM_STOP>`, `<BUCKET_MOVE:UP>`, `<BUCKET_MOVE:DOWN>`, `<BUCKET_STOP>`.

STOP freezes movement and continues holding the current position with PWM. Mechanical limits must be calibrated before installing the linkages.

## BLE identifiers — unchanged

- Device name: MiniSkidster
- Service: `7b2e0001-6d3a-4f8c-9b21-5a7d3c8e1000`
- Device information READ: `7b2e0002-6d3a-4f8c-9b21-5a7d3c8e1000`
- Wi-Fi SSID WRITE: `7b2e0003-6d3a-4f8c-9b21-5a7d3c8e1000`
- Wi-Fi password WRITE: `7b2e0004-6d3a-4f8c-9b21-5a7d3c8e1000`
- Provisioning command RX WRITE: `7b2e0005-6d3a-4f8c-9b21-5a7d3c8e1000`
- Response TX READ/NOTIFY: `7b2e0006-6d3a-4f8c-9b21-5a7d3c8e1000`

## Validation status

The ESP32 DevKit itself has passed the separate hardware-identification and Wi-Fi scan/AP tests. This does **not** yet validate the adapted Mini-Skidster firmware.

See `TEST_REPORTS/1.0.0-dev.19-esp32-devkit-adaptation.md` for the firmware validation checklist.
