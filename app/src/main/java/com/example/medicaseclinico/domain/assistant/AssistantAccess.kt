package com.example.medicaseclinico.domain.assistant

import com.example.medicaseclinico.domain.model.CaseAccess
import com.example.medicaseclinico.domain.model.CaseCapability

/**
 * Si esta cuenta puede usar el asistente de IA.
 *
 * El asistente le cuenta a Gemini la temperatura, la ubicación y las alertas del
 * estuche y puede repetírselas a quien pregunta. Por eso solo se ofrece a quien ya
 * puede ver las tres cosas: un invitado con permisos limitados no debe enterarse,
 * a través de la IA, de lo que la app le oculta.
 */
fun CaseAccess.canUseAssistant(): Boolean =
    can(CaseCapability.VIEW_TEMPERATURE) &&
        can(CaseCapability.VIEW_LOCATION) &&
        can(CaseCapability.RECEIVE_ALERTS)
