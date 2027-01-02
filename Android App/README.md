# Mini-Skidster Android App

<escape>## LAST FULLY WORKING VERSION — CONTROL BASELINE</escape>

This Android application is part of the last fully working Mini-Skidster control baseline recorded on the `main` branch.

The following vehicle functions are included in this baseline:

| Function | Baseline status |
|---|---|
| DRIVE — track control | Working |
| ARM SERVO — arm movement | Working |
| BUCKET SERVO — bucket movement | Working |

The app communicates with the ESP32-C3 firmware using BLE for discovery and Wi-Fi provisioning, then HTTP over Wi-Fi for vehicle control and keepalive.

**Important:** this is a record of the working functional baseline for the current project configuration. It does not by itself certify that every hardware safety issue has been resolved. Refer to the repository's main README for the separately documented startup motor-activation warning.

The matching firmware and current mechanical servo calibration are documented in [Firmware README](../Firmware/MiniSkidster/README.md). The servo angle values are specific to the current mechanical setup and must be recalibrated if the mechanism changes.
