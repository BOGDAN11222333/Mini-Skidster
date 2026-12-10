#pragma once
#include <Arduino.h>

// Arm and bucket PWM control using the ESP32 Arduino Core 3.x LEDC API.
// Channels attach only on first command, after the four motor channels.
class ServoControl {
public:
  bool begin();
  bool setArmAngle(int angle);
  bool setBucketAngle(int angle);

private:
  bool armAttached_ = false;
  bool bucketAttached_ = false;

  bool setServoAngle(
      uint8_t pin,
      bool& attached,
      int angle,
      const char* name);
};
