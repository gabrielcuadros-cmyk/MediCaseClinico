package com.example.medicaseclinico.ui.screens.assistant

import androidx.compose.runtime.Immutable
import com.example.medicaseclinico.domain.model.AssistantError
import com.example.medicaseclinico.domain.model.ChatMessage

/**
 * Estado de la pantalla del asistente de IA.
 */
@Immutable
sealed interface AssistantUiState {

    /** Valor inicial, antes de comprobar si el asistente está disponible. */
    data object Loading : AssistantUiState

    /** Conversación sin mensajes: la pantalla ofrece preguntas sugeridas. */
    data object Empty : AssistantUiState

    /**
     * Conversación en curso.
     *
     * @param isThinking el asistente está preparando la respuesta (se bloquea enviar otra).
     * @param failure por qué no pudo contestar la última pregunta, o null; la pantalla
     *   ofrece "Reintentar" sobre esa misma pregunta.
     */
    data class Success(
        val messages: List<ChatMessage>,
        val isThinking: Boolean,
        val failure: AssistantError?
    ) : AssistantUiState

    /** El asistente no está disponible en esta instalación (sin Firebase). */
    data class Error(val error: AssistantError) : AssistantUiState
}
