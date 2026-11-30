package com.example.medicaseclinico.domain.usecase

import com.example.medicaseclinico.domain.model.AgendaItem
import com.example.medicaseclinico.domain.model.AgendaStatus
import com.example.medicaseclinico.domain.model.CalendarEvent

/**
 * Elige qué eventos del calendario le importan al asistente ahora mismo.
 *
 * Quita los que ya terminaron, ordena por hora de inicio, marca cuál está en curso
 * y se queda con unos pocos: una agenda larguísima solo distrae a la IA. Vive en el
 * dominio para probar esos cortes en la JVM.
 *
 * @param maxItems cuántos eventos se le cuentan a la IA.
 */
class BuildAgendaUseCase(
    private val maxItems: Int = MAX_ITEMS
) {
    /**
     * @param events eventos leídos del calendario, en cualquier orden.
     * @param now hora actual (epoch ms), recibida para poder probarlo.
     */
    operator fun invoke(events: List<CalendarEvent>, now: Long): List<AgendaItem> =
        events
            .filter { it.endMillis > now }
            .sortedWith(compareBy({ it.startMillis }, { it.endMillis }))
            .take(maxItems)
            .map { event ->
                val started = event.startMillis <= now
                AgendaItem(
                    event = event,
                    status = if (started) AgendaStatus.HAPPENING_NOW else AgendaStatus.UPCOMING,
                    minutesUntilStart = if (started) 0L else (event.startMillis - now) / MINUTE_MS
                )
            }

    companion object {
        const val MAX_ITEMS = 8
        private const val MINUTE_MS = 60_000L
    }
}
