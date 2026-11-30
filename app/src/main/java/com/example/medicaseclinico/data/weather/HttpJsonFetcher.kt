package com.example.medicaseclinico.data.weather

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Descarga un texto JSON por HTTPS con `HttpURLConnection`.
 *
 * Es lo mínimo que necesita el clima: una petición GET corta. No se agrega una librería
 * de red (OkHttp, Ktor) para esto. Lanza [IOException] ante cualquier fallo de red o
 * respuesta que no sea 2xx; los repositorios lo traducen a un error de dominio.
 *
 * @param timeoutMs tiempo máximo para conectar y para leer: sin él, un servidor que no
 *   responde dejaría la pregunta del asistente colgada.
 */
internal class HttpJsonFetcher(
    private val timeoutMs: Int = DEFAULT_TIMEOUT_MS,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    suspend fun get(url: String): String = withContext(dispatcher) {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = timeoutMs
            connection.readTimeout = timeoutMs
            connection.requestMethod = "GET"
            connection.setRequestProperty("Accept", "application/json")
            val code = connection.responseCode
            if (code !in HTTP_OK_RANGE) throw IOException("HTTP $code")
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val DEFAULT_TIMEOUT_MS = 8_000
        val HTTP_OK_RANGE = 200..299
    }
}
