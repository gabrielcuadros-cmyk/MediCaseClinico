package com.example.medicaseclinico.ui.screens.assistant

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeakingPolicyTest {

    @Test
    fun `lee una respuesta nueva cuando todo esta listo`() {
        assertTrue(shouldSpeakReply(lastReplyId = 2L, lastSpokenId = 1L, speakEnabled = true, engineReady = true))
    }

    @Test
    fun `no repite una respuesta que ya se proceso`() {
        assertFalse(shouldSpeakReply(lastReplyId = 2L, lastSpokenId = 2L, speakEnabled = true, engineReady = true))
    }

    @Test
    fun `no lee si la persona apago la lectura`() {
        assertFalse(shouldSpeakReply(lastReplyId = 2L, lastSpokenId = 1L, speakEnabled = false, engineReady = true))
    }

    @Test
    fun `no lee si el telefono no tiene voz en español`() {
        assertFalse(shouldSpeakReply(lastReplyId = 2L, lastSpokenId = 1L, speakEnabled = true, engineReady = false))
    }

    @Test
    fun `sin respuestas no hay nada que leer`() {
        assertFalse(shouldSpeakReply(lastReplyId = null, lastSpokenId = null, speakEnabled = true, engineReady = true))
    }
}
