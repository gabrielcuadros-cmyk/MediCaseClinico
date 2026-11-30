package com.example.medicaseclinico.domain.usecase

import com.example.medicaseclinico.domain.model.CaseLocationSnapshot
import com.example.medicaseclinico.domain.model.PhoneLocation
import com.example.medicaseclinico.domain.model.Proximity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculatePhoneCaseDistanceUseCaseTest {

    private val useCase = CalculatePhoneCaseDistanceUseCase()

    private fun phone(lat: Double, lng: Double = -71.52, accuracy: Float? = null) =
        PhoneLocation(latitude = lat, longitude = lng, accuracyMeters = accuracy, timestamp = 0L)

    private fun case(lat: Double, lng: Double = -71.52) =
        CaseLocationSnapshot(latitude = lat, longitude = lng, timestamp = 0L, isLive = true)

    // 0,001° de latitud son unos 111 m.

    @Test
    fun `sin la posicion del telefono o la del estuche no hay distancia`() {
        assertNull(useCase(phone = null, case = case(-16.43)))
        assertNull(useCase(phone = phone(-16.43), case = null))
    }

    @Test
    fun `el mismo punto es junto a la persona y mide cero`() {
        val result = useCase(phone(-16.43), case(-16.43))!!

        assertEquals(Proximity.WITH_YOU, result.proximity)
        assertEquals(0.0, result.meters, 0.001)
    }

    @Test
    fun `unos diez metros siguen siendo junto a la persona`() {
        assertEquals(Proximity.WITH_YOU, useCase(phone(-16.43), case(-16.4301))!!.proximity)
    }

    @Test
    fun `unos cien metros es cerca`() {
        val result = useCase(phone(-16.43), case(-16.431))!!

        assertEquals(Proximity.NEARBY, result.proximity)
        assertTrue(result.meters in 100.0..125.0)
    }

    @Test
    fun `varios kilometros es lejos`() {
        val result = useCase(phone(-16.43), case(-16.48))!!

        assertEquals(Proximity.FAR, result.proximity)
        assertTrue(result.meters in 5_000.0..6_000.0)
    }

    @Test
    fun `un telefono con mucho error de gps cuenta como junto a la persona hasta ese error`() {
        // A unos 111 m, pero el sistema dice que se equivoca hasta 200 m.
        val result = useCase(phone(-16.43, accuracy = 200f), case(-16.431))!!

        assertEquals(Proximity.WITH_YOU, result.proximity)
    }

    @Test
    fun `los limites se pueden cambiar`() {
        val strict = CalculatePhoneCaseDistanceUseCase(withYouMeters = 5.0, nearbyMeters = 50.0)

        assertEquals(Proximity.FAR, strict(phone(-16.43), case(-16.431))!!.proximity)
    }
}
