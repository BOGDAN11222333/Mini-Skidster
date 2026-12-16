#include "ServoControl.h"
#include "../Config/Config.h"

namespace {
constexpr uint8_t SERVO_PWM_RESOLUTION_BITS = 14;
constexpr uint32_t SERVO_PWM_PERIOD_US = 1000000UL / MiniSkidsterConfig::SERVO_FREQUENCY_HZ;
constexpr uint32_t SERVO_PWM_MAX_DUTY = (1UL << SERVO_PWM_RESOLUTION_BITS) - 1UL;
uint32_t pulseToDuty(uint16_t pulseUs) {
  return (static_cast<uint32_t>(pulseUs) * SERVO_PWM_MAX_DUTY) / SERVO_PWM_PERIOD_US;
}
}

bool ServoControl::begin() {
  Serial.printf("[SERVO] Arm GPIO %u ready; waiting for movement command.\\n", MiniSkidsterConfig::ARM_SERVO_PIN);
  Serial.printf("[SERVO] Bucket GPIO %u ready; waiting for movement command.\\n", MiniSkidsterConfig::BUCKET_SERVO_PIN);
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
  const uint16_t pulseUs = MiniSkidsterConfig::SERVO_MIN_PULSE_US +
      ((static_cast<uint32_t>(angle) * (MiniSkidsterConfig::SERVO_MAX_PULSE_US -
        MiniSkidsterConfig::SERVO_MIN_PULSE_US)) / 180UL);
  ledcWrite(pin, pulseToDuty(pulseUs));
  return true;
}

bool ServoControl::setArmAngle(int angle) {
  if (angle < 0 || angle > 180) return false;
  armDirection_ = 0;
  if (!writeServoAngle(MiniSkidsterConfig::ARM_SERVO_PIN, armAttached_, angle, "ARM")) return false;
  armAngle_ = angle;
  Serial.printf("[%lu ms] [SERVO] ARM position set to %d degrees.\n",
                static_cast<unsigned long>(millis()), armAngle_);
  return true;
}
bool ServoControl::setBucketAngle(int angle) {
  if (angle < 0 || angle > 180) return false;
  bucketDirection_ = 0;
  if (!writeServoAngle(MiniSkidsterConfig::BUCKET_SERVO_PIN, bucketAttached_, angle, "BUCKET")) return false;
  bucketAngle_ = angle;
  Serial.printf("[%lu ms] [SERVO] BUCKET position set to %d degrees.\n",
                static_cast<unsigned long>(millis()), bucketAngle_);
  return true;
}

bool ServoControl::startMovement(uint8_t pin, bool& attached, int& angle, int8_t& direction,
    uint32_t& lastCommandAt, uint32_t& lastStepAt, bool up, const char* name) {
  if (!attached) {
    angle = 90;
    if (!writeServoAngle(pin, attached, angle, name)) return false;
    Serial.printf("[%lu ms] [SERVO] %s initialized at 90 degrees.\n",
                  static_cast<unsigned long>(millis()), name);
  }
  direction = up ? 1 : -1;
  lastCommandAt = millis();
  lastStepAt = lastCommandAt;
  Serial.printf("[%lu ms] [SERVO] %s movement %s active.\n",
                static_cast<unsigned long>(lastCommandAt), name, up ? "UP" : "DOWN");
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
  Serial.printf("[%lu ms] [SERVO] %s movement frozen; holding current position.\n",
                static_cast<unsigned long>(millis()), name);
}
void ServoControl::stopArmMovement() { stopMovement(armDirection_, "ARM"); }
void ServoControl::stopBucketMovement() { stopMovement(bucketDirection_, "BUCKET"); }

void ServoControl::updateMovement(uint8_t pin, bool attached, int& angle, int8_t& direction,
    uint32_t& lastCommandAt, uint32_t& lastStepAt, const char* name) {
  if (direction == 0 || !attached) return;
  const uint32_t now = millis();
  if (now - lastCommandAt >= MiniSkidsterConfig::SERVO_COMMAND_TIMEOUT_MS) {
    direction = 0;
    Serial.printf("[%lu ms] [SERVO] %s safety timeout after %lu ms; movement frozen.\n",
                  static_cast<unsigned long>(now), name,
                  static_cast<unsigned long>(now - lastCommandAt));
    return;
  }
  if (now - lastStepAt < MiniSkidsterConfig::SERVO_MOVE_INTERVAL_MS) return;
  lastStepAt = now;
  const int nextAngle = angle + direction * MiniSkidsterConfig::SERVO_MOVE_STEP_DEG;
  if (nextAngle < MiniSkidsterConfig::SERVO_MIN_ANGLE_DEG ||
      nextAngle > MiniSkidsterConfig::SERVO_MAX_ANGLE_DEG) {
    direction = 0;
    Serial.printf("[%lu ms] [SERVO] %s configured angle limit reached; movement frozen.\n",
                  static_cast<unsigned long>(now), name);
    return;
  }
  if (writeServoAngle(pin, attached, nextAngle, name)) {
    angle = nextAngle;
  } else {
    direction = 0;
    Serial.printf("[%lu ms] [SERVO] %s PWM setup failed; movement frozen.\n",
                  static_cast<unsigned long>(now), name);
  }
}
void ServoControl::update() {
  updateMovement(MiniSkidsterConfig::ARM_SERVO_PIN, armAttached_, armAngle_,
      armDirection_, armLastCommandAt_, armLastStepAt_, "ARM");
  updateMovement(MiniSkidsterConfig::BUCKET_SERVO_PIN, bucketAttached_, bucketAngle_,
      bucketDirection_, bucketLastCommandAt_, bucketLastStepAt_, "BUCKET");
}
