package com.example.medicaseclinico.domain.model

/**
 * Idioma de la app. [SYSTEM] sigue al teléfono (y cae en español si no es uno de los cuatro
 * compatibles); los demás fuerzan el idioma elegido sin tocar el del teléfono.
 *
 * @param tag etiqueta BCP 47 del idioma, o null para seguir al sistema.
 */
enum class AppLanguage(val tag: String?) {
    SYSTEM(null),
    SPANISH("es"),
    ENGLISH("en"),
    FRENCH("fr"),
    PORTUGUESE("pt");

    companion object {
        /** El idioma guardado con [tag]; cualquier valor desconocido vuelve a seguir al sistema. */
        fun fromTag(tag: String?): AppLanguage = entries.firstOrNull { it.tag == tag } ?: SYSTEM

        /**
         * Idioma real que se usará: el elegido, o el del teléfono si es compatible, o español.
         * Lo comparten los textos, la voz y el dictado para que hablen el mismo idioma.
         */
        fun effectiveTag(chosen: AppLanguage, systemLanguage: String): String =
            chosen.tag ?: systemLanguage.takeIf { code -> entries.any { it.tag == code } } ?: SPANISH.tag!!
    }
}
