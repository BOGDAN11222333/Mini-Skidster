#include "WiFiManager.h"

#include <WiFi.h>

namespace {

const char* wifiStatusName(wl_status_t status) {
  switch (status) {
    case WL_IDLE_STATUS: return "IDLE";
    case WL_NO_SSID_AVAIL: return "NO_SSID_AVAIL";
    case WL_SCAN_COMPLETED: return "SCAN_COMPLETED";
    case WL_CONNECTED: return "CONNECTED";
    case WL_CONNECT_FAILED: return "CONNECT_FAILED";
    case WL_CONNECTION_LOST: return "CONNECTION_LOST";
    case WL_DISCONNECTED: return "DISCONNECTED";
    default: return "UNKNOWN";
  }
}

}  // namespace

WiFiManager::WiFiManager(BLEManager& bleManager)
    : bleManager_(bleManager) {}

void WiFiManager::begin() {
  Serial.println();
  Serial.println("[WIFI] Initializing Wi-Fi station mode...");

  // Register diagnostic event logging once during startup.
  WiFi.onEvent([](WiFiEvent_t event, WiFiEventInfo_t info) {
    switch (event) {
      case ARDUINO_EVENT_WIFI_STA_START:
        Serial.println("[WIFI][EVENT] STA_START");
        break;

      case ARDUINO_EVENT_WIFI_STA_STOP:
        Serial.println("[WIFI][EVENT] STA_STOP");
        break;

      case ARDUINO_EVENT_WIFI_STA_CONNECTED:
        Serial.print("[WIFI][EVENT] STA_CONNECTED. Channel: ");
        Serial.println(info.wifi_sta_connected.channel);
        break;

      case ARDUINO_EVENT_WIFI_STA_GOT_IP:
        Serial.print("[WIFI][EVENT] GOT_IP: ");
        Serial.println(WiFi.localIP());
        break;

      case ARDUINO_EVENT_WIFI_STA_DISCONNECTED:
        Serial.print("[WIFI][EVENT] STA_DISCONNECTED. Reason code: ");
        Serial.println(info.wifi_sta_disconnected.reason);
        break;

      case ARDUINO_EVENT_WIFI_STA_LOST_IP:
        Serial.println("[WIFI][EVENT] STA_LOST_IP");
        break;

      default:
        break;
    }
  });

  WiFi.mode(WIFI_STA);
  WiFi.setAutoReconnect(false);
  WiFi.disconnect();

  state_ = State::WAITING_FOR_REQUEST;
  stateStartedAt_ = millis();
  lastStatusLogAt_ = 0;
  retryCount_ = 0;
  connectionRequested_ = false;

  Serial.println("[WIFI] Ready. App can request a scan.");
}

String WiFiManager::requestScan() {
  // A new scan request always takes priority over an existing connection,
  // connection attempt, or scheduled automatic retry.
  connectionRequested_ = false;
  retryCount_ = 0;

  // If a scan is already running, let it finish before starting its replacement.
  // This avoids asking the ESP32 Wi-Fi driver to run two scans simultaneously.
  if (state_ == State::SCANNING) {
    scanRestartPending_ = true;
  } else {
    scanRestartPending_ = false;
    state_ = State::SCAN_REQUESTED;
  }
  stateStartedAt_ = millis();

  Serial.println("[WIFI] Fresh scan requested; current connection/retry will be cancelled.");
  return "WIFI_SCAN_STARTED";
}

String WiFiManager::requestConnection(const String& ssid,
                                      const String& password) {
  if (state_ != State::WAITING_FOR_REQUEST && state_ != State::FAILED) {
    return "WIFI_CONNECT_BUSY";
  }

  if (ssid.isEmpty() || ssid.length() > 32 || password.length() > 63) {
    return "ERROR|INVALID_WIFI_CREDENTIALS";
  }

  ssid_ = ssid;
  password_ = password;
  connectionRequested_ = true;
  retryCount_ = 0;
  state_ = State::WAITING_FOR_REQUEST;

  Serial.print("[WIFI] Credentials accepted for SSID: ");
  Serial.println(ssid_);
  return "WIFI_CONNECT_REQUESTED";
}

void WiFiManager::update() {
  switch (state_) {
    case State::WAITING_FOR_REQUEST:
      if (connectionRequested_) {
        connectionRequested_ = false;
        startConnection(false);
      }
      break;

    case State::SCAN_REQUESTED:
      startScan();
      break;

    case State::SCANNING:
      updateScan();
      break;

    case State::CONNECTING: {
      const wl_status_t status = WiFi.status();

      if (status == WL_CONNECTED) {
        reportConnected();
      } else {
        const unsigned long now = millis();
        if (now - lastStatusLogAt_ >= STATUS_LOG_INTERVAL_MS) {
          Serial.print("[WIFI] Connection status: ");
          Serial.print(static_cast<int>(status));
          Serial.print(" (");
          Serial.print(wifiStatusName(status));
          Serial.println(")");
          lastStatusLogAt_ = now;
        }

        if (now - stateStartedAt_ >= CONNECT_TIMEOUT_MS) {
          scheduleRetry("CONNECT_TIMEOUT");
        }
      }
      break;
    }

    case State::CONNECTED:
      if (WiFi.status() != WL_CONNECTED) {
        Serial.println("[WIFI] Connection lost.");
        bleManager_.sendResponse("<WIFI_DISCONNECTED>");
        scheduleRetry("CONNECTION_LOST");
      }
      break;

    case State::WAITING_TO_RETRY:
      if (millis() - stateStartedAt_ >= RETRY_INTERVAL_MS) {
        startConnection(true);
      }
      break;

    case State::FAILED:
      // A new explicit WIFI_CONNECT command can start another attempt.
      break;
  }
}

void WiFiManager::startScan() {
  // Stop station activity without erasing saved credentials from NVS.
  WiFi.disconnect(false, false);
  WiFi.scanDelete();

  // Inform the app that the previous Wi-Fi session is no longer active.
  bleManager_.sendResponse("<WIFI_DISCONNECTED>");

  const int16_t result = WiFi.scanNetworks(true, false);
  if (result == WIFI_SCAN_FAILED) {
    Serial.println("[WIFI] Could not start asynchronous scan.");
    bleManager_.sendResponse("<WIFI_LIST_START>");
    bleManager_.sendResponse("<WIFI_LIST_END>");
    state_ = State::WAITING_FOR_REQUEST;
    return;
  }

  state_ = State::SCANNING;
  stateStartedAt_ = millis();

  Serial.println("[WIFI] Previous connection stopped. Fresh asynchronous scan started.");
}

void WiFiManager::updateScan() {
  const int16_t result = WiFi.scanComplete();

  if (result == WIFI_SCAN_RUNNING) {
    return;
  }

  if (result == WIFI_SCAN_FAILED) {
    Serial.println("[WIFI] Network scan failed.");
    bleManager_.sendResponse("<WIFI_LIST_START>");
    bleManager_.sendResponse("<WIFI_LIST_END>");
    WiFi.scanDelete();
    if (scanRestartPending_) {
      scanRestartPending_ = false;
      state_ = State::SCAN_REQUESTED;
    } else {
      state_ = State::WAITING_FOR_REQUEST;
    }
    return;
  }

  if (scanRestartPending_) {
    Serial.println("[WIFI] Discarding previous scan results; restarting requested scan.");
    WiFi.scanDelete();
    scanRestartPending_ = false;
    state_ = State::SCAN_REQUESTED;
    return;
  }

  reportScanResults(result);
  WiFi.scanDelete();
  state_ = State::WAITING_FOR_REQUEST;
}

void WiFiManager::reportScanResults(int16_t networkCount) {
  const uint8_t reportedCount =
      networkCount > MAX_REPORTED_NETWORKS
          ? MAX_REPORTED_NETWORKS
          : static_cast<uint8_t>(networkCount);

  Serial.print("[WIFI] Scan complete. Networks found: ");
  Serial.println(networkCount);

  // These message names and payloads match the existing MIT App Inventor
  // receive parser: clear list, append each WIFI value, then finish the list.
  bleManager_.sendResponse("<WIFI_LIST_START>");

  for (uint8_t i = 0; i < reportedCount; ++i) {
    const String ssid = WiFi.SSID(i);
    if (ssid.isEmpty()) {
      continue;
    }

    Serial.print("[WIFI] Network found: ");
    Serial.print(ssid);
    Serial.print(" (");
    Serial.print(WiFi.RSSI(i));
    Serial.println(" dBm)");

    bleManager_.sendResponse("<WIFI:" + ssid + "," + String(WiFi.RSSI(i)) + ">");
  }

  bleManager_.sendResponse("<WIFI_LIST_END>");
}

bool WiFiManager::isConnected() const {
  return state_ == State::CONNECTED && WiFi.status() == WL_CONNECTED;
}

void WiFiManager::startConnection(bool isRetry) {
  if (ssid_.isEmpty()) {
    Serial.println("[WIFI] Cannot connect: SSID is empty.");
    state_ = State::WAITING_FOR_REQUEST;
    return;
  }

  if (isRetry) {
    ++retryCount_;
    Serial.print("[WIFI] Reconnection attempt ");
    Serial.print(retryCount_);
    Serial.print("/");
    Serial.println(MAX_RETRIES);
  } else {
    Serial.println("[WIFI] Starting connection...");
    bleManager_.sendResponse("<WIFI_CONNECTING>");
  }

  Serial.print("[WIFI] Connecting to SSID: ");
  Serial.println(ssid_);

  // Diagnostic experiment: fully restart the station interface before
  // every initial connection and retry. This tests whether the Wi-Fi driver
  // has been left in an unexpected state by a previous scan/connection attempt.
  Serial.println("[WIFI] Restarting station interface before connection...");

  // No scan should be active here: connection requests are accepted only after
  // scan completion. Delete any retained scan results before restarting.
  WiFi.scanDelete();

  // Stop the current station session without erasing saved credentials.
  WiFi.disconnect(false, false);
  WiFi.mode(WIFI_OFF);
  delay(200);

  const bool stationModeEnabled = WiFi.mode(WIFI_STA);
  delay(200);
  WiFi.setAutoReconnect(false);

  Serial.print("[WIFI] Station mode restart: ");
  Serial.println(stationModeEnabled ? "OK" : "FAILED");
  Serial.print("[WIFI] Status after restart: ");
  Serial.print(static_cast<int>(WiFi.status()));
  Serial.print(" (");
  Serial.print(wifiStatusName(WiFi.status()));
  Serial.println(")");

  const wl_status_t beginStatus = WiFi.begin(ssid_.c_str(), password_.c_str());

  Serial.print("[WIFI] WiFi.begin() returned: ");
  Serial.print(static_cast<int>(beginStatus));
  Serial.print(" (");
  Serial.print(wifiStatusName(beginStatus));
  Serial.println(")");

  state_ = State::CONNECTING;
  stateStartedAt_ = millis();
  lastStatusLogAt_ = 0;
}

void WiFiManager::scheduleRetry(const String& reason) {
  WiFi.disconnect();

  if (retryCount_ >= MAX_RETRIES) {
    state_ = State::FAILED;
    Serial.print("[WIFI] Connection failed. Reason: ");
    Serial.println(reason);
    bleManager_.sendResponse("<WIFI_FAILED>");
    return;
  }

  state_ = State::WAITING_TO_RETRY;
  stateStartedAt_ = millis();

  Serial.print("[WIFI] ");
  Serial.print(reason);
  Serial.print(". Retrying in ");
  Serial.print(RETRY_INTERVAL_MS / 1000);
  Serial.println(" seconds.");

  bleManager_.sendResponse("<WIFI_RETRYING>");
}

void WiFiManager::reportConnected() {
  state_ = State::CONNECTED;
  retryCount_ = 0;

  const String ipAddress = WiFi.localIP().toString();

  Serial.println("[WIFI] Connected successfully.");
  Serial.print("[WIFI] IP address: ");
  Serial.println(ipAddress);
  Serial.print("[WIFI] Signal strength: ");
  Serial.print(WiFi.RSSI());
  Serial.println(" dBm");

  bleManager_.sendResponse("<WIFI_CONNECTED:" + ipAddress + ">");
}
