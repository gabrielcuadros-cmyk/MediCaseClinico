// =====================================================================
//  diagnostico_ds18b20 — ¿Por qué no se lee el DS18B20 del GPIO 4?
// =====================================================================
//  Cada 2 s comprueba el bus 1-Wire y dice en el Monitor Serie (115200):
//   - si la línea está en ALTO en reposo (hay pull-up de 4,7 kΩ) o en BAJO
//     (corto a GND o sensor al revés);
//   - si algún sensor contesta al pulso de reset ("presence");
//   - las direcciones encontradas, su CRC y la temperatura de cada uno.
//  Solo lee: no toca la NVS ni la configuración del estuche.
// =====================================================================
#include <DallasTemperature.h>
#include <OneWire.h>

constexpr uint8_t PIN_ONE_WIRE = 4;

OneWire bus(PIN_ONE_WIRE);
DallasTemperature sensores(&bus);

void setup() {
  Serial.begin(115200);
  delay(500);
  Serial.println("\n=== Diagnostico DS18B20 en GPIO 4 ===");
}

void loop() {
  // 1) Nivel en reposo, sin que nadie maneje la línea.
  pinMode(PIN_ONE_WIRE, INPUT);
  delayMicroseconds(50);
  int reposo = digitalRead(PIN_ONE_WIRE);

  // 2) Sin el pull-up externo, ¿la sube algo? (con pull-down interno)
  pinMode(PIN_ONE_WIRE, INPUT_PULLDOWN);
  delayMicroseconds(50);
  int conPullDown = digitalRead(PIN_ONE_WIRE);
  pinMode(PIN_ONE_WIRE, INPUT);

  // 3) Pulso de reset: 1 = algún dispositivo contestó.
  uint8_t presencia = bus.reset();

  // 4) Búsqueda de direcciones.
  uint8_t dir[8];
  int encontrados = 0;
  bus.reset_search();
  while (bus.search(dir)) {
    encontrados++;
    Serial.printf("  Sensor %d: ", encontrados);
    for (int i = 0; i < 8; i++) Serial.printf("%02X", dir[i]);
    bool crcOk = OneWire::crc8(dir, 7) == dir[7];
    Serial.printf("  familia 0x%02X  CRC %s\n", dir[0], crcOk ? "OK" : "MAL");
  }

  sensores.begin();
  sensores.requestTemperatures();  // espera la conversión (750 ms)
  float c = sensores.getTempCByIndex(0);

  Serial.printf("Reposo: %s | con pull-down: %s | presencia: %s | sensores: %d | temp: %.2f C\n",
                reposo ? "ALTO" : "BAJO", conPullDown ? "ALTO" : "BAJO",
                presencia ? "SI" : "NO", encontrados, c);
  if (!reposo) {
    Serial.println("  -> La linea esta en BAJO: corto a GND, sensor al reves o cable de datos a masa.");
  } else if (!conPullDown) {
    Serial.println("  -> Falta la resistencia de 4,7 kOhm entre DATOS y 3,3 V (o esta suelta).");
  } else if (!presencia) {
    Serial.println("  -> Hay pull-up pero ningun sensor contesta: sensor sin VCC/GND, cable de datos cortado o sensor danado.");
  } else if (c == DEVICE_DISCONNECTED_C) {
    Serial.println("  -> Contesta pero la lectura falla (CRC): contacto flojo o cable muy largo.");
  } else {
    Serial.println("  -> Sensor OK.");
  }
  delay(2000);
}
