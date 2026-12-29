# MINI SKIDSTER

## Project description
ESP32-controlled mini skid-steer vehicle with an articulated arm and bucket.

## Hardware
- Classic ESP32 DevKit (ESP32 Dev Module)
- DRV8833 motor driver
- Two N20 300 rpm DC drive motors
- Arm and bucket servos
- Rechargeable 2S battery system with regulated supplies

## Software
- Arduino IDE 2.x and ESP32 Arduino Core 3.x
- Firmware architecture 2.0
- Android Studio application (Kotlin with the supplied controller interface as the initial UI baseline)

## Vehicle controls
- One spring-return analog virtual joystick for skid-steer driving
  - Forward/backward controls vehicle speed.
  - Left/right controls differential steering.
  - Diagonal positions combine drive and steering.
  - Releasing the joystick returns it to centre and sends STOP.
- Separate press-and-hold ARM and BUCKET controls.
- A speed-limit control caps the requested drive output.

## Communication and safety
- BLE is used for discovery and Wi-Fi provisioning.
- HTTP over Wi-Fi is used for vehicle commands and keepalive supervision.
- The Android app follows the HTTP API and safety leases documented in `Firmware/MiniSkidster/README.md`.

## Development status
Firmware architecture 2.0 is under development for the classic ESP32 DevKit. The Android Studio application is the selected mobile-app direction; MIT App Inventor is no longer the active app-development platform.
