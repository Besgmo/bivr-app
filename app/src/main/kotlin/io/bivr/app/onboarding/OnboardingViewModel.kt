package io.bivr.app.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.bivr.app.home.TopicCard
import io.bivr.app.home.TopicCatalogLoader
import io.bivr.core.analytics.AnalyticsLogger
import io.bivr.core.data.preferences.GamePreferences
import io.bivr.core.data.preferences.LanguagePreferences
import io.bivr.core.data.preferences.SelectedTopics
import io.bivr.core.data.preferences.SettingsApplySignal
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Dedicated ViewModel for the 3-step onboarding flow (language, topics, daily goal).
 */
@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val topicCatalogLoader: TopicCatalogLoader,
    private val selectedTopics: SelectedTopics,
    private val gamePrefs: GamePreferences,
    private val languagePrefs: LanguagePreferences,
    private val applySignal: SettingsApplySignal,
    private val analyticsLogger: AnalyticsLogger,
) : ViewModel() {

    private val _availableTopics = MutableStateFlow<List<TopicCard>>(emptyList())
    val availableTopics: StateFlow<List<TopicCard>> = _availableTopics.asStateFlow()

    val selectedTopicsFlow: StateFlow<Set<String>> = selectedTopics.mainTopics
    val dailyWordGoal: StateFlow<Int> = gamePrefs.dailyWordGoal

    init {
        refreshTopics()
        viewModelScope.launch { applySignal.applies.collect { refreshTopics() } }
    }

    private fun refreshTopics() {
        viewModelScope.launch {
            _availableTopics.value = topicCatalogLoader.loadAvailableTopics()
        }
    }

    fun currentNativeResolved(): String = languagePrefs.currentNative()

    fun setTargetLanguage(code: String) {
        languagePrefs.setTarget(code)
        applySignal.notifyApplied()
    }

    fun toggleTopic(slug: String) {
        selectedTopics.toggleMainTopic(slug)
        applySignal.notifyApplied()
    }

    fun setDailyWordGoal(goal: Int) {
        gamePrefs.setDailyWordGoal(goal)
        applySignal.notifyApplied()
    }

    fun logOnboardingEvent(eventName: String, params: Map<String, Any> = emptyMap()) {
        analyticsLogger.logEvent(eventName, params)
    }
}
