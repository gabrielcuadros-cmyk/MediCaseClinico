package com.example.medicaseclinico.data.weather

import com.example.medicaseclinico.domain.model.WeatherCondition
import org.json.JSONException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OpenMeteoParserTest {

    private val fullWeather = """
        {
          "latitude": -16.43, "longitude": -71.52,
          "current": {
            "time": "2026-11-24T14:30", "temperature_2m": 24.6, "apparent_temperature": 23.1,
            "weather_code": 2, "precipitation": 0.0, "wind_speed_10m": 11.5
          },
          "daily": {
            "time": ["2026-11-24"], "temperature_2m_max": [27.8], "temperature_2m_min": [12.4],
            "precipitation_probability_max": [35]
          }
        }
    """.trimIndent()

    @Test
    fun `lee el clima completo`() {
        val weather = OpenMeteoParser.parseWeather(fullWeather)

        assertEquals(24.6, weather.temperatureCelsius, 0.0)
        assertEquals(WeatherCondition.PARTLY_CLOUDY, weather.condition)
        assertEquals(23.1, weather.apparentCelsius!!, 0.0)
        assertEquals(11.5, weather.windKmh!!, 0.0)
        assertEquals(27.8, weather.todayMaxCelsius!!, 0.0)
        assertEquals(12.4, weather.todayMinCelsius!!, 0.0)
        assertEquals(35, weather.rainChancePercent)
    }

    @Test
    fun `lo que no viene queda en nulo y no se inventa`() {
        val weather = OpenMeteoParser.parseWeather(
            """{"current": {"temperature_2m": 30.0, "weather_code": 0}}"""
        )

        assertEquals(30.0, weather.temperatureCelsius, 0.0)
        assertNull(weather.apparentCelsius)
        assertNull(weather.windKmh)
        assertNull(weather.todayMaxCelsius)
        assertNull(weather.rainChancePercent)
    }

    @Test
    fun `un valor nulo en una serie diaria queda en nulo`() {
        val weather = OpenMeteoParser.parseWeather(
            """{"current": {"temperature_2m": 20.0}, "daily": {"temperature_2m_max": [null]}}"""
        )

        assertNull(weather.todayMaxCelsius)
    }

    @Test
    fun `un codigo de cielo ausente es desconocido`() {
        val weather = OpenMeteoParser.parseWeather("""{"current": {"temperature_2m": 20.0}}""")

        assertEquals(WeatherCondition.UNKNOWN, weather.condition)
    }

    @Test(expected = JSONException::class)
    fun `sin temperatura la respuesta es invalida`() {
        OpenMeteoParser.parseWeather("""{"current": {"weather_code": 1}}""")
    }

    @Test(expected = JSONException::class)
    fun `un texto que no es json es invalido`() {
        OpenMeteoParser.parseWeather("<html>error</html>")
    }

    @Test
    fun `lee el primer lugar con su region y pais`() {
        val place = OpenMeteoParser.parsePlace(
            """{"results": [{"name": "Arequipa", "latitude": -16.39889, "longitude": -71.535,
               "admin1": "Arequipa", "country": "Perú"}]}"""
        )!!

        assertEquals("Arequipa, Perú", place.name)
        assertEquals(-16.39889, place.latitude, 0.0)
        assertEquals(-71.535, place.longitude, 0.0)
    }

    @Test
    fun `sin resultados no hay lugar`() {
        assertNull(OpenMeteoParser.parsePlace("""{"generationtime_ms": 0.5}"""))
        assertNull(OpenMeteoParser.parsePlace("""{"results": []}"""))
    }

    @Test(expected = JSONException::class)
    fun `un lugar sin coordenadas es invalido`() {
        OpenMeteoParser.parsePlace("""{"results": [{"name": "Lugar"}]}""")
    }
}
