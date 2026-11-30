package com.example.medicaseclinico.domain.model

/**
 * Geometría de la barra que muestra dónde está la temperatura respecto al rango seguro.
 *
 * La escala va del límite inferior menos [MARGIN_CELSIUS] al superior más [MARGIN_CELSIUS]:
 * así el rango seguro ocupa el centro y se ve cuánto falta para salirse por cualquiera de
 * los dos lados. Los límites salen de [TemperatureStatus], el único lugar donde viven.
 */
object TemperatureGauge {

    /** Grados que se muestran a cada lado del rango seguro. */
    const val MARGIN_CELSIUS = 5f

    private const val SCALE_MIN = TemperatureStatus.MIN_SAFE_CELSIUS - MARGIN_CELSIUS
    private const val SCALE_MAX = TemperatureStatus.MAX_SAFE_CELSIUS + MARGIN_CELSIUS
    private const val SCALE_SPAN = SCALE_MAX - SCALE_MIN

    /** Dónde empieza el rango seguro en la barra (0 a 1). */
    const val SAFE_START: Float = (TemperatureStatus.MIN_SAFE_CELSIUS - SCALE_MIN) / SCALE_SPAN

    /** Dónde termina el rango seguro en la barra (0 a 1). */
    const val SAFE_END: Float = (TemperatureStatus.MAX_SAFE_CELSIUS - SCALE_MIN) / SCALE_SPAN

    /**
     * Posición de [celsius] en la barra, de 0 (extremo frío) a 1 (extremo caliente). Fuera de
     * la escala se queda en el borde; un valor no finito (sensor roto) se deja en el centro
     * en lugar de inventar un extremo.
     */
    fun position(celsius: Float): Float {
        if (!celsius.isFinite()) return CENTER
        return ((celsius - SCALE_MIN) / SCALE_SPAN).coerceIn(0f, 1f)
    }

    private const val CENTER = 0.5f
}
