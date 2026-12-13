package io.bivr.app.notification.reminders

import android.content.Context
import android.content.res.Configuration
import androidx.appcompat.app.AppCompatDelegate
import java.util.Locale

/**
 * Returns a [Context] whose resources resolve strings in the user's active
 * per-app interface language (or the current default locale when following the
 * system, falling back to English `res/values/`).
 *
 * `@ApplicationContext` and WorkManager worker contexts do not automatically
 * track `AppCompatDelegate.setApplicationLocales(...)` across all API levels,
 * so any non-Activity `getString(...)` call must go through [inAppLanguage].
 */
fun Context.inAppLanguage(): Context {
    val locales = AppCompatDelegate.getApplicationLocales()
    val targetLocale = if (!locales.isEmpty) locales[0] else Locale.getDefault()
    if (targetLocale == null) return this
    val config = Configuration(resources.configuration)
    config.setLocale(targetLocale)
    return createConfigurationContext(config)
}
