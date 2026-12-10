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

  // Initialize the four drive GPIOs as 20 kHz, 8-bit PWM outputs.
  // The outputs are held at zero until a valid DRIVE command is received.
  if (!commandProcessor.begin()) {
    Serial.println("[SYSTEM] Motor GPIO/PWM initialization failed.");
  }

  bleManager.setWiFiManager(&wifiManager);

  if (!bleManager.begin()) {
    Serial.println("[SYSTEM] BLE startup failed.");
  }

  wifiManager.begin();
  httpCommandServer.begin();

  Serial.println("[SYSTEM] Startup complete.");
}

void loop() {
  if (Serial.available()) {
    char command = Serial.read();

    if (command == 'T' || command == 't') {
      bleManager.sendTestNotification();
    }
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
  Serial.println(F("Stage: 2.4 - motor GPIO/PWM LED output test"));
  Serial.println(F("BLE: discovery and Wi-Fi provisioning"));
  Serial.println(F("Wi-Fi: HTTP POST /command, GET /status"));
  Serial.println(F("Motor GPIO/PWM: initializing four drive outputs"));
  Serial.println(F("Motor PWM: 20 kHz, 8-bit"));
  Serial.println(F("Servo outputs: not initialized"));
  Serial.println(F("========================================"));
}
