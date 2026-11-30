package com.example.medicaseclinico.data.preferences

import android.content.Context
import android.content.res.Configuration
import com.example.medicaseclinico.domain.model.AppLanguage
import java.util.Locale

/**
 * Guarda el idioma elegido y lo aplica a un [Context].
 *
 * Usa `SharedPreferences` (lectura inmediata) y no DataStore porque el idioma hay que conocerlo en
 * `attachBaseContext`, antes de que exista cualquier corrutina ni pantalla. Es un dato mínimo de
 * configuración: no hay lógica de negocio aquí.
 */
object LanguageStore {

    private const val FILE = "medicase_language"
    private const val KEY = "language_tag"

    /** El idioma elegido (o [AppLanguage.SYSTEM] si nunca se eligió o no se puede leer). */
    fun get(context: Context): AppLanguage = try {
        AppLanguage.fromTag(
            context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, null)
        )
    } catch (_: RuntimeException) {
        AppLanguage.SYSTEM
    }

    /** Guarda el idioma; si falla, la app sigue en el anterior. */
    fun set(context: Context, language: AppLanguage): Boolean = try {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit().putString(KEY, language.tag).commit()
    } catch (_: RuntimeException) {
        false
    }

    /** Etiqueta del idioma que realmente se usa (ver [AppLanguage.effectiveTag]). */
    fun effectiveTag(context: Context): String =
        AppLanguage.effectiveTag(get(context), Locale.getDefault().language)

    /** [base] con el idioma elegido; sin elección devuelve [base] tal cual (sigue al teléfono). */
    fun wrap(base: Context): Context {
        val tag = get(base).tag ?: return base
        val locale = Locale.forLanguageTag(tag)
        Locale.setDefault(locale)
        val configuration = Configuration(base.resources.configuration)
        configuration.setLocale(locale)
        return base.createConfigurationContext(configuration)
    }
}
