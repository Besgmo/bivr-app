package io.bivr.core.data.preferences

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The set of topics the learner has added to their daily task (the "+" on the
 * home topic cards). Words for a session are drawn from these topics, so adding
 * one grows the word count / time estimate; removing one shrinks it.
 *
 * Two-tier persistence: the live [topics] is a working **draft** you edit by
 * tapping cards — it lives in memory only. It's persisted to disk solely when
 * [commit] is called (on pressing Play). Closing the app before committing
 * discards the draft; the next launch reloads the last committed selection. So
 * a half-made selection never "sticks" until you actually start a session with
 * it.
 */
@Singleton
class SelectedTopics @Inject constructor(
    @ApplicationContext context: Context,
) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // The main topics added in Settings. These are persisted forever and fulfill the daily goal.
    private var _persistedMain: Set<String> =
        (prefs.getStringSet(KEY_MAIN_TOPICS, emptySet()) ?: emptySet()).toSet()

    // The extra topics added on the Home screen. These are persisted only until the session is played/reset.
    private var _persistedExtra: Set<String> =
        (prefs.getStringSet(KEY_EXTRA_TOPICS, emptySet()) ?: emptySet()).toSet()

    private val _mainTopics = MutableStateFlow(_persistedMain)
    val mainTopics: StateFlow<Set<String>> = _mainTopics.asStateFlow()

    private val _extraTopics = MutableStateFlow(_persistedExtra)
    val extraTopics: StateFlow<Set<String>> = _extraTopics.asStateFlow()

    fun currentMain(): Set<String> = _mainTopics.value
    fun currentExtra(): Set<String> = _extraTopics.value

    fun persistedExtra(): Set<String> = _persistedExtra

    fun toggleMainTopic(slug: String) {
        if (slug.isBlank()) return
        val cur = _mainTopics.value
        if (slug in cur) {
            _mainTopics.value = cur - slug
        } else {
            _mainTopics.value = cur + slug
        }
        // If it becomes a main topic, remove it from extra topics just in case
        if (slug in _mainTopics.value && slug in _extraTopics.value) {
            _extraTopics.value = _extraTopics.value - slug
        }
        commit()
    }

    fun toggleExtraTopic(slug: String) {
        if (slug.isBlank()) return
        if (slug in _persistedExtra) return
        val cur = _extraTopics.value
        if (slug in cur) {
            _extraTopics.value = cur - slug
        } else {
            _extraTopics.value = cur + slug
        }
    }

    fun commit() {
        _persistedMain = _mainTopics.value
        _persistedExtra = _extraTopics.value
        prefs.edit()
            .putStringSet(KEY_MAIN_TOPICS, _persistedMain)
            .putStringSet(KEY_EXTRA_TOPICS, _persistedExtra)
            .apply()
    }

    /**
     * Clear only the extra topics (used when advancing a day).
     */
    fun resetExtra() {
        val empty = emptySet<String>()
        _persistedExtra = empty
        _extraTopics.value = empty
        prefs.edit().putStringSet(KEY_EXTRA_TOPICS, empty).apply()
    }

    fun reset() {
        _persistedMain = emptySet()
        _persistedExtra = emptySet()
        _mainTopics.value = emptySet()
        _extraTopics.value = emptySet()
        prefs.edit().clear().apply()
    }

    companion object {
        private const val PREFS_NAME = "bivr_selected_topics"
        private const val KEY_MAIN_TOPICS = "topics" // kept as "topics" for backward compatibility
        private const val KEY_EXTRA_TOPICS = "extra_topics"
    }
}
