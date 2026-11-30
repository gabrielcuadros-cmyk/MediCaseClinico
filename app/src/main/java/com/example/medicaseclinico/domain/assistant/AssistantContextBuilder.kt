package com.example.medicaseclinico.domain.assistant

import com.example.medicaseclinico.domain.model.AgendaItem
import com.example.medicaseclinico.domain.model.AssistantContext
import com.example.medicaseclinico.domain.repository.CalendarRepository
import com.example.medicaseclinico.domain.usecase.BuildAgendaUseCase
import kotlinx.coroutines.CancellationException

/**
 * Arma el texto completo con lo que el asistente sabe en el momento de cada pregunta:
 * el estado del estuche, la agenda de las próximas horas (si la persona la conectó) y el
 * clima y recorrido de hoy.
 *
 * Cada bloque dice con claridad cuando falta ("no conectada", "no disponible", "sin dato"):
 * la IA nunca debe confundir un dato ausente con un día libre ni inventar eventos o climas.
 *
 * @param currentContext foto actual del estuche (se pide en cada pregunta).
 * @param tripProvider clima y recorrido, o null si no se ofrece.
 * @param horizonMs hasta cuántas horas hacia delante se mira la agenda.
 */
class AssistantContextBuilder(
    private val currentContext: suspend () -> AssistantContext,
    private val contextFormatter: AssistantContextFormatter,
    private val calendar: CalendarRepository,
    private val agendaFormatter: AgendaFormatter,
    private val buildAgenda: BuildAgendaUseCase = BuildAgendaUseCase(),
    private val tripProvider: TripContextProvider? = null,
    private val tripFormatter: TripFormatter = TripFormatter(),
    private val horizonMs: Long = AGENDA_HORIZON_MS
) {
    /** La agenda ya escrita y sus eventos (para ubicar el destino del recorrido). */
    private class AgendaBlock(val text: String, val items: List<AgendaItem>)

    /** Los errores de leer el estuche suben al llamador; los del calendario y el clima se resumen en el texto. */
    suspend fun build(): String {
        val context = currentContext()
        val agenda = agendaBlock(now = context.now)
        val blocks = mutableListOf(contextFormatter.format(context), agenda.text)
        tripProvider?.let { provider ->
            blocks += tripFormatter.format(provider.tripFor(context.caseLocation, agenda.items))
        }
        return blocks.joinToString(separator = "\n\n")
    }

    private suspend fun agendaBlock(now: Long): AgendaBlock {
        if (!calendar.hasPermission()) return AgendaBlock(AGENDA_NOT_CONNECTED, emptyList())
        return calendar.eventsBetween(from = now, to = now + horizonMs).fold(
            onSuccess = { events ->
                val items = buildAgenda(events, now)
                AgendaBlock(agendaFormatter.format(items, now), items)
            },
            onFailure = { error ->
                if (error is CancellationException) throw error
                AgendaBlock(AGENDA_UNAVAILABLE, emptyList())
            }
        )
    }

    companion object {
        /** Veinticuatro horas: lo bastante para aconsejar "hoy y mañana temprano". */
        const val AGENDA_HORIZON_MS = 24 * 60 * 60_000L

        const val AGENDA_NOT_CONNECTED =
            "AGENDA DE LA PERSONA: no conectada (no tienes acceso a su calendario)."
        const val AGENDA_UNAVAILABLE = "AGENDA DE LA PERSONA: no disponible ahora."
    }
}
