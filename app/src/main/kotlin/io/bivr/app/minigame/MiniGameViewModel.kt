package io.bivr.app.minigame

import io.bivr.core.data.preferences.LanguagePreferences
import io.bivr.core.data.repository.TopicRepository

import io.bivr.core.model.coverImageUrl
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.bivr.core.data.repository.CardRepository
import io.bivr.core.data.network.ConnectivityObserver
import io.bivr.core.data.repository.RecommendationEngine
import io.bivr.core.data.preferences.AppClock
import io.bivr.app.common.Celebration
import io.bivr.core.data.preferences.SelectedTopics
import io.bivr.core.data.preferences.SessionCounter
import io.bivr.core.data.preferences.SettingsApplySignal
import io.bivr.core.model.GameplayConfig
import io.bivr.app.minigame.SessionBuilder.SessionItem
import io.bivr.core.data.repository.MiniGameProgressRepository
import io.bivr.core.achievements.AchievementRepository
import io.bivr.core.achievements.model.Achievement
import io.bivr.core.model.Card
import io.bivr.core.model.CefrLevel
import io.bivr.core.model.Keyword
import io.bivr.core.model.LearnerProgress
import io.bivr.core.analytics.AnalyticsLogger
import io.bivr.core.ui.organisms.AppNotification
import io.bivr.app.notification.NotificationOrchestrator
import io.bivr.app.notification.SystemNotifier
import io.bivr.app.notification.reminders.inAppLanguage
import javax.inject.Inject
import kotlin.math.ceil
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Drives the mini-game as a sequence of **sessions** (packs). A session is
 * 70% new words + 30% previous-day review words (see [SessionBuilder]).
 *
 *  - **New** card → full round: Intro (read + tap keywords) → guess each keyword.
 *  - **Review** word → a single guess on that word (no intro), to gauge
 *    retention. Missing it keeps it on screen until solved and bumps its
 *    mistake count, raising its odds of returning in future reviews.
 *
 * When the pack runs out the state flips to [MiniGameState.SessionComplete]
 * (a stub for now — the host screen sends the learner home).
 */
@HiltViewModel
class MiniGameViewModel @Inject constructor(
    @dagger.hilt.android.qualifiers.ApplicationContext private val context: android.content.Context,
    private val cardRepo: CardRepository,
    private val progressRepo: MiniGameProgressRepository,
    private val sessionPlanner: SessionPlanner,
    private val selectedTopics: SelectedTopics,
    private val applySignal: SettingsApplySignal,
    private val achievementRepo: AchievementRepository,
    private val topicRepository: io.bivr.core.data.repository.TopicRepository,
    private val languagePrefs: io.bivr.core.data.preferences.LanguagePreferences,
    private val sessionCounter: SessionCounter,
    private val notificationOrchestrator: NotificationOrchestrator,
    private val systemNotifier: SystemNotifier,
    private val appClock: AppClock,
    private val analytics: AnalyticsLogger,
    private val soundPlayer: io.bivr.app.common.SoundPlayer,
    private val appReviewManager: io.bivr.app.common.AppReviewManager,
    private val crashReporter: io.bivr.core.analytics.CrashReporter,
    private val lessonCheckIn: io.bivr.app.stake.LessonCheckIn,
    connectivity: ConnectivityObserver,
) : ViewModel() {

    private val _state = MutableStateFlow<MiniGameState>(MiniGameState.Loading)
    val state: StateFlow<MiniGameState> = _state.asStateFlow()

    val progress: StateFlow<LearnerProgress> = progressRepo.progress
        .stateIn(viewModelScope, SharingStarted.Eagerly, LearnerProgress.Empty)

    /** Achievements that just unlocked — the frontend collects this to fire the
     *  unlock overlay. Replay 0: only live crossings, not historical. */
    private val _achievementUnlocks = MutableSharedFlow<Achievement>(extraBufferCapacity = 8)
    val achievementUnlocks: SharedFlow<Achievement> = _achievementUnlocks.asSharedFlow()

    /** Remaining items in the current session pack (head = next to show). */
    private val pack = ArrayDeque<SessionItem>()

    /** Whole catalogue — kept for building guess distractors. */
    private var allCards: List<Card> = emptyList()

    /** Current global CEFR level from the last session build — fed to the
     *  achievement evaluator so "level reached" triggers can fire. */
    private var currentLevel: CefrLevel? = null

    /** Items completed in the current session — shown on the completion stub. */
    private var completedThisSession = 0

    /** How many times the endless-review pool has been (re)built this run —
     *  escalates the hardened-card intensity each loop. */
    private var reviewRound = 0

    /** When the current guess step's options first appeared — used to scale the
     *  auto-advance countdown to how fast the learner solved it. */
    private var guessStartedAtMs = 0L
    
    /** When the session started, used to display total duration on completion. */
    private var sessionStartTimeMs = 0L

    /** Number of mistakes made during the current session. */
    private var sessionMistakes = 0

    /** Card-completion write; joined before advancing so progress is consistent. */
    private var pendingCompletion: Job? = null

    /** Green-chrome / confetti window — survives tab switches (see [Celebration]). */
    private val _celebration = MutableStateFlow(Celebration())
    val celebration: StateFlow<Celebration> = _celebration.asStateFlow()

    /** Which kind of session is currently playing — drives end-of-pack behaviour
     *  (daily → complete screen; review → loop forever; topic → complete screen). */
    private var mode: Mode = Mode.DAILY

    init {
        viewModelScope.launch {
            connectivity.isOnline
                .drop(1)
                .filter { it }
                .collect {
                    // Back online: if a cold start couldn't load (empty cache +
                    // failed fetch) we're still in Loading — retry the session.
                    // Otherwise just delta-sync the visible cards.
                    if (_state.value is MiniGameState.Ready) syncDeltasFromCurrent() else loadSession()
                }
        }
        // "Reset everything" in the dev section wipes progress — rebuild fresh.
        viewModelScope.launch {
            applySignal.applies.drop(1).collect { loadSession() }
        }
        // Task topics changed on home (added/removed) — rebuild the pack so the
        // session reflects the new pool.
        viewModelScope.launch {
            selectedTopics.mainTopics.drop(1).collect { loadSession() }
        }
        viewModelScope.launch {
            selectedTopics.extraTopics.drop(1).collect { loadSession() }
        }
    }

    /** Enter the daily session (the screen calls this on launch). Resumes an
     *  in-progress daily session instead of rebuilding it. */
    fun startDaily() {
        if (mode == Mode.DAILY && _state.value is MiniGameState.Ready) return
        // A real daily start counts toward the "every Nth session is hard" cycle
        // (home estimates / mid-day rebuilds don't increment it).
        sessionCounter.increment()
        viewModelScope.launch {
            loadSession()
            syncDeltasFromCurrent()
        }
    }

    /** Enter a lesson for the stake: today's task, or the endless review once
     *  the task is done, so there are always words to check in with. */
    fun startForCheckIn() {
        if (_state.value is MiniGameState.Ready) return
        sessionCounter.increment()
        _state.value = MiniGameState.Loading
        viewModelScope.launch {
            loadSession()
            if (_state.value is MiniGameState.SessionComplete) {
                mode = Mode.REVIEW
                loadReviewSession()
            } else {
                syncDeltasFromCurrent()
            }
        }
    }

    /** Enter the endless "repeat previous words" review (home replay button). */
    fun startReview() {
        mode = Mode.REVIEW
        _state.value = MiniGameState.Loading
        viewModelScope.launch { loadReviewSession() }
    }

    /** Bonus "play this topic" mini-session (tapped on the complete screen). */
    fun startTopicSession(topicSlug: String) {
        mode = Mode.TOPIC
        _state.value = MiniGameState.Loading
        viewModelScope.launch { loadTopicSession(topicSlug) }
    }

    /** Start a fresh session pack (the next set of words). */
    fun startNextSession() {
        viewModelScope.launch { loadSession() }
    }

    /** Retry after a [MiniGameState.LoadFailed] — show the spinner, refetch. */
    fun retry() {
        _state.value = MiniGameState.Loading
        viewModelScope.launch { loadSession() }
    }

    // ── Game events ─────────────────────────────────────────────────────────

    fun onTooltipOpened(keyword: Keyword) {
        val ready = _state.value as? MiniGameState.Ready ?: return
        if (ready.phase != GamePhase.Intro) return
        val key = keyword.word.lowercase()
        if (key in ready.rewardedTooltips) return

        _state.value = ready.copy(rewardedTooltips = ready.rewardedTooltips + key)
        viewModelScope.launch {
            progressRepo.recordTooltipOpened(ready.shownCard, keyword)
            progressRepo.setCurrentPosition(ready.shownCard.id, 0)
        }
    }

    fun onOptionTapped(word: String) {
        val ready = _state.value as? MiniGameState.Ready ?: return
        val phase = ready.phase as? GamePhase.Guess ?: return
        if (phase.solved) return
        val correctKeyword = ready.shownCard.keywords.getOrNull(phase.keywordIndex) ?: return
        val correct = correctKeyword.word

        if (word.equals(correct, ignoreCase = true)) {
            val award = maxOf(
                GameplayConfig.Scoring.SolveAward,
                GameplayConfig.Scoring.ExhaustedNet +
                    GameplayConfig.Scoring.MissPenalty * phase.wrongTried.size,
            )
            // A review item is a single word; a new card finishes on its last keyword.
            val itemCompletes = ready.reviewWord != null ||
                phase.keywordIndex == ready.shownCard.keywords.lastIndex

            // Faster solve → shorter auto-advance: the countdown roughly tracks
            // how long the step took, clamped to a sane window.
            val solveMs = SystemClock.uptimeMillis() - guessStartedAtMs
            val autoAdvanceMs = solveMs
                .coerceIn(
                    GameplayConfig.AutoAdvance.MinMs.toLong(),
                    GameplayConfig.AutoAdvance.MaxMs.toLong(),
                )
                .toInt()

            _state.value = ready.copy(
                phase = phase.copy(solved = true, autoAdvanceMillis = autoAdvanceMs),
            )
            celebrate()

            pendingCompletion = viewModelScope.launch {
                progressRepo.recordCorrectGuess(
                    card = ready.shownCard,
                    keyword = correctKeyword,
                    missesBeforeSolve = phase.wrongTried.size,
                    pointsDelta = award,
                    solveMs = solveMs,
                )
                // Counts towards the stake's check-in; sends on its own scope.
                lessonCheckIn.onWordSolved(correctKeyword.word)
                if (itemCompletes) {
                    progressRepo.recordCardCompleted(ready.shownCard)
                    completedThisSession++
                    // Recompute the CEFR level from the FRESH progress first, so a
                    // level-up earned this very session unlocks its achievement now
                    // instead of lagging to the next session's build.
                    currentLevel = runCatching { sessionPlanner.currentLevel(allCards) }
                        .getOrDefault(currentLevel)
                    // Re-evaluate achievements against the fresh progress and
                    // surface any new unlocks for the overlay (frontend's job).
                    runCatching { achievementRepo.evaluate(currentLevel) }
                        .getOrDefault(emptyList())
                        .forEach { achievement ->
                            // Only surface achievements that have illustrated
                            // badge art; picture-less ones still unlock (e.g. for
                            // launcher icons) but aren't shown/notified anywhere.
                            val iconRes = io.bivr.app.achievements.badgeResFor(achievement.id)
                                ?: return@forEach
                            _achievementUnlocks.tryEmit(achievement)
                            soundPlayer.playSound(io.bivr.app.R.raw.achievement)
                            val localized = context.inAppLanguage()
                            val title = localized.getString(achievement.titleRes)
                            val message = localized.getString(achievement.descriptionRes)
                            notificationOrchestrator.show(
                                AppNotification(
                                    title = title,
                                    message = message,
                                    iconRes = iconRes,
                                    durationMs = 3000,
                                )
                            )
                            // Real system push as well. WHEN this should fire
                            // (e.g. only while backgrounded) is a rule to be
                            // added later — for now it posts on every unlock.
                            systemNotifier.notify(
                                title = title,
                                message = message,
                                largeIconRes = iconRes,
                            )
                        }
                }
            }
        } else {
            analytics.logEvent("word_incorrect", mapOf("word" to correctKeyword.word))
            sessionMistakes++
            _state.value = ready.copy(
                phase = phase.copy(
                    wrongTried = phase.wrongTried + word,
                    shakeWord = word,
                    shakeNonce = phase.shakeNonce + 1,
                ),
            )
            viewModelScope.launch {
                progressRepo.recordWrongGuess(
                    card = ready.shownCard,
                    keyword = correctKeyword,
                    attempted = word,
                    pointsDelta = -GameplayConfig.Scoring.MissPenalty,
                )
            }
        }
    }

    fun nextStep() {
        val ready = _state.value as? MiniGameState.Ready ?: return
        when (val phase = ready.phase) {
            GamePhase.Intro -> {
                if (ready.shownCard.keywords.isEmpty()) {
                    advance()
                } else {
                    _state.value = ready.copy(phase = buildGuess(ready.shownCard, ready.cards, 0))
                    viewModelScope.launch { progressRepo.setCurrentPosition(ready.shownCard.id, 0) }
                }
            }
            is GamePhase.Guess -> {
                if (!phase.solved) return
                val nextIndex = phase.keywordIndex + 1
                // Review items are one word; new cards walk all keywords.
                if (ready.reviewWord != null || nextIndex >= ready.shownCard.keywords.size) {
                    advance()
                } else {
                    _state.value = ready.copy(phase = buildGuess(ready.shownCard, ready.cards, nextIndex))
                    viewModelScope.launch { progressRepo.setCurrentPosition(ready.shownCard.id, nextIndex) }
                }
            }
        }
    }

    /** Timer ran out on the current guess — reveal the correct word (warning
     *  colour, no points/struggle credit) and let the auto-advance carry on. */
    fun onTimeUp() {
        val ready = _state.value as? MiniGameState.Ready ?: return
        val phase = ready.phase as? GamePhase.Guess ?: return
        if (phase.solved) return
        _state.value = ready.copy(
            phase = phase.copy(
                solved = true,
                timedOut = true,
                autoAdvanceMillis = GameplayConfig.AutoAdvance.MinMs,
            ),
        )
    }

    /** "Learn" header action — skip the current item to the next in the pack. */
    fun refresh() = advance()

    /**
     * A learner flagged a problem from the mini-game header. We ship it to
     * Crashlytics as a grouped non-fatal (by [reason] category) with the current
     * card, step and language as searchable context, log an analytics event, and
     * show a brief "thanks" confirmation in-app.
     */
    fun submitMiniGameReport(reason: MiniGameReportReason) {
        val ready = _state.value as? MiniGameState.Ready
        val card = ready?.shownCard
        val reportContext = buildMap {
            put("source", "minigame")
            put("mode", mode.name)
            card?.let {
                put("card_id", it.id.toString())
                it.topic?.let { topic -> put("topic", topic) }
                put("phrase", it.phrase)
            }
            (ready?.phase as? GamePhase.Guess)?.let { put("keyword_index", it.keywordIndex.toString()) }
            put("target_lang", languagePrefs.targetLanguage.value)
            put("native_lang", languagePrefs.currentNative())
            put("app_version", appVersionName())
        }

        crashReporter.reportUserFeedback(category = reason.key, context = reportContext)
        analytics.logEvent("problem_reported", mapOf("reason" to reason.key))

        val localized = context.inAppLanguage()
        notificationOrchestrator.show(
            AppNotification(
                title = localized.getString(io.bivr.app.R.string.report_sent_title),
                message = localized.getString(io.bivr.app.R.string.report_sent_body),
                durationMs = 3000,
            )
        )
    }

    private fun appVersionName(): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull() ?: "unknown"

    // ── Internals ───────────────────────────────────────────────────────────

    /** Move to the next pack item, or finish the session if the pack is empty.
     *  In [Mode.REVIEW] the empty pack is refilled (endless), otherwise the
     *  complete screen shows. */
    private fun advance() {
        val ready = _state.value as? MiniGameState.Ready ?: return
        viewModelScope.launch {
            pendingCompletion?.join()
            pendingCompletion = null

            var next = pack.removeFirstOrNull()
            if (next == null && mode == Mode.REVIEW) {
                // Endless review: next loop — reshuffle + escalate intensity.
                reviewRound++
                runCatching { sessionPlanner.planReview(allCards, reviewRound) }.getOrNull()
                    ?.let { pack.addAll(it.items) }
                next = pack.removeFirstOrNull()
            }
            if (next == null) {
                if (mode == Mode.DAILY) {
                    sessionCounter.markDailyCompleted(appClock.now())
                }
                _state.value = sessionComplete()
                return@launch
            }
            _state.value = readyFor(next, ready.cards, ready.animationKey + 1)
            progressRepo.setCurrentPosition(next.card.id, 0)
        }
    }

    /** Completion state for daily / topic sessions — carries the "play another
     *  theme" suggestions (non-base topics that still have unlearned words). */
    private suspend fun sessionComplete(): MiniGameState.SessionComplete {
        val learnedSet = runCatching { progressRepo.learnedWords() }.getOrDefault(emptySet())
        // NOTE: for now we show EVERY non-base topic that has keyworded cards
        // (not only those with unlearned words) so the complete-screen flow is
        // always visible during testing. Tighten to "has unlearned" later.
        val mainTopics = selectedTopics.currentMain()
        val extraTopics = selectedTopics.currentExtra()

        // Cards grouped by their theme, and which themes actually have cards.
        val cardsByTopic = allCards
            .filter { !it.topic.isNullOrBlank() && it.keywords.isNotEmpty() }
            .groupBy { it.topic!! }
        val topics = topicRepository.topics()
        val native = languagePrefs.currentNative()
        val topicBySlug = topics.associateBy { it.slug }

        // Companion-aware recommendations: the chosen themes' related themes first,
        // then a sensible fallback. Never re-suggests something already in the pool.
        val daySeed = java.time.Instant.ofEpochMilli(appClock.now())
            .atZone(java.time.ZoneId.systemDefault())
            .toLocalDate()
            .toEpochDay()
        val recommended = RecommendationEngine.recommend(
            selectedMain = mainTopics,
            excluded = mainTopics + extraTopics,
            topics = topics,
            availableTopicSlugs = cardsByTopic.keys,
            daySeed = daySeed,
            max = 4,
        )

        val suggestions = recommended.mapNotNull { slug ->
            val topicCards = cardsByTopic[slug] ?: return@mapNotNull null
            val words = topicCards
                .take(GameplayConfig.Session.TopicSessionCards)
                .sumOf { card ->
                    val unlearned = card.keywords.count { it.anchor.lowercase().trim() !in learnedSet }
                    if (unlearned > 0) unlearned else card.keywords.size
                }
            TopicSuggestion(
                slug = slug,
                title = topicBySlug[slug]?.displayName(native) ?: humanizeSlug(slug),
                imageUrl = topicCards.coverImageUrl(),
                // Simple estimate: 1 minute per 2 words
                minutes = ceil(words / 2.0).toInt().coerceAtLeast(1),
            )
        }
            
        val durationSeconds = ((appClock.now() - sessionStartTimeMs) / 1000).toInt()
        val levelName = currentLevel?.name ?: "A1"
        val streak = sessionCounter.current()

        analytics.logEvent(
            "session_completed",
            mapOf(
                "learned_cards" to completedThisSession,
                "duration_seconds" to durationSeconds
            )
        )

        appReviewManager.requestReview(
            durationSeconds = durationSeconds,
            wordsCompleted = completedThisSession,
            mistakes = sessionMistakes
        )

        return MiniGameState.SessionComplete(
            learnedCards = completedThisSession,
            suggestedTopics = suggestions,
            sessionDurationSeconds = durationSeconds,
            cefrLevel = levelName,
            streakDays = streak,
        )
    }

    private fun humanizeSlug(slug: String): String = slug
        .split('_', '-')
        .filter { it.isNotBlank() }
        .joinToString(" ")
        .replaceFirstChar { it.uppercase() }

    /** Build the [MiniGameState.Ready] for a pack item — Intro for new cards,
     *  a direct guess for review words. The card's [Difficulty] is resolved
     *  here (global force → review escalation → the item's own assignment). */
    private fun readyFor(item: SessionItem, cards: List<Card>, animationKey: Int): MiniGameState.Ready {
        val difficulty = effectiveDifficulty(item)
        return when (item) {
            is SessionItem.New -> MiniGameState.Ready(
                cards = cards,
                shownCard = item.card,
                animationKey = animationKey,
                // Hard mode skips Крок 1 and drops straight into guessing (all
                // keywords hidden — the screen renders every unsolved one blank).
                phase = if (difficulty.hideAllKeywords && item.card.keywords.isNotEmpty()) {
                    buildGuess(item.card, cards, 0)
                } else {
                    GamePhase.Intro
                },
                difficulty = difficulty,
            )
            is SessionItem.Review -> {
                val idx = item.card.keywords.indexOfFirst {
                    it.anchor.lowercase().trim() == item.focusWord
                }
                if (idx < 0) {
                    MiniGameState.Ready(cards, item.card, animationKey, GamePhase.Intro, difficulty = difficulty)
                } else {
                    MiniGameState.Ready(
                        cards = cards,
                        shownCard = item.card,
                        animationKey = animationKey,
                        phase = buildGuess(item.card, cards, idx),
                        reviewWord = item.focusWord,
                        difficulty = difficulty,
                    )
                }
            }
        }
    }

    /** Resolve the difficulty for the card about to show: a global force wins;
     *  otherwise it's the per-item difficulty assigned at build time (daily
     *  auto-mix, or the review loop's random sprinkle). */
    private fun effectiveDifficulty(item: SessionItem): Difficulty =
        DifficultyDirector.forcedOrNull() ?: item.difficulty

    private fun celebrate() {
        val next = _celebration.value.nonce + 1
        _celebration.value = Celebration(nonce = next, active = true)
        viewModelScope.launch {
            delay(Celebration.DURATION_MS)
            if (_celebration.value.nonce == next) {
                _celebration.value = Celebration(nonce = next, active = false)
            }
        }
    }

    /**
     * Builds the option set for guessing keyword [keywordIndex] on [card]:
     * correct word + distractors from OTHER cards' keywords (preferring the
     * same part of speech), shuffled.
     */
    private fun buildGuess(
        card: Card,
        catalogue: List<Card>,
        keywordIndex: Int,
    ): GamePhase.Guess {
        // Stamp the step start so the auto-advance timer can react to solve speed.
        guessStartedAtMs = SystemClock.uptimeMillis()
        val correctKeyword = card.keywords[keywordIndex]
        val correct = correctKeyword.word
        val ownWords = card.keywords.map { it.word.lowercase() }.toSet()

        val pool = catalogue.asSequence()
            .filter { it.id != card.id }
            .flatMap { it.keywords.asSequence() }
            .filter { it.word.lowercase() !in ownWords }
            .distinctBy { it.word.lowercase() }
            .toList()

        val (samePos, otherPos) = pool.partition {
            it.pos != null && it.pos == correctKeyword.pos
        }
        val distractors = (samePos.shuffled() + otherPos.shuffled())
            .take(GameplayConfig.Scoring.DistractorCount)
            .map { it.word }

        return GamePhase.Guess(
            keywordIndex = keywordIndex,
            options = (distractors + correct).shuffled(),
        )
    }

    private suspend fun loadSession() {
        mode = Mode.DAILY
        val loaded = runCatching { cardRepo.getCards() }.getOrNull()
        if (loaded == null) {
            // Fetch failed (e.g. offline cold start). Surface a retry state so
            // it's not a dead spinner; the connectivity collector also retries
            // once we're back online. Don't clobber a session already on screen.
            if (_state.value !is MiniGameState.Ready) _state.value = MiniGameState.LoadFailed
            return
        }
        allCards = loaded
        if (allCards.isEmpty()) {
            _state.value = MiniGameState.Empty
            return
        }


        val plan = sessionPlanner.plan(
            cards = allCards,
            mainTopics = selectedTopics.currentMain(),
            extraTopics = selectedTopics.currentExtra(),
        )
        currentLevel = plan.currentLevel
        val built = plan.pack

        // Diagnostic: catalogue shape vs what the session could build. If the
        // pack is tiny it's almost always sparse data (few keyworded cards),
        // not a logic bug.
        Log.d(
            "BivrSession",
            "cards=${allCards.size}" +
                " withKeywords=${allCards.count { it.keywords.isNotEmpty() }}" +
                " topics=${allCards.mapNotNull { it.topic }.distinct()}" +
                " level=${plan.currentLevel}" +
                " packItems=${built.items.size} packWords=${built.wordCount}",
        )

        pack.clear()
        pack.addAll(built.items)
        sessionStartTimeMs = appClock.now()
        completedThisSession = 0
        sessionMistakes = 0
        pendingCompletion = null

        val first = pack.removeFirstOrNull()
        if (first == null) {
            _state.value = sessionComplete()
            return
        }
        _state.value = readyFor(first, allCards, animationKey = 0)
        progressRepo.setCurrentPosition(first.card.id, 0)
    }

    /** Endless review pool of all learned words — looped on exhaustion. */
    private suspend fun loadReviewSession() {
        val loaded = runCatching { cardRepo.getCards() }.getOrNull()
        if (loaded == null) {
            if (_state.value !is MiniGameState.Ready) _state.value = MiniGameState.LoadFailed
            return
        }
        allCards = loaded
        reviewRound = 0
        val built = runCatching { sessionPlanner.planReview(allCards, reviewRound) }.getOrNull()
        pack.clear()
        built?.let { pack.addAll(it.items) }
        sessionStartTimeMs = appClock.now()
        completedThisSession = 0
        sessionMistakes = 0
        pendingCompletion = null

        val first = pack.removeFirstOrNull()
        if (first == null) {
            // Nothing learned yet — nothing to review.
            _state.value = sessionComplete()
            return
        }
        _state.value = readyFor(first, allCards, animationKey = 0)
    }

    /** Bonus short session drawn entirely from [topicSlug]. */
    private suspend fun loadTopicSession(topicSlug: String) {
        val loaded = runCatching { cardRepo.getCards() }.getOrNull()
        if (loaded == null) {
            if (_state.value !is MiniGameState.Ready) _state.value = MiniGameState.LoadFailed
            return
        }
        allCards = loaded
        val built = runCatching { sessionPlanner.planTopic(allCards, topicSlug) }.getOrNull()
        pack.clear()
        built?.let { pack.addAll(it.items) }
        sessionStartTimeMs = appClock.now()
        completedThisSession = 0
        sessionMistakes = 0
        pendingCompletion = null

        val first = pack.removeFirstOrNull()
        if (first == null) {
            _state.value = sessionComplete()
            return
        }
        _state.value = readyFor(first, allCards, animationKey = 0)
        progressRepo.setCurrentPosition(first.card.id, 0)
    }

    private suspend fun syncDeltasFromCurrent() {
        val currentId = (_state.value as? MiniGameState.Ready)?.shownCard?.id
        val result = runCatching { cardRepo.syncDeltas(currentId) }.getOrNull() ?: return
        if (!result.isAnythingChanged) return
        loadSession()
    }

}

@Immutable
sealed interface GamePhase {
    data object Intro : GamePhase

    @Immutable
    data class Guess(
        val keywordIndex: Int,
        val options: List<String>,
        val wrongTried: Set<String> = emptySet(),
        val solved: Boolean = false,
        val shakeWord: String? = null,
        val shakeNonce: Int = 0,
        /** Auto-advance countdown (ms) once solved — scaled to solve speed. */
        val autoAdvanceMillis: Int = GameplayConfig.AutoAdvance.MaxMs,
        /** True when the step was revealed by the timer running out (no credit,
         *  correct word shown in warning colour) rather than guessed. */
        val timedOut: Boolean = false,
    ) : GamePhase
}

@Immutable
sealed interface MiniGameState {
    data object Loading : MiniGameState
    data object Empty : MiniGameState

    /** Cold-start fetch failed (offline / Supabase unreachable) — the catalogue
     *  never loaded, so the screen offers a manual retry instead of an endless
     *  spinner. */
    data object LoadFailed : MiniGameState
    @Immutable
    data class Ready(
        val cards: List<Card>,
        val shownCard: Card,
        val animationKey: Int,
        val phase: GamePhase = GamePhase.Intro,
        val rewardedTooltips: Set<String> = emptySet(),
        /** Non-null when the current item is a single review word. */
        val reviewWord: String? = null,
        /** Difficulty modifiers for the shown card (timer / hide-all). */
        val difficulty: Difficulty = Difficulty.None,
    ) : MiniGameState

    /** Pack finished. Offers [suggestedTopics] (other themes with unlearned
     *  words) as bonus "play this topic" cards. */
    @Immutable
    data class SessionComplete(
        val learnedCards: Int,
        val suggestedTopics: List<TopicSuggestion> = emptyList(),
        val sessionDurationSeconds: Int = 0,
        val cefrLevel: String = "A1",
        val streakDays: Int = 0,
    ) : MiniGameState
}

/** A non-base topic offered on the complete screen as a bonus mini-session. */
@Immutable
data class TopicSuggestion(
    val slug: String,
    val title: String,
    val imageUrl: String?,
    val minutes: Int,
)

/** Which kind of session the VM is currently running. */
private enum class Mode { DAILY, REVIEW, TOPIC }
