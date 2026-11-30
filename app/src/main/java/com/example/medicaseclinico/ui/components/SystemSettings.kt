package com.example.medicaseclinico.ui.components

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.provider.Settings
import androidx.core.net.toUri

/**
 * Abre los ajustes de ubicación del sistema para encender la ubicación del teléfono.
 *
 * Protegido: devuelve false si el teléfono no tiene esa pantalla de ajustes, para que
 * la app avise en lugar de cerrarse.
 */
fun openLocationSettings(context: Context): Boolean =
    startSettings(context, Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))

/**
 * Abre la ficha de la app en los ajustes del sistema, donde se puede conceder el
 * permiso de ubicación cuando el sistema ya no vuelve a preguntarlo.
 */
fun openAppSettings(context: Context): Boolean =
    startSettings(
        context,
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())
    )

/** La actividad que contiene a este contexto, o null si no hay (por ejemplo, un servicio). */
tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun startSettings(context: Context, intent: Intent): Boolean =
    try {
        // Desde un contexto que no es una actividad hace falta esta bandera.
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: ActivityNotFoundException) {
        false
    } catch (e: SecurityException) {
        false
    }
