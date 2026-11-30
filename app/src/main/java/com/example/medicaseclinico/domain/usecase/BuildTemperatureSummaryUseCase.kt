package com.example.medicaseclinico.domain.usecase

import com.example.medicaseclinico.domain.model.HistoryEvent
import com.example.medicaseclinico.domain.model.InsulinSafety
import com.example.medicaseclinico.domain.model.TemperatureStats
import com.example.medicaseclinico.domain.model.TemperatureSummary
import java.util.concurrent.TimeUnit

/**
 * Arma el resumen del periodo a partir de las estadísticas y los eventos que ya calcula el
 * historial, sin volver a leer lecturas: así el resumen siempre coincide con la gráfica.
 *
 * Los umbrales de la estimación son orientativos y viven aquí, con nombre, para que un cambio
 * de criterio se haga en un solo sitio.
 */
class BuildTemperatureSummaryUseCase {

    /**
     * @return el resumen, o null si no hay estadísticas (periodo sin lecturas: la UI muestra Empty).
     */
    operator fun invoke(stats: TemperatureStats?, events: List<HistoryEvent>): TemperatureSummary? {
        if (stats == null) return null
        val outOfRangeMs = (stats.monitoredDurationMs * (100f - stats.timeInSafeRangePercent) / 100f)
            .toLong()
            .coerceAtLeast(0L)
        return TemperatureSummary(
            inRangePercent = stats.timeInSafeRangePercent,
            outOfRangeMs = outOfRangeMs,
            maxCelsius = stats.maxCelsius,
            minCelsius = stats.minCelsius,
            alertCount = events.count { it is HistoryEvent.TemperatureAlert },
            safety = assessSafety(outOfRangeMs, stats.maxCelsius, stats.minCelsius)
        )
    }

    /**
     * Estimación orientativa: cuanto más tiempo fuera de rango, o más extrema la temperatura,
     * más conviene consultar. El frío por debajo de [FREEZING_RISK_CELSIUS] se trata como riesgo
     * aunque haya durado poco, porque la insulina congelada se daña.
     */
    fun assessSafety(outOfRangeMs: Long, maxCelsius: Float, minCelsius: Float): InsulinSafety = when {
        outOfRangeMs <= 0L && maxCelsius <= SAFE_MAX_CELSIUS && minCelsius >= SAFE_MIN_CELSIUS -> InsulinSafety.GOOD
        maxCelsius >= EXTREME_HEAT_CELSIUS ||
            minCelsius <= FREEZING_RISK_CELSIUS ||
            outOfRangeMs > REVIEW_LIMIT_MS -> InsulinSafety.AT_RISK
        else -> InsulinSafety.REVIEW
    }

    private companion object {
        /** Mismos límites que el rango seguro de la app (15–30 °C). */
        const val SAFE_MAX_CELSIUS = com.example.medicaseclinico.domain.model.TemperatureStatus.MAX_SAFE_CELSIUS
        const val SAFE_MIN_CELSIUS = com.example.medicaseclinico.domain.model.TemperatureStatus.MIN_SAFE_CELSIUS

        /** Calor a partir del cual la insulina se daña con rapidez. */
        const val EXTREME_HEAT_CELSIUS = 35f

        /** A esta temperatura o menos hay riesgo de congelación. */
        const val FREEZING_RISK_CELSIUS = 2f

        /** Más de una hora acumulada fuera de rango ya no es "solo revisar". */
        val REVIEW_LIMIT_MS = TimeUnit.HOURS.toMillis(1)
    }
}
