#include "ServoControl.h"
#include "../Config/Config.h"

bool ServoControl::begin() {
  // Do not attach at boot: attaching starts servo pulses and may move a linkage.
  Serial.println("[SERVO] Arm GPIO 7 configured; waiting for command.");
  Serial.println("[SERVO] Bucket GPIO 10 configured; waiting for command.");
  return true;
}

bool ServoControl::setArmAngle(int angle) {
  return setServoAngle(armServo_, MiniSkidsterConfig::ARM_SERVO_PIN, angle, "ARM");
}

bool ServoControl::setBucketAngle(int angle) {
  return setServoAngle(bucketServo_, MiniSkidsterConfig::BUCKET_SERVO_PIN, angle, "BUCKET");
}

bool ServoControl::setServoAngle(Servo& servo, uint8_t pin, int angle, const char* name) {
  angle = constrain(angle, 0, 180);

  if (!servo.attached()) {
    servo.setPeriodHertz(MiniSkidsterConfig::SERVO_FREQUENCY_HZ);
    const int channel = servo.attach(
        pin,
        MiniSkidsterConfig::SERVO_MIN_PULSE_US,
        MiniSkidsterConfig::SERVO_MAX_PULSE_US);

    if (channel < 0) {
      Serial.print("[SERVO] ERROR: attach failed for ");
      Serial.println(name);
      return false;
    }

    Serial.print("[SERVO] ");
    Serial.print(name);
    Serial.print(" attached on GPIO ");
    Serial.print(pin);
    Serial.print(", LEDC channel ");
    Serial.println(channel);
  }

  servo.write(angle);
  Serial.print("[SERVO] ");
  Serial.print(name);
  Serial.print(" angle = ");
  Serial.println(angle);
  return true;
}
