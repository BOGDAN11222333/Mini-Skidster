#pragma once
#include <Arduino.h>
#include "../Vehicle/VehicleControl.h"
#include "../Safety/SafetyManager.h"
class WiFiManager;
class CommandProcessor {
public:
  CommandProcessor();
  bool begin();
  void update();
  void setWiFiManager(WiFiManager* manager);
  String processCommand(const String& payload);
  String processProvisioningCommand(const String& payload);
  String processKeepAlive(const String& body);
  bool isPhoneConnected() const;
private:
  WiFiManager* wifiManager_ = nullptr;
  VehicleControl vehicleControl_;
  SafetyManager safetyManager_;
  bool parseInteger(const String& text, int& value) const;
};
