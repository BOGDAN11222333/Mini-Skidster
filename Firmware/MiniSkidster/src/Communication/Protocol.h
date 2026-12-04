#pragma once

#include <Arduino.h>

class CommandProcessor;

// Reassembles BLE chunks into complete <...> frames, then forwards the
// unframed provisioning payload to the command processor.
class Protocol {
public:
  using ResponseHandler = void (*)(const String& response);

  static void processIncoming(const String& chunk,
                              CommandProcessor& commandProcessor,
                              ResponseHandler responseHandler);
  static void reset();
};
