# MiniSkidster Firmware — ESP32-C3 branch

This branch is the **ESP32-C3 Super Mini adaptation** of the Mini-Skidster firmware. It is separate from the classic ESP32 DevKit baseline. The HTTP/BLE protocol and vehicle behavior remain compatible with the existing MIT App Inventor app.

> **Hardware validation status:** firmware adaptation is in progress. Do not treat this branch as hardware-validated until the build and staged bench tests below have passed.

## ESP32-C3 build profile

- Board: **ESP32C3 Dev Module** (Arduino IDE 2.x; ESP32 Arduino Core 3.x)
- Target board: ESP32-C3 Super Mini
- Serial Monitor: 115200 baud
- Firmware version: 1.0.0-dev.20-esp32c3

| Function | ESP32-C3 GPIO |
|---|---:|
| DRV8833 AIN1 — left motor | 3 |
| DRV8833 AIN2 — left motor | 4 |
| DRV8833 BIN1 — right motor | 5 |
| DRV8833 BIN2 — right motor | 6 |
| Arm servo signal | 7 |
| Bucket servo signal | 10 |

Motor PWM remains 20 kHz / 8-bit. Servo PWM remains 50 Hz / 14-bit, with the existing provisional 500–2400 µs pulse range and 20–160° software movement bounds. The four motor pins use ESP32 Arduino Core 3.x pin-based LEDC calls.

**Power and wiring:** power the ESP32-C3 through its regulated 5 V input as appropriate for the board. Power the servos from the regulated external servo supply, and power the DRV8833/motors from the motor supply. Join all grounds. Do not power motors or servos from ESP32 GPIO pins. Verify the exact board pin labels against the physical board before wiring.

## ESP32-C3 first test sequence

1. Select **ESP32C3 Dev Module** in Arduino IDE.
2. First compile and upload with the DRV8833 motor supply disconnected and servo power disconnected.
3. Open Serial Monitor at 115200 baud. Confirm the startup banner identifies the ESP32-C3 and all four motor PWM outputs initialize.
4. Connect BLE from the existing MIT app, scan Wi-Fi, and provision the network.
5. Confirm HTTP `<PING>` and `<STATUS>` responses.
6. Test `<DRIVE:50>`, `<DRIVE:-50>`, `<DRIVE:0>` and `<STOP>` with the motor supply still disconnected.
7. Test each servo separately with its linkage unloaded and external regulated power. Confirm safe travel before connecting the mechanical linkage.
8. Only after these checks, connect the DRV8833 and motor supply and test each track at low speed with the vehicle safely raised and restrained.
9. Test press-and-hold drive and servo controls, release STOP commands, heartbeat operation and the 600 ms safety timeouts.

Keep hands clear of tracks, gears, arm and bucket during powered tests. Start with the vehicle raised so the tracks cannot propel it unexpectedly.

---

## Shared command protocol and historical baseline notes

The sections below retain protocol and behavior documentation from the classic ESP32 baseline. For this branch, use the ESP32-C3 GPIO table and build instructions above, not the classic ESP32 pin table or classic board selection in the historical sections below.

---

# MiniSkidster Firmware

Firmware for the MiniSkidster RC skid-steer vehicle, based on the classic ESP32 DevKit (Arduino IDE board selection: ESP32 Dev Module).

## Development environment

- IDE: Arduino IDE 2.x
- Board package: ESP32 Arduino Core 3.x
- Board selection: **ESP32 Dev Module** (classic ESP32)
- Serial Monitor: 115200 baud

## Current development stage

**Stage 2.7 – Press-and-hold vehicle controls (ESP32 DevKit build 1.0.0-dev.19)**

Communication remains unchanged:

1. **BLEManager** handles BLE discovery, Wi-Fi scanning/provisioning commands and BLE notifications.
2. **WiFiManager** handles station connection and asynchronous scanning.
3. **HttpCommandServer** exposes the HTTP API used by the MIT App Inventor Wi-Fi control screen.
4. **CommandProcessor** performs OLIVER-style COMMAND:DATA parsing and dispatches validated vehicle commands.
5. **VehicleControl** coordinates left and right drive channels.
6. **MotorDriver** applies the requested direction and PWM values to the four motor GPIOs.
7. **VehicleControl** applies independent 600 ms keepalive timeouts to drive and servo movement.

BLE is used for discovery and Wi-Fi provisioning. Vehicle commands from the MIT app use HTTP over the local Wi-Fi network.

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

### Serial command timing diagnostics

The HTTP command handler prints a compact timing line directly to the Arduino Serial Monitor for every valid command frame accepted by the HTTP endpoint. This diagnostic is independent of the MIT App Inventor debug-log upload and is not accumulated in its 4096-byte payload.

Example:

```text
[TIMING] 1251000 ms | <DRIVE:50> | +0 ms
[TIMING] 1251200 ms | <HEARTBEAT> | +200 ms
[TIMING] 1251401 ms | <HEARTBEAT> | +201 ms
[TIMING] 1251602 ms | <ARM_MOVE:UP> | +201 ms
```

- The first accepted command after startup or server object initialization reports an interval of 0 ms.
- The timestamp is the ESP32 `millis()` value when the validated HTTP command is handled.
- The interval is the elapsed time since the previous valid HTTP command, regardless of command type.
- Invalid frames and BLE-only provisioning requests are not included.
- Open Serial Monitor at 115200 baud and filter visually for `[TIMING]` to inspect command arrival intervals.

This measures intervals at the ESP32 HTTP handler, not the time at which the app schedules or starts each request. The existing HTTP command processing, response handling, safety timeouts and app debug-log size limit are unchanged.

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

Each side accepts a signed value from −100 to +100. A single value is applied to both sides; two comma-separated values allow independent skid-steer control. During press-and-hold driving, the app repeats the active DRIVE command every 200 ms. If no DRIVE keepalive arrives for 600 ms, firmware stops both motors. `<DRIVE:0>` and `<STOP>` stop immediately.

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
1. Connect the arm servo supply and common ground; send <ARM:90>, <ARM:60>, <ARM:90>.
2. Connect the bucket servo; send <BUCKET:90>, <BUCKET:60>, <BUCKET:90>.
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

The app repeats the relevant MOVE command every **200 ms** while held and sends STOP immediately on release. Firmware changes the target by **1 degree every 20 ms** while the movement command remains active. If no keepalive arrives for **600 ms**, the firmware freezes that servo's target. Arm and bucket movement are independent. Sending the opposite MOVE command reverses direction immediately.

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


## Drive press-and-hold safety — dev.18

The four drive controls use the existing speed values and command frames:

| App button | While held | On release |
|---|---|---|
| FW | `<DRIVE:50>` | `<STOP>` |
| BW | `<DRIVE:-50>` | `<STOP>` |
| LH | `<DRIVE:50,-30>` | `<STOP>` |
| RH | `<DRIVE:-30,50>` | `<STOP>` |

The app repeats the active DRIVE command every **200 ms** while a button is held. On release it sends **`<STOP>`** immediately. Firmware independently stops both motors if no DRIVE command is received for **600 ms**. A new valid DRIVE command refreshes the timeout. `<DRIVE:0>` and `<STOP>` stop both motors immediately.

The servo controls retain their independent ARM/BUCKET movement commands and 600 ms timeout. Drive timeout does not stop or alter either servo; servo timeout does not stop the drive motors.


## Board-specific firmware plan

This main-branch build is the classic ESP32 DevKit version (1.0.0-dev.19). The ESP32-C3 Super Mini and ESP32-S3 variants will be developed separately from this verified common firmware baseline on their own temporary development branches, with board-specific GPIO maps and validation.
