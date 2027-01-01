#pragma once
#include <Arduino.h>
class ServoControl {
public:
  bool begin();
  bool setArmAngle(int angle);
  bool setBucketAngle(int angle);
  bool startArmMovement(bool up);
  bool startBucketMovement(bool up);
  void stopArmMovement();
  void stopBucketMovement();
  void refreshActiveMovementTimeouts();
  void update();
private:
  bool armAttached_ = false, bucketAttached_ = false;
  int armAngle_ = 90, bucketAngle_ = 90;
  int8_t armDirection_ = 0, bucketDirection_ = 0;
  uint32_t armLastCommandAt_ = 0, bucketLastCommandAt_ = 0;
  uint32_t armLastStepAt_ = 0, bucketLastStepAt_ = 0;
  bool attachServo(uint8_t pin, bool& attached, const char* name);
  bool writeServoAngle(uint8_t pin, bool& attached, int angle, const char* name);
  bool startMovement(uint8_t pin, bool& attached, int& angle, int8_t& direction,
                     uint32_t& lastCommandAt, uint32_t& lastStepAt,
                     bool up, const char* name);
  void stopMovement(int8_t& direction, const char* name);
  void updateMovement(uint8_t pin, bool& attached, int& angle, int8_t& direction,
                      uint32_t& lastCommandAt, uint32_t& lastStepAt,
                      const char* name);
};