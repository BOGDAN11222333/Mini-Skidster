#pragma once
#include <Arduino.h>
#include "../Vehicle/VehicleControl.h"
class SafetyManager {
public:
  explicit SafetyManager(VehicleControl& vehicleControl);
  void begin();
  void update();
  void onKeepAlive();
  bool isPhoneConnected() const;
private:
  VehicleControl& vehicleControl_;
  bool phoneConnected_ = false;
  uint32_t lastKeepAliveAt_ = 0;
};
