#include "SafetyManager.h"
#include "../Config/Config.h"

SafetyManager::SafetyManager(VehicleControl& vehicleControl)
    : vehicleControl_(vehicleControl) {}

void SafetyManager::begin() {
  phoneConnected_ = false;
  lastKeepAliveAt_ = 0;
  Serial.println("[SAFETY] Phone connection supervision ready; waiting for keepalive.");
}

void SafetyManager::update() {
  if (!phoneConnected_) {
    return;
  }

  const uint32_t now = millis();
  if (now - lastKeepAliveAt_ < MiniSkidsterConfig::PHONE_CONNECTION_TIMEOUT_MS) {
    return;
  }

  phoneConnected_ = false;
  vehicleControl_.emergencyStopAll();
  Serial.println("[SAFETY] Phone connection timeout; all active movement stopped.");
}

void SafetyManager::onKeepAlive() {
  const uint32_t now = millis();

  // Enforce an expired deadline before accepting a late keepalive. This prevents
  // a delayed HTTP request from extending an old movement without stopping it.
  if (phoneConnected_ &&
      now - lastKeepAliveAt_ >= MiniSkidsterConfig::PHONE_CONNECTION_TIMEOUT_MS) {
    phoneConnected_ = false;
    vehicleControl_.emergencyStopAll();
    Serial.println("[SAFETY] Phone connection timeout detected on keepalive; movement stopped.");
  }

  const bool wasDisconnected = !phoneConnected_;
  phoneConnected_ = true;
  lastKeepAliveAt_ = now;

  // Refresh only controls that are already active. This never starts movement.
  vehicleControl_.refreshActiveControlTimeouts();

  if (wasDisconnected) {
    Serial.println("[SAFETY] Phone keepalive received; connection marked CONNECTED.");
  }
}

bool SafetyManager::isPhoneConnected() const {
  return phoneConnected_;
}
