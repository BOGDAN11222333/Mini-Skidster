#pragma once
#include <Arduino.h>
#include "MotorDriver.h"
#include "ServoControl.h"
class VehicleControl {
public:
  bool begin();
  void update();
  void setDriveSpeeds(int leftSpeed, int rightSpeed);
  void stop();
  void emergencyStopAll();
  void refreshActiveControlTimeouts();
  bool setArmAngle(int angle);
  bool setBucketAngle(int angle);
  bool startArmMovement(bool up);
  bool startBucketMovement(bool up);
  void stopArmMovement();
  void stopBucketMovement();
  const MotorOutput& getLeftOutput() const;
  const MotorOutput& getRightOutput() const;
private:
  MotorDriver leftMotor_;
  MotorDriver rightMotor_;
  ServoControl servoControl_;
  bool driveActive_ = false;
  uint32_t driveLastCommandAt_ = 0;
};
