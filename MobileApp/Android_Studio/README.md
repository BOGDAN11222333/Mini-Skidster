# Mini-Skidster — Native Android application

## Project decision

The active Mini-Skidster controller is a **native Android application for an Android phone**, developed in Android Studio with Kotlin and Jetpack Compose.

**There is no WebView in the application.** The Android app does not load, bundle, or depend on the HTML preview. Its screens and interactions are implemented natively in Compose; Android-specific functionality and vehicle communication are implemented in Kotlin.

The standalone HTML file at the repository path `shared/index (1).html` is used separately in a desktop browser (for example, Chrome) when reviewing or experimenting with the visual design. It is a visual reference only:
- It is not part of the Android app runtime.
- It is not loaded by the app and is not an Android asset.
- It has no BLE, Wi-Fi, HTTP, or vehicle-control connection.
- Editing its HTML, CSS, or JavaScript must not change Android app functionality.

When a visual design is approved, it will be implemented separately in the native Compose UI. The HTML preview and the Android app are intentionally independent. Do not introduce a WebView or treat the HTML as the app's UI source.

The application targets the classic ESP32 DevKit firmware on branch `Miniskidster-v2.0`. Firmware documentation is the source of truth for all communication details. Firmware changes are out of scope unless separately discussed and explicitly approved.

## UI design reference

The supplied HTML preview is useful for exploring visual arrangements and control appearance on a desktop browser. It includes:
- A top connection area for Bluetooth, general vehicle information, and Wi-Fi.
- A left control area with the spring-return analog drive joystick, horn/bucket-float UI, auxiliary pressure control, and speed limit.
- A centre area with power/status display, speed readout, and OPERATE control.
- A right control area with auxiliary rockers, emergency STOP, attachment controls, speed mode, and RPM.

This HTML layout is a design reference, not a specification that every desktop element must appear unchanged on the phone. The native phone UI should be designed and implemented for the phone form factor.

The drive concept uses one two-axis joystick rather than separate forward, backward, left, and right buttons. Forward/backward controls drive demand; left/right controls differential steering; diagonal movement combines both axes. The stick returns to centre on release and requests STOP.

The HTML reference contains illustrative control names and example bridge calls. They are **not automatically valid firmware commands**. In particular, controls such as auxiliary functions, power, operate, speed modes, and attachment actions must remain visual or safely mocked until their behaviour and firmware mapping have been explicitly agreed. Do not pass unsupported commands to the ESP32.

## Firmware and communication contract

- BLE is used for device discovery and Wi-Fi provisioning.
- HTTP over Wi-Fi is used for vehicle control.
- `GET /status` retrieves connection and firmware information.
- `POST /keepalive` sends `DRIVE=0|1,ARM=0|1,BUCKET=0|1` at a target interval of 200 ms while connected.
- `POST /command` sends complete command frames supported by the firmware, such as `<DRIVE:left,right>`, `<STOP>`, `<ARM_MOVE:UP>`, `<ARM_STOP>`, `<BUCKET_MOVE:UP>`, and `<BUCKET_STOP>`.

Keepalive renews existing control leases; it must never be used to start movement. The app sends a control command on activation and a matching STOP on release. The firmware's independent 600 ms control leases and global phone timeout remain the final safety mechanism.

HTTP requests must be coordinated to prevent overlap and stale command queues. Safety STOP must take priority over obsolete movement requests. Do not change firmware behaviour merely to accommodate the app without an explicit, separately agreed firmware task.

## BLE provisioning reference

BLE service and characteristic UUID base:

`7b2e0001-6d3a-4f8c-9b21-5a7d3c8e1000`

- Device info: `...0002...` (READ)
- SSID: `...0003...` (WRITE)
- Password: `...0004...` (WRITE)
- Provisioning RX: `...0005...` (WRITE)
- Response TX: `...0006...` (READ/NOTIFY)

Provisioning flow:
1. Discover the BLE device named `MiniSkidster`.
2. Send `<SCAN_WIFI>` through the provisioning RX characteristic.
3. Receive the Wi-Fi scan list through notifications, using the firmware's `@B...@E` framing.
4. Send the selected SSID and password using `<WIFI_CONNECT:ssid,password>`.
5. After Wi-Fi connects, use the HTTP server for status, keepalive, and control requests.

Refer to the firmware README for the authoritative current protocol and framing details.

## Technology baseline

- Android application module: `app`
- Language: Kotlin
- Native UI: Jetpack Compose
- Minimum Android version: API 26 (Android 8.0)
- Compile SDK: API 36
- Target SDK: API 36
- Gradle Wrapper: 9.6.0
- Android Gradle Plugin: 9.4.0
- JDK: 17

The standalone HTML preview is not included in this Android technology stack.

## Build and preview

Open this `Android_Studio` directory as an existing Android Studio project and allow Gradle sync to complete. Ensure Android SDK Platform 36 and matching Build Tools are installed.

In the Codespace terminal, from this directory:

```bash
bash ./gradlew clean assembleDebug
```

The debug APK is produced at `app/build/outputs/apk/debug/app-debug.apk`.

To view the standalone HTML design preview, serve the repository root in a separate terminal:

```bash
cd /workspaces/Mini-Skidster
python3 -m http.server 8000
```

Then open the Codespaces forwarded port 8000 in desktop Chrome and navigate to:

```
/shared/index%20(1).html
```

This preview runs independently in the browser. It is not connected to the Android app or the vehicle.

## Implemented app features

The native app currently provides:

- BLE scanning and connection to the MiniSkidster service, including Wi-Fi scan and credential provisioning.
- HTTP status, ping, drive, arm, bucket, and keepalive requests using the firmware protocol.
- A spring-return differential-drive joystick, speed limit, press-and-hold arm/bucket controls, and an emergency stop.
- Serialized HTTP requests and firmware keepalive supervision; leaving the app stops active controls.

The phone must join the same Wi-Fi network as the ESP32 before HTTP control can connect. Controls shown in the HTML design that have no documented firmware mapping are intentionally omitted. Physical vehicle testing is still required; build success does not establish hardware safety or validation.

## Development approach

1. Keep the HTML preview available for independent visual experimentation; implement app screens natively in Compose.
2. Test BLE provisioning and HTTP communication against the firmware, then verify joystick signs and servo directions on the vehicle.
3. Test progressively with the vehicle safely raised and motor output limited.

Work incrementally: inspect, agree, implement, test. Make one approved implementation step at a time. Preserve existing firmware and unrelated repository branches. Do not claim physical validation until it has been performed on the hardware.
