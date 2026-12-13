package io.bivr.core.achievements.catalog

import io.bivr.core.achievements.R
import io.bivr.core.achievements.model.AppIcon

/**
 * Every selectable launcher icon. The [AppIcon.aliasName]s here are the
 * `<activity-alias>` component names the manifest will declare later (frontend
 * work) — this catalog is the backend's single source of truth for which icons
 * exist and which achievement gates each one.
 *
 * To add an icon: add an entry here, reference its [AppIcon.id] from an
 * achievement's `unlocksIconId` in [AchievementCatalog], then (frontend) add
 * the matching activity-alias + drawable.
 */
object AppIconCatalog {

    val default = AppIcon(
        id = "icon_default",
        aliasName = "IconDefault",
        displayNameRes = R.string.icon_default_name,
        isDefault = true,
    )

    val all: List<AppIcon> = listOf(
        default,
        AppIcon("icon_bronze", "IconBronze", R.string.icon_bronze_name),
        AppIcon("icon_silver", "IconSilver", R.string.icon_silver_name),
        AppIcon("icon_gold", "IconGold", R.string.icon_gold_name),
        AppIcon("icon_scholar", "IconScholar", R.string.icon_scholar_name),
        AppIcon("icon_streak", "IconStreak", R.string.icon_streak_name),
    )

    fun byId(id: String?): AppIcon? = all.firstOrNull { it.id == id }
}
