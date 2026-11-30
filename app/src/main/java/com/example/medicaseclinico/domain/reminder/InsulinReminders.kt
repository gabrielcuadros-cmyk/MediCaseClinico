package com.example.medicaseclinico.domain.reminder

import java.time.Instant
import java.time.ZoneId

/**
 * Recordatorio diario de insulina a una hora fija del día.
 *
 * La hora se guarda como minuto del día (0–1439) y no como texto, así no depende del formato
 * de 12 o 24 horas del teléfono. Es también su identificador: no puede haber dos a la misma hora.
 *
 * @param minuteOfDay minutos desde la medianoche, 0–1439.
 * @param enabled si está apagado se conserva en la lista pero no suena.
 */
data class InsulinReminder(
    val minuteOfDay: Int,
    val enabled: Boolean = true
) {
    val hour: Int get() = minuteOfDay / MINUTES_PER_HOUR
    val minute: Int get() = minuteOfDay % MINUTES_PER_HOUR

    companion object {
        const val MINUTES_PER_HOUR = 60
        const val MINUTES_PER_DAY = 24 * MINUTES_PER_HOUR

        /** Tope de recordatorios: más no tiene sentido y llenaría la lista de alarmas del sistema. */
        const val MAX_REMINDERS = 6

        fun at(hour: Int, minute: Int, enabled: Boolean = true) =
            InsulinReminder(minuteOfDay = hour * MINUTES_PER_HOUR + minute, enabled = enabled)
    }
}

/** Por qué no se pudo añadir un recordatorio. */
enum class ReminderError { LIMIT_REACHED, ALREADY_EXISTS, INVALID_TIME }

/**
 * Operaciones puras sobre la lista de recordatorios, para probarlas en la JVM sin Android.
 */
object InsulinReminders {

    /** Añade un recordatorio y deja la lista ordenada por hora. */
    fun add(current: List<InsulinReminder>, minuteOfDay: Int): Result<List<InsulinReminder>> = when {
        minuteOfDay !in 0 until InsulinReminder.MINUTES_PER_DAY ->
            Result.failure(ReminderException(ReminderError.INVALID_TIME))
        current.any { it.minuteOfDay == minuteOfDay } ->
            Result.failure(ReminderException(ReminderError.ALREADY_EXISTS))
        current.size >= InsulinReminder.MAX_REMINDERS ->
            Result.failure(ReminderException(ReminderError.LIMIT_REACHED))
        else -> Result.success((current + InsulinReminder(minuteOfDay)).sortedBy { it.minuteOfDay })
    }

    fun remove(current: List<InsulinReminder>, minuteOfDay: Int): List<InsulinReminder> =
        current.filterNot { it.minuteOfDay == minuteOfDay }

    fun setEnabled(current: List<InsulinReminder>, minuteOfDay: Int, enabled: Boolean): List<InsulinReminder> =
        current.map { if (it.minuteOfDay == minuteOfDay) it.copy(enabled = enabled) else it }

    /**
     * Próximo instante (epoch ms) en que debe sonar un recordatorio: hoy a esa hora si aún no
     * pasó y, si ya pasó (o es justo ahora), mañana. Así nunca se programa un aviso en el pasado.
     */
    fun nextTriggerAt(minuteOfDay: Int, now: Long, zone: ZoneId): Long {
        val nowLocal = Instant.ofEpochMilli(now).atZone(zone)
        val today = nowLocal.toLocalDate().atStartOfDay(zone)
            .plusMinutes(minuteOfDay.toLong())
        val target = if (today.toInstant().toEpochMilli() > now) today else today.plusDays(1)
        return target.toInstant().toEpochMilli()
    }

    /** Texto guardado: "480:1;1200:0" (minuto:encendido). */
    fun encode(reminders: List<InsulinReminder>): String =
        reminders.joinToString(";") { "${it.minuteOfDay}:${if (it.enabled) 1 else 0}" }

    /**
     * Lee lo guardado con tolerancia: las entradas ilegibles, repetidas o fuera de rango se
     * descartan en vez de fallar, y el resultado queda ordenado y limitado.
     */
    fun decode(stored: String?): List<InsulinReminder> =
        stored.orEmpty().split(";").mapNotNull { entry ->
            val parts = entry.split(":")
            val minute = parts.getOrNull(0)?.toIntOrNull() ?: return@mapNotNull null
            if (minute !in 0 until InsulinReminder.MINUTES_PER_DAY) return@mapNotNull null
            InsulinReminder(minuteOfDay = minute, enabled = parts.getOrNull(1) != "0")
        }
            .distinctBy { it.minuteOfDay }
            .sortedBy { it.minuteOfDay }
            .take(InsulinReminder.MAX_REMINDERS)
}

/** Fallo controlado al editar la lista de recordatorios. */
class ReminderException(val error: ReminderError) : Exception(error.name)
