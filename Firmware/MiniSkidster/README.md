# MiniSkidster Firmware

Firmware for the MiniSkidster RC skid-steer vehicle, based on the classic ESP32 DevKit (Arduino IDE board selection: ESP32 Dev Module).

## Development environment

- IDE: Arduino IDE 2.x
- Board package: ESP32 Arduino Core 3.x
- Board selection: **ESP32 Dev Module** (classic ESP32)
- Serial Monitor: 115200 baud

## Current development stage

**Architecture 2.0 – centralized phone and control-lease supervision (firmware 2.0.0-dev.6).**

Communication remains unchanged:

1. **BLEManager** handles BLE discovery, Wi-Fi scanning/provisioning commands and BLE notifications.
2. **WiFiManager** handles station connection and asynchronous scanning.
3. **HttpCommandServer** exposes the HTTP API used by the Android Studio Wi-Fi control application.
4. **CommandProcessor** performs OLIVER-style COMMAND:DATA parsing and dispatches validated vehicle commands.
5. **VehicleControl** coordinates left and right drive channels.
6. **MotorDriver** applies the requested direction and PWM values to the four motor GPIOs.
7. **SafetyManager** centrally supervises the global phone connection and independent DRIVE, ARM and BUCKET control leases. Each timeout is 600 ms; an expired control lease stops only that control, while global phone timeout stops all controls.

BLE is used for discovery and Wi-Fi provisioning. Vehicle commands from the Android app use HTTP over the local Wi-Fi network.

## GPIO mapping – classic ESP32 DevKit

| Function | ESP32 DevKit GPIO |
|---|---:|
| Left motor IN1 | GPIO 25 |
| Left motor IN2 | GPIO 26 |
| Right motor IN1 | GPIO 27 |
| Right motor IN2 | GPIO 14 |
| Arm servo signal | GPIO 18 |
| Bucket servo signal | GPIO 19 |

This firmware build targets the classic ESP32 DevKit. GPIO 6–11 are reserved for the module's SPI flash interface and are not used. The four motor pins are initialized as 20 kHz, 8-bit LEDC PWM outputs at startup. All four outputs start at zero duty. Arm and bucket servo outputs attach lazily when their first commands arrive.

## LED test wiring

For each of GPIO 25, 26, 27 and 14:

- GPIO pin -> 1 kΩ resistor -> LED anode (long leg).
- LED cathode (short leg / flat side) -> ESP32 GND.

Use one resistor per LED. Do not connect an LED directly to a GPIO. Keep the DRV8833 and motors disconnected during this LED-only test. Do not connect the ESP32 GPIOs to a motor supply.

A lit LED indicates that its GPIO is being driven HIGH/PWM. At lower speed percentages the LED may appear dimmer because the output is PWM.

## HTTP API

### POST /keepalive

- URL: `http://<ESP32-IP>/keepalive`
- Method: `POST`
- Content-Type: `text/plain`.
- Body: `DRIVE=0|1,ARM=0|1,BUCKET=0|1`, for example `DRIVE=1,ARM=0,BUCKET=1`.
- Success response: `KEEPALIVE|CONNECTED`.
- The body reports which controls the app currently considers held. The ESP32 renews only leases that are already active and reported as active. A flag cannot start or reactivate a control. A reported inactive control is stopped immediately if its lease is active.

The Android app sends this request periodically while the Wi-Fi control connection is active (target interval: **200 ms**). Each valid request renews the global 600 ms phone-connection timer. It also renews an independent 600 ms control lease only when that control is already active and its corresponding flag is `1`. A flag of `0` stops an active control. A flag of `1` cannot start or reactivate a stopped or expired control. If keepalive is absent for 600 ms, the ESP32 marks the phone disconnected, clears all active leases, stops both drive motors and freezes incremental arm and bucket movement. A later keepalive restores the connection state but does not restart movement; a new operator command is required.

**Important:** Keepalive is a supervision/lease-renewal message, not a movement-start command. The app must send a control command when a button is pressed, then use keepalive to maintain that already-active control while the button remains held. Do not rely on keepalive alone to start movement.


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

### POST /debug-log

- URL: `http://<ESP32-IP>/debug-log`
- Method: `POST`
- Content-Type: `text/plain`
- Body: plain-text diagnostic log; angle brackets and vehicle command syntax are not required.
- Maximum body size: **16,384 bytes (16 KiB)**.

This endpoint is available for transferring an app-generated timing/debug log to the ESP32 Serial Monitor. It is diagnostic-only and is not part of normal vehicle control. It prints the received text between `APP DEBUG LOG BEGIN` and `APP DEBUG LOG END` markers, followed by the received byte count.

The debug-log endpoint is separate from `POST /command`. It does **not** call CommandProcessor and cannot execute vehicle commands. A successful upload returns HTTP 200 with a response in the form `DEBUG_LOG_RECEIVED|<byte-count>`. Missing or empty bodies are rejected; payloads larger than 16 KiB receive HTTP 413.

Example test using curl:

```bash
curl -X POST "http://<ESP32-IP>/debug-log" \
  -H "Content-Type: text/plain" \
  --data-binary "@timing_log.txt"
```

Open the ESP32 Serial Monitor at 115200 baud before sending the request to inspect the uploaded log.

## Drive command interpretation

The command parser splits once at the first colon, matching OLIVER's protocol convention.

- `<DRIVE:50>`: left +50%, right +50%.
- `<DRIVE:-50>`: left −50%, right −50%.
- `<DRIVE:50,-30>`: left +50%, right −30%.
- `<DRIVE:0>`: both sides zero.
- `<STOP>`: both sides zero.

Each side accepts a signed value from −100 to +100. A single value is applied to both sides; two comma-separated values allow independent skid-steer control. Non-zero DRIVE commands are accepted only while the phone connection is active. SafetyManager supervises the independent 600 ms DRIVE lease and the global phone connection timer. The keepalive body reports the app's active-control flags. `<DRIVE:0>` and `<STOP>` stop immediately, including while the phone is disconnected.

## DRV8833 output model

Positive speed applies PWM to IN1 with IN2 LOW; negative speed applies PWM to IN2 with IN1 LOW. Zero speed sets both inputs LOW (coast). PWM duty is scaled from 0–100% to 0–255.

| Requested speed | Direction | IN1 PWM | IN2 PWM |
|---:|---|---:|---:|
| +100% | Forward | 255 | 0 |
| +50% | Forward | 128 | 0 |
| 0% | Coast | 0 | 0 |
| −50% | Reverse | 0 | 128 |
| −100% | Reverse | 0 | 255 |

The LEDC PWM frequency is 20 kHz with 8-bit resolution. These GPIO outputs are now active. Keep the DRV8833 and motors disconnected during the LED test.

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

## Build and LED validation

1. Open `Firmware/MiniSkidster/MiniSkidster.ino` in Arduino IDE.
2. Select **ESP32 Dev Module** in Arduino IDE.
3. Connect four LEDs as described above, with the DRV8833 and motors disconnected.
4. Compile and upload to the classic ESP32 DevKit.
5. Open Serial Monitor at 115200 baud. Confirm all four motor PWM pins report ready.
6. Connect the phone over BLE, scan Wi-Fi and connect as before.
7. Send these HTTP POST bodies to `http://<ESP32-IP>/command`, Content-Type `text/plain`, and check the LEDs:

| Test command | Expected LEDs |
|---|---|
| `<DRIVE:50>` | GPIO 25 and GPIO 27 |
| `<DRIVE:-50>` | GPIO 26 and GPIO 14 |
| `<DRIVE:50,-30>` | GPIO 25 and GPIO 14 |
| `<DRIVE:-30,50>` | GPIO 26 and GPIO 27 |
| `<DRIVE:0>` | All off |
| `<STOP>` | All off |
| `<DRIVE:101>` | Rejected; output state unchanged |

The LEDs on PWM pins may appear dimmer at lower duty values. Servo commands now drive GPIO 18 (arm) and GPIO 19 (bucket).

## Servo GPIO control - dev.17

- Arm servo (FS9225M) signal: GPIO 18.
- Bucket servo (SG90) signal: GPIO 19.
- PWM frequency: 50 Hz.
- Pulse range: 500-2400 microseconds, as a starting pulse range. Pulse width is converted to 14-bit LEDC duty at 50 Hz.
- Commands: ARM and BUCKET, each accepting 0-180 degrees.
- Servo PWM uses the ESP32 Arduino Core 3.x LEDC API; no additional servo library is required. The four motor PWM outputs and two servo outputs use six LEDC channels in total.
- Servo PWM attaches only on the first corresponding command, avoiding automatic movement at startup.

Connect servo signal to its assigned GPIO. Power the servo from a regulated external supply, not from an ESP32 GPIO or 3.3 V pin. Connect the servo supply ground to ESP32 GND. Initially test one servo at a time with the horn/linkage removed and the drive motors disconnected. Establish safe mechanical travel before reconnecting linkages; 0-180 degrees is only the initial software range and may exceed safe travel for the mechanism.

Test sequence after compiling and uploading with servos disconnected:
1. Connect the arm servo supply and common ground; send `<ARM:90>`, `<ARM:60>`, `<ARM:90>`.
2. Connect the bucket servo; send `<BUCKET:90>`, `<BUCKET:60>`, `<BUCKET:90>`.
3. Confirm existing DRIVE and STOP LED tests still behave as in dev.16.

## Servo press-and-hold control — dev.18

The arm and bucket have independent press-and-hold commands over the existing HTTP `/command` endpoint:

| User action | Command frame |
|---|---|
| Hold ARM UP | `<ARM_MOVE:UP>` |
| Hold ARM DOWN | `<ARM_MOVE:DOWN>` |
| Release either ARM button | `<ARM_STOP>` |
| Hold BUCKET UP | `<BUCKET_MOVE:UP>` |
| Hold BUCKET DOWN | `<BUCKET_MOVE:DOWN>` |
| Release either BUCKET button | `<BUCKET_STOP>` |

The Android app sends the appropriate MOVE command once when the control is pressed and sends the matching STOP command immediately on release. While the button remains held, periodic keepalive requests report the corresponding flag as `1` (for example, `ARM=1`). The app must not repeatedly send MOVE commands as a substitute for keepalive. Firmware changes the target by **1 degree every 20 ms** while the movement command remains active. SafetyManager supervises the independent 600 ms ARM and BUCKET leases, as well as the global phone connection timeout. Arm and bucket movement are independent. Sending the opposite MOVE command reverses direction immediately.

STOP freezes target movement; it does not cut servo power or PWM. The servo continues receiving its 50 Hz position-hold signal. The first movement command attaches PWM and establishes a software starting target of 90 degrees.

Initial software angle bounds are **20–160 degrees**. These are provisional, not calibrated mechanical limits. The existing pulse range (500–2400 µs) is also provisional and must be physically verified. Test one servo at a time with the horn/linkage removed, drive motors disconnected, suitable regulated external servo power and common ground. Verify safe mechanical travel before loading the linkage.

Direct angle commands `<ARM:angle>` and `<BUCKET:angle>` remain available for controlled diagnostics/calibration; they cancel incremental movement for the addressed servo.

### dev.18 validation

1. Compile and upload with servos and drive motors disconnected.
2. Confirm BLE provisioning, Wi-Fi connection, HTTP PING and STATUS still work.
3. Test ARM UP/DOWN and release; repeat for BUCKET.
4. Verify independent operation and direction reversal.
5. Stop sending keepalives and verify the 600 ms timeout.
6. Verify 20–160 degree software bounds.
7. Re-run the existing drive GPIO LED tests.

Implementation and test report: `TEST_REPORTS/1.0.0-dev.18-press-hold-servo-control.md`. Hardware validation is pending.

## Analog joystick drive control — app interface decision

The Android app replaces the four separate FW/BW/LH/RH drive buttons with one **spring-return analog virtual joystick**. This is an application-interface decision; it does not require a firmware protocol or GPIO change.

The joystick reports two normalized axes:
- `Y`: forward/backward demand (positive forward, negative reverse).
- `X`: steering demand (positive/negative direction as defined consistently by the app).

The app mixes the axes into independent left and right motor requests using differential/skid-steer mixing:
- `left = Y + X`
- `right = Y - X`

The app scales or normalizes the pair as necessary so neither side exceeds the configured speed limit or the firmware's accepted range of −100 to +100. The precise joystick sign convention and steering orientation must be verified during the first physical test.

When the joystick moves away from centre, the app sends a complete `<DRIVE:left,right>` command through `POST /command`. It sends a new DRIVE command only when the requested output changes meaningfully; it must not continuously resend DRIVE as a substitute for keepalive. While the joystick remains displaced, periodic keepalive requests report `DRIVE=1` and renew the already-active DRIVE lease.

When the joystick returns to centre or is released, the app immediately requests `<STOP>`; subsequent keepalive requests report `DRIVE=0`. The virtual stick must spring back to centre on release. Firmware independently stops both motors if the DRIVE lease is not renewed within **600 ms**, or if the global phone connection times out. `<DRIVE:0>` and `<STOP>` stop both motors immediately.

The separate ARM and BUCKET press-and-hold controls remain unchanged: MOVE is sent once on press, keepalive renews the active lease, and the matching STOP is sent on release. Drive timeout does not stop or alter either servo; servo timeout does not stop the drive motors.

The Android app's HTTP request scheduler must prevent overlapping requests and avoid accumulating stale movement commands. Safety STOP must not be hidden behind obsolete drive requests.

## Board-specific firmware plan

This main-branch build is the classic ESP32 DevKit version (1.0.0-dev.19). The ESP32-C3 Super Mini and ESP32-S3 variants will be developed separately from this verified common firmware baseline on their own temporary development branches, with board-specific GPIO maps and validation.
