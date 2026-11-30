package com.example.medicaseclinico.ui.screens.assistant

/**
 * Decide si hay que leer en voz alta una respuesta de LIVI.
 *
 * Solo se lee una respuesta **nueva**: lo que ya estaba en la conversación al abrir el chat no se
 * repite, y nada se lee si la persona apagó la lectura o el teléfono no tiene voz en español.
 * Es una función pura para probarla en la JVM; el Composable solo le pasa los datos.
 *
 * @param lastReplyId id de la última respuesta de LIVI, o null si no hay ninguna.
 * @param lastSpokenId id de la última respuesta que ya se procesó.
 * @param speakEnabled la persona encendió la lectura en voz alta.
 * @param engineReady el motor de voz está listo y habla español.
 */
fun shouldSpeakReply(
    lastReplyId: Long?,
    lastSpokenId: Long?,
    speakEnabled: Boolean,
    engineReady: Boolean
): Boolean = lastReplyId != null && lastReplyId != lastSpokenId && speakEnabled && engineReady
