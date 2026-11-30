package com.example.medicaseclinico.domain.usecase

import com.example.medicaseclinico.domain.model.AgendaItem
import com.example.medicaseclinico.domain.model.AgendaStatus
import com.example.medicaseclinico.domain.model.CalendarEvent
import com.example.medicaseclinico.domain.model.GeoPlace
import com.example.medicaseclinico.domain.model.TripOrigin
import com.example.medicaseclinico.domain.model.TripOriginKind
import com.example.medicaseclinico.domain.model.Weather
import com.example.medicaseclinico.domain.model.WeatherCondition
import com.example.medicaseclinico.testing.FakePlaceSearchRepository
import com.example.medicaseclinico.testing.FakeWeatherRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BuildTripContextUseCaseTest {

    private val weather = FakeWeatherRepository()
    private val places = FakePlaceSearchRepository()
    private val useCase = BuildTripContextUseCase(weather, places)

    private val phone = TripOrigin(TripOriginKind.PHONE, latitude = -16.43, longitude = -71.52)

    private fun item(title: String, location: String?, minutes: Long = 90L) = AgendaItem(
        event = CalendarEvent(
            id = 1, title = title, startMillis = 0, endMillis = 1, isAllDay = false, location = location
        ),
        status = AgendaStatus.UPCOMING,
        minutesUntilStart = minutes
    )

    private val hot = Weather(temperatureCelsius = 33.0, condition = WeatherCondition.CLEAR)

    @Test
    fun `sin punto de partida ni eventos no hay nada que contar`() = runTest {
        val trip = useCase(origin = null, agenda = emptyList())

        assertNull(trip.originWeather)
        assertNull(trip.destination)
        assertTrue(weather.requests.isEmpty())
    }

    @Test
    fun `con punto de partida se consulta el clima de donde esta la persona`() = runTest {
        val trip = useCase(origin = phone, agenda = emptyList())

        assertEquals(TripOriginKind.PHONE, trip.originWeather?.kind)
        assertEquals(listOf(-16.43 to -71.52), weather.requests)
    }

    @Test
    fun `si falla el clima de partida el resto sigue`() = runTest {
        weather.default = FakeWeatherRepository.failure()

        val trip = useCase(origin = phone, agenda = emptyList())

        assertNull(trip.originWeather)
    }

    @Test
    fun `los eventos sin lugar no cuentan como destino`() = runTest {
        val trip = useCase(origin = phone, agenda = listOf(item("Llamada", location = null), item("Café", "   ")))

        assertNull(trip.destination)
        assertTrue(places.queries.isEmpty())
    }

    @Test
    fun `el destino es el primer evento con lugar y trae su clima y su distancia`() = runTest {
        places.result = Result.success(GeoPlace("Clínica Norte, Arequipa", latitude = -16.38, longitude = -71.52))
        weather.byLocation[-16.38 to -71.52] = Result.success(hot)

        val trip = useCase(
            origin = phone,
            agenda = listOf(item("Llamada", null), item("Cita", "Clínica Norte"), item("Cena", "Casa"))
        )

        val destination = checkNotNull(trip.destination)
        assertEquals("Cita", destination.eventTitle)
        assertEquals("Clínica Norte, Arequipa", destination.placeName)
        assertEquals(90L, destination.minutesUntilStart)
        assertEquals(hot, destination.weather)
        // 0,05 grados de latitud son unos 5,5 km.
        assertTrue(destination.distanceMeters!! in 5_000.0..6_000.0)
        assertEquals(listOf("Clínica Norte"), places.queries)
    }

    @Test
    fun `si el lugar no se encuentra se conserva el texto de la persona sin clima ni distancia`() = runTest {
        places.result = Result.success(null)

        val destination = checkNotNull(useCase(phone, listOf(item("Cita", "Hospital X"))).destination)

        assertEquals("Hospital X", destination.placeName)
        assertNull(destination.weather)
        assertNull(destination.distanceMeters)
    }

    @Test
    fun `sin punto de partida el destino no tiene distancia pero si clima`() = runTest {
        places.result = Result.success(GeoPlace("Lima", -12.05, -77.04))

        val destination = checkNotNull(useCase(origin = null, agenda = listOf(item("Viaje", "Lima"))).destination)

        assertNull(destination.distanceMeters)
        assertTrue(destination.weather != null)
    }
}
