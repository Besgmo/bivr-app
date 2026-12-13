package io.bivr.core.achievements.catalog

import io.bivr.core.achievements.R
import io.bivr.core.achievements.model.Achievement
import io.bivr.core.achievements.model.AchievementCategory
import io.bivr.core.achievements.model.AchievementDisplay
import io.bivr.core.achievements.model.AchievementTier
import io.bivr.core.achievements.model.AchievementTrigger
import io.bivr.core.achievements.model.OverlayStyle
import io.bivr.core.model.CefrLevel

/**
 * THE settings file for achievements. Everything that exists, its trigger, how
 * it celebrates ([AchievementDisplay]) and which launcher icon it unlocks is
 * declared here — add/edit entries without touching the orchestrator.
 *
 * Conventions:
 *  - `id` is a stable string key (persisted in Room); never reuse/rename it.
 *  - `titleRes`/`descriptionRes` are localized string resources (see
 *    `res/values/strings.xml`); resolve them at the UI edge.
 *  - Vocabulary milestones are the backbone and unlock most launcher icons.
 *  - `unlocksIconId` must match an [AppIconCatalog] entry.
 */
object AchievementCatalog {

    val all: List<Achievement> = listOf(

        // ── Vocabulary milestones (unlock icons) ─────────────────────────────
        Achievement(
            id = "words_10",
            titleRes = R.string.ach_words_10_title,
            descriptionRes = R.string.ach_words_10_desc,
            category = AchievementCategory.VOCABULARY,
            tier = AchievementTier.BRONZE,
            trigger = AchievementTrigger.WordsLearned(10),
            display = AchievementDisplay(overlayStyle = OverlayStyle.ICON_UNLOCK, emoji = "🌱"),
            unlocksIconId = "icon_bronze",
        ),
        Achievement(
            id = "words_50",
            titleRes = R.string.ach_words_50_title,
            descriptionRes = R.string.ach_words_50_desc,
            category = AchievementCategory.VOCABULARY,
            tier = AchievementTier.SILVER,
            trigger = AchievementTrigger.WordsLearned(50),
            display = AchievementDisplay(overlayStyle = OverlayStyle.ICON_UNLOCK, emoji = "📚"),
            unlocksIconId = "icon_silver",
        ),
        Achievement(
            id = "words_150",
            titleRes = R.string.ach_words_150_title,
            descriptionRes = R.string.ach_words_150_desc,
            category = AchievementCategory.VOCABULARY,
            tier = AchievementTier.GOLD,
            trigger = AchievementTrigger.WordsLearned(150),
            display = AchievementDisplay(overlayStyle = OverlayStyle.ICON_UNLOCK, emoji = "🏆"),
            unlocksIconId = "icon_gold",
        ),
        Achievement(
            id = "words_500",
            titleRes = R.string.ach_words_500_title,
            descriptionRes = R.string.ach_words_500_desc,
            category = AchievementCategory.VOCABULARY,
            tier = AchievementTier.PLATINUM,
            trigger = AchievementTrigger.WordsLearned(500),
            display = AchievementDisplay(overlayStyle = OverlayStyle.EPIC, emoji = "💎"),
            unlocksIconId = "icon_scholar",
        ),
        Achievement(
            id = "words_1000",
            titleRes = R.string.ach_words_1000_title,
            descriptionRes = R.string.ach_words_1000_desc,
            category = AchievementCategory.VOCABULARY,
            tier = AchievementTier.PLATINUM,
            trigger = AchievementTrigger.WordsLearned(1000),
            display = AchievementDisplay(overlayStyle = OverlayStyle.ICON_UNLOCK, emoji = "🔥"),
            // Inherits the icon freed up from streak_7 (the "fiery beaver").
            unlocksIconId = "icon_streak",
        ),

        // ── CEFR level reached ───────────────────────────────────────────────
        Achievement(
            id = "level_a1",
            titleRes = R.string.ach_level_a1_title,
            descriptionRes = R.string.ach_level_a1_desc,
            category = AchievementCategory.LEVEL,
            tier = AchievementTier.BRONZE,
            trigger = AchievementTrigger.LevelReached(CefrLevel.A1),
            display = AchievementDisplay(emoji = "🅰️"),
        ),
        Achievement(
            id = "level_a2",
            titleRes = R.string.ach_level_a2_title,
            descriptionRes = R.string.ach_level_a2_desc,
            category = AchievementCategory.LEVEL,
            tier = AchievementTier.BRONZE,
            trigger = AchievementTrigger.LevelReached(CefrLevel.A2),
            display = AchievementDisplay(emoji = "🅰️"),
        ),
        Achievement(
            id = "level_b1",
            titleRes = R.string.ach_level_b1_title,
            descriptionRes = R.string.ach_level_b1_desc,
            category = AchievementCategory.LEVEL,
            tier = AchievementTier.SILVER,
            trigger = AchievementTrigger.LevelReached(CefrLevel.B1),
            display = AchievementDisplay(emoji = "🅱️"),
        ),
        Achievement(
            id = "level_b2",
            titleRes = R.string.ach_level_b2_title,
            descriptionRes = R.string.ach_level_b2_desc,
            category = AchievementCategory.LEVEL,
            tier = AchievementTier.SILVER,
            trigger = AchievementTrigger.LevelReached(CefrLevel.B2),
            display = AchievementDisplay(emoji = "🅱️"),
        ),
        Achievement(
            id = "level_c1",
            titleRes = R.string.ach_level_c1_title,
            descriptionRes = R.string.ach_level_c1_desc,
            category = AchievementCategory.LEVEL,
            tier = AchievementTier.GOLD,
            trigger = AchievementTrigger.LevelReached(CefrLevel.C1),
            display = AchievementDisplay(overlayStyle = OverlayStyle.EPIC, emoji = "🎓"),
        ),
        Achievement(
            id = "level_c2",
            titleRes = R.string.ach_level_c2_title,
            descriptionRes = R.string.ach_level_c2_desc,
            category = AchievementCategory.LEVEL,
            tier = AchievementTier.PLATINUM,
            trigger = AchievementTrigger.LevelReached(CefrLevel.C2),
            display = AchievementDisplay(overlayStyle = OverlayStyle.EPIC, emoji = "👑"),
        ),

        // ── Topic completion ─────────────────────────────────────────────────
        Achievement(
            id = "topic_animals",
            titleRes = R.string.ach_topic_animals_title,
            descriptionRes = R.string.ach_topic_animals_desc,
            category = AchievementCategory.TOPIC,
            tier = AchievementTier.SILVER,
            trigger = AchievementTrigger.TopicCompleted("animals"),
            display = AchievementDisplay(emoji = "🦫"),
        ),

        // ── Day streaks ──────────────────────────────────────────────────────
        Achievement(
            id = "streak_3",
            titleRes = R.string.ach_streak_3_title,
            descriptionRes = R.string.ach_streak_3_desc,
            category = AchievementCategory.STREAK,
            tier = AchievementTier.BRONZE,
            trigger = AchievementTrigger.DayStreak(3),
            display = AchievementDisplay(emoji = "🔥"),
        ),
        Achievement(
            id = "streak_7",
            titleRes = R.string.ach_streak_7_title,
            descriptionRes = R.string.ach_streak_7_desc,
            category = AchievementCategory.STREAK,
            tier = AchievementTier.BRONZE,
            trigger = AchievementTrigger.DayStreak(7),
            // No longer unlocks an icon — that slot moved to words_1000.
            display = AchievementDisplay(emoji = "🔥"),
        ),
        Achievement(
            id = "streak_30",
            titleRes = R.string.ach_streak_30_title,
            descriptionRes = R.string.ach_streak_30_desc,
            category = AchievementCategory.STREAK,
            tier = AchievementTier.SILVER,
            trigger = AchievementTrigger.DayStreak(30),
            display = AchievementDisplay(overlayStyle = OverlayStyle.EPIC, emoji = "🔥"),
        ),

        // ── Community ────────────────────────────────────────────────────────
        Achievement(
            id = "beta_tester",
            titleRes = R.string.ach_beta_title,
            descriptionRes = R.string.ach_beta_desc,
            category = AchievementCategory.SPECIAL,
            tier = AchievementTier.GOLD,
            // A "thank you" for early users — fires once they've actually used the
            // app a little (distinct from the level-based A1 milestone).
            trigger = AchievementTrigger.WordsLearned(20),
            display = AchievementDisplay(emoji = "🧪"),
        ),
    )

    fun byId(id: String): Achievement? = all.firstOrNull { it.id == id }
}
