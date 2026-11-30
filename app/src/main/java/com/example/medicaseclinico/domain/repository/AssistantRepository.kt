package com.example.medicaseclinico.domain.repository

import com.example.medicaseclinico.domain.model.ChatMessage

/**
 * Contrato del asistente de IA (hoy Gemini por Firebase AI Logic).
 *
 * El dominio no conoce al proveedor: la pantalla y los tests hablan con esta
 * interfaz. Ningún método lanza excepciones; los fallos llegan en el `Result`
 * como [com.example.medicaseclinico.domain.model.AssistantException].
 */
interface AssistantRepository {
    /** false si la app se compiló sin Firebase: el chat muestra un aviso en vez de fallar. */
    val isAvailable: Boolean

    /**
     * Contesta [question] con la conversación previa y los datos reales del estuche.
     *
     * @param history mensajes anteriores de la conversación, del más viejo al más nuevo.
     * @param question lo que la persona acaba de escribir.
     * @param contextText datos actuales (estuche y, en bloques siguientes, agenda y
     *   clima) ya escritos en texto; cambian en cada pregunta, así que no se guardan
     *   en el historial.
     * @return el texto de la respuesta, o el fallo ya clasificado.
     */
    suspend fun reply(
        history: List<ChatMessage>,
        question: String,
        contextText: String
    ): Result<String>
}
