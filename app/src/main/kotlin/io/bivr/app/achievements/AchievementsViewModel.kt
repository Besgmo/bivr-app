package io.bivr.app.achievements

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.bivr.core.achievements.AchievementRepository
import io.bivr.core.achievements.catalog.AchievementCatalog
import io.bivr.core.achievements.catalog.AppIconCatalog
import io.bivr.core.achievements.model.Achievement
import io.bivr.core.achievements.model.AppIcon
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Backs the achievements page. Reads the (backend) achievements subsystem:
 * which achievements are unlocked, which launcher icons are available, and the
 * currently active icon — exposing the static catalogs so the screen can render
 * placeholders for the not-yet-illustrated achievements.
 */
@HiltViewModel
class AchievementsViewModel @Inject constructor(
    private val repo: AchievementRepository,
) : ViewModel() {

    /** Full catalog (placeholder art for now) + which are unlocked. */
    val catalog: List<Achievement> = AchievementCatalog.all
    val icons: List<AppIcon> = AppIconCatalog.all

    val unlockedIds: StateFlow<Set<String>> = repo.observeUnlockedIds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    /** Unlocked achievement id → epoch-ms when earned, for the detail modal. */
    val unlockedAt: StateFlow<Map<String, Long>> = repo.observeUnlockedAt()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** Ids of launcher icons the learner has unlocked (incl. the default). */
    val unlockedIconIds: StateFlow<Set<String>> = repo.observeAvailableIcons()
        .map { list -> list.map { it.id }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), setOf(AppIconCatalog.default.id))

    private val _activeIconId = MutableStateFlow(repo.activeIcon().id)
    val activeIconId: StateFlow<String> = _activeIconId

    /** Switch the launcher icon (no-op if not unlocked). */
    fun selectIcon(iconId: String) {
        viewModelScope.launch {
            if (repo.setActiveIcon(iconId)) _activeIconId.value = iconId
        }
    }

    /** "What to do to unlock this icon" — the (localized) description resource of
     *  the achievement that unlocks it, or null for the always-available default.
     *  Resolved with `stringResource(...)` at the UI edge. */
    fun unlockHintFor(iconId: String): Int? =
        AchievementCatalog.all.firstOrNull { it.unlocksIconId == iconId }?.descriptionRes
}
