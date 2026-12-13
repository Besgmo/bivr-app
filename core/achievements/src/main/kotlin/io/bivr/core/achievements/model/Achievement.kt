package io.bivr.core.achievements.model

import androidx.annotation.StringRes

/**
 * A single achievement definition. Pure data — declared in
 * [io.bivr.core.achievements.catalog.AchievementCatalog], evaluated by the
 * orchestrator, never mutated.
 *
 * [titleRes]/[descriptionRes] are string resources (localized) resolved at the
 * UI edge with `stringResource(...)` (or `context.getString(...)` off the main
 * thread) — the backend only carries the ids.
 *
 * [unlocksIconId] points at an [AppIcon] in the icon catalog when reaching this
 * achievement should make a new launcher icon available; null means it simply
 * lights up on the achievements page.
 */
data class Achievement(
    val id: String,
    @StringRes val titleRes: Int,
    @StringRes val descriptionRes: Int,
    val category: AchievementCategory,
    val tier: AchievementTier,
    val trigger: AchievementTrigger,
    val display: AchievementDisplay = AchievementDisplay(),
    val unlocksIconId: String? = null,
)
