# MiniSkidster Firmware

Firmware for the MiniSkidster RC skid-steer vehicle, based on the ESP32-C3 Super Mini.

## Development environment

- IDE: Arduino IDE 2.x
- Board package: ESP32 Arduino Core 3.x
- Board selection: **ESP32C3 Dev Module** (verify the selected board matches the installed ESP32-C3 Super Mini)
- Serial Monitor: 115200 baud

## Current development stage

**Stage 2.3 – Software-only dual motor control (development build 1.0.0-dev.15)**

Communication remains unchanged:

1. **BLEManager** handles BLE discovery, Wi-Fi scanning/provisioning commands and BLE notifications.
2. **WiFiManager** handles station connection and asynchronous scanning.
3. **HttpCommandServer** exposes the HTTP API used by the MIT App Inventor Wi-Fi control screen.
4. **CommandProcessor** performs OLIVER-style COMMAND:DATA parsing and dispatches validated vehicle commands.
5. **VehicleControl** coordinates left and right drive channels.
6. **MotorDriver** calculates the requested DRV8833 channel direction and PWM values.

BLE is used for discovery and Wi-Fi provisioning. Vehicle commands from the MIT app use HTTP over the local Wi-Fi network.

## HTTP API

### POST /command

- URL: `http://<ESP32-IP>/command`
- Method: `POST`
- Content-Type: `text/plain`
- Body: one complete angle-bracket frame, for example `<DRIVE:50>`

The endpoint validates the complete frame, removes the outer angle brackets, and passes the payload to CommandProcessor. Malformed frames are rejected. Wi-Fi provisioning commands are not accepted over HTTP.

Examples:

| Request body | Response |
|---|---|
| `<PING>` | `PONG` |
| `<DRIVE:50>` | `PARSED|DRIVE|50|50` |
| `<DRIVE:-50>` | `PARSED|DRIVE|-50|-50` |
| `<DRIVE:50,-30>` | `PARSED|DRIVE|50|-30` |
| `<DRIVE:0>` | `PARSED|DRIVE|0|0` |
| `<ARM:90>` | `PARSED|ARM|90` |
| `<BUCKET:120>` | `PARSED|BUCKET|120` |
| `<STOP>` | `PARSED|STOP` |

### GET /status

- URL: `http://<ESP32-IP>/status`
- Method: `GET`
- Returns plain text containing Wi-Fi state, IP address, RSSI and firmware version.

## Drive command interpretation

The command parser splits once at the first colon, matching OLIVER's protocol convention.

- `<DRIVE:50>`: left +50%, right +50%.
- `<DRIVE:-50>`: left −50%, right −50%.
- `<DRIVE:50,-30>`: left +50%, right −30%.
- `<DRIVE:0>`: both sides zero.
- `<STOP>`: both sides zero.

Each side accepts a signed value from −100 to +100. A single value is applied to both sides; two comma-separated values allow independent skid-steer control.

## DRV8833 software output model

The current MotorDriver calculates the requested state for one DRV8833 channel:

| Requested speed | Direction state | IN1 PWM | IN2 PWM |
|---:|---|---:|---:|
| +100% | Forward | 255 | 0 |
| +50% | Forward | 128 | 0 |
| 0% | Coast | 0 | 0 |
| −50% | Reverse | 0 | 128 |
| −100% | Reverse | 0 | 255 |

PWM duty is scaled from 0–100% to 0–255. Positive speed applies PWM to IN1 with IN2 LOW; negative speed applies PWM to IN2 with IN1 LOW. Zero speed sets both inputs LOW (coast).

**Important: this is not yet physical motor control.** The MotorDriver and VehicleControl currently calculate and store software output states and print them to Serial. They do not call pinMode, ledcAttach, ledcWrite, or digitalWrite. No motor GPIO or PWM is initialized, and no motor can move as a result of these commands. Servo commands remain validation-only. STOP currently updates the software state to coast; it is not yet a physical emergency stop.

## BLE Wi-Fi provisioning

1. The app sends `<SCAN_WIFI>` to the BLE command RX characteristic.
2. The ESP32 starts an asynchronous 2.4 GHz Wi-Fi scan.
3. The ESP32 sends `WIFI_LIST_START`, one `WIFI:ssid,rssi` per network, then `WIFI_LIST_END` using the existing `@B...@E` notification framing.
4. Select the SSID and enter the password.
5. The app sends `<WIFI_CONNECT:ssid,password>` through BLE.
6. Once connected, the HTTP server starts and the app can use the IP address for Wi-Fi control.

A fresh BLE `SCAN_WIFI` request cancels any current connection or pending retry, disconnects the station without erasing saved credentials, and starts a fresh asynchronous scan.

## BLE identifiers

- Device name: MiniSkidster
- Service: `7b2e0001-6d3a-4f8c-9b21-5a7d3c8e1000`
- Device information READ: `7b2e0002-6d3a-4f8c-9b21-5a7d3c8e1000`
- Wi-Fi SSID WRITE: `7b2e0003-6d3a-4f8c-9b21-5a7d3c8e1000`
- Wi-Fi password WRITE: `7b2e0004-6d3a-4f8c-9b21-5a7d3c8e1000`
- Provisioning command RX WRITE: `7b2e0005-6d3a-4f8c-9b21-5a7d3c8e1000`
- Response TX READ/NOTIFY: `7b2e0006-6d3a-4f8c-9b21-5a7d3c8e1000`

## Build and software validation

1. Open `Firmware/MiniSkidster/MiniSkidster.ino` in Arduino IDE.
2. Select the ESP32-C3 board configuration appropriate for the Super Mini.
3. Compile and upload to the ESP32-C3 Super Mini.
4. Open Serial Monitor at 115200 baud.
5. Connect the phone over BLE and verify Wi-Fi scan and connection still work.
6. After Wi-Fi connects, verify the HTTP server starts and note the IP address.
7. Test `GET http://<ESP32-IP>/status`.
8. Send the following POST bodies to `http://<ESP32-IP>/command`, Content-Type `text/plain`:
   - `<PING>`
   - `<DRIVE:50>`
   - `<DRIVE:-50>`
   - `<DRIVE:50,-30>`
   - `<DRIVE:0>`
   - `<STOP>`
   - `<DRIVE:101>` (must be rejected)
9. Confirm the HTTP response and matching `[VEHICLE]` software-state log in Serial Monitor.

Do not connect motor power or expect physical movement in this stage. GPIO/PWM activation will be a separate stage after the wiring is ready and the software mapping has been reviewed.
