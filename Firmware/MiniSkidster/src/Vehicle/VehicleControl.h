#pragma once
#include <Arduino.h>
#include "MotorDriver.h"
#include "ServoControl.h"

class VehicleControl {
public:
  bool begin();
  void setDriveSpeeds(int leftSpeed, int rightSpeed);
  void stop();
  bool setArmAngle(int angle);
  bool setBucketAngle(int angle);
  const MotorOutput& getLeftOutput() const;
  const MotorOutput& getRightOutput() const;

private:
  MotorDriver leftMotor_;
  MotorDriver rightMotor_;
  ServoControl servoControl_;
};
