package io.bivr.core.model

/**
 * Single source of truth for every gameplay / business tuning number in the
 * app. These used to live scattered across `companion object`s in
 * [SessionBuilder][io.bivr.app.minigame.SessionBuilder],
 * [MiniGameViewModel][io.bivr.app.minigame.MiniGameViewModel],
 * [HardcodedLessonOrchestrator][io.bivr.app.orchestration.HardcodedLessonOrchestrator],
 * [LearnerSnapshotProvider][io.bivr.app.orchestration.LearnerSnapshotProvider],
 * [HomeViewModel][io.bivr.app.home.HomeViewModel] and
 * [CardRepository][io.bivr.core.data.repository.CardRepository] — collecting them here
 * makes balance changes a one-file edit and keeps the rules discoverable.
 *
 * Grouped by concern. Pure compile-time constants (a plain `object`, no DI) —
 * if/when remote balancing lands this becomes the natural seam to make
 * injectable without touching call sites' intent.
 *
 * NOTE: purely visual timings (fade/spring/animation durations, sticker sizes)
 * deliberately stay next to the views that own them — this file is gameplay,
 * not motion design.
 */
object GameplayConfig {

    /** Session pack assembly — see [io.bivr.app.minigame.SessionBuilder].
     *
     *  [BaseCardsPerDay] and [AddedWordsCapPerTopic] are hardcoded for the test
     *  build; they become user-chosen settings later. */
    object Session {
        /** New words a single DAY introduces — the day's fixed goal. The base
         *  topic fills this; added topics sprinkle within it. Once the learner
         *  has learned this many new words today the session has no more new
         *  material (only review / "come back tomorrow"), and the home progress
         *  bar hits 100%. Hardcoded for the test build; later a user setting. */
        const val DailyNewWordGoal = 8

        /** Stickers (cards) each ADDED (non-base) topic sprinkles into the day,
         *  ON TOP of the base [DailyNewWordGoal] — so adding a topic grows the
         *  session (and the home minute estimate), not just reshuffles it. */
        const val AddedCardsPerTopic = 2

        /** Cards in a "play this topic" bonus mini-session (tapped from the
         *  session-complete screen) — a short ~1-2 min burst, outside the daily
         *  goal. */
        const val TopicSessionCards = 3

        /** Share of the session reserved for struggle review (0..1), measured
         *  against the REAL session size (not a fixed goal). */
        const val ReviewShare = 0.30
    }

    /** CEFR A1→C2 progression — global level, auto-promote by count + accuracy. */
    object Cefr {
        /** Completed cards at a level before promotion is eligible. */
        const val PromoteCardThreshold = 5

        /** Per-level recent guess accuracy required to promote (0..1). */
        const val PromoteAccuracyThreshold = 0.80

        /** Minimum recent guesses at the level before accuracy gets a vote. */
        const val MinAttemptsForPromote = 8

        /** How many recent guesses feed the per-level accuracy window. */
        const val RecentAccuracyWindow = 20

        // ── Adaptive "level band + momentum" (parked behind a flag) ──────────
        // The accuracy+count gate still decides the PRIMARY level; momentum
        // (how many lower levels were cleared FAST) only widens the upward MIX.
        // Speed never bypasses the accuracy gate (a quick lucky run shouldn't
        // rocket the learner up). Off until topics carry enough words/levels.

        /** Master switch for the adaptive band. False = plain single-level gate. */
        const val AdaptiveProgression = false

        /** avgSolveMs at/below which a cleared level counts as "cleared fast"
         *  and feeds momentum. */
        const val FastSolveMs = 2500L

        /** Max extra higher levels the band can mix in at peak momentum. */
        const val MaxBandExtraLevels = 2

        /** Per-step weight decay across the band (primary → higher levels). */
        const val BandDecay = 0.5

        /** Primary-level accuracy below which the band pulls back to primary
         *  only (no upward mixing) — the symmetric demotion safeguard. */
        const val PullbackAccuracyFloor = 0.50
    }

    /** Struggle score = how badly a word needs resurfacing — drives the 30%. */
    object Struggle {
        const val ErrorWeight = 0.5
        const val SlownessWeight = 0.3
        const val RecencyWeight = 0.2

        /** avgSolveMs at/above which "slowness" maxes out (1.0). */
        const val SlowThresholdMs = 6000L

        /** Struggle score above which a word re-enters the review pool. */
        const val ResurfaceThreshold = 0.35

        /** Half-life (days) of the recency boost from lastSeenAt. */
        const val RecencyHalfLifeDays = 7.0

        /** Smoothing for the avgSolveMs EMA (0..1; higher = reacts faster). */
        const val SolveEmaAlpha = 0.5
    }

    /** In-game scoring + option generation — see [io.bivr.app.minigame.MiniGameViewModel]. */
    object Scoring {
        /** Points for solving a keyword on the first try. */
        const val SolveAward = 10

        /** Points deducted per wrong pick. */
        const val MissPenalty = 2

        /** Floor net award once a keyword has been missed a few times. */
        const val ExhaustedNet = 4

        /** How many distractor options sit alongside the correct word. */
        const val DistractorCount = 4
    }

    /** Auto-advance countdown bounds (ms) after a guess is solved. Fast solves
     *  land near [MinMs]; slow ones cap at [MaxMs]. */
    object AutoAdvance {
        const val MinMs = 2500
        const val MaxMs = 6500
    }

    /** Difficulty modifiers, applied PER CARD by
     *  [io.bivr.app.minigame.DifficultyDirector]. */
    object Difficulty {

        /** During every guess step the sentence is fogged so that roughly this
         *  fraction of its chips is hidden: all unsolved keywords + random
         *  filler words to make up the count. Kills the "read the sentence,
         *  tap the obvious option" shortcut; the solved reveal still shows the
         *  full sentence. 0 = old behaviour (only the target hidden). */
        const val HiddenSentenceFraction = 0.5f

        // ── Global force (separate dev/test setting) ─────────────────────────
        // When set, overrides the director and applies to EVERY card.

        /** Force hard mode (skip Крок 1, hide all keywords) on every card. */
        const val ForceHardMode = false

        /** Force a per-guess countdown (s) on every card; 0 = off. */
        const val ForceTimerSeconds = 0

        // ── Auto-mix: endless review — probability ramps up, easing off at end ─
        object Review {
            /** Plain cards at the start of each loop before any difficulty. */
            const val WarmupCards = 3

            /** Fraction of the loop's TAIL kept plain (so each pass ends easy). */
            const val TailEaseFraction = 0.25

            /** Per-card hardening CHANCE ramps from [MinChance] (loop start) to
             *  [MaxChance] (toward the tail) — random per card, so it's gradual
             *  and unpredictable, not a fixed "every Nth". */
            const val MinChance = 0.12f
            const val MaxChance = 0.5f

            /** Extra chance added per completed loop — denser over time. */
            const val RoundChanceBonus = 0.12f

            /** Upper cap so a card is never almost-always hardened. */
            const val MaxEffectiveChance = 0.8f

            /** Timer on the easiest hardened review cards. */
            const val TimerSeconds = 30

            /** Shorter timer at the highest review intensity. */
            const val FastTimerSeconds = 12
        }

        // ── Auto-mix: main game — every Nth session is a (growing) hard one ───
        object Daily {
            /** Every this-many sessions is a hard session (the others plain). */
            const val HardEverySessions = 5

            /** Roughly one hardened card per this many new cards in the pack. */
            const val CardsPerHardened = 3

            /** Timer on hardened cards of the first hard sessions. */
            const val TimerSeconds = 20

            /** Shorter timer once the hard sessions escalate. */
            const val FastTimerSeconds = 12
        }
    }

    /** Home-screen estimates — see [io.bivr.app.home.HomeViewModel]. */
    object Home {
        /** Rough pace for the time estimate (≈ new words per minute). */
        const val WordsPerMinute = 3.0
    }

    /** Offline-first catalogue fetch resilience — see [io.bivr.core.data.repository.CardRepository]. */
    object Network {
        const val FetchRetries = 3
        const val RetryBackoffMs = 600L
    }

}
