#include "protocolo.h"

#include <ArduinoJson.h>

#include "config.h"

namespace protocolo {

namespace {

/** snprintf que avisa si el texto no cupo entero (un JSON cortado no sirve). */
template <typename... Args>
bool formatear(char* buf, size_t tam, const char* formato, Args... args) {
  int n = snprintf(buf, tam, formato, args...);
  return n > 0 && static_cast<size_t>(n) < tam;
}

/**
 * Solo letras, dígitos y guiones (un UUID). Así el id se puede devolver dentro
 * de un JSON sin escapar nada, y un mensaje raro no rompe la respuesta.
 */
bool idValido(const char* id) {
  size_t n = strlen(id);
  if (n == 0 || n > ID_MAX) return false;
  for (size_t i = 0; i < n; i++) {
    char c = id[i];
    if (!isalnum(static_cast<unsigned char>(c)) && c != '-') return false;
  }
  return true;
}

/** Copia `valor` en `destino` si es un PIN de 4 dígitos en texto (§10.2). */
bool leerPin(JsonVariantConst valor, char (&destino)[PIN_TEXTO]) {
  if (!valor.is<const char*>()) return false;
  const char* pin = valor.as<const char*>();
  if (strlen(pin) != PIN_LONGITUD) return false;
  for (size_t i = 0; i < PIN_LONGITUD; i++) {
    if (!isdigit(static_cast<unsigned char>(pin[i]))) return false;
  }
  memcpy(destino, pin, PIN_LONGITUD);
  destino[PIN_LONGITUD] = '\0';
  return true;
}

}  // namespace

static_assert(PIN_TEXTO == PIN_LONGITUD + 1, "PIN_TEXTO debe coincidir con PIN_LONGITUD de config.h");

bool jsonTemperatura(char* buf, size_t tam, float celsius) {
  return formatear(buf, tam, "{\"celsius\":%.2f}", celsius);
}

bool jsonUbicacion(char* buf, size_t tam, bool fix, double lat, double lng) {
  // Sin fix NUNCA se mandan coordenadas: ni de prueba ni la última conocida.
  if (!fix) return formatear(buf, tam, "{\"fix\":false}");
  return formatear(buf, tam, "{\"fix\":true,\"lat\":%.6f,\"lng\":%.6f}", lat, lng);
}

bool jsonCierre(char* buf, size_t tam, bool abierto, bool seguro) {
  return formatear(buf, tam, "{\"cierre\":\"%s\",\"seguro\":%s}",
                   abierto ? "abierto" : "cerrado", seguro ? "true" : "false");
}

bool jsonAcceso(char* buf, size_t tam, TipoAcceso tipo, uint8_t intentosFallidos) {
  const char* nombre = "concedido";
  if (tipo == TipoAcceso::DENEGADO) nombre = "denegado";
  if (tipo == TipoAcceso::BLOQUEO) nombre = "bloqueo";
  return formatear(buf, tam, "{\"tipo\":\"%s\",\"intentosFallidos\":%u}",
                   nombre, static_cast<unsigned>(intentosFallidos));
}

bool jsonRespuesta(char* buf, size_t tam, const char* id, const char* error) {
  if (error == nullptr) return formatear(buf, tam, "{\"id\":\"%s\",\"ok\":true}", id);
  return formatear(buf, tam, "{\"id\":\"%s\",\"ok\":false,\"error\":\"%s\"}", id, error);
}

TipoOrden tipoDeTopic(const char* subtopic) {
  if (strcmp(subtopic, TOPIC_ORDEN_PIN) == 0) return TipoOrden::PIN;
  if (strcmp(subtopic, TOPIC_ORDEN_SEGURO) == 0) return TipoOrden::SEGURO;
  if (strcmp(subtopic, TOPIC_ORDEN_ALARMA) == 0) return TipoOrden::ALARMA;
  if (strcmp(subtopic, TOPIC_ORDEN_GPS) == 0) return TipoOrden::GPS;
  return TipoOrden::DESCONOCIDA;
}

const char* nombreOrden(TipoOrden tipo) {
  switch (tipo) {
    case TipoOrden::PIN: return TOPIC_ORDEN_PIN;
    case TipoOrden::SEGURO: return TOPIC_ORDEN_SEGURO;
    case TipoOrden::ALARMA: return TOPIC_ORDEN_ALARMA;
    case TipoOrden::GPS: return TOPIC_ORDEN_GPS;
    default: return "desconocida";
  }
}

OrdenLeida leerOrden(TipoOrden tipo, const char* payload, size_t longitud, bool aceptarPin) {
  OrdenLeida orden;
  JsonDocument doc;
  // ArduinoJson copia los textos en su propia memoria; doc.clear() la libera al final.
  if (deserializeJson(doc, payload, longitud)) return orden;  // JSON roto y sin id legible

  JsonVariantConst id = doc["id"];
  if (!id.is<const char*>() || !idValido(id.as<const char*>())) return orden;
  strncpy(orden.id, id.as<const char*>(), ID_MAX);
  orden.tieneId = true;

  switch (tipo) {
    case TipoOrden::ALARMA: {
      JsonVariantConst encender = doc["encender"];
      if (encender.is<bool>()) {
        orden.encender = encender.as<bool>();
        orden.valida = true;
      }
      break;
    }
    case TipoOrden::GPS: {
      JsonVariantConst segundos = doc["segundos"];
      if (segundos.is<int>()) {
        int s = segundos.as<int>();
        if (s >= GPS_INTERVALO_MIN_S && s <= GPS_INTERVALO_MAX_S) {
          orden.segundos = static_cast<uint8_t>(s);
          orden.valida = true;
        }
      }
      break;
    }
    case TipoOrden::PIN:
      // Sin TLS ni siquiera se mira el PIN: la respuesta será "requiere_tls".
      orden.valida = !aceptarPin || (leerPin(doc["pinActual"], orden.pinActual) &&
                                     leerPin(doc["pinNuevo"], orden.pinNuevo));
      break;
    case TipoOrden::SEGURO: {
      if (!aceptarPin) {
        orden.valida = true;
        break;
      }
      JsonVariantConst activar = doc["activar"];
      if (activar.is<bool>() && leerPin(doc["pinActual"], orden.pinActual)) {
        orden.activar = activar.as<bool>();
        orden.valida = true;
      }
      break;
    }
    default:
      break;
  }
  if (!orden.valida) olvidarPines(orden);  // un PIN a medias no sirve para nada
  doc.clear();
  return orden;
}

void olvidarPines(OrdenLeida& orden) {
  // volatile: el compilador no puede saltarse este borrado aunque la orden no se use más.
  volatile char* actual = orden.pinActual;
  volatile char* nuevo = orden.pinNuevo;
  for (size_t i = 0; i < PIN_TEXTO; i++) {
    actual[i] = 0;
    nuevo[i] = 0;
  }
}

}  // namespace protocolo
