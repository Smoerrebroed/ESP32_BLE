#include <Arduino.h>
#include <FastLED.h>
#include <NimBLEDevice.h>
#include <stdio.h>

// How many leds in your strip?
#define NUM_LEDS 35

// For led chips like WS2812, which have a data line, ground, and power, you just
// need to define DATA_PIN.  For led chipsets that are SPI based (four wires - data, clock,
// ground, and power), like the LPD8806 define both DATA_PIN and CLOCK_PIN
// Clock pin only needed for SPI based chipsets when not using hardware SPI
#define DATA_PIN_1 16
#define DATA_PIN_2 14

// Define the array of leds
CRGB ledsHeim[NUM_LEDS];
CRGB ledsGast[NUM_LEDS];
CRGB color[] = {
  CRGB::Red,
  CRGB::Purple,
  CRGB::Violet,
  CRGB::Pink,
  CRGB::HotPink,
  CRGB::Magenta,
  CRGB::Green,
  CRGB::DarkGreen,
  CRGB::LightGreen,
  CRGB::LightSeaGreen,
  CRGB::Cyan,
  CRGB::Turquoise,
  CRGB::Blue,
  CRGB::DarkBlue,
  CRGB::LightBlue,
  CRGB::LightSkyBlue,
  CRGB::Orange,
  CRGB::Yellow,
  CRGB::White,
  CRGB::DarkGray
};

int farbeHeim = 13;
int farbeGast = 7;
int scoreHeim = 0;
int scoreGast = 0;

int DigitMatrix[11][35] = {
    {0,1,1,1,0, 0,1,0,1,0, 0,1,0,1,0, 0,1,0,1,0, 0,1,0,1,0, 0,1,0,1,0, 0,1,1,1,0}, //0
    {0,0,0,1,0, 0,1,1,0,0, 0,1,0,1,0, 0,1,0,0,0, 0,0,0,1,0, 0,1,0,0,0, 0,0,0,1,0}, //1
    {0,1,1,1,0, 0,1,0,0,0, 0,0,0,1,0, 0,1,1,1,0, 0,1,0,0,0, 0,0,0,1,0, 0,1,1,1,0}, //2
    {0,1,1,1,0, 0,1,0,0,0, 0,0,0,1,0, 0,1,1,0,0, 0,0,0,1,0, 0,1,0,0,0, 0,1,1,1,0}, //3
    {0,1,0,0,0, 0,1,0,1,0, 0,1,0,1,0, 0,1,1,1,0, 0,0,0,1,0, 0,1,0,0,0, 0,0,0,1,0}, //4
    {0,1,1,1,0, 0,0,0,1,0, 0,1,0,0,0, 0,1,1,1,0, 0,0,0,1,0, 0,1,0,0,0, 0,1,1,1,0}, //5
    {0,1,1,1,0, 0,0,0,1,0, 0,1,0,0,0, 0,1,1,1,0, 0,1,0,1,0, 0,1,0,1,0, 0,1,1,1,0}, //6
    {0,1,1,1,0, 0,1,0,0,0, 0,0,0,1,0, 0,1,0,0,0, 0,0,0,1,0, 0,1,0,0,0, 0,0,0,1,0}, //7
    {0,1,1,1,0, 0,1,0,1,0, 0,1,0,1,0, 0,1,1,1,0, 0,1,0,1,0, 0,1,0,1,0, 0,1,1,1,0}, //8
    {0,1,1,1,0, 0,1,0,1,0, 0,1,0,1,0, 0,1,1,1,0, 0,0,0,1,0, 0,1,0,0,0, 0,1,1,1,0}, //9
    {1,0,1,1,1, 1,0,1,0,1, 1,0,1,0,1, 1,0,1,0,1, 1,0,1,0,1, 1,0,1,0,1, 1,0,1,1,1}  //10
  };

class MeineServerCallbacks: public NimBLEServerCallbacks {
  void onConnect(NimBLEServer *pServer, NimBLEConnInfo& connInfo) override {
    Serial.print("BLE Client ist verbunden. Adresse: ");
    Serial.println(connInfo.getAddress().toString().c_str());

    FastLED.clear(true);
      for (int j = 0; j < NUM_LEDS; j++) {
        if (DigitMatrix[scoreHeim][j]) {
          ledsHeim[j] = color[farbeHeim];
        }
        if (DigitMatrix[scoreGast][j]) {
          ledsGast[j] = color[farbeGast];
        }
      }
    FastLED.show();
  }

  void onDisconnect(NimBLEServer *pServer, NimBLEConnInfo& connInfo, int reason) override {
    Serial.println("BLE Client ist getrennt.");
    FastLED.clear(true);
  }
};

/** Bluetooth LE Characteristic Callbacks. */
class MeineCallbacks: public NimBLECharacteristicCallbacks {
  void onWrite(NimBLECharacteristic* pCharacteristic, NimBLEConnInfo& connInfo) override {
    std::string rxCommand = pCharacteristic->getValue();

    if (rxCommand.length() != 2 || rxCommand[0] < '0' || rxCommand[0] > '9'
        || rxCommand[1] < '0' || rxCommand[1] > '9') {
      return;
    }
    int befehl = (rxCommand[0] - '0') * 10 + (rxCommand[1] - '0');

    switch (befehl) {
      case 10:
        scoreHeim = 0;
        break;

      case 11:
        if (scoreHeim < 10) scoreHeim++;
        break;

      case 12:
        if (scoreHeim > 0) scoreHeim--;
        break;

      case 13:
        if (farbeHeim < 19)
          farbeHeim++;
        else
          farbeHeim = 0;
        break;

      case 20:
        scoreGast = 0;
        break;

      case 21:
        if (scoreGast < 10) scoreGast++;
        break;

      case 22:
        if (scoreGast > 0) scoreGast--;
        break;

      case 23:
        if (farbeGast < 19)
          farbeGast++;
        else
          farbeGast = 0;
        break;

      default:
        return;
    }

    Serial.print("Heim: ");
    Serial.println(scoreHeim);
    Serial.print("Farbe Heim: ");
    Serial.println(farbeHeim);
    Serial.print("Gast: ");
    Serial.println(scoreGast);
    Serial.print("Farbe Gast: ");
    Serial.println(farbeGast);

    if (befehl > 9 && befehl < 20) {
      FastLED[0].clearLeds();
      for (int j = 0; j < NUM_LEDS; j++) {
        if (DigitMatrix[scoreHeim][j])
          ledsHeim[j] = color[farbeHeim];
      }
      FastLED[0].showLeds(100);
    }
    else if (befehl > 19 && befehl < 30) {
      FastLED[1].clearLeds();
      for (int j = 0; j < NUM_LEDS; j++) {
        if (DigitMatrix[scoreGast][j])
          ledsGast[j] = color[farbeGast];
      };
      FastLED[1].showLeds(100);
    }

    char state[16];
    snprintf(state, sizeof(state), "%d,%d,%d,%d",
             scoreHeim, farbeHeim, scoreGast, farbeGast);
    pCharacteristic->setValue(state);
    pCharacteristic->notify();
  }
};

static NimBLEServer *pServer;
static NimBLEService *pServiceScore;
static NimBLECharacteristic *pCharacteristicScore;
static NimBLEAdvertising *pAdvertising;

void setup() {
  Serial.begin(115200);

  FastLED.addLeds<WS2811, DATA_PIN_1, RGB>(ledsHeim, NUM_LEDS);
  FastLED.addLeds<WS2811, DATA_PIN_2, RGB>(ledsGast, NUM_LEDS);

  while (!NimBLEDevice::isInitialized()) {
    Serial.println("ESP32 NimBLE Server wird gestartet ...");
    NimBLEDevice::init("TTC MJK Herten");
  }
  Serial.println("ESP32 NimBLE Server ist initialisiert.");
  Serial.print("BT-Adresse: ");
  Serial.println(NimBLEDevice::getAddress().toString().c_str());

  NimBLEDevice::setPower(9); // +9db

  // Server erzeugen
  pServer = NimBLEDevice::createServer();
  pServer->setCallbacks(new MeineServerCallbacks());
  // Seit NimBLE 2.x nicht mehr Standard: nach dem Trennen wieder sichtbar werden
  pServer->advertiseOnDisconnect(true);

  // Service erzeugen
  pServiceScore = pServer->createService("5C0A");

  // Characteristic erzeugen
  pCharacteristicScore = pServiceScore->createCharacteristic(
      "1111", NIMBLE_PROPERTY::READ | NIMBLE_PROPERTY::WRITE | NIMBLE_PROPERTY::NOTIFY);
  char initialState[16];
  snprintf(initialState, sizeof(initialState), "%d,%d,%d,%d",
           scoreHeim, farbeHeim, scoreGast, farbeGast);
  pCharacteristicScore->setValue(initialState);
  pCharacteristicScore->setCallbacks(new MeineCallbacks());

  // Advertising starten
  pAdvertising = NimBLEDevice::getAdvertising();
  pAdvertising->addServiceUUID(pServiceScore->getUUID());
  // Seit NimBLE 2.x wird der Geraetename nicht mehr automatisch mitgesendet
  pAdvertising->enableScanResponse(true);
  pAdvertising->setName("TTC MJK Herten");
  pAdvertising->start();
} // End of setup.

// This is the Arduino main loop function.
void loop() {
} // End of loop