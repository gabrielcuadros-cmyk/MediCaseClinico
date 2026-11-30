package com.example.medicaseclinico.testing

import com.example.medicaseclinico.domain.model.GeoPlace
import com.example.medicaseclinico.domain.model.Weather
import com.example.medicaseclinico.domain.model.WeatherCondition
import com.example.medicaseclinico.domain.model.WeatherError
import com.example.medicaseclinico.domain.model.WeatherException
import com.example.medicaseclinico.domain.repository.PlaceSearchRepository
import com.example.medicaseclinico.domain.repository.WeatherRepository

/** Clima controlado por el test: un resultado por defecto y, si se quiere, uno por coordenadas. */
class FakeWeatherRepository(
    var default: Result<Weather> = Result.success(Weather(temperatureCelsius = 25.0, condition = WeatherCondition.CLEAR))
) : WeatherRepository {

    val byLocation = mutableMapOf<Pair<Double, Double>, Result<Weather>>()
    val requests = mutableListOf<Pair<Double, Double>>()

    override suspend fun weatherAt(latitude: Double, longitude: Double): Result<Weather> {
        requests += latitude to longitude
        return byLocation[latitude to longitude] ?: default
    }

    companion object {
        fun failure() = Result.failure<Weather>(WeatherException(WeatherError.NETWORK))
    }
}

/** Buscador de lugares controlado por el test. */
class FakePlaceSearchRepository(
    var result: Result<GeoPlace?> = Result.success(null)
) : PlaceSearchRepository {

    val queries = mutableListOf<String>()

    override suspend fun findPlace(query: String): Result<GeoPlace?> {
        queries += query
        return result
    }
}
