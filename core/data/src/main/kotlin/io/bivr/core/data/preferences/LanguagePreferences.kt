package io.bivr.core.data.preferences

import io.bivr.core.data.repository.CardRepository

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Single source of truth for the two language axes the content engine cares about:
 *
 *  - **target (L2)** — the language being learned (the sentence shown on the card).
 *    Owned here, persisted. English is the pivot (`cards.phrase_en`); the rest come
 *    from `card_translations` (see [SUPPORTED_TARGETS]).
 *  - **native (L1)** — the learner's own language = the **interface** language.
 *    Delegated to [InterfaceLanguage] (AndroidX per-app locales) to avoid a second
 *    store. Note: the *content* crutch (translation/transcription) is Ukrainian-only
 *    in the data today, so changing this currently only re-skins the UI chrome — the
 *    seam is ready for per-native crutch data when it lands.
 *
 * The data layer reads [currentTarget] + [currentNative] to decide what to fetch
 * and cache. The local cache holds a single (target, native) pair, so switching
 * either axis triggers a fresh catalogue fetch (see `CardRepository`).
 */
@Singleton
class LanguagePreferences @Inject constructor(
    @ApplicationContext context: Context,
    private val interfaceLanguage: InterfaceLanguage,
) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _target = MutableStateFlow(
        prefs.getString(KEY_TARGET, null) ?: defaultTargetForSystem(),
    )

    init {
        ensureDistinct()
    }

    /** Active target (learning) language as a flow, for reactive observers. */
    val targetLanguage: StateFlow<String> = _target.asStateFlow()

    /** Learning languages the catalogue is available in. */
    val supportedTargets: List<String> = SUPPORTED_TARGETS

    /** Native (interface) languages, by their own autonym. */
    val supportedNatives: List<InterfaceLanguage.Option> get() = interfaceLanguage.supported

    /** ISO-ish code of the active learning language, e.g. "en". */
    fun currentTarget(): String = _target.value

    /** Switch the active learning language and persist it. No-op if unchanged. */
    fun setTarget(code: String) {
        val normalized = code.trim().lowercase()
        if (normalized.isBlank() || normalized == _target.value) return
        _target.value = normalized
        prefs.edit().putString(KEY_TARGET, normalized).apply()
    }

    /**
     * Concrete native (L1) language code for content fetch — never empty. When the
     * interface follows the system this resolves the device language, falling back
     * to [DEFAULT_NATIVE] if it isn't one we ship.
     */
    fun currentNative(): String {
        val tag = currentNativeTag()
        return if (tag.isNotBlank()) tag else systemNative()
    }

    /** What "follow system" resolves to for content — the device language if we
     *  ship it, else [DEFAULT_NATIVE]. Used to forbid an interface==study combo. */
    fun systemNative(): String {
        val system = Locale.getDefault().language.lowercase()
        return if (supportedNatives.any { it.tag == system }) system else DEFAULT_NATIVE
    }

    /**
     * Raw native tag for content + the picker — may be blank ("follow system").
     *
     * Read from our own prefs, NOT [AppCompatDelegate] — the locale read can lag a
     * just-applied change (and the activity recreate), which made content resolve to
     * the OLD interface language. Prefs are written synchronously in [setNative], so
     * content always sees the current choice. Falls back to the AppCompat locale once
     * for users who set a language before this prefs-backing existed (migration).
     */
    fun currentNativeTag(): String =
        prefs.getString(KEY_NATIVE, null) ?: interfaceLanguage.current()

    /** Human label (autonym) for a language [code], falling back to its upper-case code. */
    fun displayName(code: String): String =
        interfaceLanguage.supported.firstOrNull { it.tag == code }?.displayName
            ?: code.uppercase()

    /**
     * Switch the native (interface) language. Persists it for content resolution
     * (immediate, reliable) AND applies the AppCompat locale for the UI chrome
     * (recreates the activity). Blank = follow system.
     */
    fun setNative(tag: String) {
        val normalized = tag.trim().lowercase()
        prefs.edit().putString(KEY_NATIVE, normalized).apply()
        interfaceLanguage.set(normalized)
    }

    /**
     * Self-heal an invalid study==interface state (would make the "translation"
     * just repeat the studied phrase): nudge the study language to the first
     * supported one that differs. No-op when they already differ.
     */
    fun ensureDistinct() {
        val native = currentNative()
        if (currentTarget() == native) {
            SUPPORTED_TARGETS.firstOrNull { it != native }?.let { setTarget(it) }
        }
    }

    private fun defaultTargetForSystem(): String =
        if (systemNative() == DEFAULT_TARGET) FALLBACK_TARGET_FOR_ENGLISH else DEFAULT_TARGET

    companion object {
        /** Default learning language until the learner picks another. */
        const val DEFAULT_TARGET = "en"

        /** Fallback learning language when the interface itself resolves to English. */
        const val FALLBACK_TARGET_FOR_ENGLISH = "es"

        /** Default native (interface) language when the system locale isn't one we ship. */
        const val DEFAULT_NATIVE = "en"

        /** Learning languages the content is available in. English is the pivot
         *  (`cards.phrase_en`); the rest come from `card_translations`. */
        val SUPPORTED_TARGETS = listOf("en", "es", "de", "fr", "pl", "uk")

        private const val PREFS_NAME = "bivr_language_prefs"
        private const val KEY_TARGET = "target_language"
        private const val KEY_NATIVE = "native_language"
    }
}
