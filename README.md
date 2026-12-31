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
- Native Android application developed in Android Studio using Kotlin and Jetpack Compose

## Mobile application architecture

The Mini-Skidster controller is a **native Android application for use on an Android phone**. Its interface is implemented in Kotlin with Jetpack Compose. The app does not use a WebView, and it does not load or depend on the HTML preview.

The HTML file at `shared/index (1).html` is a separate, standalone design preview. Open it in a desktop browser such as Chrome when experimenting with the visual layout. It is a design reference only: it is not part of the Android runtime, does not communicate with the ESP32, and cannot control the vehicle.

Changes to the HTML preview are independent of the Android app and must not affect its functionality. Once a visual design is agreed, it will be recreated in the native Compose interface. Android UI implementation and vehicle communication remain separate concerns.

## Vehicle controls
- One spring-return analog virtual joystick for skid-steer driving.
  - Forward/backward controls vehicle speed.
  - Left/right controls differential steering.
  - Diagonal positions combine drive and steering.
  - Releasing the joystick returns it to centre and requests STOP.
- Separate press-and-hold ARM and BUCKET controls.
- A speed-limit control caps the requested drive output.

## Communication and safety
- BLE is used for discovery and Wi-Fi provisioning.
- HTTP over Wi-Fi is used for vehicle commands and keepalive supervision.
- The Android app must follow the HTTP API and safety leases documented in `Firmware/MiniSkidster/README.md`.

## Development status
Firmware architecture 2.0 is under development for the classic ESP32 DevKit. The Android application is being developed as a native Kotlin/Jetpack Compose phone app. The standalone HTML page is retained only for visual design preview. MIT App Inventor is a legacy reference.
