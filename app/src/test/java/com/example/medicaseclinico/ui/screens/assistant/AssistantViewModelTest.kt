package com.example.medicaseclinico.ui.screens.assistant

import com.example.medicaseclinico.domain.model.AssistantError
import com.example.medicaseclinico.domain.model.AssistantException
import com.example.medicaseclinico.domain.model.ChatMessage
import com.example.medicaseclinico.domain.model.ChatRole
import com.example.medicaseclinico.domain.repository.AssistantRepository
import com.example.medicaseclinico.testing.MainDispatcherRule
import com.example.medicaseclinico.testing.keepObserved
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Repositorio falso: contesta lo que el test decida y recuerda qué se le preguntó. */
private class FakeAssistantRepository(
    override val isAvailable: Boolean = true
) : AssistantRepository {
    class Call(val history: List<ChatMessage>, val question: String, val contextText: String)

    val calls = mutableListOf<Call>()
    var result: Result<String> = Result.success("respuesta")

    /** Si no es null, la respuesta espera a que el test la complete. */
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun reply(
        history: List<ChatMessage>,
        question: String,
        contextText: String
    ): Result<String> {
        calls += Call(history, question, contextText)
        gate?.await()
        return result
    }
}

class AssistantViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeAssistantRepository()
    private var contextCalls = 0

    private var calendarPermission = false

    private fun TestScope.viewModel(
        assistant: AssistantRepository = repository,
        context: suspend () -> String = { "contexto ${++contextCalls}" }
    ): AssistantViewModel {
        val viewModel = AssistantViewModel(
            assistantRepository = assistant,
            contextText = context,
            isCalendarConnected = { calendarPermission },
            clock = { 1_000L }
        )
        keepObserved(viewModel.uiState)
        return viewModel
    }

    private fun AssistantViewModel.success() = uiState.value as AssistantUiState.Success

    @Test
    fun `sin mensajes muestra el estado vacio`() = runTest {
        assertEquals(AssistantUiState.Empty, viewModel().uiState.value)
    }

    @Test
    fun `sin firebase muestra el error de no configurado`() = runTest {
        val viewModel = viewModel(assistant = FakeAssistantRepository(isAvailable = false))

        assertEquals(AssistantUiState.Error(AssistantError.NOT_CONFIGURED), viewModel.uiState.value)
    }

    @Test
    fun `una pregunta agrega el mensaje de la persona y la respuesta`() = runTest {
        val viewModel = viewModel()

        viewModel.send("  ¿Cómo está mi insulina?  ")

        val state = viewModel.success()
        assertEquals(listOf(ChatRole.USER, ChatRole.ASSISTANT), state.messages.map { it.role })
        assertEquals("¿Cómo está mi insulina?", state.messages[0].text)
        assertEquals("respuesta", state.messages[1].text)
        assertEquals(false, state.isThinking)
        assertEquals(null, state.failure)
    }

    @Test
    fun `cada pregunta lleva los datos del estuche de ese momento`() = runTest {
        val viewModel = viewModel()

        viewModel.send("primera")
        viewModel.send("segunda")

        assertEquals(listOf("contexto 1", "contexto 2"), repository.calls.map { it.contextText })
        // La segunda ya ve la primera pregunta y su respuesta como historial.
        assertEquals(listOf("primera", "respuesta"), repository.calls[1].history.map { it.text })
    }

    @Test
    fun `un mensaje vacio no se envia`() = runTest {
        val viewModel = viewModel()

        viewModel.send("   ")

        assertTrue(repository.calls.isEmpty())
        assertEquals(AssistantUiState.Empty, viewModel.uiState.value)
    }

    @Test
    fun `una pregunta muy larga se recorta`() = runTest {
        val viewModel = viewModel()

        viewModel.send("a".repeat(AssistantViewModel.MAX_QUESTION_LENGTH + 100))

        assertEquals(AssistantViewModel.MAX_QUESTION_LENGTH, repository.calls.single().question.length)
    }

    @Test
    fun `mientras responde bloquea otra pregunta y marca que esta pensando`() = runTest {
        repository.gate = CompletableDeferred()
        val viewModel = viewModel()

        viewModel.send("primera")
        viewModel.send("segunda")

        assertTrue(viewModel.success().isThinking)
        assertEquals(1, repository.calls.size)
        assertEquals(1, viewModel.success().messages.size)

        repository.gate?.complete(Unit)
        assertEquals(false, viewModel.success().isThinking)
        assertEquals(2, viewModel.success().messages.size)
    }

    @Test
    fun `si la ia falla conserva la pregunta y muestra el motivo`() = runTest {
        repository.result = Result.failure(AssistantException(AssistantError.NETWORK))
        val viewModel = viewModel()

        viewModel.send("hola")

        val state = viewModel.success()
        assertEquals(AssistantError.NETWORK, state.failure)
        assertEquals(listOf("hola"), state.messages.map { it.text })
        assertEquals(false, state.isThinking)
    }

    @Test
    fun `reintentar vuelve a preguntar sin duplicar el mensaje`() = runTest {
        repository.result = Result.failure(AssistantException(AssistantError.QUOTA))
        val viewModel = viewModel()
        viewModel.send("hola")

        repository.result = Result.success("ya respondo")
        viewModel.retryLastQuestion()

        val state = viewModel.success()
        assertEquals(listOf("hola", "ya respondo"), state.messages.map { it.text })
        assertEquals(null, state.failure)
        assertEquals(listOf("hola", "hola"), repository.calls.map { it.question })
        // El reintento no cuenta su propia pregunta como parte del historial.
        assertTrue(repository.calls[1].history.isEmpty())
    }

    @Test
    fun `un error inesperado al leer los datos se clasifica como desconocido`() = runTest {
        val viewModel = viewModel(context = { error("Room no respondió") })

        viewModel.send("hola")

        assertEquals(AssistantError.UNKNOWN, viewModel.success().failure)
    }

    @Test
    fun `sin permiso el calendario figura como no conectado`() = runTest {
        assertFalse(viewModel().calendarConnected.value)
    }

    @Test
    fun `al dar el permiso del calendario la pantalla lo sabe`() = runTest {
        val viewModel = viewModel()

        calendarPermission = true
        viewModel.onCalendarPermissionChanged()

        assertTrue(viewModel.calendarConnected.value)
    }

    @Test
    fun `si el permiso se quita desde los ajustes tambien se refleja`() = runTest {
        calendarPermission = true
        val viewModel = viewModel()
        assertTrue(viewModel.calendarConnected.value)

        calendarPermission = false
        viewModel.onCalendarPermissionChanged()

        assertFalse(viewModel.calendarConnected.value)
    }

    @Test
    fun `nueva conversacion borra los mensajes`() = runTest {
        val viewModel = viewModel()
        viewModel.send("hola")

        viewModel.clearConversation()

        assertEquals(AssistantUiState.Empty, viewModel.uiState.value)
    }
}
