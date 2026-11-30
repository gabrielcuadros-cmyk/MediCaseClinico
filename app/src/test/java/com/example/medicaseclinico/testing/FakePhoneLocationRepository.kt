package com.example.medicaseclinico.testing

import com.example.medicaseclinico.domain.model.PhoneLocationState
import com.example.medicaseclinico.domain.repository.PhoneLocationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow

/**
 * Ubicación del teléfono controlada por el test. Cuenta cuántas veces alguien
 * empezó a observarla, para comprobar que dar el permiso vuelve a consultarla.
 */
class FakePhoneLocationRepository(
    initial: PhoneLocationState = PhoneLocationState.PermissionMissing
) : PhoneLocationRepository {

    val state = MutableStateFlow(initial)

    var observeCalls = 0
        private set

    /** Si no es null, el flujo falla con esto en lugar de emitir. */
    var failure: Throwable? = null

    override fun observe(): Flow<PhoneLocationState> {
        observeCalls++
        val error = failure
        return if (error != null) flow { throw error } else state
    }
}
