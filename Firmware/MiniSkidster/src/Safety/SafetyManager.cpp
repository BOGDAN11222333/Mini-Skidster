#include "SafetyManager.h"
#include "../Config/Config.h"
SafetyManager::SafetyManager(VehicleControl& vehicleControl) : vehicleControl_(vehicleControl) {}
void SafetyManager::begin() {
  phoneConnected_ = false; lastKeepAliveAt_ = 0;
  driveActive_ = armActive_ = bucketActive_ = false;
  Serial.println("[SAFETY] Phone and independent control leases ready; waiting for keepalive.");
}
void SafetyManager::stopAllForPhoneTimeout() {
  phoneConnected_ = false; driveActive_ = armActive_ = bucketActive_ = false;
  vehicleControl_.emergencyStopAll();
  Serial.println("[SAFETY] Phone timeout; all control leases cleared and movement stopped.");
}
void SafetyManager::update() {
  if (!phoneConnected_) return;
  const uint32_t now = millis();
  if (now - lastKeepAliveAt_ >= MiniSkidsterConfig::PHONE_CONNECTION_TIMEOUT_MS) {
    stopAllForPhoneTimeout(); return;
  }
  if (driveActive_ && now - driveLastRenewedAt_ >= MiniSkidsterConfig::DRIVE_LEASE_TIMEOUT_MS) {
    driveActive_ = false; vehicleControl_.stop();
    Serial.println("[SAFETY] DRIVE lease expired; motors stopped.");
  }
  if (armActive_ && now - armLastRenewedAt_ >= MiniSkidsterConfig::ARM_LEASE_TIMEOUT_MS) {
    armActive_ = false; vehicleControl_.stopArmMovement();
    Serial.println("[SAFETY] ARM lease expired; movement frozen.");
  }
  if (bucketActive_ && now - bucketLastRenewedAt_ >= MiniSkidsterConfig::BUCKET_LEASE_TIMEOUT_MS) {
    bucketActive_ = false; vehicleControl_.stopBucketMovement();
    Serial.println("[SAFETY] BUCKET lease expired; movement frozen.");
  }
}
void SafetyManager::applyKeepAliveFlag(bool requested, bool& active, uint32_t& lastRenewedAt,
    void (VehicleControl::*stopFunction)(), const char* name) {
  if (!active) return;
  if (!requested) {
    (vehicleControl_.*stopFunction)(); active = false;
    Serial.print("[SAFETY] "); Serial.print(name);
    Serial.println(" released by keepalive state; movement stopped.");
  } else lastRenewedAt = millis();
}
void SafetyManager::onKeepAlive(bool driveRequested, bool armRequested, bool bucketRequested) {
  const uint32_t now = millis(); bool deadlineExpired = false;
  if (phoneConnected_ && now - lastKeepAliveAt_ >= MiniSkidsterConfig::PHONE_CONNECTION_TIMEOUT_MS) {
    stopAllForPhoneTimeout(); deadlineExpired = true;
  }
  const bool wasDisconnected = !phoneConnected_;
  phoneConnected_ = true; lastKeepAliveAt_ = now;
  if (!deadlineExpired) {
    applyKeepAliveFlag(driveRequested, driveActive_, driveLastRenewedAt_, &VehicleControl::stop, "DRIVE");
    applyKeepAliveFlag(armRequested, armActive_, armLastRenewedAt_, &VehicleControl::stopArmMovement, "ARM");
    applyKeepAliveFlag(bucketRequested, bucketActive_, bucketLastRenewedAt_, &VehicleControl::stopBucketMovement, "BUCKET");
  }
  if (wasDisconnected) Serial.println("[SAFETY] Phone keepalive received; connection marked CONNECTED.");
}
bool SafetyManager::isPhoneConnected() const { return phoneConnected_; }
void SafetyManager::setDriveActive(bool active) { driveActive_ = active; if (active) driveLastRenewedAt_ = millis(); }
void SafetyManager::setArmActive(bool active) { armActive_ = active; if (active) armLastRenewedAt_ = millis(); }
void SafetyManager::setBucketActive(bool active) { bucketActive_ = active; if (active) bucketLastRenewedAt_ = millis(); }
