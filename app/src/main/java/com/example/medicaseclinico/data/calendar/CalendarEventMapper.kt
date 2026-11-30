package com.example.medicaseclinico.data.calendar

import com.example.medicaseclinico.domain.model.CalendarEvent
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Convierte una fila del calendario de Android en un [CalendarEvent].
 *
 * Android guarda los eventos "de todo el día" como medianoche **UTC**: en Lima, un evento
 * del 25 de noviembre empezaría "el 24 a las 19:00" y la IA diría que es de ayer. Aquí se
 * reinterpreta esa fecha como el día completo en la zona de la persona. Es una función pura
 * para probarla en la JVM, sin `ContentResolver`.
 */
internal object CalendarEventMapper {

    fun map(
        id: Long,
        title: String?,
        begin: Long,
        end: Long,
        isAllDay: Boolean,
        location: String?,
        zone: ZoneId
    ): CalendarEvent {
        val start = if (isAllDay) localMidnightOfUtcDay(begin, zone) else begin
        val finish = if (isAllDay) localMidnightOfUtcDay(end, zone) else end
        return CalendarEvent(
            id = id,
            title = title.orEmpty(),
            startMillis = start,
            endMillis = finish.coerceAtLeast(start),
            isAllDay = isAllDay,
            location = location?.takeIf { it.isNotBlank() }
        )
    }

    private fun localMidnightOfUtcDay(utcMillis: Long, zone: ZoneId): Long =
        Instant.ofEpochMilli(utcMillis)
            .atZone(ZoneOffset.UTC)
            .toLocalDate()
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()
}
