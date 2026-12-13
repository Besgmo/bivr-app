package io.bivr.core.achievements.model

import androidx.annotation.StringRes

/**
 * A selectable launcher icon. Most achievements unlock one of these (see
 * [Achievement.unlocksIconId]); the learner can then switch the app's icon to
 * any they've unlocked.
 *
 * [aliasName] is the `<activity-alias>` component name (relative to the app
 * package) that the manifest will define later — [io.bivr.core.achievements.AppIconManager]
 * toggles it via PackageManager. Kept here so the catalog is the single source
 * of truth for "which icons exist".
 */
data class AppIcon(
    val id: String,
    val aliasName: String,
    @StringRes val displayNameRes: Int,
    /** True for the always-available default launcher icon. */
    val isDefault: Boolean = false,
)
