package io.bivr.core.data.preferences

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The **interface** language (UI chrome: buttons, titles, settings, achievements).
 * This is also the **native (L1)** axis of the content engine — [LanguagePreferences]
 * delegates to it, so the UI language and the card explanation/translation language
 * are one and the same choice.
 *
 * Thin wrapper over AndroidX per-app locales: AppCompat owns persistence
 * (`autoStoreLocales` in the manifest) and recreates activities on change, so
 * this class is stateless. An empty locale list means "follow the system".
 */
@Singleton
class InterfaceLanguage @Inject constructor() {

    /** A selectable UI language; shown by its own autonym. */
    data class Option(val tag: String, val displayName: String)

    /** Tag used by the picker's "system default" entry. */
    val systemTag: String = ""

    /** Supported interface languages, in display order (English is base default). */
    val supported: List<Option> = listOf(
        Option("en", "English"),
        Option("uk", "Українська"),
        Option("es", "Español"),
        Option("de", "Deutsch"),
        Option("fr", "Français"),
        Option("pl", "Polski"),
    )

    /** Active interface-language tag, or [systemTag] (empty) when following the system. */
    fun current(): String {
        val locales = AppCompatDelegate.getApplicationLocales()
        return if (locales.isEmpty) systemTag else locales[0]?.language ?: systemTag
    }

    /** Set the interface language; pass [systemTag] (empty) to follow the system. */
    fun set(tag: String) {
        val list =
            if (tag.isBlank()) LocaleListCompat.getEmptyLocaleList()
            else LocaleListCompat.forLanguageTags(tag)
        AppCompatDelegate.setApplicationLocales(list)
    }
}
