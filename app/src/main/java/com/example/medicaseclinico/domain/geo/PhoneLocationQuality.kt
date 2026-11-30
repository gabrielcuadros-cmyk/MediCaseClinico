package com.example.medicaseclinico.domain.geo

import com.example.medicaseclinico.domain.model.PhoneLocation

/** Diferencia de hora a partir de la cual una lectura se considera claramente más nueva o más vieja. */
private const val SIGNIFICANT_AGE_MS = 10_000L

/**
 * Decide si esta lectura del teléfono debe reemplazar a la que ya se muestra.
 *
 * El teléfono entrega posiciones de dos fuentes a la vez (GPS y red) y la de red
 * es menos precisa: sin esta regla el punto del mapa saltaría de un lado a otro.
 * Gana la lectura claramente más nueva; si son de la misma época, la más precisa.
 * Es la misma idea que recomienda la documentación de Android, en una función
 * pura para probarla en la JVM.
 */
fun PhoneLocation.isBetterThan(current: PhoneLocation?): Boolean {
    if (current == null) return true
    val ageDifference = timestamp - current.timestamp
    if (ageDifference > SIGNIFICANT_AGE_MS) return true
    if (ageDifference < -SIGNIFICANT_AGE_MS) return false
    val newAccuracy = accuracyMeters ?: Float.MAX_VALUE
    val currentAccuracy = current.accuracyMeters ?: Float.MAX_VALUE
    return newAccuracy <= currentAccuracy
}
