package com.example.medicaseclinico.domain.model

/**
 * Resumen de un periodo de monitoreo (un día, una semana o un mes) en lenguaje de persona:
 * cuánto tiempo estuvo la insulina bien, cuánto fuera de rango, el pico y las alertas.
 *
 * @param inRangePercent porcentaje del tiempo vigilado dentro del rango seguro (0–100).
 * @param outOfRangeMs tiempo total vigilado fuera del rango seguro.
 * @param maxCelsius temperatura más alta registrada.
 * @param minCelsius temperatura más baja registrada.
 * @param alertCount episodios de temperatura fuera de rango en el periodo.
 * @param safety estimación orientativa de si la insulina pudo verse afectada.
 */
data class TemperatureSummary(
    val inRangePercent: Float,
    val outOfRangeMs: Long,
    val maxCelsius: Float,
    val minCelsius: Float,
    val alertCount: Int,
    val safety: InsulinSafety
)

/**
 * Estimación **orientativa** de si la insulina pudo perder efectividad por la temperatura.
 *
 * No es un dictamen médico: solo avisa de cuándo conviene preguntar a un profesional de la
 * salud o al farmacéutico antes de usarla.
 */
enum class InsulinSafety {
    /** Todo el periodo dentro del rango seguro. */
    GOOD,

    /** Salió del rango poco tiempo y sin extremos: conviene revisarla. */
    REVIEW,

    /** Mucho tiempo fuera de rango o con una temperatura extrema: consultar antes de usarla. */
    AT_RISK
}
