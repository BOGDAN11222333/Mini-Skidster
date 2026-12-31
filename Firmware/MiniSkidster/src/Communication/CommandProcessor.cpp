#include "CommandProcessor.h"
#include "WiFiManager.h"
CommandProcessor::CommandProcessor()
    : safetyManager_(vehicleControl_) {}
bool CommandProcessor::begin() {
  const bool vehicleReady = vehicleControl_.begin();
  safetyManager_.begin();
  return vehicleReady;
}
void CommandProcessor::update() {
  safetyManager_.update();
  vehicleControl_.update();
}
void CommandProcessor::setWiFiManager(WiFiManager* manager) {
  wifiManager_ = manager;
}
String CommandProcessor::processKeepAlive(const String& body) {
  String fields = body; fields.trim();
  const int firstComma = fields.indexOf(',');
  const int secondComma = firstComma < 0 ? -1 : fields.indexOf(',', firstComma + 1);
  if (firstComma < 0 || secondComma < 0 || fields.indexOf(',', secondComma + 1) >= 0)
    return "ERROR|INVALID_KEEPALIVE_BODY";
  const String driveField = fields.substring(0, firstComma);
  const String armField = fields.substring(firstComma + 1, secondComma);
  const String bucketField = fields.substring(secondComma + 1);
  if ((driveField != "DRIVE=0" && driveField != "DRIVE=1") ||
      (armField != "ARM=0" && armField != "ARM=1") ||
      (bucketField != "BUCKET=0" && bucketField != "BUCKET=1"))
    return "ERROR|INVALID_KEEPALIVE_BODY";
  safetyManager_.onKeepAlive(driveField == "DRIVE=1", armField == "ARM=1", bucketField == "BUCKET=1");
  return "KEEPALIVE|CONNECTED";
}
bool CommandProcessor::isPhoneConnected() const {
  return safetyManager_.isPhoneConnected();
}
String CommandProcessor::processProvisioningCommand(const String& payload) {
  String command = payload;
  const int separator = command.indexOf(':');
  if (separator >= 0) command = command.substring(0, separator);
  command.trim();
  if (command != "SCAN_WIFI" && command != "WIFI_CONNECT") return "ERROR|BLE_PROVISIONING_ONLY";
  return processCommand(payload);
}
String CommandProcessor::processCommand(const String& payload) {
  String command = payload, data;
  command.trim();
  // Keep the OLIVER parser convention: split at the first colon.
  const int separator = command.indexOf(':');
  if (separator >= 0) {
    data = command.substring(separator + 1);
    command = command.substring(0, separator);
    command.trim(); data.trim();
  }
  Serial.print("[CMD] Command: "); Serial.println(command);
  Serial.print("[CMD] Data: "); Serial.println(data);
  if (command == "PING") return data.isEmpty() ? "PONG" : "ERROR|INVALID_FORMAT";
  if (command == "ECHO") return "ECHO|" + data;
  if (command == "STOP") {
    if (!data.isEmpty()) return "ERROR|INVALID_FORMAT";
    vehicleControl_.stop();
    safetyManager_.setDriveActive(false);
    return "PARSED|STOP";
  }
  if (command == "HEARTBEAT") return "ERROR|USE_KEEPALIVE";
  if (command == "STATUS") return data.isEmpty() ? "PARSED|STATUS" : "ERROR|INVALID_FORMAT";
  if (command == "SCAN_WIFI") {
    if (!data.isEmpty()) return "ERROR|INVALID_FORMAT";
    if (wifiManager_ == nullptr) return "ERROR|WIFI_MANAGER_UNAVAILABLE";
    return wifiManager_->requestScan();
  }
  if (command == "WIFI_CONNECT") {
    if (wifiManager_ == nullptr) return "ERROR|WIFI_MANAGER_UNAVAILABLE";
    const int comma = data.indexOf(',');
    if (comma <= 0) return "ERROR|INVALID_WIFI_CREDENTIALS";
    const String ssid = data.substring(0, comma);
    const String password = data.substring(comma + 1);
    if (ssid.isEmpty()) return "ERROR|INVALID_WIFI_CREDENTIALS";
    return wifiManager_->requestConnection(ssid, password);
  }
  if (command == "DRIVE") {
    const int comma = data.indexOf(',');
    int leftSpeed = 0, rightSpeed = 0;
    if (comma < 0) {
      if (!parseInteger(data, leftSpeed)) return "ERROR|INVALID_FORMAT";
      rightSpeed = leftSpeed;
    } else {
      if (data.indexOf(',', comma + 1) >= 0) return "ERROR|INVALID_FORMAT";
      if (!parseInteger(data.substring(0, comma), leftSpeed) ||
          !parseInteger(data.substring(comma + 1), rightSpeed)) return "ERROR|INVALID_FORMAT";
    }
    if (leftSpeed < -100 || leftSpeed > 100 || rightSpeed < -100 || rightSpeed > 100)
      return "ERROR|INVALID_PARAMETER";
    if ((leftSpeed != 0 || rightSpeed != 0) && !safetyManager_.isPhoneConnected())
      return "ERROR|PHONE_DISCONNECTED";
    vehicleControl_.setDriveSpeeds(leftSpeed, rightSpeed);
    safetyManager_.setDriveActive(leftSpeed != 0 || rightSpeed != 0);
    return "PARSED|DRIVE|" + String(leftSpeed) + "|" + String(rightSpeed);
  }
  if (command == "ARM_MOVE" || command == "BUCKET_MOVE") {
    if (data != "UP" && data != "DOWN") return "ERROR|INVALID_PARAMETER";
    if (!safetyManager_.isPhoneConnected()) return "ERROR|PHONE_DISCONNECTED";
    const bool up = data == "UP";
    const bool ok = command == "ARM_MOVE" ? vehicleControl_.startArmMovement(up)
                                           : vehicleControl_.startBucketMovement(up);
    if (!ok) return "ERROR|SERVO_ATTACH_FAILED";
    if (command == "ARM_MOVE") safetyManager_.setArmActive(true);
    else safetyManager_.setBucketActive(true);
    return "PARSED|" + command + "|" + data;
  }
  if (command == "ARM_STOP" || command == "BUCKET_STOP") {
    if (!data.isEmpty()) return "ERROR|INVALID_FORMAT";
    if (command == "ARM_STOP") { vehicleControl_.stopArmMovement(); safetyManager_.setArmActive(false); }
    else { vehicleControl_.stopBucketMovement(); safetyManager_.setBucketActive(false); }
    return "PARSED|" + command;
  }
  // Direct angle commands are retained for diagnostics, but require a live phone link.
  if (command == "ARM" || command == "BUCKET") {
    int angle = 0;
    if (!parseInteger(data, angle)) return "ERROR|INVALID_FORMAT";
    if (angle < 0 || angle > 180) return "ERROR|INVALID_PARAMETER";
    if (!safetyManager_.isPhoneConnected()) return "ERROR|PHONE_DISCONNECTED";
    const bool ok = command == "ARM" ? vehicleControl_.setArmAngle(angle)
                                     : vehicleControl_.setBucketAngle(angle);
    if (!ok) return "ERROR|SERVO_ATTACH_FAILED";
    if (command == "ARM") safetyManager_.setArmActive(false);
    else safetyManager_.setBucketActive(false);
    return "PARSED|" + command + "|" + String(angle);
  }
  return "ERROR|UNKNOWN_COMMAND";
}
bool CommandProcessor::parseInteger(const String& text, int& value) const {
  String number = text; number.trim();
  if (number.isEmpty() || number.length() > 4) return false;
  size_t index = 0;
  if (number[0] == '-') { if (number.length() == 1) return false; index = 1; }
  for (; index < number.length(); ++index)
    if (number[index] < '0' || number[index] > '9') return false;
  value = number.toInt();
  return true;
}
