#include "Protocol.h"

#include "CommandProcessor.h"

namespace {
String g_rxBuffer;
constexpr size_t MAX_RX_BUFFER_LENGTH = 512;
}

void Protocol::processIncoming(const String& chunk,
                               CommandProcessor& commandProcessor,
                               ResponseHandler responseHandler) {
  if (chunk.isEmpty()) {
    return;
  }

  g_rxBuffer += chunk;

  if (g_rxBuffer.length() > MAX_RX_BUFFER_LENGTH) {
    Serial.println("[PROTOCOL] RX buffer overflow; clearing incomplete frame.");
    g_rxBuffer = "";
    return;
  }

  while (true) {
    const int start = g_rxBuffer.indexOf('<');

    if (start < 0) {
      // Discard data that cannot belong to a framed command.
      g_rxBuffer = "";
      return;
    }

    if (start > 0) {
      // Discard bytes preceding the next frame.
      g_rxBuffer.remove(0, start);
    }

    const int end = g_rxBuffer.indexOf('>', 1);
    if (end < 0) {
      // Keep the partial frame until the remaining BLE chunk arrives.
      return;
    }

    String payload = g_rxBuffer.substring(1, end);
    g_rxBuffer.remove(0, end + 1);
    payload.trim();

    if (!payload.isEmpty()) {
      Serial.print("[PROTOCOL] Frame: ");
      Serial.println(payload);

      const String response = commandProcessor.processCommand(payload);
      if (!response.isEmpty() && responseHandler != nullptr) {
        responseHandler(response);
      }
    }
  }
}

void Protocol::reset() {
  g_rxBuffer = "";
}
