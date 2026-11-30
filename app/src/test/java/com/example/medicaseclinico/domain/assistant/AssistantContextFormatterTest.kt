package com.example.medicaseclinico.domain.assistant

import com.example.medicaseclinico.domain.model.AlertEvent
import com.example.medicaseclinico.domain.model.AlertType
import com.example.medicaseclinico.domain.model.AssistantContext
import com.example.medicaseclinico.domain.model.CaseLocationSnapshot
import com.example.medicaseclinico.domain.model.ConnectionStatus
import com.example.medicaseclinico.domain.model.LockState
import com.example.medicaseclinico.domain.model.TemperatureSnapshot
import com.example.medicaseclinico.domain.model.TemperatureStatus
import com.example.medicaseclinico.domain.time.DateTimeLabels
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AssistantContextFormatterTest {

    // Lima (UTC-5) y un teléfono en español: la hora se escribe en la zona de la persona.
    private val formatter = AssistantContextFormatter(
        labels = DateTimeLabels(zone = ZoneId.of("America/Lima"), locale = Locale("es", "PE"))
    )

    // 2026-11-24 19:30 UTC = 14:30 en Lima.
    private val now = Instant.parse("2026-11-24T19:30:00Z").toEpochMilli()

    @Test
    fun `sin datos dice sin dato y no inventa valores`() {
        val text = formatter.format(AssistantContext(now = now, connection = ConnectionStatus.DISCONNECTED))

        assertTrue(text.contains("Temperatura: sin dato"))
        assertTrue(text.contains("Cierre: sin dato"))
        assertTrue(text.contains("Ubicación del estuche: sin señal GPS"))
        assertTrue(text.contains("desconectado"))
        assertTrue(text.contains("Alertas recientes: ninguna"))
        assertFalse(text.contains("°C"))
    }

    @Test
    fun `la temperatura lleva su valor, su estado y la hora local`() {
        val text = formatter.format(
            AssistantContext(
                now = now,
                connection = ConnectionStatus.CONNECTED,
                temperature = TemperatureSnapshot(celsius = 25.44f, status = TemperatureStatus.SAFE, timestamp = now)
            )
        )

        assertTrue(text.contains("25.4 °C"))
        assertTrue(text.contains("dentro del rango seguro"))
        assertTrue(text.contains("14:30"))
    }

    @Test
    fun `una temperatura critica se marca como fuera del rango`() {
        val text = formatter.format(
            AssistantContext(
                now = now,
                connection = ConnectionStatus.CONNECTED,
                temperature = TemperatureSnapshot(celsius = 33f, status = TemperatureStatus.CRITICAL, timestamp = now)
            )
        )

        assertTrue(text.contains("FUERA del rango seguro"))
    }

    @Test
    fun `la ubicacion usa punto decimal e indica si es en vivo`() {
        val text = formatter.format(
            AssistantContext(
                now = now,
                connection = ConnectionStatus.CONNECTED,
                caseLocation = CaseLocationSnapshot(
                    latitude = -16.430091,
                    longitude = -71.519307,
                    timestamp = now,
                    isLive = true
                )
            )
        )

        assertTrue(text.contains("-16.43009, -71.51931"))
        assertTrue(text.contains("en vivo"))
    }

    @Test
    fun `cierre, contrasena y alertas se describen en espanol`() {
        val text = formatter.format(
            AssistantContext(
                now = now,
                connection = ConnectionStatus.CONNECTED,
                lockState = LockState.OPEN,
                pinRequired = true,
                unreadAlerts = 2,
                recentAlerts = listOf(
                    AlertEvent(type = AlertType.GEOFENCE, timestamp = now, detail = "Casa"),
                    AlertEvent(type = AlertType.TEMPERATURE, timestamp = now, value = 31.2f)
                )
            )
        )

        assertTrue(text.contains("Cierre: abierto"))
        assertTrue(text.contains("Contraseña para abrir: activada"))
        assertTrue(text.contains("Alertas sin ver: 2"))
        assertTrue(text.contains("zona segura: Casa"))
        assertTrue(text.contains("temperatura (31.2)"))
    }

    @Test
    fun `la instruccion de sistema usa los limites reales del rango seguro`() {
        val text = AssistantPrompt.systemInstructionFor("es")

        assertTrue(text.contains("15 °C a 30 °C"))
        assertTrue(text.contains("nunca inventes"))
    }
}
