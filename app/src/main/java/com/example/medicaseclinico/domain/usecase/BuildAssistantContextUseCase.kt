package com.example.medicaseclinico.domain.usecase

import com.example.medicaseclinico.domain.model.AlertEvent
import com.example.medicaseclinico.domain.model.AlertType
import com.example.medicaseclinico.domain.model.AssistantContext
import com.example.medicaseclinico.domain.model.CaseControlState
import com.example.medicaseclinico.domain.model.CaseGpsReading
import com.example.medicaseclinico.domain.model.CaseLocation
import com.example.medicaseclinico.domain.model.CaseLocationSnapshot
import com.example.medicaseclinico.domain.model.CaseLocationState
import com.example.medicaseclinico.domain.model.ConnectionStatus
import com.example.medicaseclinico.domain.model.TemperatureReading
import com.example.medicaseclinico.domain.model.TemperatureSnapshot
import com.example.medicaseclinico.domain.model.TemperatureStatus

/**
 * Arma el [AssistantContext] a partir de los datos reales de la app.
 *
 * Vive en el dominio para que sus reglas se prueben en la JVM: qué ubicación
 * cuenta como "en vivo", cuántas alertas se pasan a la IA y cuáles no son
 * alertas. Así el asistente y el Dashboard clasifican la temperatura igual.
 *
 * @param maxAlerts cuántas alertas recientes se le cuentan a la IA: pocas, para
 *   que la respuesta no se pierda en el historial.
 */
class BuildAssistantContextUseCase(
    private val maxAlerts: Int = MAX_RECENT_ALERTS
) {
    /**
     * @param latestReading última lectura guardada, o null si nunca hubo una.
     * @param controlState cierre y seguro del estuche (solo con enlace).
     * @param liveLocation posición que el estuche reporta ahora.
     * @param lastKnownLocation última posición guardada en Room.
     * @param alerts alertas del historial, en cualquier orden.
     * @param now hora actual (epoch ms), recibida para poder probarlo.
     */
    operator fun invoke(
        latestReading: TemperatureReading?,
        connection: ConnectionStatus,
        controlState: CaseControlState,
        liveLocation: CaseLocationState,
        lastKnownLocation: CaseLocation?,
        alerts: List<AlertEvent>,
        unreadAlerts: Int,
        now: Long
    ): AssistantContext {
        val ready = controlState as? CaseControlState.Ready
        return AssistantContext(
            now = now,
            connection = connection,
            temperature = latestReading?.let {
                TemperatureSnapshot(
                    celsius = it.temperatureCelsius,
                    status = TemperatureStatus.fromCelsius(it.temperatureCelsius),
                    timestamp = it.timestamp
                )
            },
            lockState = ready?.lockState,
            pinRequired = ready?.pinRequired,
            caseLocation = locationOf(liveLocation, lastKnownLocation),
            unreadAlerts = unreadAlerts.coerceAtLeast(0),
            recentAlerts = alerts
                // Un acceso concedido es un registro, no una alerta.
                .filter { it.type != AlertType.ACCESS_GRANTED }
                .sortedByDescending { it.timestamp }
                .take(maxAlerts)
        )
    }

    /** En vivo si el estuche tiene fix ahora; si no, la última guardada; si no, nada. */
    private fun locationOf(live: CaseLocationState, lastKnown: CaseLocation?): CaseLocationSnapshot? {
        val reported = live as? CaseLocationState.Reported
        val fix = reported?.reading as? CaseGpsReading.Fix
        if (reported != null && fix != null) {
            return CaseLocationSnapshot(
                latitude = fix.latitude,
                longitude = fix.longitude,
                timestamp = reported.receivedAt,
                isLive = true
            )
        }
        return lastKnown?.let {
            CaseLocationSnapshot(
                latitude = it.latitude,
                longitude = it.longitude,
                timestamp = it.timestamp,
                isLive = false
            )
        }
    }

    companion object {
        const val MAX_RECENT_ALERTS = 5
    }
}
