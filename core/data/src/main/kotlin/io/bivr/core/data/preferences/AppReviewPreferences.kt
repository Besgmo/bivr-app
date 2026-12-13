package io.bivr.core.data.preferences

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppReviewPreferences @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun lastShownMs(): Long = prefs.getLong(KEY_LAST_SHOWN, 0L)

    fun markShown(nowMs: Long) {
        prefs.edit().putLong(KEY_LAST_SHOWN, nowMs).apply()
    }

    fun hasReviewed(): Boolean = prefs.getBoolean(KEY_HAS_REVIEWED, false)

    fun markReviewed() {
        prefs.edit().putBoolean(KEY_HAS_REVIEWED, true).apply()
    }

    fun reset() = prefs.edit().clear().apply()

    private companion object {
        const val PREFS_NAME = "bivr_app_review"
        const val KEY_LAST_SHOWN = "last_shown_ms"
        const val KEY_HAS_REVIEWED = "has_reviewed"
    }
}
