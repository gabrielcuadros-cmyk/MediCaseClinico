package com.example.medicaseclinico.data.reminder

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.medicaseclinico.domain.reminder.InsulinReminder
import com.example.medicaseclinico.domain.reminder.InsulinReminders
import com.example.medicaseclinico.domain.repository.ReminderRepository
import com.example.medicaseclinico.domain.repository.ReminderScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

private val Context.reminderDataStore: DataStore<Preferences>
        by preferencesDataStore(name = "medicase_reminders")

/**
 * Recordatorios guardados en DataStore, con su programación en el sistema.
 *
 * La lista se guarda como un solo texto ("480:1;1200:0") que interpreta [InsulinReminders],
 * y tras cada cambio se reprograman las alarmas con la lista nueva.
 */
class DataStoreReminderRepository(
    context: Context,
    private val scheduler: ReminderScheduler
) : ReminderRepository {

    private val dataStore = context.applicationContext.reminderDataStore

    override val reminders: Flow<List<InsulinReminder>> =
        dataStore.data
            .catch { error ->
                // Archivo ilegible: se parte de una lista vacía en lugar de fallar.
                if (error is IOException) emit(emptyPreferences()) else throw error
            }
            .map { stored -> InsulinReminders.decode(stored[KEY]) }
            .distinctUntilChanged()

    override suspend fun add(minuteOfDay: Int): Result<Unit> =
        update { InsulinReminders.add(it, minuteOfDay) }

    override suspend fun remove(minuteOfDay: Int): Result<Unit> =
        update { Result.success(InsulinReminders.remove(it, minuteOfDay)) }

    override suspend fun setEnabled(minuteOfDay: Int, enabled: Boolean): Result<Unit> =
        update { Result.success(InsulinReminders.setEnabled(it, minuteOfDay, enabled)) }

    override suspend fun rescheduleAll(): Result<Unit> = try {
        scheduler.schedule(previous = emptyList(), reminders = reminders.first())
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** Lee la lista, aplica el cambio, la guarda y reprograma las alarmas. */
    private suspend fun update(change: (List<InsulinReminder>) -> Result<List<InsulinReminder>>): Result<Unit> = try {
        val current = reminders.first()
        val changed = change(current)
        if (changed.isFailure) {
            Result.failure(changed.exceptionOrNull() ?: IllegalStateException())
        } else {
            val updated = changed.getOrThrow()
            dataStore.edit { stored -> stored[KEY] = InsulinReminders.encode(updated) }
            scheduler.schedule(previous = current, reminders = updated)
            Result.success(Unit)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    private companion object {
        val KEY = stringPreferencesKey("insulin_reminders")
    }
}
