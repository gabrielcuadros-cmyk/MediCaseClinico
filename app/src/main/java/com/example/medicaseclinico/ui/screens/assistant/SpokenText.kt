package com.example.medicaseclinico.ui.screens.assistant

/**
 * Convierte una respuesta del asistente en texto apto para leer en voz alta.
 *
 * El motor de voz lee los símbolos tal cual ("asterisco asterisco"), así que se quitan las marcas
 * de Markdown y las viñetas, y los saltos de línea pasan a pausas con punto. Es una función pura
 * para probarla en la JVM; la pantalla solo se la pasa al motor de voz.
 */
fun toSpokenText(raw: String): String =
    parseChatText(raw)
        .joinToString(separator = "") { it.text }
        .lines()
        .map { it.trim().removePrefix("•").trim() }
        .filter { it.isNotEmpty() }
        .joinToString(separator = " ") { line ->
            // Una línea que ya termina en puntuación no necesita otra pausa.
            if (line.last() in ".!?:;,") line else "$line."
        }
