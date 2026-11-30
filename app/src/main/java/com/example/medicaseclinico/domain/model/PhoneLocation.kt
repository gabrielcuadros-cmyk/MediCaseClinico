package com.example.medicaseclinico.domain.model

/**
 * Posición del **teléfono** de la persona, para que vea dónde está ella respecto al
 * estuche. Nunca sustituye ni rellena la posición del estuche (esa solo la da su GPS).
 *
 * @param accuracyMeters radio de error que informa el sistema, o null si no lo da.
 * @param timestamp momento de la lectura (epoch ms).
 */
data class PhoneLocation(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float? = null,
    val timestamp: Long
)

/** Estado de la ubicación del teléfono: la pantalla muestra algo distinto en cada caso. */
sealed interface PhoneLocationState {
    /** La persona no ha dado el permiso de ubicación (o lo quitó). */
    data object PermissionMissing : PhoneLocationState

    /** El permiso está dado pero la ubicación del teléfono está apagada. */
    data object ProviderDisabled : PhoneLocationState

    /** Se está buscando la posición; todavía no hay lectura. */
    data object Searching : PhoneLocationState

    /** Hay una posición del teléfono. */
    data class Available(val location: PhoneLocation) : PhoneLocationState
}

/** Qué tan lejos está el estuche de la persona, en palabras que la pantalla traduce. */
enum class Proximity {
    /** Prácticamente junto a la persona: dentro del margen de error del GPS. */
    WITH_YOU,

    /** A pocos cientos de metros: a la vista o a una caminata corta. */
    NEARBY,

    /** Lejos: hay que ir a buscarlo. */
    FAR
}

/**
 * Distancia entre el teléfono y el estuche.
 *
 * @param meters distancia en línea recta.
 */
data class PhoneCaseDistance(
    val meters: Double,
    val proximity: Proximity
)
