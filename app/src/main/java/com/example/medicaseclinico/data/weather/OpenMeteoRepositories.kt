package com.example.medicaseclinico.data.weather

import com.example.medicaseclinico.domain.model.GeoPlace
import com.example.medicaseclinico.domain.model.Weather
import com.example.medicaseclinico.domain.model.WeatherError
import com.example.medicaseclinico.domain.model.WeatherException
import com.example.medicaseclinico.domain.repository.PlaceSearchRepository
import com.example.medicaseclinico.domain.repository.WeatherRepository
import kotlinx.coroutines.CancellationException
import java.io.IOException
import java.net.URLEncoder
import java.util.Locale

/**
 * Clima con Open-Meteo: servicio público y gratuito, sin clave ni cuenta (el proyecto no
 * usa servicios que pidan tarjeta de crédito).
 *
 * Privacidad: solo viajan unas coordenadas, y redondeadas a dos decimales (unos 1,1 km):
 * para saber si hace calor sobra más precisión, y así no se envía el punto exacto donde
 * está la persona o su estuche.
 */
class OpenMeteoWeatherRepository : WeatherRepository {

    private val fetcher = HttpJsonFetcher()

    override suspend fun weatherAt(latitude: Double, longitude: Double): Result<Weather> =
        request { OpenMeteoParser.parseWeather(fetcher.get(weatherUrl(latitude, longitude))) }

    private fun weatherUrl(latitude: Double, longitude: Double): String =
        "https://api.open-meteo.com/v1/forecast" +
            "?latitude=${coordinate(latitude)}&longitude=${coordinate(longitude)}" +
            "&current=temperature_2m,apparent_temperature,weather_code,precipitation,wind_speed_10m" +
            "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
            "&forecast_days=1&timezone=auto"

    private fun coordinate(value: Double): String = String.format(Locale.ROOT, "%.2f", value)
}

/**
 * Búsqueda de lugares con la API de geocodificación de Open-Meteo, para ubicar el "lugar"
 * de un evento del calendario. Solo se envía el texto del lugar, recortado.
 */
class OpenMeteoPlaceSearchRepository : PlaceSearchRepository {

    private val fetcher = HttpJsonFetcher()

    override suspend fun findPlace(query: String): Result<GeoPlace?> {
        for (candidate in PlaceQueries.candidates(query.trim().take(MAX_QUERY_LENGTH))) {
            val encoded = URLEncoder.encode(candidate, "UTF-8")
            val result = request {
                OpenMeteoParser.parsePlace(
                    fetcher.get(
                        "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=es&format=json"
                    )
                )
            }
            // Un fallo de red corta la búsqueda; "no encontrado" prueba con el siguiente texto.
            if (result.isFailure || result.getOrNull() != null) return result
        }
        return Result.success(null)
    }

    private companion object {
        const val MAX_QUERY_LENGTH = 100
    }
}

/** Ejecuta la consulta y traduce sus fallos a errores de dominio, sin tragarse la cancelación. */
private inline fun <T> request(block: () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        Result.failure(WeatherException(WeatherError.NETWORK, e))
    } catch (e: Exception) {
        // JSON mal formado, campo obligatorio ausente o cualquier otra respuesta que no se entienda.
        Result.failure(WeatherException(WeatherError.INVALID_RESPONSE, e))
    }
