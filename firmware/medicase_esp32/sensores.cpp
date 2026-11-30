#include "sensores.h"

#include <DallasTemperature.h>
#include <OneWire.h>
#include <TinyGPS++.h>

#include "config.h"

namespace sensores {

namespace {

OneWire oneWire(PIN_ONE_WIRE);
DallasTemperature ds18b20(&oneWire);

TinyGPSPlus gps;
HardwareSerial gpsSerial(2);

uint32_t ultimoDatoGps = 0;
uint32_t reiniciosGps = 0;

void abrirPuertoGps() {
  gpsSerial.setRxBufferSize(GPS_BUFER_RX_BYTES);  // antes de begin(), o no se aplica
  gpsSerial.begin(GPS_BAUDIOS, SERIAL_8N1, PIN_GPS_RX, PIN_GPS_TX);
}

/**
 * Si el módulo habló y luego enmudece (un corte breve de tensión o un fallo del
 * UART), se reabre el puerto en vez de quedarse esperando para siempre.
 */
void vigilarPuertoGps(uint32_t ahora) {
  if (gps.charsProcessed() == 0 || ahora - ultimoDatoGps < GPS_SIN_DATOS_MS) return;
  gpsSerial.end();
  abrirPuertoGps();
  ultimoDatoGps = ahora;  // espera otro plazo completo antes de volver a intentarlo
  reiniciosGps++;
}

// --- Lectura del DS18B20 en dos pasos (pedir y, 750 ms después, leer) ---
bool convirtiendo = false;
uint32_t inicioConversion = 0;
uint32_t ultimaPeticion = 0;
bool primeraPeticion = true;

bool lecturaValida = false;
float ultimaTemperatura = 0.0f;
uint32_t momentoLectura = 0;

/**
 * El DS18B20 da -127 °C si está desconectado y 85 °C justo al encenderse.
 * Ninguno de los dos es una temperatura real.
 */
bool esTemperaturaReal(float c) {
  if (c == DS18B20_DESCONECTADO_C || c == DS18B20_ENCENDIDO_C) return false;
  return c >= TEMP_MIN_FISICA_C && c <= TEMP_MAX_FISICA_C;
}

void avanzarTemperatura(uint32_t ahora) {
  if (!convirtiendo) {
    if (primeraPeticion || ahora - ultimaPeticion >= LECTURA_TEMP_MS) {
      ds18b20.requestTemperatures();  // no espera: setWaitForConversion(false)
      convirtiendo = true;
      primeraPeticion = false;
      inicioConversion = ahora;
      ultimaPeticion = ahora;
    }
    return;
  }
  if (ahora - inicioConversion < CONVERSION_DS18B20_MS) return;

  convirtiendo = false;
  float c = ds18b20.getTempCByIndex(0);
  if (esTemperaturaReal(c)) {
    ultimaTemperatura = c;
    momentoLectura = ahora;
    lecturaValida = true;
  } else {
    lecturaValida = false;
  }
}

}  // namespace

void iniciar() {
  abrirPuertoGps();
  ds18b20.begin();
  ds18b20.setWaitForConversion(false);
}

void actualizar(uint32_t ahora) {
  while (gpsSerial.available() > 0) {
    char c = static_cast<char>(gpsSerial.read());
    gps.encode(c);
    ultimoDatoGps = ahora;
    if (GPS_ECO_CRUDO) {
      // Lo que no sea texto NMEA se ve como '.', para distinguirlo de un corte.
      bool esTexto = (c >= 32 && c < 127) || c == '\r' || c == '\n';
      Serial.write(esTexto ? c : '.');
    }
  }
  vigilarPuertoGps(ahora);
  avanzarTemperatura(ahora);
}

bool hayTemperatura(uint32_t ahora) {
  return lecturaValida && ahora - momentoLectura < TEMP_VIGENCIA_MS;
}

float temperaturaC() { return ultimaTemperatura; }

bool hayFix() {
  // isValid() sigue en true aunque se pierda la señal: por eso se mira también
  // la edad. TinyGPS++ solo actualiza la posición con $GPRMC "A" o $GPGGA con fix.
  return gps.location.isValid() && gps.location.age() < GPS_FIX_VIGENCIA_MS;
}

double latitud() { return gps.location.lat(); }
double longitud() { return gps.location.lng(); }

int satelites() {
  return gps.satellites.isValid() ? static_cast<int>(gps.satellites.value()) : -1;
}

bool gpsResponde() { return gps.charsProcessed() > 0; }

uint32_t gpsCaracteres() { return gps.charsProcessed(); }
uint32_t gpsFrasesValidas() { return gps.passedChecksum(); }
uint32_t gpsFrasesCorruptas() { return gps.failedChecksum(); }
uint32_t gpsReinicios() { return reiniciosGps; }

}  // namespace sensores
