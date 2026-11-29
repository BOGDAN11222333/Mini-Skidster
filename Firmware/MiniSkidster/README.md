# MiniSkidster Firmware

Firmware for the MiniSkidster RC skid-steer vehicle, based on the ESP32-C3 Super Mini.

## Development environment

- IDE: Arduino IDE 2.x
- Board package: ESP32 Arduino Core 3.x
- Board selection: **ESP32C3 Dev Module** (verify the selected board matches the installed ESP32-C3 Super Mini)
- Serial Monitor: 115200 baud

## Current development stage

**Stage 2.1 – OLIVER-compatible command protocol (development build 1.0.0-dev.12)**

The communication structure follows the proven OLIVER RC CAR separation:

1. **BLEManager** transports BLE data and sends responses. It does not parse vehicle command syntax.
2. **Protocol** reassembles incoming BLE chunks into complete angle-bracket frames, removes the outer brackets, and passes the payload onward.
3. **CommandProcessor** splits the payload at the first colon into COMMAND and DATA, following OLIVER's COMMAND:DATA convention.
4. **Vehicle modules** will receive validated command/data pairs when motor and servo control is implemented.

The phone-to-ESP command frame is <COMMAND:DATA>. The ESP-to-phone notification envelope remains @B...@E, split into 20-character BLE notifications. These are separate framing layers and must not be mixed.

## Wi-Fi provisioning

1. The app sends <SCAN_WIFI> to the BLE command RX characteristic.
2. The ESP32 starts an asynchronous 2.4 GHz Wi-Fi scan.
3. When the scan completes, the ESP32 sends @B<WIFI_LIST_START>@E, one @B<WIFI:SSID,RSSI>@E message per network, then @B<WIFI_LIST_END>@E.
4. Select the desired SSID in the app and enter the password.
5. The app sends <WIFI_CONNECT:ssid,password> through the same BLE command RX characteristic.
6. The ESP32 reports connection progress and result using the existing app response messages.

The combined credential command uses the first comma as the SSID/password separator. Passwords may contain additional commas. An SSID containing a comma is not supported by this command format.

## Vehicle command protocol

All commands are sent inside angle brackets. The command processor separates the command name and data at the first colon.

| Command frame | Meaning | Validation |
|---|---|---|
| <PING> | Connection test | Returns PONG |
| <ECHO:text> | Echo test | Returns the supplied text |
| <DRIVE:50> | Both sides forward at 50% | −100 to +100 |
| <DRIVE:-50> | Both sides reverse at 50% | −100 to +100 |
| <DRIVE:50,-50> | Left +50%, right −50% | Each −100 to +100 |
| <ARM:90> | Arm target angle | 0–180 degrees |
| <BUCKET:120> | Bucket target angle | 0–180 degrees |
| <STOP> | Stop request | No data |
| <STATUS> | Status request | No data |
| <SCAN_WIFI> | Start Wi-Fi scan | No data |
| <WIFI_CONNECT:ssid,password> | Connect to Wi-Fi | SSID/password validation |

DRIVE accepts either one signed speed (applied equally to both sides) or two comma-separated signed speeds for differential steering. This keeps the familiar OLIVER single-speed command usable while allowing MiniSkidster to control its left and right tracks independently.

Drive, arm, bucket, stop, and status commands currently return a PARSED acknowledgement only. No motor or servo hardware is initialized or activated in this stage. STOP is only recognized and acknowledged; it is not yet a physical emergency stop. Servo limits are provisional protocol limits, and safe mechanical calibration will be established before hardware control is implemented.

Malformed commands return a validation error, and unsupported commands return ERROR|UNKNOWN_COMMAND.

## BLE identifiers

- Device name: MiniSkidster
- Service: 7b2e0001-6d3a-4f8c-9b21-5a7d3c8e1000
- Device information READ: 7b2e0002-6d3a-4f8c-9b21-5a7d3c8e1000
- Wi-Fi SSID WRITE (legacy characteristic): 7b2e0003-6d3a-4f8c-9b21-5a7d3c8e1000
- Wi-Fi password WRITE (legacy characteristic): 7b2e0004-6d3a-4f8c-9b21-5a7d3c8e1000
- Command RX WRITE: 7b2e0005-6d3a-4f8c-9b21-5a7d3c8e1000
- Response TX READ/NOTIFY: 7b2e0006-6d3a-4f8c-9b21-5a7d3c8e1000

## Build and test

1. Open MiniSkidster.ino in Arduino IDE.
2. Select the ESP32-C3 board configuration appropriate for the Super Mini.
3. Compile and upload to the ESP32-C3 Super Mini.
4. Open Serial Monitor at 115200 baud and connect the phone over BLE.
5. Test Wi-Fi scan and connection from the app; confirm the existing app receives its expected response messages.
6. Test command parsing using complete frames: <PING>, <DRIVE:50>, <DRIVE:50,-50>, <ARM:90>, <BUCKET:120>, <STOP>, and <STATUS>.

The firmware implementation is not considered verified until it has been compiled, uploaded, and tested on the ESP32-C3 Super Mini. Vehicle commands in this development stage validate and acknowledge requests only; they do not activate hardware.
