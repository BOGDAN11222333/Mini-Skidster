# Wi-Fi Connection Diagnostics — Diagnostic Branch

**Branch:** `diagnostic/wifi-connection-events`  
**Base:** `feature/dev-18-servo-press-hold`  
**Status:** Instrumentation added; compile and hardware testing pending.

## Purpose

Investigate repeated `CONNECT_TIMEOUT` failures after successful Wi-Fi scans, without changing the stable `main` branch or the dev.18 feature branch.

## Changes

- Registered ESP32 Wi-Fi event logging during `WiFiManager::begin()`.
- Logs station start, association, IP acquisition, station disconnect reason code, and IP loss.
- Logs the return status from `WiFi.begin()`.
- Logs `WiFi.status()` once per second while connecting, with a readable status name and numeric value.
- Added a diagnostic station-interface restart before every initial connection and retry:
  - Delete retained scan results.
  - Disconnect the station without erasing saved credentials.
  - Switch Wi-Fi off, wait 200 ms, restore station mode, and wait 200 ms.
  - Disable automatic reconnect and log the station-mode restart result/status.
  - Call `WiFi.begin()` after the restart.
- Added a station-stop event log.
- Kept the existing scan handling, app protocol messages, retry count, connection timeout, and retry interval unchanged.

## Test procedure

1. Compile and upload this branch to the ESP32-C3.
2. Open Serial Monitor at the configured firmware baud rate.
3. Connect the phone over BLE and scan for Wi-Fi networks.
4. Select the same network that previously timed out and submit its credentials.
5. Capture the complete serial output from the first connection attempt through the final result.
6. Repeat once with the 2.4 GHz phone hotspot if the first network fails.

## Evidence to capture

- `[WIFI] WiFi.begin() returned:`
- `[WIFI] Connection status:`
- `[WIFI][EVENT] STA_CONNECTED`
- `[WIFI][EVENT] GOT_IP`
- `[WIFI][EVENT] STA_DISCONNECTED. Reason code:`

## Important

This is diagnostic instrumentation, not a confirmed Wi-Fi fix. Do not merge this branch into `main` or the dev.18 branch until it has been compiled and the connection logs have been reviewed.
