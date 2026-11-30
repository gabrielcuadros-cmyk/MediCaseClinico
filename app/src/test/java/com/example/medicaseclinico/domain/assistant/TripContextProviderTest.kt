package com.example.medicaseclinico.domain.assistant

import com.example.medicaseclinico.domain.model.CaseLocationSnapshot
import com.example.medicaseclinico.domain.model.PhoneLocation
import com.example.medicaseclinico.domain.model.PhoneLocationState
import com.example.medicaseclinico.domain.model.TripOriginKind
import com.example.medicaseclinico.domain.usecase.BuildTripContextUseCase
import com.example.medicaseclinico.testing.FakePhoneLocationRepository
import com.example.medicaseclinico.testing.FakePlaceSearchRepository
import com.example.medicaseclinico.testing.FakeWeatherRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TripContextProviderTest {

    private val phone = FakePhoneLocationRepository()
    private val weather = FakeWeatherRepository()
    private val provider = TripContextProvider(
        phoneLocationRepository = phone,
        buildTrip = BuildTripContextUseCase(weather, FakePlaceSearchRepository())
    )

    private val caseLocation = CaseLocationSnapshot(
        latitude = -16.50, longitude = -71.60, timestamp = 0L, isLive = true
    )

    private fun phoneAt(latitude: Double, longitude: Double) = PhoneLocationState.Available(
        PhoneLocation(latitude = latitude, longitude = longitude, accuracyMeters = 8f, timestamp = 0L)
    )

    @Test
    fun `con la posicion del telefono parte de la persona`() = runTest {
        phone.state.value = phoneAt(-16.43, -71.52)

        val trip = provider.tripFor(caseLocation, agenda = emptyList())

        assertEquals(TripOriginKind.PHONE, trip.originWeather?.kind)
        assertEquals(listOf(-16.43 to -71.52), weather.requests)
    }

    @Test
    fun `sin permiso del telefono parte del estuche y lo dice`() = runTest {
        phone.state.value = PhoneLocationState.PermissionMissing

        val trip = provider.tripFor(caseLocation, agenda = emptyList())

        assertEquals(TripOriginKind.CASE, trip.originWeather?.kind)
        assertEquals(listOf(-16.50 to -71.60), weather.requests)
    }

    @Test
    fun `con la ubicacion apagada tambien se usa el estuche`() = runTest {
        phone.state.value = PhoneLocationState.ProviderDisabled

        assertEquals(TripOriginKind.CASE, provider.tripFor(caseLocation, emptyList()).originWeather?.kind)
    }

    @Test
    fun `si el telefono sigue buscando no se espera para siempre`() = runTest {
        phone.state.value = PhoneLocationState.Searching

        val trip = provider.tripFor(caseLocation, agenda = emptyList())

        // El tiempo de espera es virtual: el test no tarda, y se sigue con el estuche.
        assertEquals(TripOriginKind.CASE, trip.originWeather?.kind)
    }

    @Test
    fun `si el sistema de ubicacion falla se sigue con el estuche`() = runTest {
        phone.failure = IllegalStateException("el servicio de ubicacion fallo")

        assertEquals(TripOriginKind.CASE, provider.tripFor(caseLocation, emptyList()).originWeather?.kind)
    }

    @Test
    fun `sin telefono ni estuche no hay punto de partida ni clima inventado`() = runTest {
        phone.state.value = PhoneLocationState.PermissionMissing

        val trip = provider.tripFor(caseLocation = null, agenda = emptyList())

        assertNull(trip.originWeather)
        assertEquals(emptyList<Pair<Double, Double>>(), weather.requests)
    }
}
