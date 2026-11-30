package com.example.medicaseclinico.ui.screens.map

import androidx.compose.runtime.Immutable
import com.example.medicaseclinico.domain.model.PhoneCaseDistance
import com.example.medicaseclinico.domain.model.RelativeTime

/**
 * Estado único e inmutable de la pantalla "Geolocalización".
 *
 * La posición del estuche siempre es la de su GPS: en vivo, o la última que quedó
 * guardada. Nunca una inventada ni la del teléfono; esa va aparte, en [MapPhoneState].
 */
@Immutable
sealed interface MapUiState {

    /** Aún no hay respuesta de Room. */
    data object Loading : MapUiState

    /**
     * El estuche no informa posición ahora y nunca se guardó ninguna: no hay
     * nada que poner en el mapa. [liveStatus] explica por qué.
     */
    data class Empty(val liveStatus: CaseLiveStatus) : MapUiState

    /**
     * Hay una posición que mostrar.
     *
     * @param updatedAt momento en que el teléfono recibió esa posición (epoch ms).
     * @param elapsed tiempo desde [updatedAt], ya calculado para no hacerlo al dibujar.
     * @param liveStatus [CaseLiveStatus.LIVE] si la posición es la actual; si
     * no, es la última conocida y este valor explica por qué no hay una nueva.
     * @param geofences zonas activas: primero las que contienen al estuche (la
     * más pequeña delante) y después las demás, de la más cercana a la más lejana.
     * @param phone dónde está la persona (su teléfono), aparte del estuche.
     */
    data class Success(
        val latitude: Double,
        val longitude: Double,
        val updatedAt: Long,
        val elapsed: RelativeTime,
        val liveStatus: CaseLiveStatus,
        val geofences: List<MapGeofence>,
        val phone: MapPhoneState
    ) : MapUiState {
        /** La zona que resume la tarjeta "Geocerca de Seguridad", o null si no hay ninguna activa. */
        val nearestGeofence: MapGeofence? get() = geofences.firstOrNull()
    }

    /** Fallo controlado al leer las posiciones o las zonas. La pantalla ofrece reintentar. */
    data object Error : MapUiState
}

/**
 * Lo que se sabe de la posición de la persona (su teléfono) en el mapa. Es un punto
 * aparte del estuche: la posición del estuche nunca sale de aquí.
 */
@Immutable
sealed interface MapPhoneState {
    /** Falta el permiso de ubicación: la tarjeta ofrece activarlo. */
    data object PermissionMissing : MapPhoneState

    /** Hay permiso pero la ubicación del teléfono está apagada. */
    data object ProviderDisabled : MapPhoneState

    /** Buscando la posición del teléfono. */
    data object Searching : MapPhoneState

    /**
     * El teléfono tiene posición.
     *
     * @param distance distancia al estuche, ya calculada; siempre hay estuche en esta pantalla.
     */
    data class Located(
        val latitude: Double,
        val longitude: Double,
        val distance: PhoneCaseDistance
    ) : MapPhoneState
}

/** Qué dice ahora el estuche sobre su ubicación. */
enum class CaseLiveStatus {
    /** El GPS del estuche está enviando su posición. */
    LIVE,

    /** Hay enlace, pero el GPS no tiene posición (interiores, arranque en frío). */
    NO_GPS_SIGNAL,

    /** No hay enlace Bluetooth con el estuche, o aún no ha enviado su ubicación. */
    NO_LINK,

    /** El estuche conectado no tiene GPS. */
    GPS_NOT_SUPPORTED
}

/**
 * Zona de seguridad lista para dibujar.
 *
 * @param isInside true si la posición mostrada está dentro de la zona.
 */
@Immutable
data class MapGeofence(
    val id: Long,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Double,
    val isInside: Boolean
)
