package com.example.medicaseclinico.domain.reminder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class InsulinRemindersTest {

    private val lima = ZoneId.of("America/Lima")

    private fun at(hour: Int, minute: Int = 0) = ZonedDateTime.of(2026, 11, 26, hour, minute, 0, 0, lima)
        .toInstant().toEpochMilli()

    @Test
    fun `añadir deja la lista ordenada por hora`() {
        val list = InsulinReminders.add(listOf(InsulinReminder.at(20, 0)), InsulinReminder.at(8, 30).minuteOfDay)
            .getOrThrow()

        assertEquals(listOf(8 * 60 + 30, 20 * 60), list.map { it.minuteOfDay })
    }

    @Test
    fun `no deja repetir la misma hora`() {
        val result = InsulinReminders.add(listOf(InsulinReminder.at(8, 0)), 8 * 60)

        assertEquals(ReminderError.ALREADY_EXISTS, (result.exceptionOrNull() as ReminderException).error)
    }

    @Test
    fun `respeta el limite de recordatorios`() {
        val full = (0 until InsulinReminder.MAX_REMINDERS).map { InsulinReminder.at(it + 1, 0) }

        val result = InsulinReminders.add(full, 23 * 60)

        assertEquals(ReminderError.LIMIT_REACHED, (result.exceptionOrNull() as ReminderException).error)
    }

    @Test
    fun `rechaza una hora fuera del dia`() {
        val result = InsulinReminders.add(emptyList(), InsulinReminder.MINUTES_PER_DAY)

        assertEquals(ReminderError.INVALID_TIME, (result.exceptionOrNull() as ReminderException).error)
    }

    @Test
    fun `quitar y apagar solo afectan a esa hora`() {
        val list = listOf(InsulinReminder.at(8, 0), InsulinReminder.at(20, 0))

        assertEquals(listOf(20 * 60), InsulinReminders.remove(list, 8 * 60).map { it.minuteOfDay })
        assertEquals(listOf(false, true), InsulinReminders.setEnabled(list, 8 * 60, false).map { it.enabled })
    }

    @Test
    fun `si la hora de hoy no ha pasado suena hoy`() {
        val next = InsulinReminders.nextTriggerAt(minuteOfDay = 20 * 60, now = at(10, 0), zone = lima)

        assertEquals(at(20, 0), next)
    }

    @Test
    fun `si la hora de hoy ya paso suena manana`() {
        val next = InsulinReminders.nextTriggerAt(minuteOfDay = 8 * 60, now = at(10, 0), zone = lima)

        assertEquals(at(8, 0) + 24 * 60 * 60 * 1000L, next)
    }

    @Test
    fun `justo a la hora exacta se programa para manana`() {
        val next = InsulinReminders.nextTriggerAt(minuteOfDay = 8 * 60, now = at(8, 0), zone = lima)

        assertTrue(next > at(8, 0))
    }

    @Test
    fun `guardar y leer devuelve lo mismo`() {
        val list = listOf(InsulinReminder.at(8, 0), InsulinReminder.at(20, 15, enabled = false))

        assertEquals(list, InsulinReminders.decode(InsulinReminders.encode(list)))
    }

    @Test
    fun `leer descarta lo ilegible y lo repetido`() {
        val decoded = InsulinReminders.decode("480:1;basura;480:0;99999:1;1200")

        assertEquals(listOf(480, 1200), decoded.map { it.minuteOfDay })
        assertEquals(true, decoded.first().enabled)
    }

    @Test
    fun `sin nada guardado la lista esta vacia`() {
        assertEquals(emptyList<InsulinReminder>(), InsulinReminders.decode(null))
    }
}
