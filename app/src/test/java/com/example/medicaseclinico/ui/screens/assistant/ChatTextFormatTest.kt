package com.example.medicaseclinico.ui.screens.assistant

import org.junit.Assert.assertEquals
import org.junit.Test

class ChatTextFormatTest {

    @Test
    fun `texto sin marcas queda igual`() {
        assertEquals(
            listOf(ChatTextSegment("Todo bien.", bold = false)),
            parseChatText("Todo bien.")
        )
    }

    @Test
    fun `la negrita se separa en su propio tramo`() {
        assertEquals(
            listOf(
                ChatTextSegment("Tu insulina está ", bold = false),
                ChatTextSegment("segura", bold = true),
                ChatTextSegment(" ahora.", bold = false)
            ),
            parseChatText("Tu insulina está **segura** ahora.")
        )
    }

    @Test
    fun `las viñetas con asterisco o guion pasan a punto`() {
        val joined = parseChatText("* Lleva agua\n- Evita el sol").joinToString("") { it.text }

        assertEquals("• Lleva agua\n• Evita el sol", joined)
    }

    @Test
    fun `los asteriscos sueltos se quitan`() {
        // La cursiva de una sola estrella no se soporta: se muestra el texto sin las marcas.
        assertEquals(
            listOf(ChatTextSegment("cuidado con el calor", bold = false)),
            parseChatText("cuidado con *el* calor")
        )
    }

    @Test
    fun `texto vacio no produce tramos`() {
        assertEquals(emptyList<ChatTextSegment>(), parseChatText("   "))
    }
}
