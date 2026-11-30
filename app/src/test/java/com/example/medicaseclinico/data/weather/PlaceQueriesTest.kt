package com.example.medicaseclinico.data.weather

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaceQueriesTest {

    @Test
    fun `un texto vacio no genera busquedas`() {
        assertEquals(emptyList<String>(), PlaceQueries.candidates("   "))
    }

    @Test
    fun `un solo nombre se busca una vez`() {
        assertEquals(listOf("Arequipa"), PlaceQueries.candidates(" Arequipa "))
    }

    @Test
    fun `una direccion se busca completa y luego de derecha a izquierda`() {
        assertEquals(
            listOf("Hospital Goyeneche, Arequipa", "Arequipa", "Hospital Goyeneche"),
            PlaceQueries.candidates("Hospital Goyeneche, Arequipa")
        )
    }

    @Test
    fun `no pasa de tres intentos`() {
        assertEquals(3, PlaceQueries.candidates("Av. Lima 123, Cayma, Arequipa, Perú").size)
    }

    @Test
    fun `los segmentos vacios y repetidos se descartan`() {
        assertEquals(listOf("Lima, , Lima", "Lima"), PlaceQueries.candidates("Lima, , Lima"))
    }
}
