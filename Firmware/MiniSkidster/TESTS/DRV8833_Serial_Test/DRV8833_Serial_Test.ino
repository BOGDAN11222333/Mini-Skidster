#include <Arduino.h>

// Mini-Skidster - DRV8833 + Servo serial test
// Board: ESP32-C3 Super Mini
//
// DRV8833:
//   Left motor  -> AIN1 GPIO3, AIN2 GPIO4
//   Right motor -> BIN1 GPIO5, BIN2 GPIO6
//
// Servos:
//   Arm    -> GPIO7
//   Bucket -> GPIO10
//
// Serial Monitor: 115200 baud, Newline
//
// Commands:
//   W = Forward, 70%, 2 seconds
//   S = Backward, 70%, 2 seconds
//   A = Pivot left, 70%, 2 seconds
//   D = Pivot right, 70%, 2 seconds
//   O = Arm UP
//   K = Arm DOWN
//   I = Bucket DOWN
//   L = Bucket UP
//   0 = STOP ALL

// ---------------- PIN CONFIGURATION ----------------

constexpr uint8_t LEFT_IN1_PIN  = 3;
constexpr uint8_t LEFT_IN2_PIN  = 4;
constexpr uint8_t RIGHT_IN1_PIN = 5;
constexpr uint8_t RIGHT_IN2_PIN = 6;

constexpr uint8_t ARM_SERVO_PIN = 7;
constexpr uint8_t BUCKET_SERVO_PIN = 10;

// ---------------- MOTOR SETTINGS ----------------

constexpr uint32_t MOTOR_PWM_FREQUENCY_HZ = 20000;
constexpr uint8_t MOTOR_PWM_RESOLUTION = 8;
constexpr int MOTOR_SPEED_PERCENT = 70;
constexpr uint32_t DRIVE_DURATION_MS = 2000;

// ---------------- SERVO SETTINGS ----------------

constexpr uint32_t SERVO_PWM_FREQUENCY_HZ = 50;
constexpr uint8_t SERVO_PWM_RESOLUTION = 14;

constexpr uint16_t SERVO_MIN_PULSE_US = 500;
constexpr uint16_t SERVO_MAX_PULSE_US = 2400;

constexpr int SERVO_ZERO_DEG = 90;
constexpr int SERVO_LIMIT_DEG = 40;

constexpr int SERVO_MIN_ANGLE = SERVO_ZERO_DEG - SERVO_LIMIT_DEG;
constexpr int SERVO_MAX_ANGLE = SERVO_ZERO_DEG + SERVO_LIMIT_DEG;

constexpr uint32_t SERVO_STEP_INTERVAL_MS = 20;

// ---------------- MOTOR STATE ----------------

bool driveRunning = false;
uint32_t driveStartedAt = 0;

// ---------------- SERVO STATE ----------------

int armAngle = SERVO_ZERO_DEG;
int bucketAngle = SERVO_ZERO_DEG;

int8_t armDirection = 0;
int8_t bucketDirection = 0;

uint32_t armLastStep = 0;
uint32_t bucketLastStep = 0;

// ---------------- PWM HELPERS ----------------

uint32_t servoPulseToDuty(uint16_t pulseUs) {
  constexpr uint32_t periodUs =
      1000000UL / SERVO_PWM_FREQUENCY_HZ;

  constexpr uint32_t maxDuty =
      (1UL << SERVO_PWM_RESOLUTION) - 1UL;

  return ((uint32_t)pulseUs * maxDuty) / periodUs;
}

// ---------------- MOTOR CONTROL ----------------

void setMotor(uint8_t pin1, uint8_t pin2, int speedPercent) {
  speedPercent = constrain(speedPercent, -100, 100);

  uint32_t duty =
      (uint32_t)abs(speedPercent) * 255 / 100;

  if (speedPercent > 0) {
    ledcWrite(pin1, duty);
    ledcWrite(pin2, 0);
  }
  else if (speedPercent < 0) {
    ledcWrite(pin1, 0);
    ledcWrite(pin2, duty);
  }
  else {
    ledcWrite(pin1, 0);
    ledcWrite(pin2, 0);
  }
}

void stopMotors() {
  setMotor(LEFT_IN1_PIN, LEFT_IN2_PIN, 0);
  setMotor(RIGHT_IN1_PIN, RIGHT_IN2_PIN, 0);

  driveRunning = false;
}

void startDrive(int leftSpeed, int rightSpeed) {
  // Stop previous movement first.
  stopMotors();

  setMotor(LEFT_IN1_PIN, LEFT_IN2_PIN, leftSpeed);
  setMotor(RIGHT_IN1_PIN, RIGHT_IN2_PIN, rightSpeed);

  driveStartedAt = millis();
  driveRunning = true;

  Serial.printf(
      "DRIVE: LEFT %d%% | RIGHT %d%% | 2 seconds\n",
      leftSpeed, rightSpeed
  );
}

// ---------------- SERVO CONTROL ----------------

bool writeServoAngle(uint8_t pin, int angle) {
  angle = constrain(angle, 0, 180);

  uint16_t pulseUs =
      SERVO_MIN_PULSE_US +
      ((uint32_t)angle *
       (SERVO_MAX_PULSE_US - SERVO_MIN_PULSE_US)) / 180UL;

  return ledcWrite(pin, servoPulseToDuty(pulseUs));
}

void stopServos() {
  armDirection = 0;
  bucketDirection = 0;

  // PWM remains active, holding the current positions.
}

void startArmMovement(bool up) {
  bucketDirection = 0;

  armDirection = up ? 1 : -1;
  armLastStep = millis();

  Serial.printf("ARM: %s from %d degrees\n",
                up ? "UP" : "DOWN", armAngle);
}

void startBucketMovement(bool up) {
  armDirection = 0;

  bucketDirection = up ? 1 : -1;
  bucketLastStep = millis();

  Serial.printf("BUCKET: %s from %d degrees\n",
                up ? "UP" : "DOWN", bucketAngle);
}

void updateServos() {
  uint32_t now = millis();

  if (armDirection != 0 &&
      now - armLastStep >= SERVO_STEP_INTERVAL_MS) {

    armLastStep = now;

    int nextAngle = armAngle + armDirection;

    if (nextAngle < SERVO_MIN_ANGLE ||
        nextAngle > SERVO_MAX_ANGLE) {

      armDirection = 0;
      Serial.println("ARM: software limit reached.");
    }
    else {
      armAngle = nextAngle;
      writeServoAngle(ARM_SERVO_PIN, armAngle);
    }
  }

  if (bucketDirection != 0 &&
      now - bucketLastStep >= SERVO_STEP_INTERVAL_MS) {

    bucketLastStep = now;

    int nextAngle = bucketAngle + bucketDirection;

    if (nextAngle < SERVO_MIN_ANGLE ||
        nextAngle > SERVO_MAX_ANGLE) {

      bucketDirection = 0;
      Serial.println("BUCKET: software limit reached.");
    }
    else {
      bucketAngle = nextAngle;
      writeServoAngle(BUCKET_SERVO_PIN, bucketAngle);
    }
  }
}

// ---------------- STOP ALL ----------------

void stopAll() {
  stopMotors();
  stopServos();

  Serial.println("STOP: motors and servo movements stopped.");
}

// ---------------- SERIAL MENU ----------------

void printMenu() {
  Serial.println();
  Serial.println("==================================");
  Serial.println("       MINI-SKIDSTER TEST");
  Serial.println("==================================");

  Serial.println("W = Forward 70% (2 seconds)");
  Serial.println("S = Backward 70% (2 seconds)");
  Serial.println("A = Pivot LEFT 70% (2 seconds)");
  Serial.println("D = Pivot RIGHT 70% (2 seconds)");

  Serial.println();
  Serial.println("O = Arm UP");
  Serial.println("K = Arm DOWN");
  Serial.println("I = Bucket DOWN");
  Serial.println("L = Bucket UP");

  Serial.println();
  Serial.println("0 = STOP ALL");

  Serial.printf("Arm position: %d degrees\n", armAngle);
  Serial.printf("Bucket position: %d degrees\n", bucketAngle);
  Serial.printf("Servo limits: %d to %d degrees\n",
                SERVO_MIN_ANGLE, SERVO_MAX_ANGLE);

  Serial.println("==================================");
  Serial.println();
}

// ---------------- SETUP ----------------

void setup() {
  Serial.begin(115200);
  delay(500);

  bool pwmOk = true;

  pwmOk &= ledcAttach(
      LEFT_IN1_PIN,
      MOTOR_PWM_FREQUENCY_HZ,
      MOTOR_PWM_RESOLUTION
  );

  pwmOk &= ledcAttach(
      LEFT_IN2_PIN,
      MOTOR_PWM_FREQUENCY_HZ,
      MOTOR_PWM_RESOLUTION
  );

  pwmOk &= ledcAttach(
      RIGHT_IN1_PIN,
      MOTOR_PWM_FREQUENCY_HZ,
      MOTOR_PWM_RESOLUTION
  );

  pwmOk &= ledcAttach(
      RIGHT_IN2_PIN,
      MOTOR_PWM_FREQUENCY_HZ,
      MOTOR_PWM_RESOLUTION
  );

  pwmOk &= ledcAttach(
      ARM_SERVO_PIN,
      SERVO_PWM_FREQUENCY_HZ,
      SERVO_PWM_RESOLUTION
  );

  pwmOk &= ledcAttach(
      BUCKET_SERVO_PIN,
      SERVO_PWM_FREQUENCY_HZ,
      SERVO_PWM_RESOLUTION
  );

  if (!pwmOk) {
    Serial.println("ERROR: PWM initialization failed.");

    while (true) {
      delay(1000);
    }
  }

  stopAll();

  // Initialize both servos at their zero positions.
  writeServoAngle(ARM_SERVO_PIN, armAngle);
  writeServoAngle(BUCKET_SERVO_PIN, bucketAngle);

  Serial.println("PWM initialization successful.");
  printMenu();
}

// ---------------- MAIN LOOP ----------------

void loop() {
  static char inputBuffer[16];
  static uint8_t inputLength = 0;

  while (Serial.available() > 0) {
    char incoming = Serial.read();

    if (incoming == '\r' || incoming == '\n') {
      if (inputLength > 0) {
        inputBuffer[inputLength] = '\0';

        char command = toupper(inputBuffer[0]);

        switch (command) {
          case 'W':
            stopAll();
            startDrive(
                MOTOR_SPEED_PERCENT,
                MOTOR_SPEED_PERCENT
            );
            break;

          case 'S':
            stopAll();
            startDrive(
                -MOTOR_SPEED_PERCENT,
                -MOTOR_SPEED_PERCENT
            );
            break;

          case 'A':
            stopAll();
            startDrive(
                -MOTOR_SPEED_PERCENT,
                MOTOR_SPEED_PERCENT
            );
            break;

          case 'D':
            stopAll();
            startDrive(
                MOTOR_SPEED_PERCENT,
                -MOTOR_SPEED_PERCENT
            );
            break;

          case 'O':
            stopMotors();
            startArmMovement(true);
            break;

          case 'K':
            stopMotors();
            startArmMovement(false);
            break;

          case 'I':
            stopMotors();
            startBucketMovement(false);
            break;

          case 'L':
            stopMotors();
            startBucketMovement(true);
            break;

          case '0':
            stopAll();
            break;

          default:
            Serial.println("Unknown command.");
            break;
        }

        inputLength = 0;
      }
    }
    else if (inputLength < sizeof(inputBuffer) - 1) {
      inputBuffer[inputLength++] = incoming;
    }
    else {
      inputLength = 0;
      Serial.println("Input too long. Discarded.");
    }
  }

  // Automatic motor stop.
  if (driveRunning &&
      (uint32_t)(millis() - driveStartedAt) >= DRIVE_DURATION_MS) {

    stopMotors();
    Serial.println("DRIVE: automatic 2-second stop.");
  }

  // Non-blocking servo movement.
  updateServos();
}
