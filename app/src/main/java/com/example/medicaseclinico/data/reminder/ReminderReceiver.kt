package com.example.medicaseclinico.data.reminder

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.medicaseclinico.MainActivity
import com.example.medicaseclinico.MediCaseApplication
import com.example.medicaseclinico.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Recibe dos cosas: la alarma de un recordatorio (muestra la notificación y programa la de
 * mañana) y el arranque del teléfono (las alarmas se pierden al apagarlo, así que se reprograman).
 *
 * Todo va protegido: un fallo aquí nunca debe tumbar la app ni dejar la alarma sin reprogramar.
 */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val container = (context.applicationContext as? MediCaseApplication)?.container ?: return
        when (intent.action) {
            ACTION_REMINDER -> {
                val minute = intent.getIntExtra(EXTRA_MINUTE_OF_DAY, -1)
                if (minute < 0) return
                showNotification(context)
                // La de mañana se programa ya: así sigue sonando cada día sin abrir la app.
                container.reminderScheduler.scheduleNext(minute)
            }

            Intent.ACTION_BOOT_COMPLETED -> {
                val pending = goAsync()
                scope.launch {
                    try {
                        container.reminderRepository.rescheduleAll()
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
    }

    private fun showNotification(context: Context) {
        val manager = NotificationManagerCompat.from(context)
        // Sin permiso de notificaciones (Android 13+) no se puede avisar; la alarma de mañana sí se programa.
        val allowed = android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!allowed || !manager.areNotificationsEnabled()) return

        try {
            manager.createNotificationChannel(
                NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_HIGH)
                    .setName(context.getString(R.string.reminder_channel_name))
                    .setDescription(context.getString(R.string.reminder_channel_description))
                    .build()
            )
            val open = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_medicase)
                .setContentTitle(context.getString(R.string.reminder_notification_title))
                .setContentText(context.getString(R.string.reminder_notification_text))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setAutoCancel(true)
                .setContentIntent(open)
                .build()
            manager.notify(NOTIFICATION_ID, notification)
        } catch (e: SecurityException) {
            // El permiso se retiró entre la comprobación y el aviso: no pasa nada.
        }
    }

    companion object {
        const val ACTION_REMINDER = "com.example.medicaseclinico.action.INSULIN_REMINDER"
        const val EXTRA_MINUTE_OF_DAY = "minute_of_day"
        private const val CHANNEL_ID = "medicase_insulin_reminders"
        private const val NOTIFICATION_ID = 7_001
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}
