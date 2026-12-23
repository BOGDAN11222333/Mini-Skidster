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
    stop();
    Serial.println("[VEHICLE] DRIVE safety timeout; both motors stopped.");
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
  Serial.print("[VEHICLE] DRIVE left="); Serial.print(left.speedPercent);
  Serial.print("% (IN1="); Serial.print(left.in1Pwm);
  Serial.print(", IN2="); Serial.print(left.in2Pwm);
  Serial.print(") right="); Serial.print(right.speedPercent);
  Serial.print("% (IN1="); Serial.print(right.in1Pwm);
  Serial.print(", IN2="); Serial.print(right.in2Pwm);
  Serial.println(") [GPIO/PWM active]");
}
void VehicleControl::stop() {
  driveActive_ = false;
  leftMotor_.stop(); rightMotor_.stop();
  Serial.println("[VEHICLE] STOP: both motor channels set to COAST.");
}
void VehicleControl::emergencyStopAll() {
  stop();
  stopArmMovement();
  stopBucketMovement();
  Serial.println("[VEHICLE] Emergency stop: drive and incremental servo movement stopped.");
}
void VehicleControl::refreshActiveControlTimeouts() {
  const uint32_t now = millis();
  if (driveActive_) driveLastCommandAt_ = now;
  servoControl_.refreshActiveMovementTimeouts();
  Serial.println("[VEHICLE] HEARTBEAT: active control safety timers refreshed.");
}
bool VehicleControl::setArmAngle(int angle) { return servoControl_.setArmAngle(angle); }
bool VehicleControl::setBucketAngle(int angle) { return servoControl_.setBucketAngle(angle); }
bool VehicleControl::startArmMovement(bool up) { return servoControl_.startArmMovement(up); }
bool VehicleControl::startBucketMovement(bool up) { return servoControl_.startBucketMovement(up); }
void VehicleControl::stopArmMovement() { servoControl_.stopArmMovement(); }
void VehicleControl::stopBucketMovement() { servoControl_.stopBucketMovement(); }
const MotorOutput& VehicleControl::getLeftOutput() const { return leftMotor_.getOutput(); }
const MotorOutput& VehicleControl::getRightOutput() const { return rightMotor_.getOutput(); }
