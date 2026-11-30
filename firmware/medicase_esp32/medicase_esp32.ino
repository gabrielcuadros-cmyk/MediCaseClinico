// =====================================================================
//  MediCase Clínico — Firmware del estuche (ESP32 Dev Module)
// =====================================================================
//  Estuche refrigerado de insulina: LCD 16x2, DS18B20, GPS NEO-6M,
//  servomotor, LEDs, zumbador y teclado 4x4. Publica por MQTT siguiendo
//  hardware/mqtt-protocol.md (versión 1) del proyecto de la app.
//
//  Pestañas del sketch:
//    config.h      pines, tiempos y valores de fábrica
//    secrets.h     tu Wi-Fi y tu broker (copia de secrets.example.h)
//    sensores      temperatura y GPS
//    cerradura     teclado, PIN, seguro, servo y bloqueo
//    interfaz      LCD, LEDs y zumbador
//    protocolo     los JSON de cada topic
//    red           Wi-Fi y MQTT con reconexión automática (con o sin TLS)
//    certificados.h  raíces de Let's Encrypt para verificar el broker por TLS
//
//  Nada usa delay(): el loop() da miles de vueltas por segundo y cada
//  módulo mira el reloj (millis) para saber si le toca hacer algo.
// =====================================================================

#include "cerradura.h"
#include "config.h"
#include "interfaz.h"
#include "protocolo.h"
#include "red.h"
#include "sensores.h"

static uint8_t intervaloGpsS = GPS_INTERVALO_DEFECTO_S;  // orden/gps; no se guarda (§10.5)
static uint32_t ultimaTemperaturaPublicada = 0;
static uint32_t ultimaUbicacionPublicada = 0;
static uint32_t ultimoResumen = 0;

/**
 * Última respuesta de cada tipo de orden. QoS 1 puede entregar una orden dos
 * veces: si se repite el id, se reenvía la misma respuesta sin ejecutar nada (§10.1).
 */
struct UltimaRespuesta {
  char id[protocolo::ID_MAX + 1];
  char json[128];
};
static UltimaRespuesta ultimasRespuestas[protocolo::NUM_TIPOS_ORDEN] = {};

static const char* textoAcceso(protocolo::TipoAcceso tipo) {
  switch (tipo) {
    case protocolo::TipoAcceso::CONCEDIDO: return "concedido";
    case protocolo::TipoAcceso::DENEGADO: return "denegado";
    case protocolo::TipoAcceso::BLOQUEO: return "bloqueo";
  }
  return "?";
}

static void publicarCierre() {
  char json[64];
  if (protocolo::jsonCierre(json, sizeof(json), cerradura::estaAbierto(), cerradura::seguroActivo())) {
    red::publicar(protocolo::TOPIC_CIERRE, json, 1, true);
  }
}

/** Accesos por teclado y cambios del cierre → MQTT (si no hay conexión, se pierden: §9). */
static void atenderEventosCerradura() {
  cerradura::Evento evento;
  while (cerradura::tomarEvento(evento)) {
    if (evento.tipo == cerradura::Evento::Tipo::CIERRE) {
      publicarCierre();
      continue;
    }
    // Decisión del proyecto: el PIN correcto + '*' apaga la alarma y abre.
    if (evento.acceso == protocolo::TipoAcceso::CONCEDIDO && evento.pinCorrecto &&
        interfaz::alarmaEncendida()) {
      interfaz::fijarAlarma(false);
      Serial.println("[alarma] Apagada con el PIN correcto");
    }
    char json[64];
    if (protocolo::jsonAcceso(json, sizeof(json), evento.acceso, evento.intentosFallidos)) {
      red::publicar(protocolo::TOPIC_ACCESO, json, 1, false);
    }
    Serial.printf("[acceso] %s (intentos fallidos: %u)\n", textoAcceso(evento.acceso),
                  static_cast<unsigned>(evento.intentosFallidos));
  }
}

/** Error de orden/respuesta para lo que contestó la cerradura (nullptr = ok). */
static const char* errorDe(cerradura::ResultadoOrden resultado) {
  switch (resultado) {
    case cerradura::ResultadoOrden::OK: return nullptr;
    case cerradura::ResultadoOrden::PIN_INCORRECTO: return protocolo::ERROR_PIN_INCORRECTO;
    case cerradura::ResultadoOrden::BLOQUEADO: return protocolo::ERROR_BLOQUEADO;
    case cerradura::ResultadoOrden::VALOR_INVALIDO: return protocolo::ERROR_VALOR_INVALIDO;
  }
  return protocolo::ERROR_VALOR_INVALIDO;
}

/** Ejecuta una orden ya leída. Devuelve el error para orden/respuesta, o nullptr si fue bien. */
static const char* ejecutarOrden(protocolo::TipoOrden tipo, const protocolo::OrdenLeida& orden,
                                 uint32_t ahora) {
  switch (tipo) {
    case protocolo::TipoOrden::PIN:
      // Sin TLS el PIN nunca se acepta: viajaría sin cifrar (§11).
      if (!red::usaTls()) return protocolo::ERROR_REQUIERE_TLS;
      if (!orden.valida) return protocolo::ERROR_VALOR_INVALIDO;
      return errorDe(cerradura::cambiarPin(orden.pinActual, orden.pinNuevo, ahora));
    case protocolo::TipoOrden::SEGURO:
      if (!red::usaTls()) return protocolo::ERROR_REQUIERE_TLS;
      if (!orden.valida) return protocolo::ERROR_VALOR_INVALIDO;
      return errorDe(cerradura::fijarSeguro(orden.activar, orden.pinActual, ahora));
    case protocolo::TipoOrden::ALARMA:
      if (!orden.valida) return protocolo::ERROR_VALOR_INVALIDO;
      interfaz::fijarAlarma(orden.encender);
      return nullptr;
    case protocolo::TipoOrden::GPS:
      if (!orden.valida) return protocolo::ERROR_VALOR_INVALIDO;
      intervaloGpsS = orden.segundos;
      return nullptr;
    default:
      return protocolo::ERROR_VALOR_INVALIDO;
  }
}

static void atenderOrdenes(uint32_t ahora) {
  red::Mensaje mensaje;
  while (red::tomarMensaje(mensaje)) {
    protocolo::TipoOrden tipo = protocolo::tipoDeTopic(mensaje.subtopic);
    if (tipo == protocolo::TipoOrden::DESCONOCIDA) continue;
    const char* nombre = protocolo::nombreOrden(tipo);

    // Una orden retenida en el broker es vieja: ejecutarla sería repetir algo pasado.
    if (mensaje.retenido) {
      Serial.printf("[orden] %s retenida: se ignora\n", nombre);
      continue;
    }

    // Solo con TLS se copian los PIN de orden/pin y orden/seguro.
    protocolo::OrdenLeida orden =
        protocolo::leerOrden(tipo, mensaje.payload, mensaje.longitud, red::usaTls());
    // Podría traer un PIN: no se deja en memoria ni se imprime nunca.
    memset(mensaje.payload, 0, sizeof(mensaje.payload));
    if (!orden.tieneId) {
      Serial.printf("[orden] %s sin id valido: se ignora\n", nombre);
      continue;
    }

    UltimaRespuesta& ultima = ultimasRespuestas[static_cast<size_t>(tipo)];
    if (strcmp(ultima.id, orden.id) == 0) {
      // Repetida por QoS 1: no se vuelve a comprobar el PIN (no cuenta como otro intento).
      protocolo::olvidarPines(orden);
      red::publicar(protocolo::TOPIC_RESPUESTA, ultima.json, 1, false);
      Serial.printf("[orden] %s repetida (id %s): se reenvia la misma respuesta\n", nombre, orden.id);
      continue;
    }

    const char* error = ejecutarOrden(tipo, orden, ahora);
    protocolo::olvidarPines(orden);
    char json[sizeof(ultima.json)];
    if (!protocolo::jsonRespuesta(json, sizeof(json), orden.id, error)) continue;
    strcpy(ultima.id, orden.id);
    strcpy(ultima.json, json);
    red::publicar(protocolo::TOPIC_RESPUESTA, json, 1, false);
    Serial.printf("[orden] %s -> %s\n", nombre, error == nullptr ? "ok" : error);
  }
}

static void publicarPeriodicos(uint32_t ahora) {
  // §3: tras cada conexión, el cierre retenido (estado y órdenes los hace red).
  if (red::tomarConexionNueva()) publicarCierre();

  if (ahora - ultimaTemperaturaPublicada >= PUBLICAR_TEMP_MS) {
    ultimaTemperaturaPublicada = ahora;
    char json[32];
    // Sin lectura válida no se publica nada (§5): la app mostrará "--".
    if (sensores::hayTemperatura(ahora) &&
        protocolo::jsonTemperatura(json, sizeof(json), sensores::temperaturaC())) {
      red::publicar(protocolo::TOPIC_TEMPERATURA, json, 0, false);
    }
  }

  if (ahora - ultimaUbicacionPublicada >= static_cast<uint32_t>(intervaloGpsS) * 1000UL) {
    ultimaUbicacionPublicada = ahora;
    char json[64];
    if (protocolo::jsonUbicacion(json, sizeof(json), sensores::hayFix(), sensores::latitud(),
                                 sensores::longitud())) {
      red::publicar(protocolo::TOPIC_UBICACION, json, 0, false);
    }
  }
}

static interfaz::Vista vistaActual(uint32_t ahora) {
  interfaz::Vista vista{};
  vista.hayTemperatura = sensores::hayTemperatura(ahora);
  vista.temperatura = sensores::temperaturaC();
  vista.hayFix = sensores::hayFix();
  vista.latitud = sensores::latitud();
  vista.longitud = sensores::longitud();
  vista.cerradura = cerradura::estado(ahora);
  return vista;
}

/** Resumen en el Monitor Serie (115200 baudios). Nunca imprime contraseñas ni PIN. */
static void imprimirResumen(uint32_t ahora) {
  if (ahora - ultimoResumen < ESTADO_SERIAL_MS) return;
  ultimoResumen = ahora;

  Serial.println("==========================================");
  if (!red::configuracionValida()) {
    Serial.println("Red: desactivada (revisa secrets.h)");
  } else {
    Serial.printf("WiFi: %s | MQTT: %s\n", red::wifiConectado() ? "conectado" : "desconectado",
                  red::mqttConectado() ? "conectado" : "desconectado");
  }
  if (sensores::hayTemperatura(ahora)) {
    Serial.printf("Temp: %.2f C\n", sensores::temperaturaC());
  } else {
    Serial.println("Temp: sin lectura (revisa el DS18B20 en GPIO 4)");
  }
  if (sensores::hayFix()) {
    Serial.printf("GPS: %.6f, %.6f (satelites: %d)\n", sensores::latitud(), sensores::longitud(),
                  sensores::satelites());
    Serial.printf("Google Maps: https://www.google.com/maps?q=%.6f,%.6f\n", sensores::latitud(),
                  sensores::longitud());
  } else if (!sensores::gpsResponde()) {
    Serial.println("GPS: no llegan datos del modulo (revisa RX16/TX17 y su alimentacion)");
  } else {
    // Satélites usados en el cálculo, no los vistos: sin fix siempre es 0.
    Serial.printf("GPS: sin senal, buscando satelites (en uso: %d)\n", sensores::satelites());
  }
  Serial.printf("GPS datos: %lu caracteres | %lu frases validas | %lu corruptas | %lu reinicios\n",
                static_cast<unsigned long>(sensores::gpsCaracteres()),
                static_cast<unsigned long>(sensores::gpsFrasesValidas()),
                static_cast<unsigned long>(sensores::gpsFrasesCorruptas()),
                static_cast<unsigned long>(sensores::gpsReinicios()));
  if (sensores::gpsCaracteres() > 0 && sensores::gpsFrasesValidas() == 0) {
    Serial.println("GPS: llegan datos pero ninguna frase valida (revisa GPS_BAUDIOS y la masa comun)");
  }
  Serial.printf("Cierre: %s | Seguro: %s | Alarma: %s | Intervalo GPS: %u s\n",
                cerradura::estaAbierto() ? "abierto" : "cerrado", cerradura::seguroActivo() ? "si" : "no",
                interfaz::alarmaEncendida() ? "sonando" : "apagada", static_cast<unsigned>(intervaloGpsS));
}

void setup() {
  Serial.begin(115200);
  uint32_t ahora = millis();

  interfaz::iniciar(ahora);
  sensores::iniciar();
  cerradura::iniciar(ahora);
  red::iniciar();

  Serial.println();
  Serial.println("MediCase - firmware MQTT (protocolo v1)");
  Serial.printf("Client ID: %s\n", red::clientId());
  if (red::configuracionValida()) Serial.printf("Raiz de los topics: %s\n", red::raiz());
}

void loop() {
  uint32_t ahora = millis();

  sensores::actualizar(ahora);
  red::actualizar(ahora);
  if (!interfaz::enPantallaInicio(ahora)) cerradura::actualizar(ahora);

  atenderEventosCerradura();
  atenderOrdenes(ahora);
  publicarPeriodicos(ahora);

  interfaz::actualizar(ahora, vistaActual(ahora));
  imprimirResumen(ahora);
}
