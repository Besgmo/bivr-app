package io.bivr.core.data.repository

import io.bivr.core.data.preferences.LanguagePreferences
import io.bivr.core.model.GameplayConfig
import io.bivr.core.database.dao.CardCacheDao
import io.bivr.core.database.entities.CardCacheEntity
import io.bivr.core.model.Card
import io.bivr.core.model.CardBundle
import io.bivr.core.model.CardLocalizer
import io.bivr.core.network.supabase.CardsRemoteDataSource
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Offline-first source of [Card]s for the mini-game.
 *
 * The cache stores language-neutral [CardBundle]s (every language at once), so the
 * active study + interface languages are applied at READ time via [CardLocalizer] —
 * switching either language just re-resolves the cache, no network call needed.
 *
 *  - [getCards] returns the cache resolved for the current languages; if the cache
 *    is empty it fetches once (with retries) before resolving.
 *  - [syncDeltas] is the cheap background sync: probes `(id, image_version)`, diffs
 *    against the cache, and re-fetches only the changed bundles.
 *  - [refresh] is the hard "wipe + refetch" for the manual test button.
 *
 * Image caching is handled separately by Coil's built-in disk cache.
 */
@Singleton
class CardRepository @Inject constructor(
    private val remote: CardsRemoteDataSource,
    private val dao: CardCacheDao,
    private val languagePrefs: LanguagePreferences,
    private val cacheState: ContentCacheState,
) {

    /** Serializes full catalogue downloads so a background prefetch and an
     *  in-game load don't wipe+refetch at the same time (double network / a reader
     *  catching the cache mid-clear). */
    private val fetchMutex = Mutex()

    /** The active language set (study + interface) the cache should hold. */
    private fun activeLanguages(): List<String> =
        listOf(languagePrefs.currentTarget(), languagePrefs.currentNative())
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .distinct()

    /**
     * Cards resolved for the current study + interface languages. Serves the Room
     * cache when it already holds the active language set; otherwise (cache empty
     * OR a language was switched) wipes and refetches the catalogue for the new
     * languages — with retries + backoff so a slow cold start doesn't leave the UI
     * empty. Throws on total failure so the caller can stay in Loading and retry.
     */
    suspend fun getCards(): List<Card> {
        val languages = activeLanguages()
        val wantSig = cacheState.signatureOf(languages)
        val cached = dao.loadAll()
        if (cached.isNotEmpty() && cacheState.cachedSignature() == wantSig) {
            return resolve(cached.map { it.toBundle() })
        }

        var lastError: Throwable? = null
        val retries = GameplayConfig.Network.FetchRetries
        repeat(retries) { attempt ->
            val result = runCatching { fetchAndCacheAll(languages) }
            result.getOrNull()?.let { if (it.isNotEmpty()) return resolve(it) }
            lastError = result.exceptionOrNull()
            if (attempt < retries - 1) {
                delay(GameplayConfig.Network.RetryBackoffMs * (attempt + 1))
            }
        }
        throw lastError ?: IllegalStateException("Card catalogue is empty")
    }

    /** Hard refresh: clears the cache and re-pulls every bundle for the active languages. */
    suspend fun refresh(): List<Card> = resolve(fetchAndCacheAll(activeLanguages()))

    /**
     * Cheap delta-sync. Returns the set of card ids that actually changed (new +
     * updated + deleted) so callers can decide whether to push a UI update. Won't
     * touch rows whose `image_version` matches what's cached.
     *
     * @param currentCardId the card currently visible — fetched first so the user
     *   sees its update without waiting for the rest of the catalogue.
     */
    suspend fun syncDeltas(currentCardId: String?): SyncResult {
        val languages = activeLanguages()
        val remoteVersions = remote.fetchVersions()
        val localVersions = dao.loadVersions().associate { it.id to it.imageVersion }
        // Translation freshness: card_translations edits (new transcriptions /
        // translations) don't bump image_version, so we also diff the per-card max
        // updated_at — comparing the SERVER stamp we cached to the current server
        // stamp (no device-clock involvement, so clock skew can't false-trigger).
        val remoteStamps = remote.fetchTranslationStamps(languages)
        val localStamps = dao.loadTranslationStamps().associate { it.id to it.translationsStamp }

        // Stale = remote image version differs OR a translation was updated since
        // we cached it (or the row is missing locally).
        val staleIds = remoteVersions
            .filter { (id, remoteV) ->
                localVersions[id] != remoteV ||
                    (remoteStamps[id] ?: 0L) > (localStamps[id] ?: 0L)
            }
            .keys

        // Removed = local has it but remote doesn't anymore.
        val removedIds = localVersions.keys - remoteVersions.keys

        if (staleIds.isEmpty() && removedIds.isEmpty()) {
            return SyncResult(updatedIds = emptySet(), removedIds = emptySet())
        }

        val now = System.currentTimeMillis()

        if (removedIds.isNotEmpty()) dao.deleteByIds(removedIds)

        // Pull the current card first so its update lands ASAP.
        val priorityId = currentCardId?.takeIf { it in staleIds }
        if (priorityId != null) {
            remote.fetchById(priorityId, languages)?.let { bundle ->
                dao.upsert(CardCacheEntity.fromBundle(bundle, now))
            }
        }

        // Then the rest in a single batched request.
        val remainingIds = staleIds - (priorityId?.let { setOf(it) } ?: emptySet())
        if (remainingIds.isNotEmpty()) {
            val fresh = remote.fetchByIds(remainingIds, languages)
            dao.upsertAll(fresh.map { CardCacheEntity.fromBundle(it, now) })
        }

        return SyncResult(updatedIds = staleIds, removedIds = removedIds)
    }

    /** Resolve raw bundles into game cards for the currently selected languages. */
    private fun resolve(bundles: List<CardBundle>): List<Card> {
        val study = languagePrefs.currentTarget()
        val interfaceLang = languagePrefs.currentNative()
        android.util.Log.d(
            "BivrLang",
            "resolve study=$study interface=$interfaceLang " +
                "firstCardLangs=${bundles.firstOrNull()?.translations?.keys}",
        )
        return bundles.map { CardLocalizer.resolve(it, study, interfaceLang) }
    }

    private suspend fun fetchAndCacheAll(languages: List<String>): List<CardBundle> =
        fetchMutex.withLock {
            // Another caller may have just filled the cache for these languages while
            // we waited on the lock — reuse it instead of downloading again.
            val want = cacheState.signatureOf(languages)
            val existing = dao.loadAll()
            if (existing.isNotEmpty() && cacheState.cachedSignature() == want) {
                return@withLock existing.map { it.toBundle() }
            }
            val fresh = remote.fetchAll(languages)
            val now = System.currentTimeMillis()
            dao.upsertAll(fresh.map { CardCacheEntity.fromBundle(it, now) })
            // Stamp which languages the cache now holds so a later switch refetches.
            cacheState.setCachedSignature(want)
            fresh
        }

    data class SyncResult(
        val updatedIds: Set<String>,
        val removedIds: Set<String>,
    ) {
        val isAnythingChanged: Boolean
            get() = updatedIds.isNotEmpty() || removedIds.isNotEmpty()
    }
}
