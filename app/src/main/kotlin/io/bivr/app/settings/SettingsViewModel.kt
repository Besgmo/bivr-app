package io.bivr.app.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.bivr.app.home.TopicCard
import io.bivr.app.home.TopicCatalogLoader
import io.bivr.core.achievements.AchievementRepository
import io.bivr.core.data.preferences.AppClock
import io.bivr.core.data.preferences.GamePreferences
import io.bivr.core.data.preferences.InterfaceLanguage
import io.bivr.core.data.preferences.LanguagePreferences
import io.bivr.core.data.preferences.NotificationToggleStore
import io.bivr.core.data.preferences.SelectedTopics
import io.bivr.core.data.preferences.SessionCounter
import io.bivr.core.data.preferences.SettingsApplySignal
import io.bivr.core.data.repository.MiniGameProgressRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * User-facing Settings ViewModel covering language preferences, game session targets,
 * notification toggles, and top-level settings summary statistics.
 *
 * Onboarding and Developer QA actions live in [io.bivr.app.onboarding.OnboardingViewModel]
 * and [DeveloperSettingsViewModel] respectively.
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val topicCatalogLoader: TopicCatalogLoader,
    private val progressRepo: MiniGameProgressRepository,
    private val achievementRepo: AchievementRepository,
    private val applySignal: SettingsApplySignal,
    private val clock: AppClock,
    private val selectedTopics: SelectedTopics,
    private val sessionCounter: SessionCounter,
    private val notificationPreferences: NotificationToggleStore,
    private val gamePrefs: GamePreferences,
    private val languagePrefs: LanguagePreferences,
) : ViewModel() {

    // --- Native (interface) language = translation/transcription/explanation language ---

    val supportedLanguages: List<InterfaceLanguage.Option> = languagePrefs.supportedNatives

    fun currentLanguageTag(): String = languagePrefs.currentNativeTag()

    fun setLanguage(tag: String) {
        languagePrefs.setNative(tag)
        applySignal.notifyApplied()
    }

    // --- Target (learning) language = the sentence + audio language ---

    val supportedTargetLanguages: List<String> = languagePrefs.supportedTargets
    val targetLanguage: StateFlow<String> = languagePrefs.targetLanguage

    fun setTargetLanguage(code: String) {
        languagePrefs.setTarget(code)
        applySignal.notifyApplied()
    }

    fun languageDisplayName(code: String): String = languagePrefs.displayName(code)
    fun currentNativeResolved(): String = languagePrefs.currentNative()
    fun systemNativeResolved(): String = languagePrefs.systemNative()

    // --- Notification toggles ---

    val systemNotificationsEnabled: StateFlow<Boolean> = notificationPreferences.systemEnabled
    val dailyGoalEnabled: StateFlow<Boolean> = notificationPreferences.dailyGoalEnabled
    val stakeDeadlineEnabled: StateFlow<Boolean> = notificationPreferences.stakeDeadlineEnabled
    val stakeMissEnabled: StateFlow<Boolean> = notificationPreferences.stakeMissEnabled

    fun setSystemNotificationsEnabled(enabled: Boolean) =
        notificationPreferences.setSystemEnabled(enabled)

    fun setDailyGoalEnabled(enabled: Boolean) =
        notificationPreferences.setDailyGoalEnabled(enabled)

    fun setStakeDeadlineEnabled(enabled: Boolean) =
        notificationPreferences.setStakeDeadlineEnabled(enabled)

    fun setStakeMissEnabled(enabled: Boolean) =
        notificationPreferences.setStakeMissEnabled(enabled)

    // --- Game session & top-level shell flags ---

    val dailyWordGoal: StateFlow<Int> = gamePrefs.dailyWordGoal
    val maxCefrLevel: StateFlow<String> = gamePrefs.maxCefrLevel
    val useNewHomeDesign: StateFlow<Boolean> = gamePrefs.useNewHomeDesign
    val onboardingCompleted: StateFlow<Boolean> = gamePrefs.onboardingCompleted
    val selectedTopicsFlow: StateFlow<Set<String>> = selectedTopics.mainTopics

    fun setDailyWordGoal(goal: Int) {
        gamePrefs.setDailyWordGoal(goal)
        applySignal.notifyApplied()
    }

    fun setMaxCefrLevel(level: String) {
        gamePrefs.setMaxCefrLevel(level)
        applySignal.notifyApplied()
    }

    fun setOnboardingCompleted(completed: Boolean) {
        gamePrefs.setOnboardingCompleted(completed)
        applySignal.notifyApplied()
    }

    fun toggleTopic(slug: String) {
        selectedTopics.toggleMainTopic(slug)
        applySignal.notifyApplied()
    }

    private val _availableTopics = MutableStateFlow<List<TopicCard>>(emptyList())
    val availableTopics: StateFlow<List<TopicCard>> = _availableTopics.asStateFlow()

    init {
        refreshTopics()
        viewModelScope.launch { applySignal.applies.collect { refreshTopics() } }
    }

    private fun refreshTopics() {
        viewModelScope.launch {
            _availableTopics.value = topicCatalogLoader.loadAvailableTopics()
        }
    }

    private val _learned = MutableStateFlow(0 to 0)
    val learned: StateFlow<Pair<Int, Int>> = _learned.asStateFlow()

    fun refreshLearned() {
        viewModelScope.launch {
            val words = progressRepo.learnedWords().size
            _learned.value = words to if (words == 0) 0 else progressRepo.activityDayCount()
        }
    }

    val unlockedAchievements: StateFlow<Set<String>> = achievementRepo.observeUnlockedIds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    /**
     * Reset learning progress while preserving the chosen topic(s) — used when
     * switching the learning language in [LanguageSettingsScreen].
     */
    fun resetKeepingTopics() {
        viewModelScope.launch {
            progressRepo.resetAllProgress()
            achievementRepo.reset()
            clock.reset()
            sessionCounter.reset()
            applySignal.notifyApplied()
        }
    }
}
