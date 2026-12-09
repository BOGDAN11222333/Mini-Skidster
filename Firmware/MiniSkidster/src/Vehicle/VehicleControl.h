#pragma once

#include <Arduino.h>

#include "MotorDriver.h"

// Coordinates the left and right drive channels.
// This class currently updates software output states only.
class VehicleControl {
public:
  void setDriveSpeeds(int leftSpeed, int rightSpeed);
  void stop();

  const MotorOutput& getLeftOutput() const;
  const MotorOutput& getRightOutput() const;

private:
  MotorDriver leftMotor_;
  MotorDriver rightMotor_;
};
