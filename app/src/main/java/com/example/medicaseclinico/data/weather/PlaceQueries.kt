package com.example.medicaseclinico.data.weather

/**
 * Qué textos probar al buscar el lugar de un evento del calendario.
 *
 * El buscador de Open-Meteo conoce ciudades y pueblos, no direcciones ni nombres de
 * clínicas: "Hospital Goyeneche, Arequipa" no aparece, pero "Arequipa" sí. Se prueba el
 * texto completo y, si no hay resultado, sus partes de derecha a izquierda (lo más general,
 * que suele ser la ciudad, va al final). Así el clima se ubica al menos en la ciudad del evento.
 */
internal object PlaceQueries {

    /** Tope de intentos: cada uno es una petición de red y la IA espera la respuesta. */
    private const val MAX_CANDIDATES = 3

    fun candidates(raw: String): List<String> {
        val text = raw.trim()
        if (text.isEmpty()) return emptyList()
        val segments = text.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        return (listOf(text) + segments.asReversed()).distinct().take(MAX_CANDIDATES)
    }
}
