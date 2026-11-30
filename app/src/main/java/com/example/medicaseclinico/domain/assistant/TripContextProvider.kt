package com.example.medicaseclinico.domain.assistant

import com.example.medicaseclinico.domain.model.AgendaItem
import com.example.medicaseclinico.domain.model.CaseLocationSnapshot
import com.example.medicaseclinico.domain.model.PhoneLocationState
import com.example.medicaseclinico.domain.model.TripContext
import com.example.medicaseclinico.domain.model.TripOrigin
import com.example.medicaseclinico.domain.model.TripOriginKind
import com.example.medicaseclinico.domain.repository.PhoneLocationRepository
import com.example.medicaseclinico.domain.usecase.BuildTripContextUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Decide desde dónde parte la persona y arma su recorrido para el asistente.
 *
 * El punto de partida es el teléfono, si dio el permiso de ubicación y responde a tiempo; si
 * no, el GPS del estuche (rotulado como tal para que la IA no lo confunda con la persona);
 * y si tampoco hay, ninguno: sin punto de partida no se inventa un clima ni una distancia.
 *
 * Pedir la posición del teléfono es de una sola vez: se abre el flujo, se toma la primera
 * respuesta y se cierra, así el sistema no sigue buscando mientras el chat está abierto.
 *
 * @param phoneTimeoutMs cuánto se espera al teléfono antes de seguir sin su posición: la
 *   respuesta de la IA no debe quedar colgada por un GPS que no encuentra señal.
 */
class TripContextProvider(
    private val phoneLocationRepository: PhoneLocationRepository,
    private val buildTrip: BuildTripContextUseCase,
    private val phoneTimeoutMs: Long = PHONE_TIMEOUT_MS
) {
    suspend fun tripFor(caseLocation: CaseLocationSnapshot?, agenda: List<AgendaItem>): TripContext =
        buildTrip(origin = originFor(caseLocation), agenda = agenda)

    private suspend fun originFor(caseLocation: CaseLocationSnapshot?): TripOrigin? {
        val phone = phoneState()
        if (phone is PhoneLocationState.Available) {
            return TripOrigin(
                kind = TripOriginKind.PHONE,
                latitude = phone.location.latitude,
                longitude = phone.location.longitude
            )
        }
        return caseLocation?.let {
            TripOrigin(kind = TripOriginKind.CASE, latitude = it.latitude, longitude = it.longitude)
        }
    }

    /** El primer estado que no sea "buscando", o null si no llegó a tiempo o falló. */
    private suspend fun phoneState(): PhoneLocationState? =
        try {
            withTimeoutOrNull(phoneTimeoutMs) {
                phoneLocationRepository.observe().first { it !is PhoneLocationState.Searching }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }

    companion object {
        const val PHONE_TIMEOUT_MS = 3_000L
    }
}
