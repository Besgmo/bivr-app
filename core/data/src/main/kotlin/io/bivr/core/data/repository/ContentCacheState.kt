package io.bivr.core.data.repository

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Remembers which language set the local card cache was last filled for. The cache
 * holds only the active languages (study + interface); when the active set changes,
 * the [signature] no longer matches and `CardRepository` wipes + refetches the
 * catalogue for the new languages.
 */
@Singleton
class ContentCacheState @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Canonical signature for a language set — order-independent. */
    fun signatureOf(languages: Collection<String>): String =
        languages.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSortedSet().joinToString(",")

    /** The language signature the cache currently holds, or empty if never filled. */
    fun cachedSignature(): String = prefs.getString(KEY_SIGNATURE, "") ?: ""

    fun setCachedSignature(signature: String) {
        prefs.edit().putString(KEY_SIGNATURE, signature).apply()
    }

    companion object {
        private const val PREFS_NAME = "bivr_content_cache"
        private const val KEY_SIGNATURE = "cached_languages"
    }
}
