#include "SafetyManager.h"
#include "../Config/Config.h"
SafetyManager::SafetyManager(VehicleControl& vehicleControl) : vehicleControl_(vehicleControl) {}
void SafetyManager::begin() {
  phoneConnected_ = false; lastKeepAliveAt_ = 0; hasKeepAliveTimestamp_ = false;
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
  const uint32_t phoneElapsed = now - lastKeepAliveAt_;
  if (phoneElapsed >= MiniSkidsterConfig::PHONE_CONNECTION_TIMEOUT_MS) {
    Serial.print("[SAFETY] Phone timeout detected; elapsed since last keepalive = ");
    Serial.print(phoneElapsed); Serial.println(" ms.");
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
  const uint32_t now = millis();
  const bool wasConnected = phoneConnected_;
  const uint32_t interval = now - lastKeepAliveAt_;
  bool deadlineExpired = false;
  if (phoneConnected_ && interval >= MiniSkidsterConfig::PHONE_CONNECTION_TIMEOUT_MS) {
    Serial.print("[SAFETY] Phone timeout detected on keepalive; elapsed since previous keepalive = ");
    Serial.print(interval); Serial.println(" ms.");
    stopAllForPhoneTimeout(); deadlineExpired = true;
  }
  Serial.print("[SAFETY] Keepalive received at "); Serial.print(now); Serial.print(" ms");
  if (hasKeepAliveTimestamp_) {
    Serial.print("; interval since previous keepalive = "); Serial.print(interval); Serial.println(" ms.");
  } else {
    Serial.println("; first keepalive timestamp.");
  }
  const bool wasDisconnected = !phoneConnected_;
  phoneConnected_ = true; lastKeepAliveAt_ = now; hasKeepAliveTimestamp_ = true;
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
