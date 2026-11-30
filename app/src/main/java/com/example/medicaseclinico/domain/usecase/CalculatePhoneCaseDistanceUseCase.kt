package com.example.medicaseclinico.domain.usecase

import com.example.medicaseclinico.domain.geo.distanceMeters
import com.example.medicaseclinico.domain.model.CaseLocationSnapshot
import com.example.medicaseclinico.domain.model.PhoneCaseDistance
import com.example.medicaseclinico.domain.model.PhoneLocation
import com.example.medicaseclinico.domain.model.Proximity

/**
 * Calcula qué tan lejos está el estuche del teléfono.
 *
 * El GPS de un teléfono se equivoca por varios metros, así que "junto a ti" no es
 * una distancia exacta de cero: se considera así todo lo que cae dentro del error
 * que el propio sistema informa (con un mínimo). Vive en el dominio para probar
 * esos cortes en la JVM.
 *
 * @param withYouMeters margen mínimo para decir que el estuche está junto a la persona.
 * @param nearbyMeters hasta aquí se considera "cerca".
 */
class CalculatePhoneCaseDistanceUseCase(
    private val withYouMeters: Double = WITH_YOU_METERS,
    private val nearbyMeters: Double = NEARBY_METERS
) {
    /** null si falta la posición del teléfono o la del estuche: no se inventa una distancia. */
    operator fun invoke(phone: PhoneLocation?, case: CaseLocationSnapshot?): PhoneCaseDistance? {
        if (phone == null || case == null) return null
        val meters = distanceMeters(
            fromLatitude = phone.latitude,
            fromLongitude = phone.longitude,
            toLatitude = case.latitude,
            toLongitude = case.longitude
        )
        val withYouLimit = maxOf(withYouMeters, phone.accuracyMeters?.toDouble() ?: 0.0)
        val proximity = when {
            meters <= withYouLimit -> Proximity.WITH_YOU
            meters <= nearbyMeters -> Proximity.NEARBY
            else -> Proximity.FAR
        }
        return PhoneCaseDistance(meters = meters, proximity = proximity)
    }

    companion object {
        /** Configuración de fábrica: error típico de un GPS de teléfono al aire libre. */
        const val WITH_YOU_METERS = 30.0

        /** Configuración de fábrica: unas pocas cuadras. */
        const val NEARBY_METERS = 300.0
    }
}
