// =====================================================================
//  cerradura.h — Teclado 4x4, PIN, seguro, servomotor y bloqueo
// =====================================================================
//  Funciona igual con o sin red: abrir el estuche nunca depende del Wi-Fi.
//  Lo que pasa (accesos y cambios del cierre) queda en una cola de eventos
//  que el sketch principal publica por MQTT si hay conexión.
// =====================================================================
#pragma once

#include <Arduino.h>

#include "config.h"
#include "protocolo.h"

namespace cerradura {

/** Qué está haciendo la cerradura (decide qué muestra la pantalla). */
enum class Modo : uint8_t { REPOSO, ABIERTO, CLAVE_INCORRECTA, BLOQUEADO };

struct Estado {
  Modo modo;
  char clave[PIN_LONGITUD + 1];  // lo tecleado hasta ahora (se ve en la LCD, como en el original)
  uint32_t pulsaciones;          // crece con cada tecla útil: la pantalla vuelve a la página de la clave
  uint8_t intentosFallidos;
  uint32_t bloqueoRestanteMs;
};

struct Evento {
  enum class Tipo : uint8_t { ACCESO, CIERRE } tipo;
  protocolo::TipoAcceso acceso;  // solo en ACCESO
  uint8_t intentosFallidos;      // solo en ACCESO
  bool pinCorrecto;              // ACCESO concedido tecleando el PIN (apaga la alarma)
};

/** Resultado de una orden remota que exige el PIN actual (orden/pin, orden/seguro). */
enum class ResultadoOrden : uint8_t { OK, PIN_INCORRECTO, BLOQUEADO, VALOR_INVALIDO };

void iniciar(uint32_t ahora);
void actualizar(uint32_t ahora);

/**
 * Cambia el PIN y lo guarda en NVS (§10.2). Un pinActual equivocado cuenta como
 * intento fallido, igual que uno tecleado, y puede bloquear el estuche.
 * Los dos PIN deben venir ya validados (4 dígitos): no se guardan ni se imprimen.
 */
ResultadoOrden cambiarPin(const char* pinActual, const char* pinNuevo, uint32_t ahora);

/** Activa o quita el seguro (§10.3), lo guarda en NVS y avisa con un evento CIERRE. */
ResultadoOrden fijarSeguro(bool activar, const char* pinActual, uint32_t ahora);

Estado estado(uint32_t ahora);
bool estaAbierto();
bool seguroActivo();

/** Saca el evento más antiguo pendiente. false si no hay ninguno. */
bool tomarEvento(Evento& evento);

}  // namespace cerradura
