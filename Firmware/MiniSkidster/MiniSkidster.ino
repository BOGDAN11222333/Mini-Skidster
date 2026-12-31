#include <Arduino.h>
#include <WiFi.h>
#include <esp_heap_caps.h>
#include "src/Config/Config.h"
#include "src/Communication/CommandProcessor.h"
#include "src/Communication/BLEManager.h"
#include "src/Communication/WiFiManager.h"
#include "src/Communication/HttpCommandServer.h"
CommandProcessor commandProcessor;
BLEManager bleManager(commandProcessor);
WiFiManager wifiManager(bleManager);
HttpCommandServer httpCommandServer(commandProcessor, wifiManager);

static uint32_t previousLoopStartUs = 0;
static uint32_t maxLoopGapUs = 0;
static uint32_t lastDiagnosticAtMs = 0;

void printRuntimeDiagnostics();
void printStartupInformation();
void setup() {
  Serial.begin(MINISKIDSTER_SERIAL_BAUD);
  delay(500);
  pinMode(MiniSkidsterConfig::PHONE_STATUS_LED_PIN, OUTPUT);
  pinMode(MiniSkidsterConfig::WIFI_STATUS_LED_PIN, OUTPUT);
  digitalWrite(MiniSkidsterConfig::PHONE_STATUS_LED_PIN, LOW);
  digitalWrite(MiniSkidsterConfig::WIFI_STATUS_LED_PIN, LOW);
  printStartupInformation();
  if (!commandProcessor.begin()) Serial.println("[SYSTEM] Vehicle GPIO/PWM initialization failed.");
  bleManager.setWiFiManager(&wifiManager);
  if (!bleManager.begin()) Serial.println("[SYSTEM] BLE startup failed.");
  wifiManager.begin();
  httpCommandServer.begin();
  lastDiagnosticAtMs = millis();
  previousLoopStartUs = micros();
  Serial.println("[SYSTEM] Runtime diagnostics: every 5 seconds.");
  Serial.println("[SYSTEM] Status LEDs: phone GPIO 32, Wi-Fi GPIO 33.");
  Serial.println("[SYSTEM] Startup complete.");
}
void loop() {
  const uint32_t loopStartUs = micros();
  if (previousLoopStartUs != 0) {
    const uint32_t loopGapUs = loopStartUs - previousLoopStartUs;
    if (loopGapUs > maxLoopGapUs) {
      maxLoopGapUs = loopGapUs;
    }
  }
  previousLoopStartUs = loopStartUs;

  if (Serial.available()) {
    const char command = Serial.read();
    if (command == 'T' || command == 't') bleManager.sendTestNotification();
  }
  wifiManager.update();
  httpCommandServer.update();
  commandProcessor.update();

  digitalWrite(MiniSkidsterConfig::PHONE_STATUS_LED_PIN,
               commandProcessor.isPhoneConnected() ? HIGH : LOW);
  digitalWrite(MiniSkidsterConfig::WIFI_STATUS_LED_PIN,
               wifiManager.isConnected() ? HIGH : LOW);

  const uint32_t nowMs = millis();
  if (nowMs - lastDiagnosticAtMs >= 5000) {
    printRuntimeDiagnostics();
    lastDiagnosticAtMs = nowMs;
    maxLoopGapUs = 0;
  }

  delay(2);
}

void printRuntimeDiagnostics() {
  const uint32_t freeHeap = ESP.getFreeHeap();
  const uint32_t minFreeHeap = ESP.getMinFreeHeap();
  const uint32_t largestFreeBlock =
      heap_caps_get_largest_free_block(MALLOC_CAP_8BIT);
  const bool wifiConnected = WiFi.status() == WL_CONNECTED;
  const int32_t rssi = wifiConnected ? WiFi.RSSI() : 0;
  const uint32_t maxHttpDurationUs =
      httpCommandServer.takeMaxHandleClientDurationUs();

  Serial.printf(
      "[DIAG] heap=%lu minHeap=%lu largestBlock=%lu wifi=%s rssi=%lddBm maxHttpUs=%lu maxLoopGapUs=%lu\n",
      static_cast<unsigned long>(freeHeap),
      static_cast<unsigned long>(minFreeHeap),
      static_cast<unsigned long>(largestFreeBlock),
      wifiConnected ? "UP" : "DOWN",
      static_cast<long>(rssi),
      static_cast<unsigned long>(maxHttpDurationUs),
      static_cast<unsigned long>(maxLoopGapUs));
}
void printStartupInformation() {
  Serial.println();
  Serial.println(F("========================================"));
  Serial.println(F("          MINI SKIDSTER"));
  Serial.println(F("========================================"));
  Serial.print(F("Firmware: ")); Serial.println(MINISKIDSTER_FIRMWARE_VERSION);
  Serial.print(F("Board: ")); Serial.println(MINISKIDSTER_BOARD_NAME);
  Serial.print(F("Chip: ")); Serial.println(ESP.getChipModel());
  Serial.print(F("CPU frequency: ")); Serial.print(ESP.getCpuFreqMHz()); Serial.println(F(" MHz"));
  Serial.println(F("Architecture: 2.0 - ESP32-managed phone connection supervision"));
  Serial.println(F("BLE: discovery and Wi-Fi provisioning"));
  Serial.println(F("Wi-Fi: HTTP POST /command, POST /keepalive, GET /status"));
  Serial.println(F("Motor GPIO/PWM: four outputs, 20 kHz, 8-bit"));
  Serial.print(F("Arm servo: GPIO ")); Serial.print(MiniSkidsterConfig::ARM_SERVO_PIN); Serial.println(F(", 50 Hz, press-and-hold"));
  Serial.print(F("Bucket servo: GPIO ")); Serial.print(MiniSkidsterConfig::BUCKET_SERVO_PIN); Serial.println(F(", 50 Hz, press-and-hold"));
  Serial.println(F("Phone connection timeout: 600 ms"));
  Serial.println(F("Drive command timeout: 600 ms"));
  Serial.println(F("Servo command timeout: 600 ms"));
  Serial.println(F("========================================"));
}
