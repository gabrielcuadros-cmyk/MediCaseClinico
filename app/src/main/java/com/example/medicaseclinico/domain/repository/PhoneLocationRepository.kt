package com.example.medicaseclinico.domain.repository

import com.example.medicaseclinico.domain.model.PhoneLocationState
import kotlinx.coroutines.flow.Flow

/**
 * Contrato de la ubicación del teléfono.
 *
 * La pantalla pide el permiso (eso es de la interfaz) y esta interfaz solo cuenta
 * qué posición hay. Ningún método lanza excepciones: los fallos del sistema se
 * convierten en [PhoneLocationState.ProviderDisabled] o
 * [PhoneLocationState.PermissionMissing].
 */
interface PhoneLocationRepository {
    /**
     * Posición del teléfono mientras alguien recolecte el flujo.
     *
     * Es un flujo frío: el sistema solo busca la posición (y gasta batería) mientras
     * la pantalla lo observa. Al volver a recolectarlo, por ejemplo tras dar el
     * permiso, se vuelve a comprobar todo desde cero.
     */
    fun observe(): Flow<PhoneLocationState>
}
