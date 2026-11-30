package com.example.medicaseclinico.domain.assistant

import com.example.medicaseclinico.domain.model.AssistantContext
import com.example.medicaseclinico.domain.model.CalendarError
import com.example.medicaseclinico.domain.model.CalendarEvent
import com.example.medicaseclinico.domain.model.CalendarException
import com.example.medicaseclinico.domain.model.ConnectionStatus
import com.example.medicaseclinico.domain.model.GeoPlace
import com.example.medicaseclinico.domain.model.PhoneLocation
import com.example.medicaseclinico.domain.model.PhoneLocationState
import com.example.medicaseclinico.domain.time.DateTimeLabels
import com.example.medicaseclinico.domain.usecase.BuildTripContextUseCase
import com.example.medicaseclinico.testing.FakeCalendarRepository
import com.example.medicaseclinico.testing.FakePhoneLocationRepository
import com.example.medicaseclinico.testing.FakePlaceSearchRepository
import com.example.medicaseclinico.testing.FakeWeatherRepository
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AssistantContextBuilderTest {

    private val zone = ZoneId.of("America/Lima")
    private val locale = Locale("es", "PE")

    // 2026-11-24 19:30 UTC = 14:30 en Lima.
    private val now = Instant.parse("2026-11-24T19:30:00Z").toEpochMilli()

    private val calendar = FakeCalendarRepository()

    private fun builder() = AssistantContextBuilder(
        currentContext = { AssistantContext(now = now, connection = ConnectionStatus.CONNECTED) },
        contextFormatter = AssistantContextFormatter(DateTimeLabels(zone, locale)),
        calendar = calendar,
        agendaFormatter = AgendaFormatter(zone, locale)
    )

    private fun event(title: String, startHoursFromNow: Double, lengthHours: Double = 1.0) = CalendarEvent(
        id = 1,
        title = title,
        startMillis = now + (startHoursFromNow * 3_600_000).toLong(),
        endMillis = now + ((startHoursFromNow + lengthHours) * 3_600_000).toLong(),
        isAllDay = false
    )

    @Test
    fun `siempre incluye los datos del estuche`() = runTest {
        val text = builder().build()

        assertTrue(text.contains("DATOS ACTUALES DEL ESTUCHE"))
    }

    @Test
    fun `sin permiso dice que la agenda no esta conectada y no pide eventos`() = runTest {
        calendar.permission = false

        val text = builder().build()

        assertTrue(text.contains(AssistantContextBuilder.AGENDA_NOT_CONNECTED))
        assertEquals(null, calendar.lastRange)
    }

    @Test
    fun `con permiso pide las proximas veinticuatro horas`() = runTest {
        builder().build()

        assertEquals(now to now + AssistantContextBuilder.AGENDA_HORIZON_MS, calendar.lastRange)
    }

    @Test
    fun `los eventos del calendario entran al texto con su hora`() = runTest {
        calendar.result = Result.success(listOf(event("Cita médica", startHoursFromNow = 2.0)))

        val text = builder().build()

        assertTrue(text.contains("hoy 16:30–17:30: Cita médica"))
    }

    @Test
    fun `sin eventos la agenda dice sin eventos y no inventa`() = runTest {
        val text = builder().build()

        assertTrue(text.contains("sin eventos"))
    }

    @Test
    fun `si el calendario falla se dice que no esta disponible y la pregunta sigue`() = runTest {
        calendar.result = Result.failure(CalendarException(CalendarError.UNAVAILABLE))

        val text = builder().build()

        assertTrue(text.contains(AssistantContextBuilder.AGENDA_UNAVAILABLE))
        assertTrue(text.contains("DATOS ACTUALES DEL ESTUCHE"))
    }

    private fun builderWithTrip(
        weatherRepository: FakeWeatherRepository = FakeWeatherRepository(),
        places: FakePlaceSearchRepository = FakePlaceSearchRepository()
    ) = AssistantContextBuilder(
        currentContext = { AssistantContext(now = now, connection = ConnectionStatus.CONNECTED) },
        contextFormatter = AssistantContextFormatter(DateTimeLabels(zone, locale)),
        calendar = calendar,
        agendaFormatter = AgendaFormatter(zone, locale),
        tripProvider = TripContextProvider(
            phoneLocationRepository = FakePhoneLocationRepository(
                PhoneLocationState.Available(PhoneLocation(-16.43, -71.52, 8f, now))
            ),
            buildTrip = BuildTripContextUseCase(weatherRepository, places)
        )
    )

    @Test
    fun `sin proveedor de recorrido no agrega el bloque de clima`() = runTest {
        assertFalse(builder().build().contains("CLIMA Y RECORRIDO"))
    }

    @Test
    fun `con proveedor agrega el clima de donde esta la persona`() = runTest {
        val text = builderWithTrip().build()

        assertTrue(text.contains("CLIMA Y RECORRIDO"))
        assertTrue(text.contains("(según su teléfono): 25.0 °C"))
    }

    @Test
    fun `un evento de la agenda con lugar se convierte en el destino del recorrido`() = runTest {
        calendar.result = Result.success(
            listOf(event("Cita médica", startHoursFromNow = 2.0).copy(location = "Clínica Norte"))
        )
        val places = FakePlaceSearchRepository(Result.success(GeoPlace("Clínica Norte, Arequipa", -16.38, -71.52)))

        val text = builderWithTrip(places = places).build()

        assertEquals(listOf("Clínica Norte"), places.queries)
        assertTrue(text.contains("\"Cita médica\" en Clínica Norte, Arequipa, empieza en 2 h"))
    }

    @Test
    fun `si el clima falla la pregunta sigue con sin dato`() = runTest {
        val text = builderWithTrip(weatherRepository = FakeWeatherRepository(FakeWeatherRepository.failure())).build()

        assertTrue(text.contains("DATOS ACTUALES DEL ESTUCHE"))
        assertTrue(text.contains("sin dato"))
    }

    @Test
    fun `un evento ya terminado no aparece`() = runTest {
        calendar.result = Result.success(listOf(event("Ayer", startHoursFromNow = -5.0, lengthHours = 1.0)))

        assertFalse(builder().build().contains("Ayer"))
    }
}
