package io.bivr.core.achievements

import io.bivr.core.achievements.catalog.AchievementCatalog
import io.bivr.core.achievements.catalog.AppIconCatalog
import io.bivr.core.achievements.model.Achievement
import io.bivr.core.achievements.model.AchievementState
import io.bivr.core.achievements.model.AppIcon
import io.bivr.core.achievements.orchestrator.AchievementOrchestrator
import io.bivr.core.database.dao.AchievementDao
import io.bivr.core.database.entities.AchievementEntity
import io.bivr.core.model.CefrLevel
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Public face of the achievements subsystem — the only type the app wires to.
 *
 *  - [evaluate] is called after meaningful game progress: it builds a snapshot,
 *    runs the orchestrator, persists any new unlocks and returns them so the
 *    frontend can fire unlock overlays.
 *  - [states] powers the achievements page (full list + progress).
 *  - [observeUnlockedIds] / [observeAvailableIcons] are reactive streams for
 *    badges and the icon picker.
 *  - icon selection is delegated to [AppIconManager], gated by what's unlocked.
 */
@Singleton
class AchievementRepository @Inject constructor(
    private val orchestrator: AchievementOrchestrator,
    private val snapshotProvider: AchievementSnapshotProvider,
    private val achievementDao: AchievementDao,
    private val appIconManager: AppIconManager,
) {

    /** Reactive set of unlocked achievement ids. */
    fun observeUnlockedIds(): Flow<Set<String>> =
        achievementDao.observe().map { rows -> rows.map { it.id }.toSet() }

    /** Reactive map of unlocked achievement id → when it was earned (epoch ms). */
    fun observeUnlockedAt(): Flow<Map<String, Long>> =
        achievementDao.observe().map { rows -> rows.associate { it.id to it.unlockedAt } }

    /** Reactive list of launcher icons the learner may switch to (default +
     *  any whose unlocking achievement is unlocked). */
    fun observeAvailableIcons(): Flow<List<AppIcon>> =
        achievementDao.observe().map { rows -> availableIcons(rows.map { it.id }.toSet()) }

    /**
     * Re-evaluate all achievements against the current state. Persists newly
     * crossed ones and returns them (newest crossings) for unlock overlays.
     */
    suspend fun evaluate(currentLevel: CefrLevel?): List<Achievement> {
        val snapshot = snapshotProvider.build(currentLevel)
        val existing = achievementDao.loadAll().associate { it.id to it.unlockedAt }
        val evaluation = orchestrator.evaluate(snapshot, existing)

        if (evaluation.newlyUnlocked.isNotEmpty()) {
            val now = System.currentTimeMillis()
            achievementDao.insertAll(
                evaluation.newlyUnlocked.map { AchievementEntity(it.id, now) },
            )
        }
        return evaluation.newlyUnlocked
    }

    /** Full achievement list with unlocked flags + progress — for the page. */
    suspend fun states(currentLevel: CefrLevel?): List<AchievementState> {
        val snapshot = snapshotProvider.build(currentLevel)
        val existing = achievementDao.loadAll().associate { it.id to it.unlockedAt }
        return orchestrator.evaluate(snapshot, existing).states
    }

    /** The currently active launcher icon. */
    fun activeIcon(): AppIcon = appIconManager.current()

    /**
     * Switch the launcher icon. No-ops and returns false if the icon isn't
     * unlocked yet. The actual system flip is best-effort (see [AppIconManager]).
     */
    suspend fun setActiveIcon(iconId: String): Boolean {
        val unlockedIds = achievementDao.loadAll().map { it.id }.toSet()
        val icon = availableIcons(unlockedIds).firstOrNull { it.id == iconId } ?: return false
        appIconManager.setActive(icon)
        return true
    }

    /** Dev tool: apply a launcher icon directly, bypassing the unlock gate, so
     *  every icon can be previewed on the home screen without earning it. */
    fun forceApplyIcon(iconId: String) {
        val icon = AppIconCatalog.byId(iconId) ?: return
        appIconManager.setActive(icon)
    }

    /** Wipe unlocked achievements — dev "reset all progress" path. */
    suspend fun reset() = achievementDao.clear()

    /** Dev tool: artificially unlock specific achievements. */
    suspend fun forceUnlock(ids: Set<String>) {
        val now = System.currentTimeMillis()
        achievementDao.insertAll(ids.map { AchievementEntity(it, now) })
    }

    /** Dev tool: forcibly re-lock specific achievements. */
    suspend fun revokeUnlock(ids: Set<String>) {
        // Since we don't have a direct deleteByIds in the dao (probably), 
        // we'll load all, filter out the revoked ones, clear and re-insert.
        val existing = achievementDao.loadAll()
        val remaining = existing.filter { it.id !in ids }
        achievementDao.clear()
        achievementDao.insertAll(remaining)
    }

    private fun availableIcons(unlockedAchievementIds: Set<String>): List<AppIcon> {
        val unlockedIconIds = AchievementCatalog.all
            .filter { it.id in unlockedAchievementIds }
            .mapNotNull { it.unlocksIconId }
            .toSet()
        return AppIconCatalog.all.filter { it.isDefault || it.id in unlockedIconIds }
    }
}
