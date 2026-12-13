package io.bivr.app.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.bivr.app.R
import io.bivr.app.common.AppReviewManager
import io.bivr.app.minigame.SessionPlanner
import io.bivr.app.notification.NotificationOrchestrator
import io.bivr.app.notification.SystemNotifier
import io.bivr.app.notification.reminders.inAppLanguage
import io.bivr.core.achievements.AchievementRepository
import io.bivr.core.achievements.catalog.AchievementCatalog
import io.bivr.core.achievements.catalog.AppIconCatalog
import io.bivr.core.achievements.model.Achievement
import io.bivr.core.achievements.model.AppIcon
import io.bivr.core.data.preferences.AppClock
import io.bivr.core.data.preferences.GamePreferences
import io.bivr.core.data.preferences.SelectedTopics
import io.bivr.core.data.preferences.SessionCounter
import io.bivr.core.data.preferences.SettingsApplySignal
import io.bivr.core.data.repository.CardRepository
import io.bivr.core.data.repository.MiniGameProgressRepository
import io.bivr.core.ui.organisms.AppNotification
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Isolated ViewModel for debug-only QA and developer tools ([DeveloperSettingsScreen]).
 * Keeping debug simulation, fake notifications, and hard resets out of [SettingsViewModel]
 * preserves single responsibility in production user settings.
 */
@HiltViewModel
class DeveloperSettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val progressRepo: MiniGameProgressRepository,
    private val cardRepo: CardRepository,
    private val sessionPlanner: SessionPlanner,
    private val achievementRepo: AchievementRepository,
    private val applySignal: SettingsApplySignal,
    private val clock: AppClock,
    private val selectedTopics: SelectedTopics,
    private val sessionCounter: SessionCounter,
    private val notificationOrchestrator: NotificationOrchestrator,
    private val systemNotifier: SystemNotifier,
    private val gamePrefs: GamePreferences,
    private val appReviewManager: AppReviewManager,
) : ViewModel() {

    val dayOffset: StateFlow<Int> = clock.offsetDays
    val useNewHomeDesign: StateFlow<Boolean> = gamePrefs.useNewHomeDesign

    val allAchievements: List<Achievement> = AchievementCatalog.all
    val allAppIcons: List<AppIcon> = AppIconCatalog.all

    val unlockedAchievements: StateFlow<Set<String>> = achievementRepo.observeUnlockedIds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    fun setUseNewHomeDesign(useNew: Boolean) {
        gamePrefs.setUseNewHomeDesign(useNew)
        applySignal.notifyApplied()
    }

    fun setOnboardingCompleted(completed: Boolean) {
        gamePrefs.setOnboardingCompleted(completed)
        applySignal.notifyApplied()
    }

    fun applyIcon(iconId: String) {
        achievementRepo.forceApplyIcon(iconId)
    }

    fun toggleAchievement(id: String, unlock: Boolean) {
        viewModelScope.launch {
            if (unlock) {
                achievementRepo.forceUnlock(setOf(id))
            } else {
                achievementRepo.revokeUnlock(setOf(id))
            }
        }
    }

    fun resetEverything() {
        viewModelScope.launch {
            progressRepo.resetAllProgress()
            achievementRepo.reset()
            clock.reset()
            selectedTopics.reset()
            sessionCounter.reset()
            gamePrefs.setOnboardingCompleted(false)
            applySignal.notifyApplied()
        }
    }

    fun advanceDay() {
        clock.advanceOneDay()
        selectedTopics.resetExtra()
        applySignal.notifyApplied()
    }

    fun passDailyChallenge() {
        viewModelScope.launch {
            val cards = runCatching { cardRepo.getCards() }.getOrDefault(emptyList())
            val plan = runCatching {
                sessionPlanner.plan(cards, selectedTopics.currentMain(), selectedTopics.currentExtra())
            }.getOrNull() ?: return@launch
            val toLearnCount = plan.dailyNewGoal - plan.learnedToday
            if (toLearnCount <= 0) return@launch

            var learned = 0
            val uniqueCards = plan.pack.items.map { it.card }.distinctBy { it.id }
            for (card in uniqueCards) {
                for (keyword in card.keywords) {
                    if (learned >= toLearnCount) break
                    progressRepo.recordCorrectGuess(
                        card = card,
                        keyword = keyword,
                        missesBeforeSolve = 0,
                        pointsDelta = 10,
                        solveMs = 1500,
                    )
                    learned++
                }
                if (learned >= toLearnCount) break
            }
            sessionCounter.increment()
            applySignal.notifyApplied()
        }
    }

    fun testNotification(delaySeconds: Int, withAchievement: Boolean) {
        viewModelScope.launch {
            delay(delaySeconds * 1000L)
            val localized = context.inAppLanguage()

            if (withAchievement) {
                val achievement = AchievementCatalog.byId("words_10")
                if (achievement != null) {
                    val title = localized.getString(achievement.titleRes)
                    val message = localized.getString(achievement.descriptionRes)
                    notificationOrchestrator.show(
                        AppNotification(
                            title = title,
                            message = message,
                            iconRes = R.drawable.badge_words_10,
                            durationMs = 3000,
                        ),
                    )
                    systemNotifier.notify(
                        title = title,
                        message = message,
                        largeIconRes = R.drawable.badge_words_10,
                    )
                    return@launch
                }
            }

            val testTitle = localized.getString(R.string.dev_test_notif_title)
            val testBody = localized.getString(R.string.dev_test_notif_body)
            notificationOrchestrator.show(
                AppNotification(
                    title = testTitle,
                    message = testBody,
                    durationMs = 3000,
                ),
            )
            systemNotifier.notify(
                title = testTitle,
                message = testBody,
            )
        }
    }

    fun sendGoalReminderNow(delaySeconds: Int) {
        viewModelScope.launch {
            delay(delaySeconds * 1000L)
            val goal = gamePrefs.dailyWordGoal.value
            val learnedToday = runCatching {
                progressRepo.learnedCountSince(startOfTodayMs())
            }.getOrDefault(0)
            val remaining = (goal - learnedToday).coerceAtLeast(1)
            val localized = context.inAppLanguage()
            val title = localized.getString(R.string.reminder_goal_title)
            val message = localized.getString(R.string.reminder_goal_body, remaining)
            notificationOrchestrator.show(
                AppNotification(title = title, message = message, durationMs = 3000),
            )
            systemNotifier.notify(title = title, message = message)
        }
    }

    fun previewGoalReminder(wordsLeft: Int, monthly: Boolean, delaySeconds: Int) {
        viewModelScope.launch {
            delay(delaySeconds * 1000L)
            val n = wordsLeft.coerceAtLeast(1)
            val localized = context.inAppLanguage()
            val title: String
            val message: String
            if (monthly) {
                title = localized.getString(R.string.reminder_monthly_title)
                message = localized.getString(R.string.reminder_monthly_body, n, 3)
            } else {
                title = localized.getString(R.string.reminder_goal_title)
                message = localized.getString(R.string.reminder_goal_body, n)
            }
            notificationOrchestrator.show(
                AppNotification(title = title, message = message, durationMs = 3000),
            )
            systemNotifier.notify(title = title, message = message)
        }
    }

    private fun startOfTodayMs(): Long {
        val zone = ZoneId.systemDefault()
        return Instant.ofEpochMilli(clock.now())
            .atZone(zone)
            .toLocalDate()
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()
    }

    fun forceShowReviewPopup() {
        appReviewManager.forceShowReview()
    }
}
