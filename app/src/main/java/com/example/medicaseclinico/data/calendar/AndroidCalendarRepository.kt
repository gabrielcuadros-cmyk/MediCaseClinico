package com.example.medicaseclinico.data.calendar

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.example.medicaseclinico.domain.model.CalendarError
import com.example.medicaseclinico.domain.model.CalendarEvent
import com.example.medicaseclinico.domain.model.CalendarException
import com.example.medicaseclinico.domain.repository.CalendarRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.ZoneId

/**
 * Calendario del teléfono con el proveedor de contenido de Android (`CalendarContract`).
 *
 * Lee los calendarios que la persona ya tiene en el teléfono, también el de Google si su
 * cuenta está agregada, sin inicio de sesión ni claves propias. Solo pide lectura, solo
 * lee título, hora y lugar, y solo cuando se le pregunta algo al asistente.
 *
 * Se consulta la tabla de *instancias* y no la de eventos para que las repeticiones de
 * eventos periódicos ("todos los lunes") aparezcan en su fecha.
 */
class AndroidCalendarRepository(
    context: Context,
    private val zone: () -> ZoneId = { ZoneId.systemDefault() },
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO
) : CalendarRepository {

    private val appContext = context.applicationContext

    override fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED

    override suspend fun eventsBetween(from: Long, to: Long): Result<List<CalendarEvent>> {
        if (!hasPermission()) {
            return Result.failure(CalendarException(CalendarError.PERMISSION_MISSING))
        }
        return withContext(dispatcher) {
            try {
                Result.success(query(from, to))
            } catch (e: CancellationException) {
                throw e
            } catch (e: SecurityException) {
                // El permiso se quitó entre la comprobación y la consulta.
                Result.failure(CalendarException(CalendarError.PERMISSION_MISSING, e))
            } catch (e: Exception) {
                Result.failure(CalendarException(CalendarError.UNAVAILABLE, e))
            }
        }
    }

    private fun query(from: Long, to: Long): List<CalendarEvent> {
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon()
            .also { ContentUris.appendId(it, from) }
            .also { ContentUris.appendId(it, to) }
            .build()
        val currentZone = zone()
        val events = mutableListOf<CalendarEvent>()
        // Un proveedor ausente devuelve null: se trata como "sin calendario", no como fallo.
        appContext.contentResolver.query(uri, PROJECTION, null, null, SORT_ORDER)?.use { cursor ->
            while (cursor.moveToNext() && events.size < MAX_ROWS) {
                events += CalendarEventMapper.map(
                    id = cursor.getLong(COLUMN_EVENT_ID),
                    title = cursor.getString(COLUMN_TITLE),
                    begin = cursor.getLong(COLUMN_BEGIN),
                    end = cursor.getLong(COLUMN_END),
                    isAllDay = cursor.getInt(COLUMN_ALL_DAY) != 0,
                    location = cursor.getString(COLUMN_LOCATION),
                    zone = currentZone
                )
            }
        }
        return events
    }

    private companion object {
        val PROJECTION = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.EVENT_LOCATION
        )
        const val COLUMN_EVENT_ID = 0
        const val COLUMN_TITLE = 1
        const val COLUMN_BEGIN = 2
        const val COLUMN_END = 3
        const val COLUMN_ALL_DAY = 4
        const val COLUMN_LOCATION = 5

        const val SORT_ORDER = "${CalendarContract.Instances.BEGIN} ASC"

        /** Tope de filas leídas: la agenda que se usa es corta, un calendario enorme no debe frenar la pregunta. */
        const val MAX_ROWS = 100
    }
}
