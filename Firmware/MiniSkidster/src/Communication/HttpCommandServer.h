#pragma once

#include <Arduino.h>
#include <WebServer.h>

class CommandProcessor;
class WiFiManager;

// Provides the HTTP API used by the MIT App Inventor Wi-Fi control screen.
// The server is started only while the ESP32 is connected to the Wi-Fi network.
class HttpCommandServer {
public:
  HttpCommandServer(CommandProcessor& commandProcessor, WiFiManager& wifiManager);

  // Registers HTTP routes. Call once during setup().
  void begin();

  // Starts/stops the server as Wi-Fi connectivity changes and services clients.
  void update();

private:
  void handleCommand();
  void handleKeepAlive();
  void handleDebugLog();
  void handleStatus();
  void handleNotFound();

  CommandProcessor& commandProcessor_;
  WiFiManager& wifiManager_;
  WebServer server_;

  bool routesRegistered_ = false;
  bool serverStarted_ = false;

  // Serial-only timing diagnostics for valid HTTP command arrivals.
  uint32_t lastCommandTimestampMs_ = 0;
  bool commandTimingInitialized_ = false;
};
