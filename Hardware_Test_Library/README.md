# Mini-Skidster Hardware Test Library

A permanent collection of independent diagnostic sketches and repeatable procedures for checking ESP32 boards before installation and after physical modifications.

## Supported boards

- ESP32-C3 Super Mini
- Classic ESP32 DevKit (ESP32-D0WD-V3)
- Additional ESP32 variants may be added after their pinouts and APIs are verified.

## Rules

1. Run radio tests with the board powered from a known-good USB supply and with motors/servos disconnected.
2. Keep the antenna area clear of metal, wires, screw terminals, batteries and other components during Wi-Fi/BLE baseline tests.
3. Record the exact board, chip, Arduino-ESP32 core version, power source and physical modifications.
4. Test Wi-Fi and BLE independently before testing coexistence.
5. Never treat a successful scan as proof of stable connection; run repeated connect/disconnect and advertising/re-discovery tests.
6. Do not copy test GPIO assignments into vehicle firmware without checking the exact board pinout.
7. Do not store Wi-Fi passwords, private network credentials or other secrets in test reports or Git.

## Test order

| ID | Sketch / procedure | Purpose |
|---|---|---|
| HW-01 | `01_Chip_Diagnostics` | Identify chip, revision, CPU, flash, PSRAM, heap and reset reason |
| HW-02 | `02_WiFi_Test` | Scan nearby networks and report SSID, RSSI, channel and encryption |
| HW-03 | `03_BLE_Advertising_Test` | Advertise a test BLE service and verify phone discovery, connection and re-advertising |
| HW-04 | Wi-Fi + BLE coexistence | To be added after independent radio tests pass |
| HW-05 | GPIO / PWM | To be added after board-specific pin mapping is recorded |
| HW-06 | I2C | To be added when I2C hardware is selected |
| HW-07 | Power / stability | Repeated operation, uptime, heap and reset monitoring |

## How to run

Open the required `.ino` sketch in Arduino IDE. Select the exact board, port and upload settings. Open Serial Monitor at **115200 baud** unless the sketch says otherwise.

Run one test at a time. Save the complete serial output in `TEST_REPORTS` using the report template.

## Current C3 investigation

The ESP32-C3 Super Mini previously showed Wi-Fi visibility problems after screw-terminal soldering. Wi-Fi recovered after one terminal was removed. The purpose of this test library is to compare the same board before and after physical changes, using repeatable tests.

For this investigation, perform the Wi-Fi and BLE tests:
- With no external wiring connected.
- With the board in its normal installed configuration.
- With the antenna area clear and then with the physical modification present, if safe to compare.

Do not intentionally short pins or connect loads during radio tests.

## Results

A test is marked **PASS** only when its stated checks are completed and the serial output is saved. Record failures as observations; do not silently change the expected result.
