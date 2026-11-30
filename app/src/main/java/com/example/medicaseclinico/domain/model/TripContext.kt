package com.example.medicaseclinico.domain.model

/** De dónde se toma el punto de partida del recorrido. */
enum class TripOriginKind {
    /** El teléfono de la persona (si dio el permiso de ubicación). */
    PHONE,

    /** El GPS del estuche, cuando no hay posición del teléfono. */
    CASE
}

/** Punto de partida del recorrido: dónde está la persona (o, en su defecto, su estuche). */
data class TripOrigin(
    val kind: TripOriginKind,
    val latitude: Double,
    val longitude: Double
)

/** Clima del punto de partida. */
data class OriginWeather(
    val kind: TripOriginKind,
    val weather: Weather
)

/**
 * Hacia dónde va la persona: el próximo evento de su agenda que tiene un lugar.
 *
 * @param placeName cómo se muestra el lugar: el nombre que encontró el buscador o, si no
 *   lo encontró, el texto tal cual lo escribió la persona en el calendario.
 * @param minutesUntilStart minutos que faltan para el evento; 0 si ya empezó.
 * @param distanceMeters distancia en línea recta desde el punto de partida, o null si no
 *   se pudo ubicar el lugar o no hay punto de partida.
 * @param weather clima en el lugar, o null si no se pudo ubicar o consultar.
 */
data class TripDestination(
    val eventTitle: String,
    val placeName: String,
    val minutesUntilStart: Long,
    val distanceMeters: Double?,
    val weather: Weather?
)

/**
 * Lo que el asistente sabe del recorrido de hoy: clima de donde está la persona y,
 * si hay un evento con lugar, hacia dónde va y qué clima la espera. Cada parte puede
 * faltar; nunca se rellena con valores inventados.
 */
data class TripContext(
    val originWeather: OriginWeather? = null,
    val destination: TripDestination? = null
)
