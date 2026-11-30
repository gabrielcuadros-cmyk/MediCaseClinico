package com.example.medicaseclinico.ui.screens.assistant

import android.content.Context
import android.speech.tts.TextToSpeech
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.medicaseclinico.data.preferences.LanguageStore
import java.util.Locale

/**
 * Lee en voz alta las respuestas de LIVI con la voz de texto a voz del teléfono.
 *
 * Se usa el motor del sistema y no uno de la nube: no cuesta tokens ni necesita internet, y la
 * voz es la que la persona ya tiene configurada. Si el teléfono no tiene voz en español, [isReady]
 * se queda en false y la pantalla simplemente no ofrece el botón de leer.
 */
class SpeechController(context: Context) {

    /** true cuando el motor está listo y habla español. */
    var isReady by mutableStateOf(false)
        private set

    private var engine: TextToSpeech? = null

    init {
        try {
            engine = TextToSpeech(context.applicationContext) { status ->
                val tts = engine
                if (status == TextToSpeech.SUCCESS && tts != null) {
                    val result = tts.setLanguage(Locale.forLanguageTag(LanguageStore.effectiveTag(context)))
                    val supported = result != TextToSpeech.LANG_MISSING_DATA &&
                        result != TextToSpeech.LANG_NOT_SUPPORTED
                    if (supported) {
                        // Ritmo y tono neutros: una voz normal, cercana pero seria.
                        tts.setSpeechRate(SPEECH_RATE)
                        tts.setPitch(PITCH)
                    }
                    isReady = supported
                }
            }
        } catch (e: RuntimeException) {
            // Sin motor de voz en este teléfono: la lectura simplemente no se ofrece.
            isReady = false
        }
    }

    /** Lee [text] cortando lo que estuviera diciendo. */
    fun speak(text: String) {
        if (!isReady || text.isBlank()) return
        try {
            engine?.speak(text, TextToSpeech.QUEUE_FLUSH, null, UTTERANCE_ID)
        } catch (e: RuntimeException) {
            isReady = false
        }
    }

    /** Calla de inmediato (al apagar la lectura, enviar otra pregunta o cerrar el chat). */
    fun stop() {
        try {
            engine?.stop()
        } catch (e: RuntimeException) {
            // Nada que hacer: ya estaba callado.
        }
    }

    /** Libera el motor; hay que llamarlo cuando la pantalla deja de usarse. */
    fun shutdown() {
        try {
            engine?.stop()
            engine?.shutdown()
        } catch (e: RuntimeException) {
            // Se está cerrando de todos modos.
        }
        engine = null
        isReady = false
    }

    private companion object {
        const val UTTERANCE_ID = "livi_reply"
        const val SPEECH_RATE = 1.0f
        const val PITCH = 1.0f
    }
}
