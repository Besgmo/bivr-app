package io.bivr.core.achievements.model

/** Broad grouping for the achievements page (tabs / sections). */
enum class AchievementCategory {
    VOCABULARY,
    LEVEL,
    TOPIC,
    STREAK,

    /** One-off / community achievements (e.g. a beta-tester thank-you). */
    SPECIAL,
}
