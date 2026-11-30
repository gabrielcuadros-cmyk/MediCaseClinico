package com.example.medicaseclinico.domain.model

/**
 * Por qué el asistente no pudo contestar, para que la pantalla muestre un
 * mensaje útil y no un texto técnico del proveedor de IA.
 */
enum class AssistantError {
    /** La app se compiló sin Firebase (`google-services.json`): no hay IA. */
    NOT_CONFIGURED,

    /** Sin internet o la respuesta tardó demasiado. */
    NETWORK,

    /** Se agotó la cuota gratuita del modelo; conviene reintentar más tarde. */
    QUOTA,

    /** Firebase AI Logic no está activado en el proyecto o el servicio falló. */
    SERVICE,

    /** El modelo no contestó esta pregunta (contenido bloqueado o respuesta vacía). */
    NO_ANSWER,

    UNKNOWN
}

/** Fallo del asistente: va dentro del `Result` que devuelve el repositorio. */
class AssistantException(val error: AssistantError, cause: Throwable? = null) :
    Exception(error.name, cause)
