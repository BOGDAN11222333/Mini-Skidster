#include "CommandProcessor.h"
#include "WiFiManager.h"
bool CommandProcessor::begin() { return vehicleControl_.begin(); }
void CommandProcessor::update() { vehicleControl_.update(); }
void CommandProcessor::setWiFiManager(WiFiManager* manager) { wifiManager_ = manager; }

String CommandProcessor::processProvisioningCommand(const String& payload) {
  String command = payload;
  const int separator = command.indexOf(':');
  if (separator >= 0) command = command.substring(0, separator);
  command.trim();
  if (command != "SCAN_WIFI" && command != "WIFI_CONNECT") return "ERROR|BLE_PROVISIONING_ONLY";
  return processCommand(payload);
}

String CommandProcessor::processKeepAlive(const String& payload) {
  String input = payload;
  input.trim();
  const int first = input.indexOf(',');
  const int second = first < 0 ? -1 : input.indexOf(',', first + 1);
  if (first < 0 || second < 0 || input.indexOf(',', second + 1) >= 0)
    return "ERROR|INVALID_KEEPALIVE";

  String fields[3] = {input.substring(0, first), input.substring(first + 1, second), input.substring(second + 1)};
  const char* keys[3] = {"DRIVE", "ARM", "BUCKET"};
  bool active[3] = {false, false, false};
  for (int i = 0; i < 3; ++i) {
    fields[i].trim();
    const int equals = fields[i].indexOf('=');
    if (equals <= 0) return "ERROR|INVALID_KEEPALIVE";
    String key = fields[i].substring(0, equals);
    String value = fields[i].substring(equals + 1);
    key.trim(); value.trim();
    if (key != keys[i] || (value != "0" && value != "1")) return "ERROR|INVALID_KEEPALIVE";
    active[i] = value == "1";
  }

  // Stop each control only on an active-to-inactive transition.
  if (!active[0] && keepAliveDriveActive_) processCommand("STOP");
  if (!active[1] && keepAliveArmActive_) processCommand("ARM_STOP");
  if (!active[2] && keepAliveBucketActive_) processCommand("BUCKET_STOP");

  keepAliveDriveActive_ = active[0];
  keepAliveArmActive_ = active[1];
  keepAliveBucketActive_ = active[2];

  // Renew safety timeouts while at least one control is held.
  if (active[0] || active[1] || active[2]) processCommand("HEARTBEAT");
  return "KEEPALIVE_OK";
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
    return "PARSED|STOP";
  }
  if (command == "HEARTBEAT") {
    if (!data.isEmpty()) return "ERROR|INVALID_FORMAT";
    vehicleControl_.refreshActiveControlTimeouts();
    return "PARSED|HEARTBEAT";
  }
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
    vehicleControl_.setDriveSpeeds(leftSpeed, rightSpeed);
    return "PARSED|DRIVE|" + String(leftSpeed) + "|" + String(rightSpeed);
  }
  if (command == "ARM_MOVE" || command == "BUCKET_MOVE") {
    if (data != "UP" && data != "DOWN") return "ERROR|INVALID_PARAMETER";
    const bool up = data == "UP";
    const bool ok = command == "ARM_MOVE" ? vehicleControl_.startArmMovement(up)
                                           : vehicleControl_.startBucketMovement(up);
    if (!ok) return "ERROR|SERVO_ATTACH_FAILED";
    return "PARSED|" + command + "|" + data;
  }
  if (command == "ARM_STOP" || command == "BUCKET_STOP") {
    if (!data.isEmpty()) return "ERROR|INVALID_FORMAT";
    if (command == "ARM_STOP") vehicleControl_.stopArmMovement();
    else vehicleControl_.stopBucketMovement();
    return "PARSED|" + command;
  }
  // Retained for controlled diagnostics/calibration; each direct angle
  // command cancels incremental movement of that same servo.
  if (command == "ARM" || command == "BUCKET") {
    int angle = 0;
    if (!parseInteger(data, angle)) return "ERROR|INVALID_FORMAT";
    if (angle < 0 || angle > 180) return "ERROR|INVALID_PARAMETER";
    const bool ok = command == "ARM" ? vehicleControl_.setArmAngle(angle)
                                     : vehicleControl_.setBucketAngle(angle);
    if (!ok) return "ERROR|SERVO_ATTACH_FAILED";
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