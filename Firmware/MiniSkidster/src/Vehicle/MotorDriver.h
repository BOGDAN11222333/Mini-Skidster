#pragma once

#include <Arduino.h>

// Controls one DRV8833 H-bridge channel.
// ESP32 Arduino Core 3.x LEDC PWM is used on both input pins.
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
  bool begin(uint8_t in1Pin, uint8_t in2Pin);
  void setSpeed(int speedPercent);
  void stop();

  const MotorOutput& getOutput() const;

private:
  MotorOutput output_;
  uint8_t in1Pin_ = 0;
  uint8_t in2Pin_ = 0;
  bool initialized_ = false;

  static uint8_t speedToPwm(int speedPercent);
  void applyOutput();
};
