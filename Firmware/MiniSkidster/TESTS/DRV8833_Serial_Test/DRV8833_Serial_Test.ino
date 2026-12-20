#include <Arduino.h>

// Mini-Skidster - standalone DRV8833 motor test
// Board: ESP32-C3 Super Mini
// Driver: DRV8833
//
// Wiring:
//   Left motor  -> AIN1 GPIO3, AIN2 GPIO4
//   Right motor -> BIN1 GPIO5, BIN2 GPIO6
//
// Serial Monitor: 115200 baud, Newline or Both NL & CR
//
// Commands:
//   1 = LEFT +50%, RIGHT +50%
//   2 = LEFT -50%, RIGHT -50%
//   3 = LEFT +50%, RIGHT -30%
//   4 = LEFT -50%, RIGHT +30%
//   0 = STOP immediately
//
// Each movement stops automatically after 2 seconds.
// A STOP command can interrupt the test immediately.

constexpr uint8_t LEFT_IN1_PIN  = 3;
constexpr uint8_t LEFT_IN2_PIN  = 4;
constexpr uint8_t RIGHT_IN1_PIN = 5;
constexpr uint8_t RIGHT_IN2_PIN = 6;

constexpr uint32_t PWM_FREQUENCY_HZ = 20000;
constexpr uint8_t PWM_RESOLUTION_BITS = 8;
constexpr uint32_t TEST_DURATION_MS = 2000;

bool testRunning = false;
uint32_t testStartedAt = 0;

void setMotor(uint8_t input1Pin, uint8_t input2Pin, int speedPercent) {
  speedPercent = constrain(speedPercent, -100, 100);
  const uint32_t duty = (uint32_t)abs(speedPercent) * 255 / 100;

  if (speedPercent > 0) {
    ledcWrite(input1Pin, duty);
    ledcWrite(input2Pin, 0);
  } else if (speedPercent < 0) {
    ledcWrite(input1Pin, 0);
    ledcWrite(input2Pin, duty);
  } else {
    ledcWrite(input1Pin, 0);
    ledcWrite(input2Pin, 0);
  }
}

void stopMotors() {
  setMotor(LEFT_IN1_PIN, LEFT_IN2_PIN, 0);
  setMotor(RIGHT_IN1_PIN, RIGHT_IN2_PIN, 0);
  testRunning = false;
}

void startTest(int leftSpeed, int rightSpeed) {
  setMotor(LEFT_IN1_PIN, LEFT_IN2_PIN, leftSpeed);
  setMotor(RIGHT_IN1_PIN, RIGHT_IN2_PIN, rightSpeed);

  testStartedAt = millis();
  testRunning = true;

  Serial.printf("Running: LEFT %d%% | RIGHT %d%% (maximum 2 seconds)\n",
                leftSpeed, rightSpeed);
}

void printMenu() {
  Serial.println();
  Serial.println("MINI-SKIDSTER DRV8833 TEST");
  Serial.println("1 = LEFT +50%, RIGHT +50%");
  Serial.println("2 = LEFT -50%, RIGHT -50%");
  Serial.println("3 = LEFT +50%, RIGHT -30%");
  Serial.println("4 = LEFT -50%, RIGHT +30%");
  Serial.println("0 = STOP immediately");
  Serial.println("Each movement has a 2-second automatic stop.");
  Serial.println();
}

void setup() {
  Serial.begin(115200);
  delay(500);

  const bool pwmOk =
      ledcAttach(LEFT_IN1_PIN, PWM_FREQUENCY_HZ, PWM_RESOLUTION_BITS) &
      ledcAttach(LEFT_IN2_PIN, PWM_FREQUENCY_HZ, PWM_RESOLUTION_BITS) &
      ledcAttach(RIGHT_IN1_PIN, PWM_FREQUENCY_HZ, PWM_RESOLUTION_BITS) &
      ledcAttach(RIGHT_IN2_PIN, PWM_FREQUENCY_HZ, PWM_RESOLUTION_BITS);

  if (!pwmOk) {
    Serial.println("ERROR: One or more PWM channels could not be initialized.");
    while (true) {
      delay(1000);
    }
  }

  stopMotors();
  Serial.println("PWM initialized: 20 kHz, 8-bit.");
  printMenu();
}

void loop() {
  static char inputBuffer[16];
  static uint8_t inputLength = 0;

  while (Serial.available() > 0) {
    const char incoming = (char)Serial.read();

    if (incoming == '\r' || incoming == '\n') {
      if (inputLength > 0) {
        inputBuffer[inputLength] = '\0';

        switch (inputBuffer[0]) {
          case '1':
            startTest(50, 50);
            break;
          case '2':
            startTest(-50, -50);
            break;
          case '3':
            startTest(50, -30);
            break;
          case '4':
            startTest(-50, 30);
            break;
          case '0':
            stopMotors();
            Serial.println("STOP: both motors stopped.");
            break;
          default:
            Serial.println("Unknown command. Enter 0, 1, 2, 3 or 4.");
            break;
        }

        inputLength = 0;
      }
    } else if (inputLength < sizeof(inputBuffer) - 1) {
      inputBuffer[inputLength++] = incoming;
    } else {
      inputLength = 0;
      Serial.println("Input too long. Command discarded.");
    }
  }

  if (testRunning && (uint32_t)(millis() - testStartedAt) >= TEST_DURATION_MS) {
    stopMotors();
    Serial.println("Automatic stop: test duration completed.");
  }
}
