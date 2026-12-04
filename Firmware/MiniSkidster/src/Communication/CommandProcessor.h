#pragma once

#include <Arduino.h>

class WiFiManager;

// Decodes OLIVER-compatible COMMAND:DATA payloads.
// Vehicle commands are validated only at this stage; hardware outputs remain
// inactive until the vehicle-control modules are implemented.
class CommandProcessor {
public:
  void setWiFiManager(WiFiManager* manager);
  String processCommand(const String& payload) const;
  String processProvisioningCommand(const String& payload) const;

private:
  WiFiManager* wifiManager_ = nullptr;

  bool parseInteger(const String& text, int& value) const;
};
