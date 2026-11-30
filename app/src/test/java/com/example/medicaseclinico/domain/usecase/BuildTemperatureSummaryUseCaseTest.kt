package com.example.medicaseclinico.domain.usecase

import com.example.medicaseclinico.domain.model.HistoryEvent
import com.example.medicaseclinico.domain.model.InsulinSafety
import com.example.medicaseclinico.domain.model.TemperatureExcursion
import com.example.medicaseclinico.domain.model.TemperatureStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.concurrent.TimeUnit

class BuildTemperatureSummaryUseCaseTest {

    private val useCase = BuildTemperatureSummaryUseCase()

    private fun stats(
        inRangePercent: Float,
        monitoredHours: Long = 10,
        max: Float = 26f,
        min: Float = 20f
    ) = TemperatureStats(
        sampleCount = 100,
        minCelsius = min,
        maxCelsius = max,
        averageCelsius = 23f,
        timeInSafeRangePercent = inRangePercent,
        monitoredDurationMs = TimeUnit.HOURS.toMillis(monitoredHours)
    )

    private fun alert(at: Long) = HistoryEvent.TemperatureAlert(
        timestamp = at,
        direction = TemperatureExcursion.HIGH,
        peakCelsius = 32f,
        endTimestamp = at + 1
    )

    @Test
    fun `sin estadisticas no hay resumen`() {
        assertNull(useCase(stats = null, events = emptyList()))
    }

    @Test
    fun `todo en rango es bueno y no hay tiempo fuera`() {
        val summary = checkNotNull(useCase(stats(inRangePercent = 100f), emptyList()))

        assertEquals(InsulinSafety.GOOD, summary.safety)
        assertEquals(0L, summary.outOfRangeMs)
        assertEquals(0, summary.alertCount)
    }

    @Test
    fun `calcula el tiempo fuera de rango y cuenta solo las alertas`() {
        val events = listOf(
            alert(1L),
            HistoryEvent.TemperatureNormalized(2L, 25f, TemperatureExcursion.HIGH),
            alert(3L)
        )

        val summary = checkNotNull(useCase(stats(inRangePercent = 90f, monitoredHours = 10, max = 31f), events))

        assertEquals(TimeUnit.HOURS.toMillis(1), summary.outOfRangeMs)
        assertEquals(2, summary.alertCount)
        assertEquals(31f, summary.maxCelsius)
    }

    @Test
    fun `poco tiempo fuera de rango pide revisar`() {
        // 5 % de 10 h = 30 min, con un pico moderado.
        val summary = checkNotNull(useCase(stats(inRangePercent = 95f, max = 32f), emptyList()))

        assertEquals(InsulinSafety.REVIEW, summary.safety)
    }

    @Test
    fun `mas de una hora fuera de rango es riesgo`() {
        val summary = checkNotNull(useCase(stats(inRangePercent = 80f, monitoredHours = 10, max = 32f), emptyList()))

        assertEquals(InsulinSafety.AT_RISK, summary.safety)
    }

    @Test
    fun `un calor extremo es riesgo aunque dure poco`() {
        val summary = checkNotNull(useCase(stats(inRangePercent = 99f, max = 38f), emptyList()))

        assertEquals(InsulinSafety.AT_RISK, summary.safety)
    }

    @Test
    fun `el frio de congelacion es riesgo`() {
        val summary = checkNotNull(useCase(stats(inRangePercent = 99f, min = 1f), emptyList()))

        assertEquals(InsulinSafety.AT_RISK, summary.safety)
    }
}
