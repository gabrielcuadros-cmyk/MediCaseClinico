package com.example.medicaseclinico.data.weather

import com.example.medicaseclinico.domain.model.GeoPlace
import com.example.medicaseclinico.domain.model.Weather
import com.example.medicaseclinico.domain.model.WeatherCondition
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import kotlin.math.roundToInt

/**
 * Lee las respuestas JSON de Open-Meteo (clima y búsqueda de lugares).
 *
 * Es una función pura para probarla en la JVM con respuestas de ejemplo, sin red. Lo que
 * el servicio no informa queda en `null`; una respuesta sin lo imprescindible (la
 * temperatura, las coordenadas) lanza [JSONException] y el repositorio la trata como
 * respuesta inválida.
 */
internal object OpenMeteoParser {

    fun parseWeather(body: String): Weather {
        val root = JSONObject(body)
        val current = root.getJSONObject("current")
        val daily = root.optJSONObject("daily")
        return Weather(
            temperatureCelsius = current.getDouble("temperature_2m"),
            condition = WeatherCondition.fromWmoCode(current.optInt("weather_code", UNKNOWN_CODE)),
            apparentCelsius = current.doubleOrNull("apparent_temperature"),
            precipitationMm = current.doubleOrNull("precipitation"),
            windKmh = current.doubleOrNull("wind_speed_10m"),
            todayMaxCelsius = daily?.firstValue("temperature_2m_max"),
            todayMinCelsius = daily?.firstValue("temperature_2m_min"),
            rainChancePercent = daily?.firstValue("precipitation_probability_max")?.roundToInt()
        )
    }

    /** El primer resultado de la búsqueda, o null si el servicio no encontró nada. */
    fun parsePlace(body: String): GeoPlace? {
        val results = JSONObject(body).optJSONArray("results") ?: return null
        if (results.length() == 0) return null
        val place = results.getJSONObject(0)
        val name = listOf(place.optString("name"), place.optString("admin1"), place.optString("country"))
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(", ")
        return GeoPlace(
            name = name.ifEmpty { place.getString("name") },
            latitude = place.getDouble("latitude"),
            longitude = place.getDouble("longitude")
        )
    }

    private fun JSONObject.doubleOrNull(key: String): Double? =
        if (has(key) && !isNull(key)) optDouble(key).takeUnless { it.isNaN() } else null

    /** El valor de hoy de una serie diaria (el primer elemento del arreglo). */
    private fun JSONObject.firstValue(key: String): Double? {
        val array: JSONArray = optJSONArray(key) ?: return null
        return if (array.length() > 0 && !array.isNull(0)) array.optDouble(0).takeUnless { it.isNaN() } else null
    }

    private const val UNKNOWN_CODE = -1
}
