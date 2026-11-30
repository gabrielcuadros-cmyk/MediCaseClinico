package com.example.medicaseclinico.ui.screens.assistant

/** Un tramo de una respuesta del asistente, con o sin negrita. */
data class ChatTextSegment(val text: String, val bold: Boolean)

/**
 * Convierte el texto con marcas simples de Markdown que devuelve Gemini en tramos
 * listos para pintar.
 *
 * El modelo escribe `**negrita**` y listas con `* ` o `- `; mostrarlos tal cual se
 * ve como ruido. Solo se soporta eso (no hace falta un intérprete completo): las
 * viñetas pasan a "• " y los asteriscos sueltos se quitan. Es una función pura
 * para poder probarla en la JVM; la pantalla solo la pinta.
 */
fun parseChatText(raw: String): List<ChatTextSegment> {
    val normalized = raw.trim().lines().joinToString("\n") { line ->
        val trimmed = line.trimStart()
        if (trimmed.startsWith("* ") || trimmed.startsWith("- ")) {
            "• " + trimmed.drop(2)
        } else {
            line
        }
    }
    return normalized.split("**").mapIndexedNotNull { index, part ->
        val clean = part.replace("*", "")
        if (clean.isEmpty()) null else ChatTextSegment(text = clean, bold = index % 2 == 1)
    }
}
