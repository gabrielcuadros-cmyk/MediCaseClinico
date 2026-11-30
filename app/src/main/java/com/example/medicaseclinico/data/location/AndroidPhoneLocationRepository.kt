package com.example.medicaseclinico.data.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import com.example.medicaseclinico.domain.geo.isBetterThan
import com.example.medicaseclinico.domain.model.PhoneLocation
import com.example.medicaseclinico.domain.model.PhoneLocationState
import com.example.medicaseclinico.domain.repository.PhoneLocationRepository
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * Posición del teléfono con el `LocationManager` de Android.
 *
 * Se usa el administrador del sistema y no `play-services-location`: el proyecto no
 * depende de los servicios de Google para ubicar (la posición del estuche viene de su
 * propio GPS). Busca solo mientras alguien observa el flujo y deja de hacerlo al cerrarse.
 *
 * Con permiso aproximado solo se usa la ubicación por red; con el preciso, también el GPS.
 */
class AndroidPhoneLocationRepository(context: Context) : PhoneLocationRepository {

    private val appContext = context.applicationContext

    override fun observe(): Flow<PhoneLocationState> = callbackFlow {
        val manager = appContext.getSystemService(LocationManager::class.java)
        val providers = manager?.let { availableProviders(it) }.orEmpty()

        when {
            !hasAnyLocationPermission() -> {
                trySend(PhoneLocationState.PermissionMissing)
                awaitClose { }
            }
            manager == null || providers.isEmpty() -> {
                trySend(PhoneLocationState.ProviderDisabled)
                awaitClose { }
            }
            else -> {
                trySend(PhoneLocationState.Searching)
                var best: PhoneLocation? = null

                fun offer(location: Location) {
                    val candidate = location.toPhoneLocation()
                    if (candidate.isBetterThan(best)) {
                        best = candidate
                        trySend(PhoneLocationState.Available(candidate))
                    }
                }

                val listener = object : LocationListener {
                    override fun onLocationChanged(location: Location) = offer(location)

                    override fun onProviderEnabled(provider: String) = Unit

                    override fun onProviderDisabled(provider: String) {
                        // Si ya no queda ninguna fuente encendida, se avisa en lugar de quedar buscando.
                        if (availableProviders(manager).isEmpty()) {
                            best = null
                            trySend(PhoneLocationState.ProviderDisabled)
                        }
                    }

                    // Obligatorio en Android 10 o menor; en versiones nuevas ya no se llama.
                    @Suppress("OVERRIDE_DEPRECATION")
                    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
                }

                try {
                    providers.forEach { provider ->
                        manager.requestLocationUpdates(
                            provider,
                            UPDATE_INTERVAL_MS,
                            MIN_DISTANCE_METERS,
                            listener,
                            Looper.getMainLooper()
                        )
                        // La última posición conocida se muestra enseguida, sin esperar al primer fix.
                        manager.getLastKnownLocation(provider)?.let(::offer)
                    }
                } catch (e: SecurityException) {
                    // El permiso se quitó entre la comprobación y la petición.
                    trySend(PhoneLocationState.PermissionMissing)
                } catch (e: IllegalArgumentException) {
                    trySend(PhoneLocationState.ProviderDisabled)
                }

                awaitClose {
                    try {
                        manager.removeUpdates(listener)
                    } catch (e: SecurityException) {
                        // Nada que liberar si el permiso ya no está.
                    }
                }
            }
        }
    }

    private fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(appContext, permission) == PackageManager.PERMISSION_GRANTED

    private fun hasAnyLocationPermission(): Boolean =
        hasPermission(Manifest.permission.ACCESS_FINE_LOCATION) ||
            hasPermission(Manifest.permission.ACCESS_COARSE_LOCATION)

    /** Fuentes encendidas que el permiso concedido deja usar. */
    private fun availableProviders(manager: LocationManager): List<String> {
        val candidates = buildList {
            if (hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)) add(LocationManager.GPS_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
        }
        return candidates.filter { provider ->
            try {
                manager.isProviderEnabled(provider)
            } catch (e: IllegalArgumentException) {
                false
            }
        }
    }

    private fun Location.toPhoneLocation() = PhoneLocation(
        latitude = latitude,
        longitude = longitude,
        accuracyMeters = if (hasAccuracy()) accuracy else null,
        timestamp = time
    )

    private companion object {
        /** Una lectura cada pocos segundos: el punto del mapa se mueve sin gastar de más la batería. */
        const val UPDATE_INTERVAL_MS = 3_000L
        const val MIN_DISTANCE_METERS = 3f
    }
}
