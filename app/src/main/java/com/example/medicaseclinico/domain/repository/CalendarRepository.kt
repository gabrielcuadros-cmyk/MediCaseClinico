package com.example.medicaseclinico.domain.repository

import com.example.medicaseclinico.domain.model.CalendarEvent

/**
 * Contrato del calendario del teléfono (incluye el de Google si la cuenta está
 * agregada al teléfono).
 *
 * Ningún método lanza excepciones: los fallos llegan en el `Result` como
 * [com.example.medicaseclinico.domain.model.CalendarException].
 */
interface CalendarRepository {
    /** Si la persona ya dio el permiso de lectura del calendario. */
    fun hasPermission(): Boolean

    /**
     * Eventos que ocurren entre [from] y [to] (epoch ms), incluidos los que ya
     * empezaron pero siguen en curso y las repeticiones de eventos periódicos.
     */
    suspend fun eventsBetween(from: Long, to: Long): Result<List<CalendarEvent>>
}
