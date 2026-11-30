package com.example.medicaseclinico.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TemperatureGaugeTest {

    @Test
    fun `el rango seguro queda centrado en la barra`() {
        // Escala de 10 a 35 °C (el rango seguro de 15 a 30 más 5 °C de margen por lado).
        assertEquals(0.2f, TemperatureGauge.SAFE_START, 0.0001f)
        assertEquals(0.8f, TemperatureGauge.SAFE_END, 0.0001f)
        assertEquals(0.5f, (TemperatureGauge.SAFE_START + TemperatureGauge.SAFE_END) / 2f, 0.0001f)
    }

    @Test
    fun `los limites del rango seguro caen en los bordes de la zona segura`() {
        assertEquals(TemperatureGauge.SAFE_START, TemperatureGauge.position(TemperatureStatus.MIN_SAFE_CELSIUS), 0.0001f)
        assertEquals(TemperatureGauge.SAFE_END, TemperatureGauge.position(TemperatureStatus.MAX_SAFE_CELSIUS), 0.0001f)
    }

    @Test
    fun `una temperatura segura queda dentro de la zona segura`() {
        val position = TemperatureGauge.position(22.5f)

        assertTrue(position in TemperatureGauge.SAFE_START..TemperatureGauge.SAFE_END)
        assertEquals(0.5f, position, 0.0001f)
    }

    @Test
    fun `fuera de la escala se queda en el borde`() {
        assertEquals(0f, TemperatureGauge.position(-40f), 0f)
        assertEquals(1f, TemperatureGauge.position(80f), 0f)
    }

    @Test
    fun `un sensor roto no inventa un extremo`() {
        assertEquals(0.5f, TemperatureGauge.position(Float.NaN), 0f)
        assertEquals(0.5f, TemperatureGauge.position(Float.POSITIVE_INFINITY), 0f)
    }
}
