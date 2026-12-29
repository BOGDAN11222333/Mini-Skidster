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
- Android application developed in Android Studio using Kotlin and an HTML/CSS/JavaScript interface rendered in an Android WebView.

## Mobile application UI decision
The mobile controller will use **HTML inside the Android project**, displayed by a native Android WebView. HTML, CSS and JavaScript define the screen layout and visual controls; Kotlin provides the Android integration and native communication services.

This separation allows the interface layout and styling to be adjusted and previewed in Chrome without rewriting or disturbing the Android communication and vehicle-control functionality. The browser preview is for UI review; Android-specific bridge functions are supplied by the app and are not available as real hardware functions in an ordinary desktop browser.

Jetpack Compose was evaluated as a visual translation but was not selected for the controller UI. The original HTML design in `shared/index (1).html` is the visual reference. The active implementation will be maintained inside `MobileApp/Android_Studio`.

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
Firmware architecture 2.0 is under development for the classic ESP32 DevKit. Android Studio with an HTML/WebView interface is the selected mobile-app direction. MIT App Inventor is retained as a legacy reference only.
