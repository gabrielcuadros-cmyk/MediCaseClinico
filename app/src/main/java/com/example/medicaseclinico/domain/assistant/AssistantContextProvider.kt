package com.example.medicaseclinico.domain.assistant

import com.example.medicaseclinico.domain.model.AssistantContext
import com.example.medicaseclinico.domain.repository.AlertEventRepository
import com.example.medicaseclinico.domain.repository.CaseDeviceRepository
import com.example.medicaseclinico.domain.repository.CaseLocationRepository
import com.example.medicaseclinico.domain.repository.TemperatureRepository
import com.example.medicaseclinico.domain.usecase.BuildAssistantContextUseCase
import kotlinx.coroutines.flow.first

/**
 * Toma la foto actual del estuche para el asistente.
 *
 * Es la única puerta del asistente a los repositorios: lee el valor más reciente
 * de cada flujo (Room y enlace con el estuche) y deja que
 * [BuildAssistantContextUseCase] decida qué cuenta. Se llama al hacer cada
 * pregunta, no antes, para que la respuesta use datos de ese momento.
 */
class AssistantContextProvider(
    private val temperatureRepository: TemperatureRepository,
    private val alertEventRepository: AlertEventRepository,
    private val caseLocationRepository: CaseLocationRepository,
    private val deviceRepository: CaseDeviceRepository,
    private val buildContext: BuildAssistantContextUseCase = BuildAssistantContextUseCase(),
    private val clock: () -> Long = System::currentTimeMillis
) {
    /** Los errores de lectura de Room suben al llamador (el ViewModel los maneja). */
    suspend fun current(): AssistantContext = buildContext(
        latestReading = temperatureRepository.observeLatestReading().first(),
        connection = deviceRepository.connectionStatus.value,
        controlState = deviceRepository.controlState.value,
        liveLocation = deviceRepository.caseLocation.value,
        lastKnownLocation = caseLocationRepository.observeLastKnownLocation().first(),
        alerts = alertEventRepository.observeAlertEvents().first(),
        unreadAlerts = alertEventRepository.observeUnreadCount().first(),
        now = clock()
    )
}
