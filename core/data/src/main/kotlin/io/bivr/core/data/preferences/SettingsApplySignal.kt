package io.bivr.core.data.preferences

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Broadcast for "the user pressed Apply in settings".
 *
 * The game ViewModels can't react to the profile table alone: pressing Apply
 * with unchanged dropdown values writes identical rows, so a value-diff guard
 * never fires — yet the press also resets all progress, which absolutely must
 * rebuild both game queues. This signal makes the button press itself the
 * trigger, regardless of whether any profile field changed.
 *
 * [applies] starts at 0; every [notifyApplied] bumps it. Collectors that
 * already load once on startup should `drop(1)` to skip the initial value.
 */
@Singleton
class SettingsApplySignal @Inject constructor() {
    private val _applies = MutableStateFlow(0)
    val applies: StateFlow<Int> = _applies.asStateFlow()

    fun notifyApplied() {
        _applies.value++
    }
}
