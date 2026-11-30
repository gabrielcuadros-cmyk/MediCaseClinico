package com.example.medicaseclinico.domain.repository

import com.example.medicaseclinico.domain.reminder.InsulinReminder
import kotlinx.coroutines.flow.Flow

/**
 * Recordatorios de insulina que la persona definió, y su programación en el sistema.
 *
 * Cada cambio vuelve a programar las alarmas, así la lista guardada y lo que sonará nunca
 * se desincronizan.
 */
interface ReminderRepository {
    /** Emite los recordatorios guardados, ordenados por hora, y cada cambio posterior. */
    val reminders: Flow<List<InsulinReminder>>

    /** Añade uno a esa hora (minuto del día). Falla si está repetido, lleno o fuera de rango. */
    suspend fun add(minuteOfDay: Int): Result<Unit>

    suspend fun remove(minuteOfDay: Int): Result<Unit>

    suspend fun setEnabled(minuteOfDay: Int, enabled: Boolean): Result<Unit>

    /** Vuelve a programar todas las alarmas (al arrancar el teléfono). */
    suspend fun rescheduleAll(): Result<Unit>
}

/** Programa y cancela las alarmas del sistema para los recordatorios. */
interface ReminderScheduler {
    /** Deja programadas solo las alarmas de [reminders] encendidos y cancela el resto. */
    fun schedule(previous: List<com.example.medicaseclinico.domain.reminder.InsulinReminder>, reminders: List<com.example.medicaseclinico.domain.reminder.InsulinReminder>)

    /** Programa la siguiente alarma de una hora (la de mañana, tras sonar la de hoy). */
    fun scheduleNext(minuteOfDay: Int)
}
