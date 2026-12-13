package io.bivr.app.achievements

import androidx.annotation.DrawableRes
import io.bivr.app.R

/**
 * Maps an achievement id to its PNG badge art, when one has been drawn.
 *
 * Kept here (app layer) rather than in the catalog so the pure-Kotlin
 * `:core:achievements` module stays free of Android resource ids. Achievements
 * without an entry fall back to the emoji tile in the grid and have no badge
 * modal.
 */
@DrawableRes
fun badgeResFor(achievementId: String): Int? = when (achievementId) {
    "words_10" -> R.drawable.badge_words_10
    "level_a1" -> R.drawable.badge_level_a1
    "level_a2" -> R.drawable.badge_level_a2
    "level_b1" -> R.drawable.badge_level_b1
    "level_b2" -> R.drawable.badge_level_b2
    "level_c1" -> R.drawable.badge_level_c1
    "level_c2" -> R.drawable.badge_level_c2
    "streak_7" -> R.drawable.badge_streak_7
    "streak_30" -> R.drawable.badge_streak_30
    "beta_tester" -> R.drawable.badge_beta_tester
    else -> null
}
