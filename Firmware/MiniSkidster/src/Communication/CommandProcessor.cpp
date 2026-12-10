#include "CommandProcessor.h"

#include "WiFiManager.h"

bool CommandProcessor::begin() {
  return vehicleControl_.begin();
}

void CommandProcessor::setWiFiManager(WiFiManager* manager) {
  wifiManager_ = manager;
}

String CommandProcessor::processProvisioningCommand(const String& payload) {
  String command = payload;
  const int separator = command.indexOf(':');
  if (separator >= 0) {
    command = command.substring(0, separator);
  }
  command.trim();

  if (command != "SCAN_WIFI" && command != "WIFI_CONNECT") {
    return "ERROR|BLE_PROVISIONING_ONLY";
  }

  return processCommand(payload);
}

String CommandProcessor::processCommand(const String& payload) {
  String command = payload;
  String data;
  command.trim();

  // Match OLIVER: split once at the first colon into COMMAND and DATA.
  const int separator = command.indexOf(':');
  if (separator >= 0) {
    data = command.substring(separator + 1);
    command = command.substring(0, separator);
    command.trim();
    data.trim();
  }

  Serial.print("[CMD] Command: ");
  Serial.println(command);
  Serial.print("[CMD] Data: ");
  Serial.println(data);

  if (command == "PING") {
    return data.isEmpty() ? "PONG" : "ERROR|INVALID_FORMAT";
  }

  if (command == "ECHO") {
    return "ECHO|" + data;
  }

  if (command == "STOP") {
    if (!data.isEmpty()) {
      return "ERROR|INVALID_FORMAT";
    }
    vehicleControl_.stop();
    return "PARSED|STOP";
  }

  if (command == "STATUS") {
    return data.isEmpty() ? "PARSED|STATUS" : "ERROR|INVALID_FORMAT";
  }

  if (command == "SCAN_WIFI") {
    if (!data.isEmpty()) {
      return "ERROR|INVALID_FORMAT";
    }
    if (wifiManager_ == nullptr) {
      return "ERROR|WIFI_MANAGER_UNAVAILABLE";
    }
    return wifiManager_->requestScan();
  }

  if (command == "WIFI_CONNECT") {
    if (wifiManager_ == nullptr) {
      return "ERROR|WIFI_MANAGER_UNAVAILABLE";
    }

    // Split only at the first comma so commas in the password are retained.
    const int comma = data.indexOf(',');
    if (comma <= 0) {
      return "ERROR|INVALID_WIFI_CREDENTIALS";
    }

    const String ssid = data.substring(0, comma);
    const String password = data.substring(comma + 1);
    if (ssid.isEmpty()) {
      return "ERROR|INVALID_WIFI_CREDENTIALS";
    }

    return wifiManager_->requestConnection(ssid, password);
  }

  if (command == "DRIVE") {
    const int comma = data.indexOf(',');
    int leftSpeed = 0;
    int rightSpeed = 0;

    if (comma < 0) {
      if (!parseInteger(data, leftSpeed)) {
        return "ERROR|INVALID_FORMAT";
      }
      rightSpeed = leftSpeed;
    } else {
      if (data.indexOf(',', comma + 1) >= 0) {
        return "ERROR|INVALID_FORMAT";
      }

      const String leftText = data.substring(0, comma);
      const String rightText = data.substring(comma + 1);
      if (!parseInteger(leftText, leftSpeed) ||
          !parseInteger(rightText, rightSpeed)) {
        return "ERROR|INVALID_FORMAT";
      }
    }

    if (leftSpeed < -100 || leftSpeed > 100 ||
        rightSpeed < -100 || rightSpeed > 100) {
      return "ERROR|INVALID_PARAMETER";
    }

    vehicleControl_.setDriveSpeeds(leftSpeed, rightSpeed);
    return "PARSED|DRIVE|" + String(leftSpeed) + "|" + String(rightSpeed);
  }

  if (command == "ARM" || command == "BUCKET") {
    int angle = 0;
    if (!parseInteger(data, angle)) {
      return "ERROR|INVALID_FORMAT";
    }
    if (angle < 0 || angle > 180) {
      return "ERROR|INVALID_PARAMETER";
    }

    // Servo commands remain validation-only until their modules are added.
    return "PARSED|" + command + "|" + String(angle);
  }

  return "ERROR|UNKNOWN_COMMAND";
}

bool CommandProcessor::parseInteger(const String& text, int& value) const {
  String number = text;
  number.trim();

  if (number.isEmpty() || number.length() > 4) {
    return false;
  }

  size_t index = 0;
  if (number[0] == '-') {
    if (number.length() == 1) {
      return false;
    }
    index = 1;
  }

  for (; index < number.length(); ++index) {
    if (number[index] < '0' || number[index] > '9') {
      return false;
    }
  }

  value = number.toInt();
  return true;
}
