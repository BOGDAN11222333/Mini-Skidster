#pragma once
#include <Arduino.h>
#include "../Vehicle/VehicleControl.h"
class SafetyManager {
public:
  explicit SafetyManager(VehicleControl& vehicleControl);
  void begin();
  void update();
  void onKeepAlive(bool driveRequested, bool armRequested, bool bucketRequested);
  bool isPhoneConnected() const;
  void setDriveActive(bool active);
  void setArmActive(bool active);
  void setBucketActive(bool active);
private:
  void stopAllForPhoneTimeout();
  void applyKeepAliveFlag(bool requested, bool& active, uint32_t& lastRenewedAt,
                          void (VehicleControl::*stopFunction)(), const char* name);
  VehicleControl& vehicleControl_;
  bool phoneConnected_ = false;
  uint32_t lastKeepAliveAt_ = 0;
  bool hasKeepAliveTimestamp_ = false;
  bool driveActive_ = false, armActive_ = false, bucketActive_ = false;
  uint32_t driveLastRenewedAt_ = 0, armLastRenewedAt_ = 0, bucketLastRenewedAt_ = 0;
};
