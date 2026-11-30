package com.example.medicaseclinico.data.calendar

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CalendarEventMapperTest {

    private val lima = ZoneId.of("America/Lima")

    private fun utc(iso: String): Long = Instant.parse(iso).toEpochMilli()

    @Test
    fun `un evento con hora se copia tal cual`() {
        val event = CalendarEventMapper.map(
            id = 7, title = "Cita", begin = utc("2026-11-24T21:00:00Z"), end = utc("2026-11-24T22:00:00Z"),
            isAllDay = false, location = "Clínica", zone = lima
        )

        assertEquals(7L, event.id)
        assertEquals("Cita", event.title)
        assertEquals(utc("2026-11-24T21:00:00Z"), event.startMillis)
        assertEquals("Clínica", event.location)
    }

    @Test
    fun `un evento de todo el dia cae en el dia local y no en la medianoche utc`() {
        // Android lo guarda como 25 nov 00:00 UTC → 26 nov 00:00 UTC; en Lima debe ser el 25 completo.
        val event = CalendarEventMapper.map(
            id = 1, title = "Congreso", begin = utc("2026-11-25T00:00:00Z"), end = utc("2026-11-26T00:00:00Z"),
            isAllDay = true, location = null, zone = lima
        )

        assertEquals(utc("2026-11-25T05:00:00Z"), event.startMillis)
        assertEquals(utc("2026-11-26T05:00:00Z"), event.endMillis)
    }

    @Test
    fun `un titulo nulo queda vacio y un lugar en blanco queda nulo`() {
        val event = CalendarEventMapper.map(
            id = 1, title = null, begin = 1_000L, end = 2_000L, isAllDay = false, location = "   ", zone = lima
        )

        assertEquals("", event.title)
        assertNull(event.location)
    }

    @Test
    fun `el fin nunca queda antes del inicio`() {
        val event = CalendarEventMapper.map(
            id = 1, title = "x", begin = 5_000L, end = 1_000L, isAllDay = false, location = null, zone = lima
        )

        assertEquals(5_000L, event.endMillis)
    }
}
