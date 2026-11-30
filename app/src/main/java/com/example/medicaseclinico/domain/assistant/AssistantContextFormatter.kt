package com.example.medicaseclinico.domain.assistant

import com.example.medicaseclinico.domain.model.AlertEvent
import com.example.medicaseclinico.domain.model.AlertType
import com.example.medicaseclinico.domain.model.AssistantContext
import com.example.medicaseclinico.domain.model.ConnectionStatus
import com.example.medicaseclinico.domain.model.LockState
import com.example.medicaseclinico.domain.model.TemperatureStatus
import com.example.medicaseclinico.domain.time.DateTimeLabels
import java.util.Locale

/**
 * Convierte el [AssistantContext] en el texto que se le da a Gemini en cada pregunta.
 *
 * Es texto plano, en español y con "sin dato" donde falta algo: la IA no puede
 * confundir un dato ausente con un cero. Recibe [DateTimeLabels] para escribir las
 * horas en la zona de la persona y poder probarlo con una zona fija.
 */
class AssistantContextFormatter(
    private val labels: DateTimeLabels
) {
    fun format(context: AssistantContext): String = buildString {
        appendLine("DATOS ACTUALES DEL ESTUCHE (hora actual: ${labels.reportDateTime(context.now)})")
        appendLine("- Conexión con el estuche: ${connectionText(context.connection)}")
        appendLine("- Temperatura: ${temperatureText(context)}")
        appendLine("- Cierre: ${lockText(context.lockState)}")
        appendLine("- Contraseña para abrir: ${pinText(context.pinRequired)}")
        appendLine("- Ubicación del estuche: ${locationText(context)}")
        appendLine("- Alertas sin ver: ${context.unreadAlerts}")
        if (context.recentAlerts.isEmpty()) {
            append("- Alertas recientes: ninguna")
        } else {
            appendLine("- Alertas recientes (la más nueva primero):")
            context.recentAlerts.forEachIndexed { index, alert ->
                if (index > 0) appendLine()
                append("  * ${alertText(alert)}")
            }
        }
    }

    private fun connectionText(status: ConnectionStatus): String = when (status) {
        ConnectionStatus.CONNECTED -> "conectado"
        ConnectionStatus.CONNECTING -> "conectando"
        ConnectionStatus.DISCONNECTED -> "desconectado (los datos pueden estar desactualizados)"
    }

    private fun temperatureText(context: AssistantContext): String {
        val temperature = context.temperature ?: return SIN_DATO
        val status = when (temperature.status) {
            TemperatureStatus.SAFE -> "dentro del rango seguro"
            TemperatureStatus.WARNING -> "cerca del límite del rango seguro"
            TemperatureStatus.CRITICAL -> "FUERA del rango seguro"
        }
        return "${decimal(temperature.celsius.toDouble(), 1)} °C, $status, " +
            "medida el ${labels.readingTime(temperature.timestamp)}"
    }

    private fun lockText(lockState: LockState?): String = when (lockState) {
        LockState.LOCKED -> "cerrado"
        LockState.OPEN -> "abierto"
        null -> SIN_DATO
    }

    private fun pinText(pinRequired: Boolean?): String = when (pinRequired) {
        true -> "activada"
        false -> "desactivada"
        null -> SIN_DATO
    }

    private fun locationText(context: AssistantContext): String {
        val location = context.caseLocation ?: return "sin señal GPS ($SIN_DATO)"
        val origin = if (location.isLive) "en vivo" else "última conocida"
        return "${decimal(location.latitude, 5)}, ${decimal(location.longitude, 5)} " +
            "($origin, ${labels.readingTime(location.timestamp)})"
    }

    private fun alertText(alert: AlertEvent): String {
        val kind = when (alert.type) {
            AlertType.TEMPERATURE -> "temperatura"
            AlertType.BATTERY -> "batería"
            AlertType.CONNECTION -> "conexión"
            AlertType.GEOFENCE -> "zona segura"
            AlertType.SECURITY -> "seguridad"
            AlertType.ACCESS_GRANTED -> "acceso"
        }
        val value = alert.value?.let { " (${decimal(it.toDouble(), 1)})" }.orEmpty()
        val detail = alert.detail?.let { ": $it" }.orEmpty()
        return "$kind$value$detail, ${labels.readingTime(alert.timestamp)}"
    }

    /** Punto decimal siempre, sin depender del idioma del teléfono. */
    private fun decimal(value: Double, digits: Int): String =
        String.format(Locale.ROOT, "%.${digits}f", value)

    private companion object {
        const val SIN_DATO = "sin dato"
    }
}
