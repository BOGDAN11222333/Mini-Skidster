#include "VehicleControl.h"
#include "../Config/Config.h"

bool VehicleControl::begin() {
  const bool leftReady = leftMotor_.begin(MiniSkidsterConfig::MOTOR_LEFT_IN1_PIN, MiniSkidsterConfig::MOTOR_LEFT_IN2_PIN);
  const bool rightReady = rightMotor_.begin(MiniSkidsterConfig::MOTOR_RIGHT_IN1_PIN, MiniSkidsterConfig::MOTOR_RIGHT_IN2_PIN);
  if (!leftReady || !rightReady) {
    leftMotor_.stop(); rightMotor_.stop();
    Serial.println("[VEHICLE] ERROR: motor GPIO/PWM initialization incomplete.");
    return false;
  }
  if (!servoControl_.begin()) {
    leftMotor_.stop(); rightMotor_.stop();
    Serial.println("[VEHICLE] ERROR: servo controller initialization failed.");
    return false;
  }
  stop();
  Serial.println("[VEHICLE] Motor and servo controllers ready.");
  return true;
}

void VehicleControl::update() {
  servoControl_.update();

  if (driveActive_ &&
      millis() - driveLastCommandAt_ >= MiniSkidsterConfig::DRIVE_COMMAND_TIMEOUT_MS) {
    Serial.printf("[%lu ms] [VEHICLE] DRIVE safety timeout after %lu ms; both motors stopped.\n",
                  static_cast<unsigned long>(millis()),
                  static_cast<unsigned long>(millis() - driveLastCommandAt_));
    stop();
  }
}

void VehicleControl::setDriveSpeeds(int leftSpeed, int rightSpeed) {
  leftSpeed = constrain(leftSpeed, -100, 100);
  rightSpeed = constrain(rightSpeed, -100, 100);

  driveActive_ = (leftSpeed != 0 || rightSpeed != 0);
  driveLastCommandAt_ = millis();

  leftMotor_.setSpeed(leftSpeed); rightMotor_.setSpeed(rightSpeed);
  const MotorOutput& left = leftMotor_.getOutput();
  const MotorOutput& right = rightMotor_.getOutput();
  Serial.printf("[%lu ms] [VEHICLE] DRIVE left=%d%% (IN1=%u, IN2=%u) right=%d%% (IN1=%u, IN2=%u) [GPIO/PWM active]\n",
                static_cast<unsigned long>(driveLastCommandAt_),
                left.speedPercent, left.in1Pwm, left.in2Pwm,
                right.speedPercent, right.in1Pwm, right.in2Pwm);
}

void VehicleControl::stop() {
  driveActive_ = false;
  leftMotor_.stop(); rightMotor_.stop();
  Serial.printf("[%lu ms] [VEHICLE] STOP: both motor channels set to COAST.\n",
                static_cast<unsigned long>(millis()));
}

bool VehicleControl::setArmAngle(int angle) { return servoControl_.setArmAngle(angle); }
bool VehicleControl::setBucketAngle(int angle) { return servoControl_.setBucketAngle(angle); }
bool VehicleControl::startArmMovement(bool up) { return servoControl_.startArmMovement(up); }
bool VehicleControl::startBucketMovement(bool up) { return servoControl_.startBucketMovement(up); }
void VehicleControl::stopArmMovement() { servoControl_.stopArmMovement(); }
void VehicleControl::stopBucketMovement() { servoControl_.stopBucketMovement(); }
const MotorOutput& VehicleControl::getLeftOutput() const { return leftMotor_.getOutput(); }
const MotorOutput& VehicleControl::getRightOutput() const { return rightMotor_.getOutput(); }
