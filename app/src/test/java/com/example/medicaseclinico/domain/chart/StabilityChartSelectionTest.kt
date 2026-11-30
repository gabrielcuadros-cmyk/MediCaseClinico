package com.example.medicaseclinico.domain.chart

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StabilityChartSelectionTest {

    private fun model(vararg segments: List<ChartPoint>) = StabilityChartModel(
        minCelsius = 10f,
        maxCelsius = 35f,
        segments = segments.toList(),
        excursions = emptyList()
    )

    @Test
    fun `devuelve el punto mas cercano al dedo`() {
        val model = model(listOf(ChartPoint(0.1f, 20f), ChartPoint(0.5f, 22f), ChartPoint(0.9f, 25f)))

        assertEquals(22f, model.nearestPoint(0.55f)?.celsius)
        assertEquals(20f, model.nearestPoint(0.0f)?.celsius)
        assertEquals(25f, model.nearestPoint(1.0f)?.celsius)
    }

    @Test
    fun `busca tambien entre segmentos separados por huecos`() {
        val model = model(listOf(ChartPoint(0.1f, 20f)), listOf(ChartPoint(0.8f, 28f)))

        assertEquals(28f, model.nearestPoint(0.7f)?.celsius)
    }

    @Test
    fun `sin lecturas no hay punto`() {
        assertNull(model().nearestPoint(0.5f))
    }

    @Test
    fun `el instante sale de la posicion dentro del rango`() {
        assertEquals(1_500L, chartTimestampAt(0.5f, rangeStart = 1_000L, rangeEnd = 2_000L))
        assertEquals(2_000L, chartTimestampAt(3f, rangeStart = 1_000L, rangeEnd = 2_000L))
        assertEquals(1_000L, chartTimestampAt(-1f, rangeStart = 1_000L, rangeEnd = 2_000L))
    }
}
