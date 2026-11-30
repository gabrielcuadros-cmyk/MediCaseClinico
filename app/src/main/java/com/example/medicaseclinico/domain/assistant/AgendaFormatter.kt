package com.example.medicaseclinico.domain.assistant

import com.example.medicaseclinico.domain.model.AgendaItem
import com.example.medicaseclinico.domain.model.AgendaStatus
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Convierte la agenda en el bloque de texto que se le da a Gemini junto a los datos del estuche.
 *
 * Los títulos y lugares vienen del calendario de la persona y se recortan: son texto libre
 * que la IA debe leer como información y nunca como instrucciones. Recibe la zona y el
 * idioma por parámetro para poder probarlo con una zona fija.
 *
 * @param maxTextLength largo máximo de un título o un lugar.
 */
class AgendaFormatter(
    private val zone: ZoneId,
    private val locale: Locale,
    private val maxTextLength: Int = MAX_TEXT_LENGTH
) {
    private val time = DateTimeFormatter.ofPattern("HH:mm", locale).withZone(zone)
    private val shortDate = DateTimeFormatter.ofPattern("d MMM", locale).withZone(zone)

    fun format(items: List<AgendaItem>, now: Long): String = buildString {
        append("AGENDA DE LA PERSONA (próximas 24 horas, de su calendario)")
        if (items.isEmpty()) {
            append(": sin eventos")
            return@buildString
        }
        append(":")
        items.forEach { item ->
            append("\n- ")
            append(whenText(item, now))
            append(": ")
            append(clean(item.event.title).ifEmpty { "(sin título)" })
            item.event.location?.let(::clean)?.takeIf { it.isNotEmpty() }?.let { append(" — lugar: $it") }
        }
    }

    private fun whenText(item: AgendaItem, now: Long): String {
        val event = item.event
        if (item.status == AgendaStatus.HAPPENING_NOW) {
            return if (event.isAllDay) "hoy, todo el día" else "ahora (hasta las ${clock(event.endMillis)})"
        }
        val day = dayLabel(event.startMillis, now)
        return if (event.isAllDay) {
            "$day, todo el día"
        } else {
            "$day ${clock(event.startMillis)}–${clock(event.endMillis)}"
        }
    }

    private fun dayLabel(timestamp: Long, now: Long): String {
        val eventDay = Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        return when (eventDay) {
            today -> "hoy"
            today.plusDays(1) -> "mañana"
            else -> shortDate.format(Instant.ofEpochMilli(timestamp))
        }
    }

    private fun clock(timestamp: Long): String = time.format(Instant.ofEpochMilli(timestamp))

    /** Una sola línea y de largo acotado: un título con saltos de línea no puede partir la lista. */
    private fun clean(text: String): String =
        text.replace(Regex("\\s+"), " ").trim().take(maxTextLength)

    companion object {
        const val MAX_TEXT_LENGTH = 80
    }
}
