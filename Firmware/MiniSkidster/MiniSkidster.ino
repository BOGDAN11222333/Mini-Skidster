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

  if (!commandProcessor.begin()) {
    Serial.println("[SYSTEM] Vehicle GPIO/PWM initialization failed.");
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
    const char command = Serial.read();
    if (command == 'T' || command == 't') {
      bleManager.sendTestNotification();
    }
  }

  wifiManager.update();
  httpCommandServer.update();
  commandProcessor.update();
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
  Serial.print(F("Flash size: "));
  Serial.print(ESP.getFlashChipSize() / (1024 * 1024));
  Serial.println(F(" MB"));
  Serial.println(F("Stage: 2.7 - press-and-hold vehicle controls"));
  Serial.println(F("BLE: discovery and Wi-Fi provisioning"));
  Serial.println(F("Wi-Fi: HTTP POST /command, GET /status"));
  Serial.println(F("Motor PWM: four DRV8833 inputs, 20 kHz, 8-bit"));
  Serial.print(F("Left motor: AIN1 GPIO"));
  Serial.print(MiniSkidsterConfig::MOTOR_LEFT_IN1_PIN);
  Serial.print(F(", AIN2 GPIO"));
  Serial.println(MiniSkidsterConfig::MOTOR_LEFT_IN2_PIN);
  Serial.print(F("Right motor: BIN1 GPIO"));
  Serial.print(MiniSkidsterConfig::MOTOR_RIGHT_IN1_PIN);
  Serial.print(F(", BIN2 GPIO"));
  Serial.println(MiniSkidsterConfig::MOTOR_RIGHT_IN2_PIN);
  Serial.print(F("Arm servo: GPIO "));
  Serial.print(MiniSkidsterConfig::ARM_SERVO_PIN);
  Serial.println(F(", 50 Hz, press-and-hold"));
  Serial.print(F("Bucket servo: GPIO "));
  Serial.print(MiniSkidsterConfig::BUCKET_SERVO_PIN);
  Serial.println(F(", 50 Hz, press-and-hold"));
  Serial.println(F("Drive keepalive timeout: 600 ms"));
  Serial.println(F("Servo keepalive timeout: 600 ms"));
  Serial.println(F("========================================"));
}
