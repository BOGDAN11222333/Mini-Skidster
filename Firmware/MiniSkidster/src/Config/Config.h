#pragma once
#include <Arduino.h>
#define MINISKIDSTER_FIRMWARE_VERSION "2.0.0-dev.6"
#define MINISKIDSTER_BOARD_NAME "Classic ESP32 DevKit"
#define MINISKIDSTER_SERIAL_BAUD 115200
#define MINISKIDSTER_BLE_DEVICE_NAME "MiniSkidster"
#define MINISKIDSTER_BLE_SERVICE_UUID "7b2e0001-6d3a-4f8c-9b21-5a7d3c8e1000"
#define MINISKIDSTER_BLE_INFO_CHARACTERISTIC_UUID "7b2e0002-6d3a-4f8c-9b21-5a7d3c8e1000"
#define MINISKIDSTER_BLE_WIFI_SSID_CHARACTERISTIC_UUID "7b2e0003-6d3a-4f8c-9b21-5a7d3c8e1000"
#define MINISKIDSTER_BLE_WIFI_PASSWORD_CHARACTERISTIC_UUID "7b2e0004-6d3a-4f8c-9b21-5a7d3c8e1000"
#define MINISKIDSTER_BLE_RX_CHARACTERISTIC_UUID "7b2e0005-6d3a-4f8c-9b21-5a7d3c8e1000"
#define MINISKIDSTER_BLE_TX_CHARACTERISTIC_UUID "7b2e0006-6d3a-4f8c-9b21-5a7d3c8e1000"
namespace MiniSkidsterConfig {
constexpr uint8_t MOTOR_LEFT_IN1_PIN = 25;
constexpr uint8_t MOTOR_LEFT_IN2_PIN = 26;
constexpr uint8_t MOTOR_RIGHT_IN1_PIN = 27;
constexpr uint8_t MOTOR_RIGHT_IN2_PIN = 14;
constexpr uint8_t ARM_SERVO_PIN = 18;
constexpr uint8_t BUCKET_SERVO_PIN = 19;
constexpr uint8_t PHONE_STATUS_LED_PIN = 32;
constexpr uint8_t WIFI_STATUS_LED_PIN = 33;
constexpr uint16_t SERVO_FREQUENCY_HZ = 50;
constexpr uint16_t SERVO_MIN_PULSE_US = 500;
constexpr uint16_t SERVO_MAX_PULSE_US = 2400;
constexpr uint8_t SERVO_MOVE_STEP_DEG = 1;
constexpr uint16_t SERVO_MOVE_INTERVAL_MS = 20;
constexpr uint16_t DRIVE_LEASE_TIMEOUT_MS = 600;
constexpr uint16_t ARM_LEASE_TIMEOUT_MS = 600;
constexpr uint16_t BUCKET_LEASE_TIMEOUT_MS = 600;
constexpr uint16_t PHONE_CONNECTION_TIMEOUT_MS = 600;
// Provisional limits pending unloaded mechanical travel calibration.
constexpr uint8_t SERVO_MIN_ANGLE_DEG = 20;
constexpr uint8_t SERVO_MAX_ANGLE_DEG = 160;
}  // namespace MiniSkidsterConfig
