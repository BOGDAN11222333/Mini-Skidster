#include "VehicleControl.h"

void VehicleControl::setDriveSpeeds(int leftSpeed, int rightSpeed) {
  leftMotor_.setSpeed(leftSpeed);
  rightMotor_.setSpeed(rightSpeed);

  const MotorOutput& left = leftMotor_.getOutput();
  const MotorOutput& right = rightMotor_.getOutput();

  Serial.print("[VEHICLE] DRIVE left=");
  Serial.print(left.speedPercent);
  Serial.print("% (IN1=");
  Serial.print(left.in1Pwm);
  Serial.print(", IN2=");
  Serial.print(left.in2Pwm);
  Serial.print(") right=");
  Serial.print(right.speedPercent);
  Serial.print("% (IN1=");
  Serial.print(right.in1Pwm);
  Serial.print(", IN2=");
  Serial.print(right.in2Pwm);
  Serial.println(") [software state only]");
}

void VehicleControl::stop() {
  leftMotor_.stop();
  rightMotor_.stop();
  Serial.println("[VEHICLE] STOP: both motor channels set to COAST [software state only]");
}

const MotorOutput& VehicleControl::getLeftOutput() const {
  return leftMotor_.getOutput();
}

const MotorOutput& VehicleControl::getRightOutput() const {
  return rightMotor_.getOutput();
}
