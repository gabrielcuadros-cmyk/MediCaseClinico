package com.example.medicaseclinico.ui.screens.assistant

import org.junit.Assert.assertEquals
import org.junit.Test

class SpokenTextTest {

    @Test
    fun `quita la negrita y los asteriscos`() {
        assertEquals("Tu insulina está segura.", toSpokenText("Tu **insulina** está segura."))
    }

    @Test
    fun `las viñetas se leen como frases separadas`() {
        val spoken = toSpokenText("Consejos:\n* Lleva el estuche\n- Evita el sol")

        assertEquals("Consejos: Lleva el estuche. Evita el sol.", spoken)
    }

    @Test
    fun `no duplica la puntuacion`() {
        assertEquals("¿Todo bien? Sí.", toSpokenText("¿Todo bien?\nSí"))
    }

    @Test
    fun `un texto vacio no dice nada`() {
        assertEquals("", toSpokenText("  \n "))
    }
}
