package com.example.medicaseclinico.ui.screens.assistant

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.medicaseclinico.MediCaseApplication
import com.example.medicaseclinico.domain.assistant.AgendaFormatter
import com.example.medicaseclinico.domain.assistant.AssistantContextBuilder
import com.example.medicaseclinico.domain.assistant.AssistantContextFormatter
import com.example.medicaseclinico.domain.assistant.TripContextProvider
import com.example.medicaseclinico.domain.model.AssistantError
import com.example.medicaseclinico.domain.model.AssistantException
import com.example.medicaseclinico.domain.model.ChatMessage
import com.example.medicaseclinico.domain.model.ChatRole
import com.example.medicaseclinico.domain.repository.AssistantRepository
import com.example.medicaseclinico.domain.usecase.BuildTripContextUseCase
import com.example.medicaseclinico.domain.time.DateTimeLabels
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException

/**
 * Conduce la conversación con el asistente de IA.
 *
 * Reglas de esta pantalla:
 *  - Cada pregunta se responde con los datos del estuche **de ese momento**
 *    ([contextText] se evalúa al preguntar, no al abrir el chat).
 *  - Si la IA falla, la pregunta de la persona se conserva y se ofrece
 *    reintentar; nunca se inventa una respuesta.
 *  - Solo hay una pregunta en curso a la vez.
 *
 * El ViewModel vive mientras la app está abierta (la pantalla es una hoja
 * superpuesta ligada a la actividad), así que la conversación no se pierde al
 * cerrar y volver a abrir el asistente.
 *
 * @param contextText texto con los datos actuales del estuche (y la agenda) para el modelo.
 * @param isCalendarConnected si la persona ya dio el permiso del calendario; la pantalla
 *   ofrece conectarlo mientras sea false.
 */
class AssistantViewModel(
    private val assistantRepository: AssistantRepository,
    private val contextText: suspend () -> String,
    private val isCalendarConnected: () -> Boolean = { false },
    private val clock: () -> Long = System::currentTimeMillis
) : ViewModel() {

    private data class Conversation(
        val messages: List<ChatMessage> = emptyList(),
        val isThinking: Boolean = false,
        val failure: AssistantError? = null
    )

    private val conversation = MutableStateFlow(Conversation())
    private val calendarConnectedState = MutableStateFlow(isCalendarConnected())

    /** Si el asistente puede leer el calendario de la persona. */
    val calendarConnected: StateFlow<Boolean> = calendarConnectedState.asStateFlow()
    private val speakRepliesState = MutableStateFlow(false)

    /** true si LIVI debe leer sus respuestas en voz alta. Apagado de fábrica: nadie quiere sorpresas. */
    val speakReplies: StateFlow<Boolean> = speakRepliesState.asStateFlow()

    /** Enciende o apaga la lectura en voz alta. */
    fun toggleSpeakReplies() {
        speakRepliesState.update { !it }
    }

    private val retryTrigger = MutableStateFlow(0)
    private var nextMessageId = 0L
    private var pendingJob: Job? = null

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<AssistantUiState> =
        retryTrigger
            .flatMapLatest { observeConversation() }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = AssistantUiState.Loading
            )

    private fun observeConversation() = conversation
        .map<Conversation, AssistantUiState> { current ->
            when {
                !assistantRepository.isAvailable ->
                    AssistantUiState.Error(AssistantError.NOT_CONFIGURED)
                current.messages.isEmpty() && current.failure == null -> AssistantUiState.Empty
                else -> AssistantUiState.Success(
                    messages = current.messages,
                    isThinking = current.isThinking,
                    failure = current.failure
                )
            }
        }
        .catch { throwable ->
            if (throwable is CancellationException) throw throwable
            emit(AssistantUiState.Error(AssistantError.UNKNOWN))
        }

    /** Envía lo que la persona escribió. Se ignora si está vacío o ya hay una respuesta en curso. */
    fun send(text: String) {
        val question = text.trim().take(MAX_QUESTION_LENGTH)
        val current = conversation.value
        if (question.isEmpty() || current.isThinking) return

        val history = current.messages
        conversation.update {
            it.copy(messages = it.messages + newMessage(ChatRole.USER, question))
        }
        ask(question = question, history = history)
    }

    /** Vuelve a preguntar lo último que falló, sin repetir el mensaje en la lista. */
    fun retryLastQuestion() {
        val current = conversation.value
        if (current.isThinking || current.failure == null) return
        val lastQuestion = current.messages.lastOrNull()?.takeIf { it.role == ChatRole.USER } ?: return
        ask(question = lastQuestion.text, history = current.messages.dropLast(1))
    }

    /** Empieza una conversación nueva, cancelando la respuesta que estuviera pendiente. */
    fun clearConversation() {
        pendingJob?.cancel()
        pendingJob = null
        conversation.value = Conversation()
    }

    /**
     * La pantalla avisa que la persona respondió al permiso del calendario, o que volvió de
     * los ajustes: se vuelve a comprobar, porque pudo darlo o quitarlo desde fuera.
     */
    fun onCalendarPermissionChanged() {
        calendarConnectedState.value = isCalendarConnected()
    }

    /** Vuelve a comprobar si el asistente está disponible (acción de "Reintentar" del error). */
    fun retry() {
        retryTrigger.update { it + 1 }
    }

    private fun ask(question: String, history: List<ChatMessage>) {
        conversation.update { it.copy(isThinking = true, failure = null) }
        pendingJob = viewModelScope.launch {
            val result = try {
                assistantRepository.reply(
                    history = history,
                    question = question,
                    contextText = contextText()
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(AssistantException(AssistantError.UNKNOWN, e))
            }
            result.fold(
                onSuccess = { answer ->
                    conversation.update {
                        it.copy(
                            messages = it.messages + newMessage(ChatRole.ASSISTANT, answer),
                            isThinking = false
                        )
                    }
                },
                onFailure = { throwable ->
                    val error = (throwable as? AssistantException)?.error ?: AssistantError.UNKNOWN
                    conversation.update { it.copy(isThinking = false, failure = error) }
                }
            )
        }
    }

    private fun newMessage(role: ChatRole, text: String) =
        ChatMessage(id = nextMessageId++, role = role, text = text, timestamp = clock())

    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L

        /** Tope de la pregunta: un mensaje muy largo solo encarece y retrasa la respuesta. */
        const val MAX_QUESTION_LENGTH = 500

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = (checkNotNull(this[APPLICATION_KEY]) as MediCaseApplication).container
                val contextBuilder = AssistantContextBuilder(
                    currentContext = container.assistantContextProvider::current,
                    contextFormatter = AssistantContextFormatter(labels = DateTimeLabels.system()),
                    calendar = container.calendarRepository,
                    agendaFormatter = AgendaFormatter(zone = ZoneId.systemDefault(), locale = Locale.getDefault()),
                    tripProvider = TripContextProvider(
                        phoneLocationRepository = container.phoneLocationRepository,
                        buildTrip = BuildTripContextUseCase(
                            weatherRepository = container.weatherRepository,
                            placeSearchRepository = container.placeSearchRepository
                        )
                    )
                )
                AssistantViewModel(
                    assistantRepository = container.assistantRepository,
                    contextText = contextBuilder::build,
                    isCalendarConnected = container.calendarRepository::hasPermission
                )
            }
        }
    }
}
