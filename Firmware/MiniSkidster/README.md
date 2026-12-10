# MiniSkidster Firmware — dev.18

Stage 2.6 adds independent press-and-hold control for the arm and bucket. BLE provisioning, Wi-Fi HTTP transport, and drive commands remain on the existing implementation.

## Servo command protocol

| Action | Command |
|---|---|
| Hold arm up/down | `<ARM_MOVE:UP>` / `<ARM_MOVE:DOWN>` |
| Release arm | `<ARM_STOP>` |
| Hold bucket up/down | `<BUCKET_MOVE:UP>` / `<BUCKET_MOVE:DOWN>` |
| Release bucket | `<BUCKET_STOP>` |

The app repeats the relevant MOVE command every 200 ms while held and sends STOP immediately on release. Firmware changes the target by 1 degree every 20 ms. A 600 ms keepalive timeout freezes that servo if commands stop arriving. Each servo has independent state; stopping one does not stop the other. STOP freezes target progression while PWM continues to hold the last position.

First movement initializes that servo's software target at 90 degrees. Provisional software angle limits are 20–160 degrees. Direct `<ARM:angle>` and `<BUCKET:angle>` commands remain available for controlled calibration and cancel movement for the addressed servo.

## GPIO and PWM

- Drive: GPIO 3, 4, 5, 6; 20 kHz, 8-bit.
- Arm servo signal: GPIO 7.
- Bucket servo signal: GPIO 10.
- Servo PWM: 50 Hz, 14-bit LEDC.
- Initial pulse range: 500–2400 µs (must be physically verified).

The software angle and pulse ranges are provisional, not mechanical calibration. Test one servo at a time with the horn/linkage removed, motors disconnected, suitable regulated servo power, and common ground. Verify regulator voltage/current capacity and safe mechanical travel before loading the linkage.

## Validation checklist

1. Compile/upload with servos and drive motors disconnected.
2. Confirm dev.18 startup, BLE Wi-Fi scan/connect, HTTP PING and STATUS.
3. Test ARM UP/DOWN and release; repeat for BUCKET.
4. Verify independent operation and direction reversal.
5. Stop keepalives and verify timeout freeze.
6. Verify 20–160 degree software bounds.
7. Re-run existing motor GPIO LED tests.

## Test status

Implementation only; hardware compile and functional validation are pending. See `TEST_REPORTS/1.0.0-dev.18-press-hold-servo-control.md`.
