#pragma once
#include <Arduino.h>
#include "../Vehicle/VehicleControl.h"
class WiFiManager;
class CommandProcessor {
public:
  bool begin();
  void update();
  void setWiFiManager(WiFiManager* manager);
  String processCommand(const String& payload);
  String processKeepAlive(const String& payload);
  String processProvisioningCommand(const String& payload);
private:
  WiFiManager* wifiManager_ = nullptr;
  VehicleControl vehicleControl_;
  bool keepAliveDriveActive_ = false;
  bool keepAliveArmActive_ = false;
  bool keepAliveBucketActive_ = false;
  bool parseInteger(const String& text, int& value) const;
};