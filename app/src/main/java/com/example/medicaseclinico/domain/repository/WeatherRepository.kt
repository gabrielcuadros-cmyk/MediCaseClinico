package com.example.medicaseclinico.domain.repository

import com.example.medicaseclinico.domain.model.GeoPlace
import com.example.medicaseclinico.domain.model.Weather

/**
 * Clima de un lugar. Ningún método lanza excepciones: los fallos llegan en el `Result`
 * como [com.example.medicaseclinico.domain.model.WeatherException].
 */
interface WeatherRepository {
    /** Clima ahora y previsión de hoy en las coordenadas dadas. */
    suspend fun weatherAt(latitude: Double, longitude: Double): Result<Weather>
}

/**
 * Búsqueda de lugares por nombre, para ubicar el destino de un evento del calendario.
 * Mismas reglas de errores que [WeatherRepository].
 */
interface PlaceSearchRepository {
    /** El lugar que mejor coincide con [query], o `null` si no se encontró ninguno. */
    suspend fun findPlace(query: String): Result<GeoPlace?>
}
