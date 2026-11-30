package com.example.medicaseclinico.domain.model

/**
 * Tamaño de letra que la persona eligió para toda la app.
 *
 * Se multiplica por el tamaño que ya tenga el teléfono, así quien ya usa letra grande en el
 * sistema conserva su ajuste y puede crecer un poco más. Pensado para quien no lee bien.
 *
 * @param scale factor aplicado a todos los textos.
 */
enum class TextSize(val scale: Float) {
    NORMAL(1.0f),
    LARGE(1.15f),
    EXTRA_LARGE(1.3f);

    companion object {
        /** Configuración de fábrica: el tamaño de siempre. */
        val DEFAULT = NORMAL

        /** Lee lo guardado con tolerancia: si falta o no se reconoce vuelve al de fábrica. */
        fun fromStored(name: String?): TextSize = entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}
