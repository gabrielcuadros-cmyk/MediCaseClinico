package com.example.medicaseclinico.data.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.AlarmManagerCompat
import com.example.medicaseclinico.domain.reminder.InsulinReminder
import com.example.medicaseclinico.domain.reminder.InsulinReminders
import com.example.medicaseclinico.domain.repository.ReminderScheduler
import java.time.ZoneId

/**
 * Programa los recordatorios con `AlarmManager`.
 *
 * Se usan alarmas no exactas que despiertan el teléfono (`setAndAllowWhileIdle`): no hace falta el
 * permiso de alarmas exactas y, para recordar una dosis, un retraso de pocos minutos es aceptable.
 * Cada hora tiene su propia alarma, identificada por su minuto del día.
 */
class AlarmReminderScheduler(
    context: Context,
    private val clock: () -> Long = System::currentTimeMillis,
    private val zone: () -> ZoneId = ZoneId::systemDefault
) : ReminderScheduler {

    private val appContext = context.applicationContext
    private val alarmManager: AlarmManager? = appContext.getSystemService(AlarmManager::class.java)

    override fun schedule(previous: List<InsulinReminder>, reminders: List<InsulinReminder>) {
        // Se cancelan las que ya no están o se apagaron y se programan las encendidas.
        val active = reminders.filter { it.enabled }.map { it.minuteOfDay }.toSet()
        previous.map { it.minuteOfDay }.filterNot { it in active }.forEach(::cancel)
        active.forEach(::scheduleNext)
    }

    override fun scheduleNext(minuteOfDay: Int) {
        val manager = alarmManager ?: return
        val triggerAt = InsulinReminders.nextTriggerAt(minuteOfDay, clock(), zone())
        try {
            AlarmManagerCompat.setAndAllowWhileIdle(manager, AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent(minuteOfDay))
        } catch (e: SecurityException) {
            // El sistema puede negar alarmas (modo de ahorro extremo): el recordatorio no suena, la app sigue.
        }
    }

    private fun cancel(minuteOfDay: Int) {
        try {
            alarmManager?.cancel(pendingIntent(minuteOfDay))
        } catch (e: SecurityException) {
            // Nada que cancelar si el sistema no deja tocar alarmas.
        }
    }

    private fun pendingIntent(minuteOfDay: Int): PendingIntent {
        val intent = Intent(appContext, ReminderReceiver::class.java)
            .setAction(ReminderReceiver.ACTION_REMINDER)
            .putExtra(ReminderReceiver.EXTRA_MINUTE_OF_DAY, minuteOfDay)
        return PendingIntent.getBroadcast(
            appContext,
            minuteOfDay,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
