package com.example.medicaseclinico.domain.model

/**
 * Clima de un lugar: lo que hace falta para aconsejar sobre la insulina (calor, lluvia,
 * viento), no un parte meteorológico completo.
 *
 * Todo lo opcional queda en `null` cuando el servicio no lo informa: nunca se rellena.
 *
 * @param temperatureCelsius temperatura del aire ahora.
 * @param apparentCelsius sensación térmica, o null.
 * @param precipitationMm lluvia de la última hora, o null.
 * @param windKmh velocidad del viento, o null.
 * @param todayMaxCelsius máxima prevista de hoy, o null.
 * @param todayMinCelsius mínima prevista de hoy, o null.
 * @param rainChancePercent probabilidad de lluvia de hoy (0–100), o null.
 */
data class Weather(
    val temperatureCelsius: Double,
    val condition: WeatherCondition,
    val apparentCelsius: Double? = null,
    val precipitationMm: Double? = null,
    val windKmh: Double? = null,
    val todayMaxCelsius: Double? = null,
    val todayMinCelsius: Double? = null,
    val rainChancePercent: Int? = null
)

/** Cómo está el cielo, agrupando los códigos meteorológicos (WMO) que usa el servicio. */
enum class WeatherCondition {
    CLEAR,
    PARTLY_CLOUDY,
    CLOUDY,
    FOG,
    DRIZZLE,
    RAIN,
    SNOW,
    THUNDERSTORM,
    UNKNOWN;

    companion object {
        /**
         * Traduce un código WMO (0 despejado … 99 tormenta con granizo). Un código que no
         * conocemos es [UNKNOWN]: mejor no decir nada del cielo que decirlo mal.
         */
        fun fromWmoCode(code: Int): WeatherCondition = when (code) {
            0, 1 -> CLEAR
            2 -> PARTLY_CLOUDY
            3 -> CLOUDY
            45, 48 -> FOG
            in 51..57 -> DRIZZLE
            in 61..67, in 80..82 -> RAIN
            in 71..77, 85, 86 -> SNOW
            in 95..99 -> THUNDERSTORM
            else -> UNKNOWN
        }
    }
}

/** Por qué no se pudo obtener el clima o el lugar. */
enum class WeatherError {
    /** Sin internet o el servicio no respondió a tiempo. */
    NETWORK,

    /** El servicio respondió algo que no se entiende. */
    INVALID_RESPONSE
}

/** Fallo al consultar el clima o buscar un lugar: va dentro del `Result` del repositorio. */
class WeatherException(val error: WeatherError, cause: Throwable? = null) :
    Exception(error.name, cause)

/**
 * Un lugar encontrado por su nombre (el "lugar" de un evento del calendario).
 *
 * @param name nombre con el que se mostrará ("Arequipa, Perú").
 */
data class GeoPlace(
    val name: String,
    val latitude: Double,
    val longitude: Double
)
