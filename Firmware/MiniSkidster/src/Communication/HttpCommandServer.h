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

  // Returns and clears the longest handleClient() duration since the previous read.
  uint32_t takeMaxHandleClientDurationUs();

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
  uint32_t maxHandleClientDurationUs_ = 0;
};
