#pragma once

#include <Arduino.h>

// Software representation of one DRV8833 H-bridge channel.
// This stage calculates the requested input PWM values only; it does not
// configure GPIO pins or write to hardware.
enum class MotorDirection : uint8_t {
  COAST,
  FORWARD,
  REVERSE
};

struct MotorOutput {
  MotorDirection direction = MotorDirection::COAST;
  uint8_t in1Pwm = 0;
  uint8_t in2Pwm = 0;
  int8_t speedPercent = 0;
};

class MotorDriver {
public:
  void setSpeed(int speedPercent);
  void stop();

  const MotorOutput& getOutput() const;

private:
  MotorOutput output_;
  static uint8_t speedToPwm(int speedPercent);
};
