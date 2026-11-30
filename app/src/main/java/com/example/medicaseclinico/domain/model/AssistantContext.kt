package com.example.medicaseclinico.domain.model

/**
 * Lo que el asistente de IA sabe del estuche en este momento.
 *
 * Es una foto de datos reales (Room, MQTT/BLE): lo que falta queda en `null` y
 * el asistente lo dice como "sin dato"; nunca se rellena con valores inventados.
 * Los bloques siguientes de la fase (ubicación del teléfono, agenda, clima) suman
 * sus propios campos con valor por defecto, para no romper a quien ya lo construye.
 *
 * @param now hora de la foto (epoch ms); sirve para decir "hace X" sin depender del reloj.
 */
data class AssistantContext(
    val now: Long,
    val connection: ConnectionStatus,
    val temperature: TemperatureSnapshot? = null,
    val lockState: LockState? = null,
    val pinRequired: Boolean? = null,
    val caseLocation: CaseLocationSnapshot? = null,
    val unreadAlerts: Int = 0,
    val recentAlerts: List<AlertEvent> = emptyList()
)

/** Última temperatura conocida del estuche y su clasificación clínica. */
data class TemperatureSnapshot(
    val celsius: Float,
    val status: TemperatureStatus,
    val timestamp: Long
)

/**
 * Posición del estuche según su GPS.
 *
 * @param isLive true si el estuche la acaba de enviar; false si es la última
 *   ubicación guardada y el estuche ya no está enlazado.
 */
data class CaseLocationSnapshot(
    val latitude: Double,
    val longitude: Double,
    val timestamp: Long,
    val isLive: Boolean
)
