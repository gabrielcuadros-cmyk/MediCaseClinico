package com.example.medicaseclinico.testing

import com.example.medicaseclinico.domain.model.CalendarEvent
import com.example.medicaseclinico.domain.repository.CalendarRepository

/** Calendario controlado por el test: recuerda el rango que se le pidió. */
class FakeCalendarRepository(
    var permission: Boolean = true,
    var result: Result<List<CalendarEvent>> = Result.success(emptyList())
) : CalendarRepository {

    var lastRange: Pair<Long, Long>? = null
        private set

    override fun hasPermission(): Boolean = permission

    override suspend fun eventsBetween(from: Long, to: Long): Result<List<CalendarEvent>> {
        lastRange = from to to
        return result
    }
}
