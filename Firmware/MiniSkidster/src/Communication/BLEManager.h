#pragma once

#include <Arduino.h>

class CommandProcessor;
class WiFiManager;

// Handles BLE discovery and Wi-Fi provisioning transport.
class BLEManager {
public:
  explicit BLEManager(CommandProcessor& commandProcessor);

  bool begin();
  bool isConnected() const;

  void setWiFiManager(WiFiManager* manager);

  bool hasWiFiCredentials() const;
  String getProvisionedSSID() const;
  String getProvisionedPassword() const;

  void sendTestNotification();
  void sendResponse(const String& payload);

private:
  CommandProcessor& commandProcessor_;
};
