// =====================================================================
//  red.h — Wi-Fi y MQTT (hardware/mqtt-protocol.md, §2–§4)
// =====================================================================
//  Se conecta solo y se reconecta solo, sin detener nunca el loop():
//  el teclado y el servo siguen funcionando aunque no haya red.
//  Los mensajes recibidos se guardan en una cola y el loop() los atiende.
// =====================================================================
#pragma once

#include <Arduino.h>

namespace red {

constexpr size_t SUBTOPIC_MAX = 64;
constexpr size_t PAYLOAD_MAX  = 256;

/** Un mensaje recibido de una orden, ya sin la raíz del topic. */
struct Mensaje {
  char subtopic[SUBTOPIC_MAX];
  char payload[PAYLOAD_MAX];
  size_t longitud;
  bool retenido;
};

void iniciar();
void actualizar(uint32_t ahora);

/** false si secrets.h está vacío o mal escrito: el estuche funciona sin red. */
bool configuracionValida();
bool wifiConectado();
bool mqttConectado();

/**
 * true si la conexión con el broker va cifrada y con el certificado verificado
 * (MQTT_USE_TLS en secrets.h). Solo entonces se aceptan orden/pin y orden/seguro.
 */
bool usaTls();

/** true una sola vez tras cada conexión al broker: momento de publicar el cierre. */
bool tomarConexionNueva();

/** Saca el mensaje recibido más antiguo. false si no hay ninguno. */
bool tomarMensaje(Mensaje& mensaje);

/** Publica en <raíz>/<subtopic>. Sin conexión devuelve false y no guarda nada. */
bool publicar(const char* subtopic, const char* json, uint8_t qos, bool retenido);

const char* clientId();
const char* raiz();

}  // namespace red
