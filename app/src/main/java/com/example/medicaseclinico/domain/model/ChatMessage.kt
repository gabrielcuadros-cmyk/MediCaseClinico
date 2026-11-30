package com.example.medicaseclinico.domain.model

/** Quién escribió un mensaje del chat con el asistente. */
enum class ChatRole {
    /** La persona que usa la app. */
    USER,

    /** El asistente de IA. */
    ASSISTANT
}

/**
 * Un mensaje de la conversación con el asistente.
 *
 * Vive en el dominio (sin tipos de Firebase) para que la pantalla y los tests no
 * dependan del proveedor de IA. El [id] lo asigna quien crea el mensaje y sirve
 * de clave estable en la lista de la pantalla.
 *
 * @param timestamp momento de creación (epoch ms).
 */
data class ChatMessage(
    val id: Long,
    val role: ChatRole,
    val text: String,
    val timestamp: Long
)
