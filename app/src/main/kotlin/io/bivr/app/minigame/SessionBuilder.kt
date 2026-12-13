package io.bivr.app.minigame

import io.bivr.core.model.GameplayConfig
import io.bivr.core.data.repository.WordStat
import io.bivr.core.model.Card
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.round
import kotlin.random.Random

/**
 * Builds one game session — a "pack" of word-slots split ~70% new / ~30%
 * struggle-review (the split is measured against the REAL session size, not a
 * fixed goal).
 *
 *  - **New** ([SessionItem.New]) — full round (intro + guess every keyword) on
 *    cards the learner hasn't finished. Total new words are capped at the day's

 *    remaining budget ([maxNewWords]); the main topics fill it, while every
 *    EXTRA topic just sprinkles in [GameplayConfig.Session.AddedCardsPerTopic]
 *    stickers (a couple), not its whole word list. Selection prefers the
 *    learner's current CEFR level, spilling to adjacent levels when short.
 *  - **Struggle review** ([SessionItem.Review]) — single guess on a word the
 *    learner is shaky on, ranked by a [struggleScore] that blends past errors,
 *    deliberation time and recency. A word resurfaces even after it's
 *    "learned", and stops once its score decays below the threshold.
 *
 * Only topics the learner added (either main or extra) ever appear.
 *
 * Reviews are interleaved among the new cards so retention checks are spread
 * across the session.
 */
@Singleton
class SessionBuilder @Inject constructor() {

    sealed interface SessionItem {
        val card: Card

        /** Per-card difficulty (plain by default; the daily build hardens a
         *  proportion, the VM overrides for endless review). */
        val difficulty: Difficulty

        /** Full round on a brand-new card (intro → guess every keyword). */
        data class New(
            override val card: Card,
            override val difficulty: Difficulty = Difficulty.None,
        ) : SessionItem

        /** Single guess on [focusWord] of a card (struggle review). */
        data class Review(
            override val card: Card,
            val focusWord: String,
            override val difficulty: Difficulty = Difficulty.None,
        ) : SessionItem
    }

    data class Pack(
        val items: List<SessionItem>,
        /** Total word-slots (new + review) — drives the time estimate. */
        val wordCount: Int,
        /** New word-slots only (excludes review) — drives daily progress %. */
        val newWordCount: Int,
    )

    fun build(
        cards: List<Card>,
        stats: List<WordStat>,
        nowMs: Long,
        mainTopics: Set<String>,
        extraTopics: Set<String>,
        levelPlan: LevelPlan,
        maxNewWords: Int,
        sessionNumber: Int = 0,
        seenCardIds: Set<String> = emptySet(),
    ): Pack {
        val activeTopics = mainTopics + extraTopics
        val pool = cards.filter { it.topic in activeTopics }
        val learned = stats.filter { it.learned }.map { it.word }.toSet()
        fun unlearned(card: Card): Int =
            card.keywords.count { it.anchor.lowercase().trim() !in learned }

        // Cards that still have something new to teach, grouped per topic and
        // ordered by closeness to the current CEFR level (then random).
        val byTopic = pool
            .filter { it.keywords.isNotEmpty() && unlearned(it) > 0 }
            .groupBy { it.topic }
            .mapValues { (_, topicCards) ->
                // Shuffle first, then a STABLE sort by level cost — random order
                // is preserved within each cost bucket (no unstable comparator
                // that could trip TimSort). Cards seen in any language are penalized.
                topicCards.shuffled()
                    .sortedBy { 
                        val cost = levelCost(it, levelPlan)
                        if (it.id in seenCardIds) cost + 1000.0 else cost
                    }
                    .toMutableList()
            }

        // ── New words: the main topics fill the day's remaining goal; each
        // EXTRA topic then sprinkles a couple of cards ON TOP of that goal — so
        // adding an extra topic always grows the session (and the home minute estimate),
        // it doesn't just reshuffle within a fixed budget. ──
        val newItems = mutableListOf<SessionItem>()
        var newWords = 0

        // Main Topics — fill until the day's remaining new-word budget.
        // We round-robin across main topics so they get an even spread.
        val availableMainTopics = byTopic.keys.filter { it in mainTopics }.shuffled()
        var pulledAny = true
        while (newWords < maxNewWords && pulledAny) {
            pulledAny = false
            for (topic in availableMainTopics) {
                if (newWords >= maxNewWords) break
                val list = byTopic[topic]
                if (list != null && list.isNotEmpty()) {
                    val card = list.removeAt(0) // removeFirst() needs Android 15
                    newItems.add(SessionItem.New(card))
                    newWords += unlearned(card)
                    pulledAny = true
                }
            }
        }

        val mainNewWords = newWords

        // Extra topics — a couple of cards each, beyond the base budget.
        var extraNewWords = 0
        byTopic.filterKeys { it in extraTopics }.forEach { (_, topicCards) ->
            topicCards.take(GameplayConfig.Session.AddedCardsPerTopic).forEach { card ->
                newItems += SessionItem.New(card)
                val unl = unlearned(card)
                newWords += unl
                extraNewWords += unl
            }
        }

        // ── Struggle review: most-struggled words, ~30% of the session. ──
        // Words already being taught as "new" this session are excluded.
        val newWordSet = newItems
            .flatMap { it.card.keywords }
            .map { it.anchor.lowercase().trim() }
            .toSet()

        val baseNaturalReviews = round(
            mainNewWords * GameplayConfig.Session.ReviewShare /
                (1.0 - GameplayConfig.Session.ReviewShare),
        ).toInt()
        
        val baseReviews = if (mainNewWords + baseNaturalReviews < maxNewWords) {
            maxNewWords - mainNewWords
        } else {
            baseNaturalReviews
        }
        
        val extraNaturalReviews = round(
            extraNewWords * GameplayConfig.Session.ReviewShare /
                (1.0 - GameplayConfig.Session.ReviewShare),
        ).toInt()

        val reviewGoal = baseReviews + extraNaturalReviews

        val reviewItems = mutableListOf<SessionItem>()
        if (reviewGoal > 0) {
            val candidates = stats
                .asSequence()
                .filter { it.word !in newWordSet }
                .map { it to struggleScore(it, nowMs) }
                .filter { (_, score) -> score > GameplayConfig.Struggle.ResurfaceThreshold }
                .sortedByDescending { (_, score) -> score }
                .map { (stat, _) -> stat.word }
                .toList()

            for (word in candidates) {
                if (reviewItems.size >= reviewGoal) break
                val card = pool.firstOrNull { c ->
                    c.keywords.any { it.anchor.lowercase().trim() == word }
                } ?: continue
                reviewItems += SessionItem.Review(card, word)
            }
        }

        // Point-wise difficulty: every Nth session is a hard one — harden a
        // proportion of its new cards (intensity grows each hard session).
        val hardenedCount = DifficultyDirector.dailyHardenedCount(sessionNumber, newItems.size)
        val finalNewItems = if (hardenedCount <= 0) {
            newItems
        } else {
            val diff = DifficultyDirector.dailyDifficulty(sessionNumber)
            val step = max(1, newItems.size / hardenedCount)
            newItems.mapIndexed { i, item ->
                if ((i + 1) % step == 0 && item is SessionItem.New) item.copy(difficulty = diff) else item
            }
        }

        val items = interleave(finalNewItems, reviewItems)
        return Pack(
            items = items,
            wordCount = newWords + reviewItems.size,
            newWordCount = newWords,
        )
    }

    /**
     * Bonus "play this topic" mini-session: up to [maxCards] unlearned cards
     * from [topic], full rounds, no review, ignoring the daily new-word budget.
     * Level-preferred ordering like the daily build.
     */
    fun buildTopicSession(
        cards: List<Card>,
        stats: List<WordStat>,
        topic: String,
        levelPlan: LevelPlan,
        maxCards: Int,
        seenCardIds: Set<String> = emptySet(),
    ): Pack {
        val learned = stats.filter { it.learned }.map { it.word }.toSet()
        fun unlearned(card: Card): Int =
            card.keywords.count { it.anchor.lowercase().trim() !in learned }

        val topicCards = cards.filter { it.topic == topic && it.keywords.isNotEmpty() }
        // Prefer cards with new words; if the topic is fully learned, fall back
        // to replaying any of its cards so the tap always starts a session.
        val source = topicCards.filter { unlearned(it) > 0 }.ifEmpty { topicCards }
        val picks = source
            .shuffled()
            .sortedBy { 
                val cost = levelCost(it, levelPlan)
                if (it.id in seenCardIds) cost + 1000.0 else cost
            }
            .take(maxCards)
        val words = picks.sumOf { unlearned(it).coerceAtLeast(it.keywords.size) }
        return Pack(
            items = picks.map { SessionItem.New(it) },
            wordCount = words,
            newWordCount = words,
        )
    }

    /**
     * Endless review pool: every learned word as a single guess, shuffled. The
     * caller loops it ([round] = how many loops so far) for "repeat previous
     * words forever".
     *
     * Difficulty is **eased off near the end** (a plain warm-up head + a plain
     * tail) so each loop starts and finishes easy even on a small pool. Through
     * the middle each card is hardened with a CHANCE that ramps up across the
     * loop (and grows with [round]) — random per card, so it builds gradually
     * and the learner can't predict "every Nth word". Intensity also grows with
     * [round].
     */
    fun buildReviewSession(cards: List<Card>, stats: List<WordStat>, round: Int = 0): Pack {
        val learnedWords = stats.filter { it.learned }.map { it.word }.distinct().shuffled()
        val base = learnedWords.mapNotNull { word ->
            cards.firstOrNull { c ->
                c.keywords.any { it.anchor.lowercase().trim() == word }
            }?.let { SessionItem.Review(it, word) }
        }
        val n = base.size
        if (n == 0) return Pack(emptyList(), 0, 0)

        val cfg = GameplayConfig.Difficulty.Review
        val hardenFrom = cfg.WarmupCards
        val hardenUntil = n - max(2, (n * cfg.TailEaseFraction).toInt()) // plain tail
        val span = (hardenUntil - hardenFrom).coerceAtLeast(1)
        val intensity = DifficultyDirector.reviewIntensity(round)

        val items = base.toMutableList()
        for (i in hardenFrom until hardenUntil) {
            val progress = (i - hardenFrom).toFloat() / span // 0 → 1 across the middle
            val chance = (cfg.MinChance + (cfg.MaxChance - cfg.MinChance) * progress +
                round * cfg.RoundChanceBonus).coerceIn(0f, cfg.MaxEffectiveChance)
            if (Random.nextFloat() < chance) {
                items[i] = (items[i] as SessionItem.Review).copy(difficulty = intensity)
            }
        }
        return Pack(items = items, wordCount = items.size, newWordCount = 0)
    }

    /**
     * Lower = pick sooner. Cards whose level is in the plan's band cost
     * `1 - weight` (heavier weight → cheaper → picked first); off-band leveled
     * cards cost `1 + distance` to the nearest band level; unleveled cards rank
     * last whenever a level preference exists, but tie with everything when the
     * catalogue carries no levels at all.
     *
     * With a single-level plan (`{primary: 1.0}`) this reduces exactly to the
     * old "prefer current level, then nearest" ordering.
     */
    private fun levelCost(card: Card, plan: LevelPlan): Double {
        val cardLevel = card.level
            ?: return if (plan.weights.isEmpty()) 0.0 else Double.MAX_VALUE
        plan.weights[cardLevel]?.let { weight -> return 1.0 - weight }
        val nearest = plan.weights.keys.minOfOrNull { abs(it.ordinal - cardLevel.ordinal) }
            ?: return 0.0
        return 1.0 + nearest
    }

    /**
     * How badly a word needs resurfacing, 0..~1:
     *  - error rate (wrong / total guesses),
     *  - slowness (avgSolveMs vs the "slow" threshold),
     *  - recency (recent struggles weigh more; decays with a half-life).
     */
    private fun struggleScore(stat: WordStat, nowMs: Long): Double {
        val total = stat.correctCount + stat.wrongCount
        val errorRate = if (total == 0) 0.0 else stat.wrongCount.toDouble() / total
        val slowness = (stat.avgSolveMs.toDouble() / GameplayConfig.Struggle.SlowThresholdMs)
            .coerceIn(0.0, 1.0)
        val days = ((nowMs - stat.lastSeenAt).coerceAtLeast(0L)) / 86_400_000.0
        val recency = 0.5.pow(days / GameplayConfig.Struggle.RecencyHalfLifeDays)

        return GameplayConfig.Struggle.ErrorWeight * errorRate +
            GameplayConfig.Struggle.SlownessWeight * slowness +
            GameplayConfig.Struggle.RecencyWeight * recency
    }

    /** Spread [review] items roughly evenly through the [new] ones. */
    private fun interleave(
        new: List<SessionItem>,
        review: List<SessionItem>,
    ): List<SessionItem> {
        if (review.isEmpty()) return new
        if (new.isEmpty()) return review
        val step = max(1, new.size / (review.size + 1))
        val result = mutableListOf<SessionItem>()
        var r = 0
        new.forEachIndexed { i, item ->
            result += item
            if (r < review.size && (i + 1) % step == 0) {
                result += review[r]; r++
            }
        }
        while (r < review.size) { result += review[r]; r++ }
        return result
    }
}
