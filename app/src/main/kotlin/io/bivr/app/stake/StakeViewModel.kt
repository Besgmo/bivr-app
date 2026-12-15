package io.bivr.app.stake

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.bivr.core.data.preferences.GamePreferences
import io.bivr.core.data.repository.MiniGameProgressRepository
import io.bivr.core.analytics.AnalyticsLogger
import io.bivr.core.chain.GnoError
import io.bivr.core.chain.PoolInfo
import io.bivr.core.chain.SprintInfo
import io.bivr.core.chain.SprintStatus
import io.bivr.core.chain.StakePlan
import io.bivr.core.chain.Wallet
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The chain action in flight. */
enum class StakeAction { Joining, CheckingIn, Quitting, Claiming, Sending }

/** Why the last read or action failed. */
sealed interface StakeError {
    data object Network : StakeError
    data object NotEnoughCoins : StakeError

    /** The realm's own words. */
    data class Refused(val reason: String) : StakeError
}

/** Something worth telling the learner once. Amounts are ugnot. */
sealed interface StakeEvent {
    data object Joined : StakeEvent
    data object CheckedIn : StakeEvent
    data class Quit(val returned: Long) : StakeEvent
    data class Claimed(val amount: Long) : StakeEvent
    data class Sent(val amount: Long) : StakeEvent
}

/** A finished sprint to celebrate, with the learning totals behind it. */
@Immutable
data class SprintResult(val sprint: SprintInfo, val wordsLearned: Int)

@Immutable
data class StakeUiState(
    val phase: StakePhase = StakePhase.Loading,
    val address: String? = null,
    val balance: Long = 0,
    /** The plan picked for the next stake. */
    val plan: StakePlan = StakePlan.Month,
    val pools: List<PoolInfo> = emptyList(),
    /** Words solved and waiting for the next check-in. */
    val collected: Int = 0,
    val wordsNeeded: Int = 3,
    val refreshing: Boolean = false,
    val busy: StakeAction? = null,
    val error: StakeError? = null,
    val gateSkipped: Boolean = false,
    val result: SprintResult? = null,
    /** The wallet has had a sprint before, so a new join needs a smaller reserve. */
    val joinedBefore: Boolean = false,
) {
    val sprint: SprintInfo?
        get() = when (phase) {
            is StakePhase.Active -> phase.sprint
            is StakePhase.Claimable -> phase.sprint
            else -> null
        }

    /** Rules and totals of the pool in view: the sprint's, else the picked one. */
    val pool: PoolInfo?
        get() {
            val shown = sprint?.plan ?: plan
            return pools.firstOrNull { it.plan == shown }
        }

    /** True when tapping Play should offer a stake first. */
    val offersStake: Boolean
        get() = !gateSkipped &&
            (phase == StakePhase.NoWallet || phase == StakePhase.NeedsCoins || phase == StakePhase.Joinable)
}

@HiltViewModel
class StakeViewModel @Inject constructor(
    private val chain: StakeChain,
    private val wallet: Wallet,
    private val lesson: LessonCheckIn,
    private val preferences: GamePreferences,
    private val progress: MiniGameProgressRepository,
    private val analytics: AnalyticsLogger,
) : ViewModel() {

    private val _state = MutableStateFlow(
        StakeUiState(
            address = wallet.address.value,
            plan = StakePlan.of(preferences.stakePlan()),
            phase = if (wallet.address.value == null) StakePhase.NoWallet else StakePhase.Loading,
        ),
    )
    val state: StateFlow<StakeUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<StakeEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<StakeEvent> = _events.asSharedFlow()

    private var loading: Job? = null

    init {
        viewModelScope.launch {
            lesson.collected.collect { count -> _state.update { it.copy(collected = count) } }
        }
        viewModelScope.launch {
            preferences.dailyWordGoal.collect { _state.update { it.withWordsNeeded() } }
        }
        viewModelScope.launch {
            preferences.stakeGateSkipped.collect { skipped -> _state.update { it.copy(gateSkipped = skipped) } }
        }
        viewModelScope.launch {
            lesson.sent.collect {
                _events.tryEmit(StakeEvent.CheckedIn)
                refresh()
            }
        }
        refresh()
    }

    /** Reads the chain again. Failures keep what is already on screen. */
    fun refresh() {
        loading?.cancel()
        loading = viewModelScope.launch { load() }
    }

    /** Sends a finished lesson whose window has opened since it was solved. */
    fun sendPendingLesson() {
        viewModelScope.launch { lesson.trySend() }
    }

    fun createWallet() {
        val created = runCatching { wallet.create() }.getOrNull() ?: return
        analytics.logEvent("wallet_created")
        _state.update { it.copy(address = created.address, phase = StakePhase.Loading, error = null) }
        refresh()
    }

    fun setPlan(plan: StakePlan) {
        preferences.setStakePlan(plan.id)
        _state.update { it.copy(plan = plan, error = null).withWordsNeeded() }
    }

    fun skipGate() = preferences.setStakeGateSkipped(true)

    fun join(stakeUgnot: Long) {
        val plan = _state.value.plan
        act(StakeAction.Joining) { key ->
            chain.join(key, plan, stakeUgnot)
            lesson.clear()
            preferences.setStakeGateSkipped(false)
            analytics.logEvent("stake_joined", mapOf("plan" to plan.id, "ugnot" to stakeUgnot))
            StakeEvent.Joined
        }
    }

    fun checkInNow() {
        if (_state.value.busy != null) return
        _state.update { it.copy(busy = StakeAction.CheckingIn, error = null) }
        viewModelScope.launch {
            val outcome = lesson.trySend()
            _state.update {
                it.copy(
                    busy = null,
                    error = (outcome as? CheckInOutcome.Failed)?.let { failed -> describe(failed.error) },
                )
            }
            refresh()
        }
    }

    fun quit() {
        val sprint = _state.value.sprint ?: return
        val returned = sprint.left - quitFee(sprint, _state.value.pool)
        act(StakeAction.Quitting) { key ->
            chain.quit(key, sprint.plan)
            analytics.logEvent("stake_quit")
            StakeEvent.Quit(returned)
        }
    }

    fun claim() {
        val sprint = _state.value.result?.sprint?.takeIf { it.waitsForClaim }
            ?: _state.value.sprint ?: return
        act(StakeAction.Claiming) { key ->
            chain.claim(key, sprint.plan)
            analytics.logEvent("stake_claimed")
            // The result screen stays up, now showing what was paid.
            _state.update { state ->
                state.copy(
                    result = state.result?.copy(
                        sprint = state.result.sprint.copy(claimed = true, payout = sprint.claimable),
                    ),
                )
            }
            StakeEvent.Claimed(sprint.claimable)
        }
    }

    /** Sends coins out of the app's wallet; [ugnot] null means all of them. */
    fun withdraw(to: String, ugnot: Long?) {
        val balance = _state.value.balance
        act(StakeAction.Sending) { key ->
            val amount = ugnot ?: run {
                // Everything but the fee; the little extra covers its rounding.
                val fee = chain.transferFee(key, to, (balance / 2).coerceAtLeast(1))
                balance - fee - SendCushionUgnot
            }
            if (amount <= 0) throw GnoError.NotEnoughCoins()
            chain.transfer(key, to, amount)
            analytics.logEvent("wallet_sent")
            StakeEvent.Sent(amount)
        }
    }

    fun dismissResult() {
        _state.value.result?.let { preferences.setSeenResult(it.sprint.startedAt) }
        _state.update { it.copy(result = null) }
    }

    private fun act(action: StakeAction, block: suspend (io.bivr.core.chain.GnoKey) -> StakeEvent) {
        if (_state.value.busy != null) return
        val key = wallet.key() ?: return
        _state.update { it.copy(busy = action, error = null) }
        viewModelScope.launch {
            try {
                val event = block(key)
                _state.update { it.copy(busy = null) }
                _events.tryEmit(event)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(busy = null, error = describe(e)) }
            }
            refresh()
        }
    }

    private suspend fun load() {
        val address = wallet.address.value
        _state.update { it.copy(refreshing = true) }
        try {
            val (pools, balance, sprint) = coroutineScope {
                val pools = async { chain.pools() }
                val balance = async { address?.let { chain.balance(it) } ?: 0L }
                val sprint = async { address?.let { chain.sprint(it) } }
                Triple(pools.await(), balance.await(), sprint.await())
            }
            val result = resultFor(sprint)
            _state.update { state ->
                val minStake = pools.firstOrNull { it.plan == state.plan }?.minStake ?: DefaultMinStake
                state.copy(
                    phase = stakePhase(address != null, balance, sprint, minStake),
                    address = address,
                    balance = balance,
                    joinedBefore = sprint != null,
                    pools = pools,
                    refreshing = false,
                    // A good read clears a stale network error, not a refusal.
                    error = state.error.takeUnless { it == StakeError.Network },
                    result = result ?: state.result,
                ).withWordsNeeded()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { state ->
                state.copy(
                    phase = if (state.phase == StakePhase.Loading) StakePhase.Offline else state.phase,
                    refreshing = false,
                    error = describe(e),
                )
            }
        }
    }

    private suspend fun resultFor(sprint: SprintInfo?): SprintResult? {
        if (sprint == null || sprint.status != SprintStatus.Finished) return null
        if (sprint.startedAt == preferences.seenResult.value) return null
        return SprintResult(
            sprint = sprint,
            wordsLearned = runCatching { progress.learnedWords().size }.getOrDefault(0),
        )
    }

    private fun StakeUiState.withWordsNeeded(): StakeUiState =
        copy(wordsNeeded = wordsNeeded(sprint?.plan ?: plan, preferences.dailyWordGoal.value))

    private fun describe(error: Throwable): StakeError = when (error) {
        is GnoError.NotEnoughCoins -> StakeError.NotEnoughCoins
        is GnoError.Rejected -> StakeError.Refused(error.reason)
        else -> StakeError.Network
    }

    private companion object {
        const val DefaultMinStake = 100_000L
        const val SendCushionUgnot = 1_000L
    }
}
