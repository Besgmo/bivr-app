package io.bivr.core.data.preferences

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import io.bivr.core.model.GameplayConfig
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Singleton
class GamePreferences @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _dailyWordGoal = MutableStateFlow(
        prefs.getInt(KEY_DAILY_WORD_GOAL, GameplayConfig.Session.DailyNewWordGoal)
    )
    val dailyWordGoal: StateFlow<Int> = _dailyWordGoal.asStateFlow()

    private val _maxCefrLevel = MutableStateFlow(
        prefs.getString(KEY_MAX_CEFR_LEVEL, "C2") ?: "C2"
    )
    val maxCefrLevel: StateFlow<String> = _maxCefrLevel.asStateFlow()

    private val _useNewHomeDesign = MutableStateFlow(
        prefs.getBoolean(KEY_USE_NEW_HOME_DESIGN, false)
    )
    val useNewHomeDesign: StateFlow<Boolean> = _useNewHomeDesign.asStateFlow()

    private val _onboardingCompleted = MutableStateFlow(
        prefs.getBoolean(KEY_ONBOARDING_COMPLETED, false)
    )
    val onboardingCompleted: StateFlow<Boolean> = _onboardingCompleted.asStateFlow()

    /** Start time of the finished sprint whose result screen was dismissed, so
     *  it appears once per sprint. */
    private val _seenResult = MutableStateFlow(prefs.getLong(KEY_SEEN_RESULT, 0L))
    val seenResult: StateFlow<Long> = _seenResult.asStateFlow()

    fun setSeenResult(sprintStartedAt: Long) {
        _seenResult.value = sprintStartedAt
        prefs.edit().putLong(KEY_SEEN_RESULT, sprintStartedAt).apply()
    }

    /** Id of the stake plan picked last: "month" or "demo". */
    fun stakePlan(): String = prefs.getString(KEY_STAKE_PLAN, "month") ?: "month"

    fun setStakePlan(plan: String) {
        prefs.edit().putString(KEY_STAKE_PLAN, plan).apply()
    }

    /** True once the pre-game staking sheet was skipped; staking resets it. */
    private val _stakeGateSkipped = MutableStateFlow(prefs.getBoolean(KEY_GATE_SKIPPED, false))
    val stakeGateSkipped: StateFlow<Boolean> = _stakeGateSkipped.asStateFlow()

    fun setStakeGateSkipped(skipped: Boolean) {
        _stakeGateSkipped.value = skipped
        prefs.edit().putBoolean(KEY_GATE_SKIPPED, skipped).apply()
    }

    fun setDailyWordGoal(goal: Int) {
        _dailyWordGoal.value = goal
        prefs.edit().putInt(KEY_DAILY_WORD_GOAL, goal).apply()
    }

    fun setMaxCefrLevel(level: String) {
        _maxCefrLevel.value = level
        prefs.edit().putString(KEY_MAX_CEFR_LEVEL, level).apply()
    }

    fun setUseNewHomeDesign(useNew: Boolean) {
        _useNewHomeDesign.value = useNew
        prefs.edit().putBoolean(KEY_USE_NEW_HOME_DESIGN, useNew).apply()
    }

    fun setOnboardingCompleted(completed: Boolean) {
        _onboardingCompleted.value = completed
        prefs.edit().putBoolean(KEY_ONBOARDING_COMPLETED, completed).apply()
    }

    companion object {
        private const val PREFS_NAME = "bivr_game_prefs"
        private const val KEY_DAILY_WORD_GOAL = "daily_word_goal"
        private const val KEY_MAX_CEFR_LEVEL = "max_cefr_level"
        private const val KEY_USE_NEW_HOME_DESIGN = "use_new_home_design"
        private const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
        private const val KEY_SEEN_RESULT = "seen_result_start"
        private const val KEY_GATE_SKIPPED = "stake_gate_skipped"
        private const val KEY_STAKE_PLAN = "stake_plan"
    }
}
