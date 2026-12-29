# Mini-Skidster — Android Studio application

## Project decision

The active Mini-Skidster mobile application will be developed in **Android Studio using Kotlin**. MIT App Inventor is retained only as a legacy reference and is no longer the development platform.

The initial UI baseline is the user-provided `RemoteControlApp.zip` project. Preserve its existing controller appearance and layout as far as practical for the first working version. The first planned UI change is to replace the four separate forward/backward/left/right drive buttons with one spring-return analog virtual joystick. Avoid unrelated visual redesign during initial functional development.

## Agreed control layout

- **Drive:** one two-axis analog joystick.
  - Forward/backward controls speed and direction.
  - Left/right controls differential steering.
  - Diagonal movement combines both.
  - The joystick returns to centre on release and causes an immediate STOP request.
- **Arm and bucket:** retain separate press-and-hold controls.
- **Speed limit:** retain the existing speed adjustment control and use it to cap the joystick's requested motor output.
- **Status:** show vehicle/Wi-Fi/communication state without changing the firmware protocol.

## Firmware and communication contract

The target is the classic ESP32 DevKit firmware on branch `Miniskidster-v2.0`. Firmware documentation is the source of truth.

- BLE is used for device discovery and Wi-Fi provisioning.
- HTTP over Wi-Fi is used for vehicle control.
- `GET /status` retrieves connection and firmware information.
- `POST /keepalive` sends `DRIVE=0|1,ARM=0|1,BUCKET=0|1` at a target interval of 200 ms while connected.
- `POST /command` sends complete command frames such as `<DRIVE:left,right>`, `<STOP>`, `<ARM_MOVE:UP>`, and `<ARM_STOP>`.

Keepalive renews existing control leases; it must never be used to start movement. The app must send a control command on activation and a matching STOP on release. The firmware's independent 600 ms control leases and global phone timeout remain the final safety mechanism.

The app must coordinate HTTP requests to prevent overlapping requests and stale command queues. Safety STOP must take priority over obsolete movement requests. Do not change firmware behaviour merely to accommodate the app without an explicit, separately agreed firmware task.

## Development approach

1. Inspect and establish the supplied ZIP as the Android Studio project baseline.
2. Implement and test the analog joystick UI and its drive-value mapping.
3. Implement a coordinated HTTP request scheduler and keepalive.
4. Integrate BLE discovery and Wi-Fi provisioning.
5. Connect ARM and BUCKET press-and-hold controls.
6. Test progressively with the vehicle safely raised and motor output limited.

Work incrementally. Preserve the existing working firmware and unrelated repository branches. Do not claim physical validation until it has been performed on the hardware.
