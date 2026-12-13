package io.bivr.app.common

import io.bivr.core.data.preferences.AppClock
import io.bivr.core.data.preferences.AppReviewPreferences

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.time.Duration.Companion.days

@Singleton
class AppReviewManager @Inject constructor(
    private val preferences: AppReviewPreferences,
    private val appClock: AppClock,
) {
    private val _showReviewBanner = MutableStateFlow(false)
    val showReviewBanner: StateFlow<Boolean> = _showReviewBanner.asStateFlow()

    fun requestReview(durationSeconds: Int, wordsCompleted: Int, mistakes: Int) {
        if (wordsCompleted <= 0) return
        
        // Conditions: fast (avg < 10s per word) and low error rate (< 10%)
        val isFast = (durationSeconds.toFloat() / wordsCompleted) < 10f
        val mistakeRate = mistakes.toFloat() / (wordsCompleted + mistakes)
        val isAccurate = mistakeRate < 0.1f

        if (isFast && isAccurate && canShowReview()) {
            show()
        }
    }

    fun forceShowReview() {
        show()
    }

    fun dismissReview() {
        _showReviewBanner.value = false
    }

    fun markReviewed() {
        preferences.markReviewed()
        dismissReview()
    }

    private fun canShowReview(): Boolean {
        if (preferences.hasReviewed()) return false
        
        val nowMs = appClock.now()
        val lastShownMs = preferences.lastShownMs()
        
        // Cooldown: at least 14 days between prompts
        val cooldownMs = 14.days.inWholeMilliseconds
        return (nowMs - lastShownMs) > cooldownMs
    }

    private fun show() {
        preferences.markShown(appClock.now())
        _showReviewBanner.value = true
    }
}
