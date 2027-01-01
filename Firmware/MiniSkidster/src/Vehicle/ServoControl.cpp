#include "ServoControl.h"
#include "../Config/Config.h"

namespace {
constexpr uint8_t SERVO_PWM_RESOLUTION_BITS = 14;
constexpr uint32_t SERVO_PWM_PERIOD_US = 1000000UL / MiniSkidsterConfig::SERVO_FREQUENCY_HZ;
constexpr uint32_t SERVO_PWM_MAX_DUTY = (1UL << SERVO_PWM_RESOLUTION_BITS) - 1UL;
uint16_t servoAngleToPulseUs(int angle) {
  angle = constrain(angle, 0, 180);
  return MiniSkidsterConfig::SERVO_MIN_PULSE_US +
      ((static_cast<uint32_t>(angle) * (MiniSkidsterConfig::SERVO_MAX_PULSE_US -
        MiniSkidsterConfig::SERVO_MIN_PULSE_US)) / 180UL);
}
uint32_t pulseToDuty(uint16_t pulseUs) {
  return (static_cast<uint32_t>(pulseUs) * SERVO_PWM_MAX_DUTY) / SERVO_PWM_PERIOD_US;
}
int armLogicalToServoAngle(int logicalAngle) {
  return (2 * MiniSkidsterConfig::ARM_ELECTRICAL_ZERO_DEG) - logicalAngle;
}
int armServoMinimumAngle() {
  return armLogicalToServoAngle(MiniSkidsterConfig::ARM_UPPER_LIMIT_DEG);
}
int armServoMaximumAngle() {
  return armLogicalToServoAngle(MiniSkidsterConfig::ARM_LOWER_LIMIT_DEG);
}
void printServoStatus(const char* name, int servoAngle, bool isArm) {
  const uint16_t pulseUs = servoAngleToPulseUs(servoAngle);
  Serial.print("[SERVO] "); Serial.print(name);
  if (isArm) {
    const int logicalAngle = armLogicalToServoAngle(servoAngle);
    Serial.print(" logical="); Serial.print(logicalAngle); Serial.print(" deg");
    Serial.print(" (limits "); Serial.print(MiniSkidsterConfig::ARM_LOWER_LIMIT_DEG);
    Serial.print("-"); Serial.print(MiniSkidsterConfig::ARM_UPPER_LIMIT_DEG); Serial.print(" deg)");
  } else {
    Serial.print(" position="); Serial.print(servoAngle); Serial.print(" deg");
    Serial.print(" (limits "); Serial.print(MiniSkidsterConfig::SERVO_MIN_ANGLE_DEG);
    Serial.print("-"); Serial.print(MiniSkidsterConfig::SERVO_MAX_ANGLE_DEG); Serial.print(" deg)");
  }
  Serial.print("; servo angle="); Serial.print(servoAngle);
  Serial.print(" deg; PWM="); Serial.print(pulseUs); Serial.println(" us");
}
}

bool ServoControl::begin() {
  Serial.print("[SERVO] Arm GPIO "); Serial.print(MiniSkidsterConfig::ARM_SERVO_PIN); Serial.println(" ready; waiting for movement command.");
  Serial.print("[SERVO] Bucket GPIO "); Serial.print(MiniSkidsterConfig::BUCKET_SERVO_PIN); Serial.println(" ready; waiting for movement command.");
  return true;
}

bool ServoControl::attachServo(uint8_t pin, bool& attached, const char* name) {
  if (attached) return true;
  pinMode(pin, OUTPUT);
  digitalWrite(pin, LOW);
  if (!ledcAttach(pin, MiniSkidsterConfig::SERVO_FREQUENCY_HZ, SERVO_PWM_RESOLUTION_BITS)) {
    Serial.print("[SERVO] ERROR: LEDC attach failed for ");
    Serial.println(name);
    return false;
  }
  attached = true;
  Serial.print("[SERVO] "); Serial.print(name);
  Serial.print(" PWM attached on GPIO "); Serial.println(pin);
  return true;
}

bool ServoControl::writeServoAngle(uint8_t pin, bool& attached, int angle, const char* name) {
  angle = constrain(angle, 0, 180);
  if (!attachServo(pin, attached, name)) return false;
  const uint16_t pulseUs = servoAngleToPulseUs(angle);
  ledcWrite(pin, pulseToDuty(pulseUs));
  return true;
}

bool ServoControl::setArmAngle(int angle) {
  if (angle < MiniSkidsterConfig::ARM_LOWER_LIMIT_DEG ||
      angle > MiniSkidsterConfig::ARM_UPPER_LIMIT_DEG) {
    Serial.println("[SERVO] ARM angle rejected: configured travel limit.");
    return false;
  }
  armDirection_ = 0;
  const int servoAngle = armLogicalToServoAngle(angle);
  if (!writeServoAngle(MiniSkidsterConfig::ARM_SERVO_PIN, armAttached_, servoAngle, "ARM")) return false;
  armAngle_ = servoAngle;
  printServoStatus("ARM", armAngle_, true);
  return true;
}
bool ServoControl::setBucketAngle(int angle) {
  if (angle < 0 || angle > 180) return false;
  bucketDirection_ = 0;
  if (!writeServoAngle(MiniSkidsterConfig::BUCKET_SERVO_PIN, bucketAttached_, angle, "BUCKET")) return false;
  bucketAngle_ = angle;
  printServoStatus("BUCKET", bucketAngle_, false);
  return true;
}

bool ServoControl::startMovement(uint8_t pin, bool& attached, int& angle, int8_t& direction,
    uint32_t& lastCommandAt, uint32_t& lastStepAt, bool up, const char* name) {
  const bool isArm = strcmp(name, "ARM") == 0;
  const int minimumAngle = isArm ? armServoMinimumAngle()
                                 : MiniSkidsterConfig::SERVO_MIN_ANGLE_DEG;
  const int maximumAngle = isArm ? armServoMaximumAngle()
                                 : MiniSkidsterConfig::SERVO_MAX_ANGLE_DEG;
  if (!attached) {
    angle = isArm ? MiniSkidsterConfig::ARM_ELECTRICAL_ZERO_DEG : 90;
    if (!writeServoAngle(pin, attached, angle, name)) return false;
    printServoStatus(name, angle, isArm);
    Serial.print("[SERVO] "); Serial.print(name);
    Serial.println(" initialized.");
  }
  const int requestedDirection = (up ? 1 : -1) * (isArm ? -1 : 1);
  if ((requestedDirection > 0 && angle >= maximumAngle) ||
      (requestedDirection < 0 && angle <= minimumAngle)) {
    direction = 0;
    Serial.print("[SERVO] "); Serial.print(name);
    Serial.println(" is already at the requested travel limit.");
    printServoStatus(name, angle, isArm);
    return true;
  }
  direction = requestedDirection;
  lastCommandAt = millis();
  lastStepAt = lastCommandAt;
  Serial.print("[SERVO] "); Serial.print(name);
  Serial.println(up ? " movement UP active." : " movement DOWN active.");
  return true;
}
bool ServoControl::startArmMovement(bool up) {
  return startMovement(MiniSkidsterConfig::ARM_SERVO_PIN, armAttached_, armAngle_,
      armDirection_, armLastCommandAt_, armLastStepAt_, up, "ARM");
}
bool ServoControl::startBucketMovement(bool up) {
  return startMovement(MiniSkidsterConfig::BUCKET_SERVO_PIN, bucketAttached_, bucketAngle_,
      bucketDirection_, bucketLastCommandAt_, bucketLastStepAt_, up, "BUCKET");
}
void ServoControl::stopMovement(int8_t& direction, const char* name) {
  if (direction == 0) return;
  direction = 0;
  Serial.print("[SERVO] "); Serial.print(name);
  Serial.println(" movement frozen; holding current position.");
}
void ServoControl::stopArmMovement() { stopMovement(armDirection_, "ARM"); }
void ServoControl::stopBucketMovement() { stopMovement(bucketDirection_, "BUCKET"); }

void ServoControl::refreshActiveMovementTimeouts() {
  const uint32_t now = millis();
  if (armDirection_ != 0) armLastCommandAt_ = now;
  if (bucketDirection_ != 0) bucketLastCommandAt_ = now;
}

void ServoControl::updateMovement(uint8_t pin, bool& attached, int& angle, int8_t& direction,
    uint32_t& lastCommandAt, uint32_t& lastStepAt, const char* name) {
  if (direction == 0 || !attached) return;
  const uint32_t now = millis();
  if (now - lastCommandAt >= MiniSkidsterConfig::SERVO_COMMAND_TIMEOUT_MS) {
    direction = 0;
    Serial.print("[SERVO] "); Serial.print(name);
    Serial.println(" safety timeout; movement frozen.");
    return;
  }
  if (now - lastStepAt < MiniSkidsterConfig::SERVO_MOVE_INTERVAL_MS) return;
  lastStepAt = now;
  const bool isArm = strcmp(name, "ARM") == 0;
  const int minimumAngle = isArm ? armServoMinimumAngle()
                                 : MiniSkidsterConfig::SERVO_MIN_ANGLE_DEG;
  const int maximumAngle = isArm ? armServoMaximumAngle()
                                 : MiniSkidsterConfig::SERVO_MAX_ANGLE_DEG;
  const int nextAngle = angle + direction * MiniSkidsterConfig::SERVO_MOVE_STEP_DEG;
  if (nextAngle < minimumAngle || nextAngle > maximumAngle) {
    direction = 0;
    Serial.print("[SERVO] "); Serial.print(name);
    Serial.println(" configured angle limit reached; movement frozen.");
    printServoStatus(name, angle, isArm);
    return;
  }
  if (writeServoAngle(pin, attached, nextAngle, name)) {
    angle = nextAngle;
    printServoStatus(name, angle, isArm);
  } else {
    direction = 0;
    Serial.print("[SERVO] "); Serial.print(name);
    Serial.println(" PWM setup failed; movement frozen.");
  }
}
void ServoControl::update() {
  updateMovement(MiniSkidsterConfig::ARM_SERVO_PIN, armAttached_, armAngle_,
      armDirection_, armLastCommandAt_, armLastStepAt_, "ARM");
  updateMovement(MiniSkidsterConfig::BUCKET_SERVO_PIN, bucketAttached_, bucketAngle_,
      bucketDirection_, bucketLastCommandAt_, bucketLastStepAt_, "BUCKET");
}
