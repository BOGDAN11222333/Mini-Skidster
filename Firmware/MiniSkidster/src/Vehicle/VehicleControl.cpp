#include "VehicleControl.h"

#include "../Config/Config.h"

bool VehicleControl::begin() {
  const bool leftReady = leftMotor_.begin(
      MiniSkidsterConfig::MOTOR_LEFT_IN1_PIN,
      MiniSkidsterConfig::MOTOR_LEFT_IN2_PIN);

  const bool rightReady = rightMotor_.begin(
      MiniSkidsterConfig::MOTOR_RIGHT_IN1_PIN,
      MiniSkidsterConfig::MOTOR_RIGHT_IN2_PIN);

  if (!leftReady || !rightReady) {
    leftMotor_.stop();
    rightMotor_.stop();
    Serial.println("[VEHICLE] ERROR: motor GPIO/PWM initialization incomplete.");
    return false;
  }

  stop();
  Serial.println("[VEHICLE] Motor GPIO/PWM initialization complete.");
  return true;
}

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
  Serial.println(") [GPIO/PWM active]");
}

void VehicleControl::stop() {
  leftMotor_.stop();
  rightMotor_.stop();
  Serial.println("[VEHICLE] STOP: both motor channels set to COAST.");
}

const MotorOutput& VehicleControl::getLeftOutput() const {
  return leftMotor_.getOutput();
}

const MotorOutput& VehicleControl::getRightOutput() const {
  return rightMotor_.getOutput();
}
