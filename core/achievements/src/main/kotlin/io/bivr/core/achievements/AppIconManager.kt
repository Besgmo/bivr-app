package io.bivr.core.achievements

import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import dagger.hilt.android.qualifiers.ApplicationContext
import io.bivr.core.achievements.catalog.AppIconCatalog
import io.bivr.core.achievements.model.AppIcon
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Backend for the "change the app's launcher icon" feature.
 *
 * Stores which icon the learner picked and knows how to flip the launcher
 * `<activity-alias>` components of the app manifest via [PackageManager].
 *
 * NOTE: enabling/disabling launcher aliases typically restarts the app — the
 * frontend should warn the user before calling [setActive].
 */
@Singleton
class AppIconManager @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Currently selected icon (defaults to the always-available default). */
    fun current(): AppIcon =
        AppIconCatalog.byId(prefs.getString(KEY_SELECTED, null)) ?: AppIconCatalog.default

    /**
     * Persist [icon] as selected and try to flip the launcher components.
     * Returns true if persisted; the system flip is best-effort (see class doc).
     */
    fun setActive(icon: AppIcon) {
        prefs.edit().putString(KEY_SELECTED, icon.id).apply()
        applyToSystem(icon)
    }

    private fun applyToSystem(selected: AppIcon) {
        val pm = context.packageManager
        fun component(icon: AppIcon) =
            // The aliases are classes of the app module; the package id may carry a
            // build suffix, their names never do.
            ComponentName(context.packageName, "$AliasPackage.${icon.aliasName}")
        fun setState(icon: AppIcon, state: Int) {
            // A catalogue entry without a manifest alias must not crash.
            runCatching {
                pm.setComponentEnabledSetting(component(icon), state, PackageManager.DONT_KILL_APP)
            }
        }

        // Enable the chosen alias FIRST, then disable the rest. Doing it in the
        // other order leaves a brief window with zero enabled launcher entries —
        // some launchers (and IDE relaunch) then report the just-disabled
        // component as "Activity class ... does not exist" and the icon vanishes.
        setState(selected, PackageManager.COMPONENT_ENABLED_STATE_ENABLED)
        AppIconCatalog.all.forEach { icon ->
            if (icon.id != selected.id) {
                setState(icon, PackageManager.COMPONENT_ENABLED_STATE_DISABLED)
            }
        }
    }

    private companion object {
        const val PREFS_NAME = "bivr_app_icon"
        const val KEY_SELECTED = "selected"
        const val AliasPackage = "io.bivr.app"
    }
}
