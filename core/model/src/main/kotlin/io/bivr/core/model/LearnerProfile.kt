package io.bivr.core.model

/**
 * Persistent learner preferences that steer the word mini-game.
 *
 * Trimmed to the word-learning concept: the old grammar / sentence-sprint
 * fields (form, tense, difficulty, day counters) were removed when those
 * surfaces were cut. Sprint / commitment fields land here in Phase 2 of the
 * new mechanic.
 */
data class LearnerProfile(
    /** CEFR level the orchestrator serves cards for ("A1".."C2"). */
    val cefrLevel: String = "A1",
    /** Active vocabulary topic — biases card ordering toward this theme. */
    val currentTopicSlug: String = "daily_routine",
    /**
     * Topics opened to study, most-recent first (deduped). Lets the home
     * screen feature the latest topic that isn't fully learned yet — if the
     * last-opened one hits 100%, it falls back to the previous one.
     */
    val recentTopicSlugs: List<String> = emptyList(),
) {
    companion object {
        val Default: LearnerProfile = LearnerProfile(
            cefrLevel = "A1",
            currentTopicSlug = "daily_routine",
            recentTopicSlugs = emptyList(),
        )
    }
}
