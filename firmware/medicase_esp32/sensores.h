// =====================================================================
//  sensores.h — Temperatura (DS18B20) y posición (GPS NEO-6M)
// =====================================================================
//  Regla de oro: si no hay una medida real, se dice "no hay dato".
//  Nunca una temperatura fija ni coordenadas de prueba.
// =====================================================================
#pragma once

#include <Arduino.h>

namespace sensores {

void iniciar();

/** Llamar en cada vuelta de loop(): lee el GPS y avanza la lectura del DS18B20. */
void actualizar(uint32_t ahora);

/** true si hay una temperatura válida y reciente. */
bool hayTemperatura(uint32_t ahora);
float temperaturaC();

/** true solo si el GPS dio una posición válida hace poco (hay fix ahora). */
bool hayFix();
double latitud();
double longitud();
/** Satélites que ve el GPS, o -1 si aún no lo sabe (solo para el Monitor Serie). */
int satelites();
/** true si alguna vez llegaron datos por el puerto del GPS (sirve para ver si está cableado). */
bool gpsResponde();
/**
 * Contadores de TinyGPS++ para el Monitor Serie. Caracteres que suben sin frases
 * válidas = velocidad equivocada o ruido; muchas corruptas = búfer desbordado o
 * cable flojo; válidas sin fix = el módulo funciona pero no ve el cielo.
 */
uint32_t gpsCaracteres();
uint32_t gpsFrasesValidas();
uint32_t gpsFrasesCorruptas();
/** Veces que se reabrió el puerto del GPS porque el módulo dejó de hablar. */
uint32_t gpsReinicios();

}  // namespace sensores
