package com.example.medicaseclinico.data.assistant

import android.content.Context
import android.util.Log
import com.example.medicaseclinico.data.preferences.LanguageStore
import com.example.medicaseclinico.domain.assistant.AssistantPrompt
import com.example.medicaseclinico.domain.model.AssistantError
import com.example.medicaseclinico.domain.model.AssistantException
import com.example.medicaseclinico.domain.model.ChatMessage
import com.example.medicaseclinico.domain.model.ChatRole
import com.example.medicaseclinico.domain.repository.AssistantRepository
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ServiceDisabledException
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException

/**
 * Asistente con Gemini a través de Firebase AI Logic.
 *
 * Se usa la Gemini Developer API (gratuita en el plan Spark): la clave la guarda
 * Firebase, nunca la app. Sin `google-services.json` no hay Firebase y cada
 * pregunta devuelve [AssistantError.NOT_CONFIGURED] en vez de cerrar la app.
 *
 * Cada pregunta es una petición completa (instrucción de sistema + conversación),
 * no una sesión de chat guardada: así los datos del estuche van siempre frescos y
 * un fallo a mitad de camino no deja una sesión a medias.
 */
class FirebaseAssistantRepository(context: Context) : AssistantRepository {

    private val appContext = context.applicationContext

    private var cachedModel: Pair<String, GenerativeModel?>? = null

    /**
     * null si Firebase no está configurado en esta compilación. Se vuelve a crear si la persona
     * cambia el idioma de la app, porque las instrucciones de LIVI llevan ese idioma.
     */
    private val model: GenerativeModel?
        get() {
            val tag = LanguageStore.effectiveTag(appContext)
            cachedModel?.takeIf { it.first == tag }?.let { return it.second }
            return createModel(tag).also { cachedModel = tag to it }
        }

    private fun createModel(languageTag: String): GenerativeModel? = try {
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            null
        } else {
            Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                modelName = MODEL_NAME,
                generationConfig = generationConfig {
                    temperature = TEMPERATURE
                    maxOutputTokens = MAX_OUTPUT_TOKENS
                },
                systemInstruction = content { text(AssistantPrompt.systemInstructionFor(languageTag)) }
            )
        }
    } catch (e: IllegalStateException) {
        null
    }

    override val isAvailable: Boolean
        get() = model != null

    override suspend fun reply(
        history: List<ChatMessage>,
        question: String,
        contextText: String
    ): Result<String> {
        val model = model
            ?: return Result.failure(AssistantException(AssistantError.NOT_CONFIGURED))
        return try {
            val response = withTimeoutOrNull(REQUEST_TIMEOUT_MS) {
                model.generateContent(buildContents(history, question, contextText))
            } ?: run {
                Log.w(TAG, "Gemini no respondió (NETWORK): sin respuesta en ${REQUEST_TIMEOUT_MS / 1_000} s")
                return Result.failure(AssistantException(AssistantError.NETWORK))
            }
            val text = response.text?.trim()
            if (text.isNullOrEmpty()) {
                Result.failure(AssistantException(AssistantError.NO_ANSWER))
            } else {
                Result.success(text)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val error = classify(e)
            // Solo el tipo y el mensaje del fallo: nunca la pregunta ni los datos del estuche.
            Log.w(TAG, "Gemini no respondió ($error): ${e::class.java.name}: ${e.message}")
            Result.failure(AssistantException(error, e))
        }
    }

    /**
     * Conversación para Gemini. Debe empezar con un mensaje de la persona, así que
     * se descartan los del asistente que abran la lista (un saludo, por ejemplo).
     * Los datos del estuche van solo en la última pregunta.
     */
    private fun buildContents(
        history: List<ChatMessage>,
        question: String,
        contextText: String
    ): List<Content> {
        val previous = history
            .dropWhile { it.role == ChatRole.ASSISTANT }
            .takeLast(MAX_HISTORY_MESSAGES)
            .map { message ->
                content(role = if (message.role == ChatRole.USER) "user" else "model") {
                    text(message.text)
                }
            }
        // Con la conversación empezada, la propia pregunta recuerda no volver a presentarse:
        // cada petición se envía completa y el modelo, si no, saludaría en todas.
        val ongoing = if (previous.isEmpty()) "" else "\n(La conversación ya empezó: no saludes ni te presentes otra vez.)"
        val current = content(role = "user") {
            text("$contextText\n\nPREGUNTA DE LA PERSONA:\n$question$ongoing")
        }
        return previous + current
    }

    /** Traduce los fallos del SDK a los motivos que la pantalla sabe explicar. */
    private fun classify(error: Exception): AssistantError = when {
        error is QuotaExceededException -> AssistantError.QUOTA
        // El servidor rechazó la petición: AI Logic sin activar o App Check obligatorio.
        error is ServiceDisabledException || error is ServerException -> AssistantError.SERVICE
        error is RequestTimeoutException -> AssistantError.NETWORK
        hasCause<IOException>(error) -> AssistantError.NETWORK
        else -> AssistantError.UNKNOWN
    }

    private inline fun <reified T : Throwable> hasCause(error: Throwable): Boolean =
        generateSequence(error) { it.cause }.take(MAX_CAUSE_DEPTH).any { it is T }

    private companion object {
        const val TAG = "FirebaseAssistant"
        // Alias "latest" del modelo ligero: responde en ~2 s (los demás probados tardaban más
        // del tiempo máximo) y no se retira como gemini-2.5-flash, que ya no admite proyectos nuevos.
        const val MODEL_NAME = "gemini-flash-lite-latest"
        const val TEMPERATURE = 0.6f
        const val MAX_OUTPUT_TOKENS = 300
        const val REQUEST_TIMEOUT_MS = 30_000L
        const val MAX_HISTORY_MESSAGES = 6
        const val MAX_CAUSE_DEPTH = 6
    }
}
