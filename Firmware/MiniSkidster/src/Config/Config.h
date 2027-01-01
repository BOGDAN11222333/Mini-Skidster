#pragma once
#include <Arduino.h>

#define MINISKIDSTER_FIRMWARE_VERSION "1.0.0-dev.24-esp32c3-arm-reversed"
#define MINISKIDSTER_BOARD_NAME "ESP32-C3 Super Mini"
#define MINISKIDSTER_SERIAL_BAUD 115200

#define MINISKIDSTER_BLE_DEVICE_NAME "MiniSkidster"
#define MINISKIDSTER_BLE_SERVICE_UUID "7b2e0001-6d3a-4f8c-9b21-5a7d3c8e1000"
#define MINISKIDSTER_BLE_INFO_CHARACTERISTIC_UUID "7b2e0002-6d3a-4f8c-9b21-5a7d3c8e1000"
#define MINISKIDSTER_BLE_WIFI_SSID_CHARACTERISTIC_UUID "7b2e0003-6d3a-4f8c-9b21-5a7d3c8e1000"
#define MINISKIDSTER_BLE_WIFI_PASSWORD_CHARACTERISTIC_UUID "7b2e0004-6d3a-4f8c-9b21-5a7d3c8e1000"
#define MINISKIDSTER_BLE_RX_CHARACTERISTIC_UUID "7b2e0005-6d3a-4f8c-9b21-5a7d3c8e1000"
#define MINISKIDSTER_BLE_TX_CHARACTERISTIC_UUID "7b2e0006-6d3a-4f8c-9b21-5a7d3c8e1000"

namespace MiniSkidsterConfig {
// DRV8833 motor driver: left channel A, right channel B.
constexpr uint8_t MOTOR_LEFT_IN1_PIN = 3;   // AIN1
constexpr uint8_t MOTOR_LEFT_IN2_PIN = 4;   // AIN2
constexpr uint8_t MOTOR_RIGHT_IN1_PIN = 5;  // BIN1
constexpr uint8_t MOTOR_RIGHT_IN2_PIN = 6;  // BIN2

// Servo signal outputs.
constexpr uint8_t ARM_SERVO_PIN = 7;
constexpr uint8_t BUCKET_SERVO_PIN = 10;

constexpr uint16_t MOTOR_PWM_FREQUENCY_HZ = 20000;
constexpr uint8_t MOTOR_PWM_RESOLUTION_BITS = 8;

constexpr uint16_t SERVO_FREQUENCY_HZ = 50;
constexpr uint8_t SERVO_PWM_RESOLUTION_BITS = 14;
constexpr uint16_t SERVO_MIN_PULSE_US = 500;
constexpr uint16_t SERVO_MAX_PULSE_US = 2400;
constexpr uint8_t SERVO_MOVE_STEP_DEG = 1;
constexpr uint16_t SERVO_MOVE_INTERVAL_MS = 20;
constexpr uint16_t SERVO_COMMAND_TIMEOUT_MS = 600;
constexpr uint16_t DRIVE_COMMAND_TIMEOUT_MS = 600;

// Arm reference and provisional mechanical travel limits.
// These are servo command angles; confirm the physical travel before operation.
constexpr uint8_t ARM_ELECTRICAL_ZERO_DEG = 90;
constexpr uint8_t ARM_UPPER_LIMIT_DEG = 125;
constexpr uint8_t ARM_LOWER_LIMIT_DEG = 40;

// Provisional bucket limits pending mechanical travel calibration.
constexpr uint8_t SERVO_MIN_ANGLE_DEG = 20;
constexpr uint8_t SERVO_MAX_ANGLE_DEG = 160;
}  // namespace MiniSkidsterConfig
