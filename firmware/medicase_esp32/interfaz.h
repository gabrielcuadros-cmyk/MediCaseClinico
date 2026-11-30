// =====================================================================
//  interfaz.h — Pantalla LCD, LEDs, zumbador y alarma sonora
// =====================================================================
//  Solo muestra: recibe en cada vuelta lo que hay que enseñar (Vista) y
//  decide qué escribir, qué LED encender y cuándo pitar. Nada se bloquea.
// =====================================================================
#pragma once

#include <Arduino.h>

#include "cerradura.h"

namespace interfaz {

struct Vista {
  bool hayTemperatura;
  float temperatura;
  bool hayFix;
  double latitud;
  double longitud;
  cerradura::Estado cerradura;
};

void iniciar(uint32_t ahora);
void actualizar(uint32_t ahora, const Vista& vista);

/** true durante la pantalla de bienvenida (el teclado aún no responde). */
bool enPantallaInicio(uint32_t ahora);

/** Pitido corto que no bloquea (tone con duración). */
void pitar(unsigned frecuenciaHz, uint32_t duracionMs);

/** Alarma sonora del Modo Pérdida: suena hasta que se apaga por MQTT o con el PIN. */
void fijarAlarma(bool encendida);
bool alarmaEncendida();

}  // namespace interfaz
