#pragma once
#include <Arduino.h>
#include <ESP32Servo.h>

// Arm and bucket PWM control. Servo channels attach only on first command.
class ServoControl {
public:
  bool begin();
  bool setArmAngle(int angle);
  bool setBucketAngle(int angle);

private:
  Servo armServo_;
  Servo bucketServo_;
  bool setServoAngle(Servo& servo, uint8_t pin, int angle, const char* name);
};
