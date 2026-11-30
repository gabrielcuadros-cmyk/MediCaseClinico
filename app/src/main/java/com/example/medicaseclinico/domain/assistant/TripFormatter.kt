package com.example.medicaseclinico.domain.assistant

import com.example.medicaseclinico.domain.geo.DistanceDisplay
import com.example.medicaseclinico.domain.geo.displayDistance
import com.example.medicaseclinico.domain.model.TripContext
import com.example.medicaseclinico.domain.model.TripDestination
import com.example.medicaseclinico.domain.model.TripOriginKind
import com.example.medicaseclinico.domain.model.Weather
import com.example.medicaseclinico.domain.model.WeatherCondition
import java.util.Locale

/**
 * Escribe el recorrido y el clima como bloque de texto para Gemini.
 *
 * Dice con claridad lo que falta ("sin dato") para que la IA no lo invente, y cita la
 * fuente del clima. Números con punto decimal siempre, sin depender del idioma del teléfono.
 *
 * @param maxTextLength largo máximo de un título o lugar, que vienen del calendario.
 */
class TripFormatter(private val maxTextLength: Int = AgendaFormatter.MAX_TEXT_LENGTH) {

    fun format(trip: TripContext): String = buildString {
        append("CLIMA Y RECORRIDO (clima de Open-Meteo):")
        append("\n- Clima donde está la persona ")
        append(originLabel(trip))
        append(": ")
        append(trip.originWeather?.let { describe(it.weather) } ?: NO_DATA)
        append("\n- Próximo evento con lugar: ")
        append(trip.destination?.let(::describe) ?: "ninguno en las próximas 24 horas")
    }

    private fun originLabel(trip: TripContext): String = when (trip.originWeather?.kind) {
        TripOriginKind.PHONE -> "(según su teléfono)"
        TripOriginKind.CASE -> "(según la ubicación del estuche, no hay ubicación del teléfono)"
        null -> "(sin ubicación del teléfono ni del estuche)"
    }

    private fun describe(destination: TripDestination): String = buildString {
        append("\"${clean(destination.eventTitle).ifEmpty { "sin título" }}\" en ")
        append(clean(destination.placeName))
        append(", ")
        append(startText(destination.minutesUntilStart))
        destination.distanceMeters?.let { append("; está a ${distance(it)} de la persona") }
        append("; clima allí: ")
        append(destination.weather?.let { describe(it) } ?: NO_DATA)
    }

    private fun describe(weather: Weather): String {
        val parts = mutableListOf<String>()
        val temperature = StringBuilder(decimal(weather.temperatureCelsius)).append(" °C")
        weather.apparentCelsius?.let { temperature.append(" (sensación ${decimal(it)} °C)") }
        parts += temperature.toString()
        conditionText(weather.condition)?.let { parts += it }
        weather.windKmh?.let { parts += "viento ${it.toInt()} km/h" }
        val forecast = buildList {
            weather.todayMaxCelsius?.let { add("máxima ${decimal(it)} °C") }
            weather.todayMinCelsius?.let { add("mínima ${decimal(it)} °C") }
            weather.rainChancePercent?.let { add("lluvia ${it} %") }
        }
        if (forecast.isNotEmpty()) parts += "hoy " + forecast.joinToString(", ")
        return parts.joinToString(", ")
    }

    private fun conditionText(condition: WeatherCondition): String? = when (condition) {
        WeatherCondition.CLEAR -> "despejado"
        WeatherCondition.PARTLY_CLOUDY -> "parcialmente nublado"
        WeatherCondition.CLOUDY -> "nublado"
        WeatherCondition.FOG -> "niebla"
        WeatherCondition.DRIZZLE -> "llovizna"
        WeatherCondition.RAIN -> "lluvia"
        WeatherCondition.SNOW -> "nieve"
        WeatherCondition.THUNDERSTORM -> "tormenta"
        WeatherCondition.UNKNOWN -> null
    }

    private fun startText(minutes: Long): String = when {
        minutes <= 0L -> "ya empezó"
        minutes < MINUTES_PER_HOUR -> "empieza en $minutes min"
        else -> {
            val hours = minutes / MINUTES_PER_HOUR
            val rest = minutes % MINUTES_PER_HOUR
            if (rest == 0L) "empieza en $hours h" else "empieza en $hours h $rest min"
        }
    }

    private fun distance(meters: Double): String = when (val display = displayDistance(meters)) {
        is DistanceDisplay.Meters -> "${display.value} m"
        is DistanceDisplay.Kilometers -> "${decimal(display.value)} km"
    }

    private fun decimal(value: Double): String = String.format(Locale.ROOT, "%.1f", value)

    /** Una sola línea y de largo acotado: texto libre del calendario, que la IA lee como dato. */
    private fun clean(text: String): String =
        text.replace(Regex("\\s+"), " ").trim().take(maxTextLength)

    private companion object {
        const val NO_DATA = "sin dato"
        const val MINUTES_PER_HOUR = 60L
    }
}
