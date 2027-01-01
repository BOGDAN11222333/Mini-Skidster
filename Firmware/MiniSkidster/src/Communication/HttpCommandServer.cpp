#include "HttpCommandServer.h"

#include <WiFi.h>

#include "CommandProcessor.h"
#include "WiFiManager.h"
#include "../Config/Config.h"

HttpCommandServer::HttpCommandServer(CommandProcessor& commandProcessor,
                                     WiFiManager& wifiManager)
    : commandProcessor_(commandProcessor),
      wifiManager_(wifiManager),
      server_(80) {}

void HttpCommandServer::begin() {
  if (routesRegistered_) {
    return;
  }

  server_.on("/command", HTTP_POST, [this]() {
    handleCommand();
  });

  server_.on("/status", HTTP_GET, [this]() {
    handleStatus();
  });

  server_.on("/keepalive", HTTP_POST, [this]() {
    handleKeepAlive();
  });

  server_.on("/debug-log", HTTP_POST, [this]() {
    handleDebugLog();
  });

  server_.onNotFound([this]() {
    handleNotFound();
  });

  routesRegistered_ = true;
  Serial.println("[HTTP] Routes registered: POST /command, POST /keepalive, GET /status, POST /debug-log");
  Serial.println("[HTTP] Server will start after Wi-Fi connects.");
}

void HttpCommandServer::update() {
  if (!routesRegistered_) {
    return;
  }

  if (wifiManager_.isConnected()) {
    if (!serverStarted_) {
      server_.begin();
      serverStarted_ = true;
      Serial.println("[HTTP] Server started on port 80.");
      Serial.print("[HTTP] Control URL: http://");
      Serial.print(WiFi.localIP());
      Serial.println("/command");
    }

    server_.handleClient();
    return;
  }

  if (serverStarted_) {
    server_.stop();
    serverStarted_ = false;
    Serial.println("[HTTP] Wi-Fi disconnected; HTTP server stopped.");
  }
}

void HttpCommandServer::handleCommand() {
  if (!server_.hasArg("plain")) {
    server_.send(400, "text/plain", "ERROR|MISSING_BODY");
    return;
  }

  String frame = server_.arg("plain");
  frame.trim();

  if (frame.length() < 3 || frame.length() > 128 ||
      frame[0] != '<' || frame[frame.length() - 1] != '>' ||
      frame.indexOf('<', 1) >= 0 ||
      frame.indexOf('>', 1) != static_cast<int>(frame.length() - 1)) {
    server_.send(400, "text/plain", "ERROR|INVALID_FRAME");
    Serial.println("[HTTP] Rejected malformed command frame.");
    return;
  }

  String payload = frame.substring(1, frame.length() - 1);
  payload.trim();

  if (payload.isEmpty()) {
    server_.send(400, "text/plain", "ERROR|EMPTY_COMMAND");
    return;
  }

  // Wi-Fi provisioning remains on BLE. HTTP is the vehicle-control transport.
  const int separator = payload.indexOf(':');
  String command = separator < 0 ? payload : payload.substring(0, separator);
  command.trim();

  if (command == "SCAN_WIFI" || command == "WIFI_CONNECT") {
    server_.send(403, "text/plain", "ERROR|BLE_PROVISIONING_ONLY");
    return;
  }

  // Measure arrival intervals for valid HTTP commands. This diagnostic is
  // written directly to Serial and is not added to the app debug-log payload.
  const uint32_t currentTimestampMs = millis();
  const uint32_t intervalMs = commandTimingInitialized_
                                  ? currentTimestampMs - lastCommandTimestampMs_
                                  : 0;

  lastCommandTimestampMs_ = currentTimestampMs;
  commandTimingInitialized_ = true;

  Serial.printf("[TIMING] %lu ms | %s | +%lu ms\n",
                static_cast<unsigned long>(currentTimestampMs),
                frame.c_str(),
                static_cast<unsigned long>(intervalMs));

  Serial.print("[HTTP] Command received: ");
  Serial.println(frame);

  const String response = commandProcessor_.processCommand(payload);
  const bool isError = response.startsWith("ERROR|");

  server_.send(isError ? 400 : 200, "text/plain", response);

  Serial.print("[HTTP] Command response: ");
  Serial.println(response);
}

void HttpCommandServer::handleKeepAlive() {
  if (!server_.hasArg("plain")) {
    server_.send(400, "text/plain", "ERROR|MISSING_BODY");
    return;
  }
  const String response = commandProcessor_.processKeepAlive(server_.arg("plain"));
  const bool isError = response.startsWith("ERROR|");
  server_.send(isError ? 400 : 200, "text/plain", response);
}

void HttpCommandServer::handleDebugLog() {
  if (!server_.hasArg("plain")) {
    server_.send(400, "text/plain", "ERROR|MISSING_DEBUG_LOG");
    return;
  }

  const String logText = server_.arg("plain");

  if (logText.isEmpty()) {
    server_.send(400, "text/plain", "ERROR|EMPTY_DEBUG_LOG");
    return;
  }

  // Keep diagnostic uploads bounded; this endpoint never executes commands.
  if (logText.length() > 4096) {
    server_.send(413, "text/plain", "ERROR|DEBUG_LOG_TOO_LARGE");
    Serial.println("[DEBUG LOG] Rejected: payload exceeds 4096 bytes.");
    return;
  }

  Serial.println();
  Serial.println("========== APP DEBUG LOG BEGIN ==========");
  Serial.print(logText);
  if (!logText.endsWith("\n")) Serial.println();
  Serial.println("=========== APP DEBUG LOG END ===========");
  Serial.print("[DEBUG LOG] Received ");
  Serial.print(logText.length());
  Serial.println(" bytes.");

  server_.send(200, "text/plain",
               "DEBUG_LOG_RECEIVED|" + String(logText.length()));
}

void HttpCommandServer::handleStatus() {
  String response;
  response.reserve(160);

  response += "MINISKIDSTER_STATUS\n";
  response += "WIFI=CONNECTED\n";
  response += "IP=" + WiFi.localIP().toString() + "\n";
  response += "RSSI=" + String(WiFi.RSSI()) + " dBm\n";
  response += "FIRMWARE=";
  response += MINISKIDSTER_FIRMWARE_VERSION;
  response += "\n";
  response += "CONTROL=HTTP";

  server_.send(200, "text/plain", response);

  Serial.println("[HTTP] GET /status");
}

void HttpCommandServer::handleNotFound() {
  server_.send(404, "text/plain", "ERROR|NOT_FOUND");
}
