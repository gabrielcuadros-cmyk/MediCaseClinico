package com.example.medicaseclinico.domain.usecase

import com.example.medicaseclinico.domain.model.AgendaStatus
import com.example.medicaseclinico.domain.model.CalendarEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BuildAgendaUseCaseTest {

    private val useCase = BuildAgendaUseCase()
    private val now = 10 * HOUR_MS

    private fun event(id: Long, startHour: Double, endHour: Double, allDay: Boolean = false) = CalendarEvent(
        id = id,
        title = "Evento $id",
        startMillis = (startHour * HOUR_MS).toLong(),
        endMillis = (endHour * HOUR_MS).toLong(),
        isAllDay = allDay
    )

    @Test
    fun `sin eventos no hay agenda`() {
        assertTrue(useCase(events = emptyList(), now = now).isEmpty())
    }

    @Test
    fun `los eventos que ya terminaron no cuentan`() {
        val agenda = useCase(listOf(event(1, 8.0, 9.0), event(2, 11.0, 12.0)), now)

        assertEquals(listOf(2L), agenda.map { it.event.id })
    }

    @Test
    fun `un evento que termina justo ahora ya no cuenta`() {
        assertTrue(useCase(listOf(event(1, 9.0, 10.0)), now).isEmpty())
    }

    @Test
    fun `se ordena por hora de inicio aunque lleguen desordenados`() {
        val agenda = useCase(listOf(event(3, 14.0, 15.0), event(1, 11.0, 12.0), event(2, 12.5, 13.0)), now)

        assertEquals(listOf(1L, 2L, 3L), agenda.map { it.event.id })
    }

    @Test
    fun `el evento en curso se marca y no le faltan minutos`() {
        val item = useCase(listOf(event(1, 9.0, 11.0)), now).single()

        assertEquals(AgendaStatus.HAPPENING_NOW, item.status)
        assertEquals(0L, item.minutesUntilStart)
    }

    @Test
    fun `un evento futuro dice cuantos minutos faltan`() {
        val item = useCase(listOf(event(1, 11.5, 12.0)), now).single()

        assertEquals(AgendaStatus.UPCOMING, item.status)
        assertEquals(90L, item.minutesUntilStart)
    }

    @Test
    fun `solo se queda con los primeros para no saturar a la ia`() {
        val many = (1..12).map { event(it.toLong(), 10.5 + it, 11.0 + it) }

        val agenda = useCase(many, now)

        assertEquals(BuildAgendaUseCase.MAX_ITEMS, agenda.size)
        assertEquals(1L, agenda.first().event.id)
    }

    @Test
    fun `un evento de todo el dia que sigue en curso aparece como en curso`() {
        val allDay = event(1, 0.0, 24.0, allDay = true)

        assertEquals(AgendaStatus.HAPPENING_NOW, useCase(listOf(allDay), now).single().status)
    }

    private companion object {
        const val HOUR_MS = 60 * 60_000L
    }
}
