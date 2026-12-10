#include "ServoControl.h"
#include "../Config/Config.h"

namespace {
constexpr uint8_t SERVO_PWM_RESOLUTION_BITS = 14;
constexpr uint32_t SERVO_PWM_PERIOD_US = 1000000UL / MiniSkidsterConfig::SERVO_FREQUENCY_HZ;
constexpr uint32_t SERVO_PWM_MAX_DUTY = (1UL << SERVO_PWM_RESOLUTION_BITS) - 1UL;

uint32_t pulseToDuty(uint16_t pulseUs) {
  return (static_cast<uint32_t>(pulseUs) * SERVO_PWM_MAX_DUTY) /
         SERVO_PWM_PERIOD_US;
}
}

bool ServoControl::begin() {
  // Leave both pins unattached until a deliberate position command arrives.
  Serial.println("[SERVO] Arm GPIO 7 configured; waiting for command.");
  Serial.println("[SERVO] Bucket GPIO 10 configured; waiting for command.");
  return true;
}

bool ServoControl::setArmAngle(int angle) {
  return setServoAngle(
      MiniSkidsterConfig::ARM_SERVO_PIN, armAttached_, angle, "ARM");
}

bool ServoControl::setBucketAngle(int angle) {
  return setServoAngle(
      MiniSkidsterConfig::BUCKET_SERVO_PIN, bucketAttached_, angle, "BUCKET");
}

bool ServoControl::setServoAngle(
    uint8_t pin,
    bool& attached,
    int angle,
    const char* name) {
  angle = constrain(angle, 0, 180);

  if (!attached) {
    pinMode(pin, OUTPUT);
    digitalWrite(pin, LOW);

    if (!ledcAttach(
            pin,
            MiniSkidsterConfig::SERVO_FREQUENCY_HZ,
            SERVO_PWM_RESOLUTION_BITS)) {
      Serial.print("[SERVO] ERROR: LEDC attach failed for ");
      Serial.println(name);
      return false;
    }

    attached = true;
    Serial.print("[SERVO] ");
    Serial.print(name);
    Serial.print(" PWM attached on GPIO ");
    Serial.println(pin);
  }

  const uint16_t pulseUs =
      MiniSkidsterConfig::SERVO_MIN_PULSE_US +
      ((static_cast<uint32_t>(angle) *
        (MiniSkidsterConfig::SERVO_MAX_PULSE_US -
         MiniSkidsterConfig::SERVO_MIN_PULSE_US)) / 180UL);

  ledcWrite(pin, pulseToDuty(pulseUs));

  Serial.print("[SERVO] ");
  Serial.print(name);
  Serial.print(" angle=");
  Serial.print(angle);
  Serial.print(" pulse=");
  Serial.print(pulseUs);
  Serial.println(" us");

  return true;
}
