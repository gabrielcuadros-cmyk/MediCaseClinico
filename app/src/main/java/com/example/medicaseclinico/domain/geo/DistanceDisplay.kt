package com.example.medicaseclinico.domain.geo

import kotlin.math.roundToInt

/**
 * Una distancia lista para escribir: metros enteros o kilómetros con un decimal.
 *
 * Decidir la unidad y el redondeo aquí (y no al dibujar) permite probar los cortes
 * en la JVM: 999,6 m no debe verse como "1000 m" sino como "1,0 km".
 */
sealed interface DistanceDisplay {
    data class Meters(val value: Int) : DistanceDisplay

    data class Kilometers(val value: Double) : DistanceDisplay
}

/** Menos de esto se muestra en metros; desde aquí, en kilómetros. */
private const val METERS_PER_KILOMETER = 1_000.0

/** Convierte [meters] (negativos y no finitos se tratan como 0) en algo que la pantalla pueda escribir. */
fun displayDistance(meters: Double): DistanceDisplay {
    val safe = if (meters.isFinite() && meters > 0.0) meters else 0.0
    val roundedMeters = safe.roundToInt()
    if (roundedMeters < METERS_PER_KILOMETER) return DistanceDisplay.Meters(roundedMeters)
    val kilometers = (safe / METERS_PER_KILOMETER * 10.0).roundToInt() / 10.0
    return DistanceDisplay.Kilometers(kilometers)
}
