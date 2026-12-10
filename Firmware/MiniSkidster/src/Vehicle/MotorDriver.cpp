#include "MotorDriver.h"

namespace {
constexpr uint32_t MOTOR_PWM_FREQUENCY_HZ = 20000;
constexpr uint8_t MOTOR_PWM_RESOLUTION_BITS = 8;
}

bool MotorDriver::begin(uint8_t in1Pin, uint8_t in2Pin) {
  in1Pin_ = in1Pin;
  in2Pin_ = in2Pin;

  // Establish a safe LOW state before attaching PWM.
  pinMode(in1Pin_, OUTPUT);
  pinMode(in2Pin_, OUTPUT);
  digitalWrite(in1Pin_, LOW);
  digitalWrite(in2Pin_, LOW);

  const bool in1Attached =
      ledcAttach(in1Pin_, MOTOR_PWM_FREQUENCY_HZ, MOTOR_PWM_RESOLUTION_BITS);
  const bool in2Attached =
      ledcAttach(in2Pin_, MOTOR_PWM_FREQUENCY_HZ, MOTOR_PWM_RESOLUTION_BITS);

  if (!in1Attached || !in2Attached) {
    Serial.print("[MOTOR] ERROR: LEDC attach failed for pins ");
    Serial.print(in1Pin_);
    Serial.print(" / ");
    Serial.println(in2Pin_);
    return false;
  }

  initialized_ = true;
  stop();

  Serial.print("[MOTOR] PWM ready: IN1 GPIO");
  Serial.print(in1Pin_);
  Serial.print(", IN2 GPIO");
  Serial.println(in2Pin_);
  return true;
}

uint8_t MotorDriver::speedToPwm(int speedPercent) {
  const int magnitude = abs(speedPercent);
  // Convert 0-100% to 0-255 with integer rounding.
  return static_cast<uint8_t>((magnitude * 255 + 50) / 100);
}

void MotorDriver::setSpeed(int speedPercent) {
  speedPercent = constrain(speedPercent, -100, 100);

  output_.speedPercent = static_cast<int8_t>(speedPercent);
  output_.in1Pwm = 0;
  output_.in2Pwm = 0;

  if (speedPercent > 0) {
    output_.direction = MotorDirection::FORWARD;
    output_.in1Pwm = speedToPwm(speedPercent);
  } else if (speedPercent < 0) {
    output_.direction = MotorDirection::REVERSE;
    output_.in2Pwm = speedToPwm(speedPercent);
  } else {
    output_.direction = MotorDirection::COAST;
  }

  applyOutput();
}

void MotorDriver::stop() {
  output_.direction = MotorDirection::COAST;
  output_.in1Pwm = 0;
  output_.in2Pwm = 0;
  output_.speedPercent = 0;
  applyOutput();
}

void MotorDriver::applyOutput() {
  if (!initialized_) {
    return;
  }

  ledcWrite(in1Pin_, output_.in1Pwm);
  ledcWrite(in2Pin_, output_.in2Pwm);
}

const MotorOutput& MotorDriver::getOutput() const {
  return output_;
}
