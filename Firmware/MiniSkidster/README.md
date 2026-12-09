# MiniSkidster Firmware

Firmware for the MiniSkidster RC skid-steer vehicle, based on the ESP32-C3 Super Mini.

## Development environment

- IDE: Arduino IDE 2.x
- Board package: ESP32 Arduino Core 3.x
- Board selection: **ESP32C3 Dev Module** (verify the selected board matches the installed ESP32-C3 Super Mini)
- Serial Monitor: 115200 baud

## Current development stage

**Stage 2.2 – Wi-Fi HTTP command transport (development build 1.0.0-dev.14)**

The communication architecture follows the proven OLIVER separation:

1. **BLEManager** handles BLE discovery, Wi-Fi scanning/provisioning commands and BLE notifications.
2. **WiFiManager** handles station connection, asynchronous scanning and reconnection.
3. **HttpCommandServer** exposes the HTTP API used by the MIT App Inventor Wi-Fi control screen.
4. **CommandProcessor** is shared by the communication layers and performs the existing OLIVER-style COMMAND:DATA parsing and validation.
5. Vehicle modules will receive validated command/data pairs when motor and servo control is implemented.

BLE is used to discover the device and provision Wi-Fi. Vehicle commands from the MIT app's Wi-Fi control screen use HTTP over the local Wi-Fi network.

## HTTP API (vehicle-control transport)

The endpoint and frame format match the existing MIT App Inventor project. No app-side URL or command-format change is intended.

### POST /command

- URL: `http://<ESP32-IP>/command`
- Method: `POST`
- Content-Type: `text/plain`
- Body: one complete angle-bracket frame, for example `<DRIVE:50>`

The endpoint validates the complete frame, removes the outer angle brackets, and passes the payload to the shared CommandProcessor. Malformed frames are rejected. Wi-Fi provisioning commands are not accepted over HTTP.

Examples:

| Request body | Current response |
|---|---|
| `<PING>` | `PONG` |
| `<DRIVE:50>` | `PARSED|DRIVE|50|50` |
| `<DRIVE:50,-50>` | `PARSED|DRIVE|50|-50` |
| `<ARM:90>` | `PARSED|ARM|90` |
| `<BUCKET:120>` | `PARSED|BUCKET|120` |
| `<STOP>` | `PARSED|STOP` |
| `<STATUS>` | `PARSED|STATUS` |

A command validation error is returned as HTTP 400. A valid parsed command is returned as HTTP 200. This is a text response; the current MIT app project does not define a Web1.GotText handler in the inspected Wi-Fi control screen.

### GET /status

- URL: `http://<ESP32-IP>/status`
- Method: `GET`
- Returns plain text containing Wi-Fi state, IP address, RSSI and firmware version.

The server starts only after Wi-Fi connects and stops when the station disconnects. A new BLE `SCAN_WIFI` request now cancels any current connection or pending retry, disconnects the station without erasing saved credentials, and starts a fresh asynchronous scan. The app receives `WIFI_DISCONNECTED` followed by the normal `WIFI_LIST_START`, network entries, and `WIFI_LIST_END` messages.

## BLE Wi-Fi provisioning

1. The app sends `<SCAN_WIFI>` to the BLE command RX characteristic.
2. The ESP32 starts an asynchronous 2.4 GHz Wi-Fi scan.
3. When the scan completes, the ESP32 sends `@B<WIFI_LIST_START>@E`, one `@B<WIFI:SSID,RSSI>@E` message per network, then `@B<WIFI_LIST_END>@E`.
4. Select the desired SSID in the app and enter the password.
5. The app sends `<WIFI_CONNECT:ssid,password>` through the BLE command RX characteristic.
6. The ESP32 reports connection progress and result using the existing app response messages.
7. Once connected, the HTTP server starts and the app can use the IP address for Wi-Fi control.

The combined credential command uses the first comma as the SSID/password separator. Passwords may contain additional commas. An SSID containing a comma is not supported by this command format.

## Vehicle command protocol

All application commands use complete `<COMMAND:DATA>` frames. The CommandProcessor separates the command name and data at the first colon.

| Command frame | Meaning | Validation |
|---|---|---|
| `<PING>` | Connection test | Returns PONG |
| `<ECHO:text>` | Echo test | Returns the supplied text |
| `<DRIVE:50>` | Both sides forward at 50% | −100 to +100 |
| `<DRIVE:-50>` | Both sides reverse at 50% | −100 to +100 |
| `<DRIVE:50,-50>` | Left +50%, right −50% | Each −100 to +100 |
| `<ARM:90>` | Arm target angle | 0–180 degrees |
| `<BUCKET:120>` | Bucket target angle | 0–180 degrees |
| `<STOP>` | Stop request | No data |
| `<STATUS>` | Status request | No data |

DRIVE accepts either one signed speed (applied equally to both sides) or two comma-separated signed speeds for differential steering. This keeps the familiar OLIVER single-speed command usable while allowing MiniSkidster to control its left and right tracks independently.

**Safety at this stage:** Drive, arm, bucket, stop, and status commands currently return a PARSED acknowledgement only. No motor or servo hardware is initialized or activated. STOP is only recognized and acknowledged; it is not yet a physical emergency stop. Servo limits are provisional protocol limits, and safe mechanical calibration will be established before hardware control is implemented.

Malformed commands return a validation error, and unsupported commands return `ERROR|UNKNOWN_COMMAND`.

## BLE identifiers

- Device name: MiniSkidster
- Service: `7b2e0001-6d3a-4f8c-9b21-5a7d3c8e1000`
- Device information READ: `7b2e0002-6d3a-4f8c-9b21-5a7d3c8e1000`
- Wi-Fi SSID WRITE (legacy characteristic): `7b2e0003-6d3a-4f8c-9b21-5a7d3c8e1000`
- Wi-Fi password WRITE (legacy characteristic): `7b2e0004-6d3a-4f8c-9b21-5a7d3c8e1000`
- Provisioning command RX WRITE: `7b2e0005-6d3a-4f8c-9b21-5a7d3c8e1000`
- Response TX READ/NOTIFY: `7b2e0006-6d3a-4f8c-9b21-5a7d3c8e1000`

## Build and test

1. Open `Firmware/MiniSkidster/MiniSkidster.ino` in Arduino IDE.
2. Select the ESP32-C3 board configuration appropriate for the Super Mini.
3. Compile and upload to the ESP32-C3 Super Mini.
4. Open Serial Monitor at 115200 baud and connect the phone over BLE.
5. Test Wi-Fi scan and connection from the app; confirm the existing app receives its expected response messages.
6. After Wi-Fi connects, confirm the serial monitor reports the HTTP server started and note the IP address.
7. Test `GET http://<ESP32-IP>/status`.
8. Test `POST http://<ESP32-IP>/command` with Content-Type `text/plain` and body `<PING>`, then `<DRIVE:50>`, `<DRIVE:50,-50>`, `<ARM:90>`, `<BUCKET:120>`, and `<STOP>`.
9. Confirm responses in the HTTP client and matching request/response messages in Serial Monitor.

The firmware implementation is not considered verified until it has been compiled, uploaded, and tested on the ESP32-C3 Super Mini. Vehicle commands in this development stage validate and acknowledge requests only; they do not activate hardware.
