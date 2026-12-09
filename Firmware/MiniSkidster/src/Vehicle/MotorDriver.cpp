#include "MotorDriver.h"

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
}

void MotorDriver::stop() {
  output_.direction = MotorDirection::COAST;
  output_.in1Pwm = 0;
  output_.in2Pwm = 0;
  output_.speedPercent = 0;
}

const MotorOutput& MotorDriver::getOutput() const {
  return output_;
}
