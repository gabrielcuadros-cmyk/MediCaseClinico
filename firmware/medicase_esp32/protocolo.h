// =====================================================================
//  protocolo.h — Los JSON del contrato hardware/mqtt-protocol.md
// =====================================================================
//  Aquí solo se construyen y se leen mensajes: este módulo no sabe nada
//  de Wi-Fi, del servo ni de la pantalla. Si cambia un JSON en la app,
//  se cambia aquí (y en el contrato).
// =====================================================================
#pragma once

#include <Arduino.h>

namespace protocolo {

// Subtopics bajo la raíz (<prefijo> o <prefijo>/<id>).
constexpr const char* TOPIC_ESTADO       = "estado";
constexpr const char* TOPIC_TEMPERATURA  = "temperatura";
constexpr const char* TOPIC_UBICACION    = "ubicacion";
constexpr const char* TOPIC_CIERRE       = "cierre";
constexpr const char* TOPIC_ACCESO       = "acceso";
constexpr const char* TOPIC_ORDEN_PIN    = "orden/pin";
constexpr const char* TOPIC_ORDEN_SEGURO = "orden/seguro";
constexpr const char* TOPIC_ORDEN_ALARMA = "orden/alarma";
constexpr const char* TOPIC_ORDEN_GPS    = "orden/gps";
constexpr const char* TOPIC_RESPUESTA    = "orden/respuesta";

constexpr const char* ESTADO_ONLINE  = "{\"online\":true}";
constexpr const char* ESTADO_OFFLINE = "{\"online\":false}";  // también es el LWT

// Errores de orden/respuesta (§10.1).
constexpr const char* ERROR_PIN_INCORRECTO = "pin_incorrecto";
constexpr const char* ERROR_BLOQUEADO      = "bloqueado";
constexpr const char* ERROR_VALOR_INVALIDO = "valor_invalido";
constexpr const char* ERROR_REQUIERE_TLS   = "requiere_tls";

// PIN de 4 dígitos (config.h: PIN_LONGITUD) más el '\0'.
constexpr size_t PIN_TEXTO = 5;

// Los "id" de las órdenes son UUID (36 caracteres): se admite hasta 40.
constexpr size_t ID_MAX = 40;

enum class TipoAcceso : uint8_t { CONCEDIDO, DENEGADO, BLOQUEO };

enum class TipoOrden : uint8_t { PIN, SEGURO, ALARMA, GPS, DESCONOCIDA };
constexpr size_t NUM_TIPOS_ORDEN = 4;  // las conocidas, para recordar el último id de cada una

/**
 * Lo que se pudo leer de una orden. Solo lleva PIN si se leyó con aceptarPin
 * (conexión TLS); quien la use debe borrarla con olvidarPines() al terminar.
 */
struct OrdenLeida {
  bool tieneId = false;        // sin id no hay a quién responder: se ignora
  char id[ID_MAX + 1] = {0};
  bool valida = false;         // false → responder "valor_invalido"
  bool encender = false;       // orden/alarma
  uint8_t segundos = 0;        // orden/gps
  bool activar = false;        // orden/seguro
  char pinActual[PIN_TEXTO] = {0};  // orden/pin y orden/seguro
  char pinNuevo[PIN_TEXTO] = {0};   // orden/pin
};

// --- Construcción (devuelven false si el buffer no alcanza) ---
bool jsonTemperatura(char* buf, size_t tam, float celsius);
bool jsonUbicacion(char* buf, size_t tam, bool fix, double lat, double lng);
bool jsonCierre(char* buf, size_t tam, bool abierto, bool seguro);
bool jsonAcceso(char* buf, size_t tam, TipoAcceso tipo, uint8_t intentosFallidos);
/** error == nullptr → {"id":…,"ok":true}. */
bool jsonRespuesta(char* buf, size_t tam, const char* id, const char* error);

// --- Lectura de órdenes ---
TipoOrden tipoDeTopic(const char* subtopic);
const char* nombreOrden(TipoOrden tipo);
/**
 * Lee una orden. Con aceptarPin = false (sin TLS) orden/pin y orden/seguro solo
 * sacan el id: el PIN que traigan ni se copia.
 */
OrdenLeida leerOrden(TipoOrden tipo, const char* payload, size_t longitud, bool aceptarPin);

/** Borra los PIN de la orden de la memoria (no basta con que salga de ámbito). */
void olvidarPines(OrdenLeida& orden);

}  // namespace protocolo
