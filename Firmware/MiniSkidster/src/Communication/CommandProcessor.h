#pragma once

#include <Arduino.h>

#include "../Vehicle/VehicleControl.h"

class WiFiManager;

// Decodes OLIVER-compatible COMMAND:DATA payloads and dispatches validated
// vehicle commands. The vehicle layer currently updates software states only.
class CommandProcessor {
public:
  void setWiFiManager(WiFiManager* manager);
  String processCommand(const String& payload);
  String processProvisioningCommand(const String& payload);

private:
  WiFiManager* wifiManager_ = nullptr;
  VehicleControl vehicleControl_;

  bool parseInteger(const String& text, int& value) const;
};
