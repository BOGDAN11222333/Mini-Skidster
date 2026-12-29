# Mini-Skidster — Android application

## Project decision

The active Mini-Skidster mobile application is being developed in **Android Studio using Kotlin, an Android WebView, and HTML/CSS/JavaScript**.

The controller screen will be authored in HTML and rendered inside the Android app. This is the chosen approach because it lets the UI layout and styling evolve independently from the native Android functionality. The same HTML page will also be opened in Chrome for quick visual review. Changing HTML/CSS layout must not require changes to BLE, Wi-Fi, HTTP, keepalive, safety, or command-handling code.

Jetpack Compose was tested as a translation of the supplied HTML design and rejected as the UI direction. The Compose trial is not the selected controller interface. The supplied `shared/index (1).html` remains the visual reference and must not be modified unless explicitly requested.

The application targets the classic ESP32 DevKit firmware on branch `Miniskidster-v2.0`. Firmware documentation is the source of truth for all communication details. Firmware changes are out of scope unless separately discussed and explicitly approved.

## UI and WebView architecture

- HTML/CSS/JavaScript define the controller screen, layout, styling, and UI interactions.
- A native Android WebView displays the HTML page.
- Kotlin owns Android-specific functionality, including BLE discovery/provisioning, Wi-Fi connection, HTTP requests, keepalive scheduling, lifecycle handling, and safety-related request coordination.
- A narrowly defined JavaScript-to-Kotlin bridge connects UI events to native app functions.
- The browser preview must use the same HTML source as the WebView wherever practical, avoiding two independently maintained visual implementations.
- UI-only changes (HTML structure, CSS, labels, sizing, spacing, colours, and visual assets) must not alter the native communication implementation or firmware protocol.
- JavaScript must not invent or send undocumented vehicle commands. UI controls are connected only after their mapping to the documented firmware API has been agreed.
- In desktop Chrome, Android bridge calls should degrade safely to preview/mock behaviour and must not imply that a real vehicle is connected.

The next implementation step is to establish the HTML page as the single UI source within this Android project and configure the browser preview to open that same page. Then the Android WebView will load it from the app's local assets. The exact file placement and bridge interface will be documented when implemented.

## Agreed controller design

The supplied HTML reference establishes the intended visual direction and includes:

- A top connection area for Bluetooth, general vehicle information, and Wi-Fi.
- A left control area with the spring-return analog drive joystick, horn/bucket-float UI, auxiliary pressure control, and speed limit.
- A centre area with power/status display, speed readout, and OPERATE control.
- A right control area with auxiliary rockers, emergency STOP, attachment controls, speed mode, and RPM.
- A landscape-first layout intended for a tablet-sized display.

The drive interface uses one two-axis joystick rather than separate forward, backward, left, and right buttons. Forward/backward controls drive demand; left/right controls differential steering; diagonal movement combines both axes. The stick returns to centre on release and requests STOP.

The HTML reference contains illustrative control names and example bridge calls. They are **not automatically valid firmware commands**. In particular, controls such as auxiliary functions, power, operate, speed modes, and attachment actions must remain visual or safely mocked until their behaviour and firmware mapping are explicitly agreed. Do not pass unsupported commands to the ESP32.

## Firmware and communication contract

- BLE is used for device discovery and Wi-Fi provisioning.
- HTTP over Wi-Fi is used for vehicle control.
- `GET /status` retrieves connection and firmware information.
- `POST /keepalive` sends `DRIVE=0|1,ARM=0|1,BUCKET=0|1` at a target interval of 200 ms while connected.
- `POST /command` sends complete command frames supported by the firmware, such as `<DRIVE:left,right>`, `<STOP>`, `<ARM_MOVE:UP>`, `<ARM_STOP>`, `<BUCKET_MOVE:UP>`, and `<BUCKET_STOP>`.

Keepalive renews existing control leases; it must never be used to start movement. The app sends a control command on activation and a matching STOP on release. The firmware's independent 600 ms control leases and global phone timeout remain the final safety mechanism.

HTTP requests must be coordinated to prevent overlap and stale command queues. Safety STOP must take priority over obsolete movement requests. Do not change firmware behaviour merely to accommodate the app without an explicit, separately agreed firmware task.

## Technology baseline

- Android application module: `app`
- Language: Kotlin
- UI: HTML/CSS/JavaScript in Android WebView
- Native integration: Android WebView JavaScript bridge
- Minimum Android version: API 26 (Android 8.0)
- Compile SDK: API 36
- Target SDK: API 36
- Gradle Wrapper: 9.6.0
- Android Gradle Plugin: 9.4.0
- JDK: 17

## Build and preview

Open this `Android_Studio` directory as an existing Android Studio project and allow Gradle sync to complete. Ensure Android SDK Platform 36 and matching Build Tools are installed.

In the Codespace terminal, from this directory:

```bash
bash ./gradlew clean assembleDebug
```

The debug APK is produced at `app/build/outputs/apk/debug/app-debug.apk`.

The browser preview will be served from the same HTML source used by the Android WebView. Once the HTML page is placed in its final project location, start a local server from the Android project directory and open that page through the Codespaces Ports tab in Chrome. Do not use the older root-level `index.html` or the rejected `shared/index_translated.html` as the active design source.

## Development approach

1. Establish the HTML page as the single controller UI source inside the Android project.
2. Make the same page available for Chrome preview and configure Android WebView to load it locally.
3. Keep the JavaScript/native bridge small and stable so visual layout work does not affect native communication.
4. Implement and test joystick interaction and drive-value mapping without connecting motors.
5. Implement a coordinated HTTP request scheduler and keepalive.
6. Integrate BLE discovery and Wi-Fi provisioning.
7. Connect ARM and BUCKET press-and-hold controls using only documented firmware commands.
8. Add or activate other controls only after their functions and firmware mappings are agreed.
9. Test progressively with the vehicle safely raised and motor output limited.

Work incrementally: inspect, agree, implement, test. Make one approved implementation step at a time. Preserve existing firmware and unrelated repository branches. Do not claim physical validation until it has been performed on the hardware.
