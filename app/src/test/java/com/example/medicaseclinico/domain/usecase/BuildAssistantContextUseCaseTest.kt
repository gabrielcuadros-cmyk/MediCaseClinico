package com.example.medicaseclinico.domain.usecase

import com.example.medicaseclinico.domain.model.AlertEvent
import com.example.medicaseclinico.domain.model.AlertType
import com.example.medicaseclinico.domain.model.CaseControlState
import com.example.medicaseclinico.domain.model.CaseGpsReading
import com.example.medicaseclinico.domain.model.CaseLocation
import com.example.medicaseclinico.domain.model.CaseLocationState
import com.example.medicaseclinico.domain.model.ConnectionStatus
import com.example.medicaseclinico.domain.model.LockState
import com.example.medicaseclinico.domain.model.TemperatureReading
import com.example.medicaseclinico.domain.model.TemperatureStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BuildAssistantContextUseCaseTest {

    private val useCase = BuildAssistantContextUseCase()
    private val now = 1_000_000L

    private fun build(
        reading: TemperatureReading? = null,
        connection: ConnectionStatus = ConnectionStatus.CONNECTED,
        control: CaseControlState = CaseControlState.Unavailable,
        live: CaseLocationState = CaseLocationState.Unavailable,
        lastKnown: CaseLocation? = null,
        alerts: List<AlertEvent> = emptyList(),
        unread: Int = 0
    ) = useCase(
        latestReading = reading,
        connection = connection,
        controlState = control,
        liveLocation = live,
        lastKnownLocation = lastKnown,
        alerts = alerts,
        unreadAlerts = unread,
        now = now
    )

    private fun alert(type: AlertType, timestamp: Long) = AlertEvent(type = type, timestamp = timestamp)

    @Test
    fun `sin datos no inventa nada`() {
        val context = build(connection = ConnectionStatus.DISCONNECTED)

        assertNull(context.temperature)
        assertNull(context.lockState)
        assertNull(context.pinRequired)
        assertNull(context.caseLocation)
        assertTrue(context.recentAlerts.isEmpty())
    }

    @Test
    fun `la temperatura se clasifica con el rango seguro de la app`() {
        val safe = build(reading = TemperatureReading(temperatureCelsius = 22f, timestamp = 5L, isAlertTriggered = false))
        val high = build(reading = TemperatureReading(temperatureCelsius = 31f, timestamp = 5L, isAlertTriggered = true))

        assertEquals(TemperatureStatus.SAFE, safe.temperature?.status)
        assertEquals(TemperatureStatus.CRITICAL, high.temperature?.status)
        assertEquals(31f, high.temperature?.celsius)
    }

    @Test
    fun `el cierre y el seguro salen del estado de control cuando esta listo`() {
        val context = build(control = CaseControlState.Ready(lockState = LockState.LOCKED, pinRequired = true))

        assertEquals(LockState.LOCKED, context.lockState)
        assertEquals(true, context.pinRequired)
    }

    @Test
    fun `con fix en vivo la ubicacion es en vivo`() {
        val live = CaseLocationState.Reported(
            reading = CaseGpsReading.Fix(latitude = -16.4, longitude = -71.5),
            receivedAt = 900L
        )
        val saved = CaseLocation(latitude = 1.0, longitude = 2.0, timestamp = 10L)

        val location = build(live = live, lastKnown = saved).caseLocation

        assertTrue(location!!.isLive)
        assertEquals(-16.4, location.latitude, 0.0)
        assertEquals(900L, location.timestamp)
    }

    @Test
    fun `sin fix usa la ultima ubicacion guardada marcada como no en vivo`() {
        val noSignal = CaseLocationState.Reported(reading = CaseGpsReading.NoSignal, receivedAt = 900L)
        val saved = CaseLocation(latitude = -16.5, longitude = -71.6, timestamp = 10L)

        val location = build(live = noSignal, lastKnown = saved).caseLocation

        assertFalse(location!!.isLive)
        assertEquals(-16.5, location.latitude, 0.0)
        assertEquals(10L, location.timestamp)
    }

    @Test
    fun `sin fix ni ubicacion guardada no hay ubicacion`() {
        val noSignal = CaseLocationState.Reported(reading = CaseGpsReading.NoSignal, receivedAt = 900L)

        assertNull(build(live = noSignal).caseLocation)
    }

    @Test
    fun `las alertas van de la mas nueva a la mas vieja y limitadas`() {
        val alerts = (1..8).map { alert(AlertType.TEMPERATURE, timestamp = it * 100L) }

        val recent = build(alerts = alerts).recentAlerts

        assertEquals(BuildAssistantContextUseCase.MAX_RECENT_ALERTS, recent.size)
        assertEquals(800L, recent.first().timestamp)
        assertEquals(400L, recent.last().timestamp)
    }

    @Test
    fun `un acceso concedido no cuenta como alerta`() {
        val alerts = listOf(
            alert(AlertType.ACCESS_GRANTED, timestamp = 900L),
            alert(AlertType.SECURITY, timestamp = 100L)
        )

        val recent = build(alerts = alerts).recentAlerts

        assertEquals(listOf(AlertType.SECURITY), recent.map { it.type })
    }

    @Test
    fun `el contador de alertas sin ver nunca es negativo`() {
        assertEquals(0, build(unread = -3).unreadAlerts)
        assertEquals(4, build(unread = 4).unreadAlerts)
    }
}
