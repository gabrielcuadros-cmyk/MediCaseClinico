package com.example.medicaseclinico.domain.repository

import com.example.medicaseclinico.domain.model.AppearanceMode
import com.example.medicaseclinico.domain.model.TextSize
import kotlinx.coroutines.flow.Flow

/** Persistencia de la apariencia elegida (Sistema / Claro / Oscuro). */
interface AppearanceRepository {
    /** Emite la apariencia guardada y cada cambio posterior. */
    val mode: Flow<AppearanceMode>

    suspend fun setMode(mode: AppearanceMode): Result<Unit>

    /** Emite el tamaño de letra guardado y cada cambio posterior. */
    val textSize: Flow<TextSize>

    suspend fun setTextSize(size: TextSize): Result<Unit>
}
