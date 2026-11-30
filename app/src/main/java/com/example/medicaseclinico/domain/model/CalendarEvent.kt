package com.example.medicaseclinico.domain.model

/**
 * Un evento del calendario de la persona.
 *
 * Solo lleva lo que el asistente necesita para aconsejar (qué, cuándo y dónde): no
 * se lee la descripción ni los invitados, porque son datos de otras personas que no
 * hacen falta y no deben viajar a la IA.
 *
 * @param startMillis inicio (epoch ms). En eventos de todo el día ya es la medianoche
 *   local del día, no la medianoche UTC que usa el calendario de Android.
 * @param endMillis fin (epoch ms), con la misma normalización.
 * @param location lugar del evento, o null si no tiene.
 */
data class CalendarEvent(
    val id: Long,
    val title: String,
    val startMillis: Long,
    val endMillis: Long,
    val isAllDay: Boolean,
    val location: String? = null
)

/** Por qué no se pudo leer el calendario. */
enum class CalendarError {
    /** La persona no ha dado el permiso de lectura del calendario. */
    PERMISSION_MISSING,

    /** El teléfono no tiene calendario o falló la lectura. */
    UNAVAILABLE
}

/** Fallo al leer el calendario: va dentro del `Result` del repositorio. */
class CalendarException(val error: CalendarError, cause: Throwable? = null) :
    Exception(error.name, cause)

/** Cómo está un evento de la agenda respecto a este momento. */
enum class AgendaStatus {
    /** Ya empezó y todavía no termina. */
    HAPPENING_NOW,

    /** Empieza más adelante. */
    UPCOMING
}

/**
 * Un evento de la agenda con su estado ya decidido.
 *
 * @param minutesUntilStart minutos que faltan para que empiece; 0 si ya empezó.
 */
data class AgendaItem(
    val event: CalendarEvent,
    val status: AgendaStatus,
    val minutesUntilStart: Long
)
