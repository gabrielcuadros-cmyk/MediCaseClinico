package com.example.medicaseclinico.domain.usecase

import com.example.medicaseclinico.domain.geo.distanceMeters
import com.example.medicaseclinico.domain.model.AgendaItem
import com.example.medicaseclinico.domain.model.GeoPlace
import com.example.medicaseclinico.domain.model.OriginWeather
import com.example.medicaseclinico.domain.model.TripContext
import com.example.medicaseclinico.domain.model.TripDestination
import com.example.medicaseclinico.domain.model.TripOrigin
import com.example.medicaseclinico.domain.model.Weather
import com.example.medicaseclinico.domain.repository.PlaceSearchRepository
import com.example.medicaseclinico.domain.repository.WeatherRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * Arma el contexto del recorrido: el clima de donde está la persona y, si su agenda tiene
 * un evento con lugar, hacia dónde va, a qué distancia y qué clima encontrará.
 *
 * Todo lo que falla (sin internet, lugar no encontrado) se queda en `null` y el resto sigue:
 * el asistente debe poder contestar aunque el clima no esté disponible. Las consultas se
 * hacen a la vez para no alargar la respuesta de la IA.
 */
class BuildTripContextUseCase(
    private val weatherRepository: WeatherRepository,
    private val placeSearchRepository: PlaceSearchRepository
) {
    /**
     * @param origin dónde está la persona (teléfono o, en su defecto, estuche), o null si
     *   no se sabe: sin él no hay clima de partida ni distancia.
     * @param agenda eventos próximos, ya ordenados por [BuildAgendaUseCase].
     */
    suspend operator fun invoke(origin: TripOrigin?, agenda: List<AgendaItem>): TripContext =
        coroutineScope {
            val originWeather = async {
                origin?.let { start ->
                    weatherAt(start.latitude, start.longitude)?.let { OriginWeather(kind = start.kind, weather = it) }
                }
            }
            val destination = async { destinationFor(origin, agenda) }
            TripContext(originWeather = originWeather.await(), destination = destination.await())
        }

    /** El primer evento (en curso o próximo) que tiene un lugar escrito. */
    private suspend fun destinationFor(origin: TripOrigin?, agenda: List<AgendaItem>): TripDestination? =
        coroutineScope {
            val item = agenda.firstOrNull { !it.event.location.isNullOrBlank() } ?: return@coroutineScope null
            val rawPlace = item.event.location.orEmpty().trim()
            val place: GeoPlace? = placeSearchRepository.findPlace(rawPlace).getOrNull()
            val weather = place?.let { weatherAt(it.latitude, it.longitude) }
            TripDestination(
                eventTitle = item.event.title,
                placeName = place?.name ?: rawPlace,
                minutesUntilStart = item.minutesUntilStart,
                distanceMeters = if (origin != null && place != null) {
                    distanceMeters(origin.latitude, origin.longitude, place.latitude, place.longitude)
                } else {
                    null
                },
                weather = weather
            )
        }

    private suspend fun weatherAt(latitude: Double, longitude: Double): Weather? =
        weatherRepository.weatherAt(latitude, longitude).getOrNull()
}
