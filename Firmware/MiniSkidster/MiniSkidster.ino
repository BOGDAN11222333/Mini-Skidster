#include <Arduino.h>
#include "src/Config/Config.h"
#include "src/Communication/CommandProcessor.h"
#include "src/Communication/BLEManager.h"
#include "src/Communication/WiFiManager.h"
#include "src/Communication/HttpCommandServer.h"

CommandProcessor commandProcessor;
BLEManager bleManager(commandProcessor);
WiFiManager wifiManager(bleManager);
HttpCommandServer httpCommandServer(commandProcessor, wifiManager);

void printStartupInformation();

void setup() {
  Serial.begin(MINISKIDSTER_SERIAL_BAUD);
  delay(500);
  printStartupInformation();

  // Initialize drive GPIO/PWM. Servo PWM channels attach on first command.
  if (!commandProcessor.begin()) {
    Serial.println("[SYSTEM] Vehicle GPIO/PWM initialization failed.");
  }

  bleManager.setWiFiManager(&wifiManager);
  if (!bleManager.begin()) Serial.println("[SYSTEM] BLE startup failed.");

  wifiManager.begin();
  httpCommandServer.begin();
  Serial.println("[SYSTEM] Startup complete.");
}

void loop() {
  if (Serial.available()) {
    const char command = Serial.read();
    if (command == 'T' || command == 't') bleManager.sendTestNotification();
  }
  wifiManager.update();
  httpCommandServer.update();
  delay(2);
}

void printStartupInformation() {
  Serial.println();
  Serial.println(F("========================================"));
  Serial.println(F("          MINI SKIDSTER"));
  Serial.println(F("========================================"));
  Serial.print(F("Firmware: "));
  Serial.println(MINISKIDSTER_FIRMWARE_VERSION);
  Serial.print(F("Board: "));
  Serial.println(MINISKIDSTER_BOARD_NAME);
  Serial.print(F("Chip: "));
  Serial.println(ESP.getChipModel());
  Serial.print(F("CPU frequency: "));
  Serial.print(ESP.getCpuFreqMHz());
  Serial.println(F(" MHz"));
  Serial.println(F("Stage: 2.5 - servo GPIO control"));
  Serial.println(F("BLE: discovery and Wi-Fi provisioning"));
  Serial.println(F("Wi-Fi: HTTP POST /command, GET /status"));
  Serial.println(F("Motor GPIO/PWM: four outputs, 20 kHz, 8-bit"));
  Serial.println(F("Arm servo: GPIO 7, 50 Hz, lazy attach"));
  Serial.println(F("Bucket servo: GPIO 10, 50 Hz, lazy attach"));
  Serial.println(F("Servo pulse range: 500-2400 us"));
  Serial.println(F("========================================"));
}
