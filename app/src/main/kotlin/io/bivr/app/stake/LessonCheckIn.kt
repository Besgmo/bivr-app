package io.bivr.app.stake

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import io.bivr.core.data.preferences.GamePreferences
import io.bivr.core.chain.MaxCheckInWords
import io.bivr.core.chain.SprintStatus
import io.bivr.core.chain.StakePlan
import io.bivr.core.chain.Wallet
import io.bivr.core.chain.toCheckInWord
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** A word solved on this phone and not yet written to the chain. */
data class SolvedWord(val word: String, val atSec: Long)

/** Keeps solved words across app restarts. */
interface WordBox {
    fun load(): List<SolvedWord>
    fun save(words: List<SolvedWord>)
}

class PrefsWordBox @Inject constructor(
    @ApplicationContext context: Context,
) : WordBox {
    private val prefs = context.getSharedPreferences("bivr_lesson", Context.MODE_PRIVATE)

    override fun load(): List<SolvedWord> =
        prefs.getString(Key, "").orEmpty().lines().mapNotNull { line ->
            val at = line.substringBefore('\t').toLongOrNull() ?: return@mapNotNull null
            SolvedWord(line.substringAfter('\t'), at)
        }

    override fun save(words: List<SolvedWord>) {
        prefs.edit().putString(Key, words.joinToString("\n") { "${it.atSec}\t${it.word}" }).apply()
    }

    private companion object {
        const val Key = "words"
    }
}

/** How a try to check in ended. */
sealed interface CheckInOutcome {
    data object NotStaked : CheckInOutcome
    data class NeedMore(val have: Int, val need: Int) : CheckInOutcome
    data class Waiting(val opensAt: Long) : CheckInOutcome
    data class Sent(val words: Int) : CheckInOutcome
    data class Failed(val error: Throwable) : CheckInOutcome
}

/** Words one check-in needs: a short lesson in the demo, the daily goal otherwise. */
fun wordsNeeded(plan: StakePlan, dailyGoal: Int): Int =
    if (plan == StakePlan.Demo) DemoWords else dailyGoal.coerceIn(DemoWords, MaxCheckInWords)

private const val DemoWords = 3

/**
 * Turns finished lessons into check-ins. Every solved word lands in the
 * [WordBox]; once there are enough and the sprint's window is open, they are
 * written to the realm. What could not be sent is tried again later.
 */
@Singleton
class LessonCheckIn(
    private val box: WordBox,
    private val wallet: Wallet,
    private val chain: StakeChain,
    private val dailyGoal: () -> Int,
    private val nowSec: () -> Long,
) {
    @Inject
    constructor(
        box: WordBox,
        wallet: Wallet,
        chain: StakeChain,
        preferences: GamePreferences,
        // Real time, never the app's dev clock: the chain keeps its own.
    ) : this(box, wallet, chain, { preferences.dailyWordGoal.value }, { System.currentTimeMillis() / 1000 })

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sending = Mutex()
    private val lock = Any()

    private val _collected = MutableStateFlow(box.load().size)

    /** Words waiting for the next check-in. */
    val collected: StateFlow<Int> = _collected.asStateFlow()

    private val _sent = MutableSharedFlow<Int>(extraBufferCapacity = 1)

    /** Emits the word count each time a check-in lands. */
    val sent: SharedFlow<Int> = _sent.asSharedFlow()

    /** Records a solved word and checks in when that completes a lesson. */
    fun onWordSolved(word: String) {
        if (remember(word)) scope.launch { trySend() }
    }

    /** Adds [word] to the box; false when the realm could not accept it. */
    fun remember(word: String): Boolean {
        val clean = toCheckInWord(word) ?: return false
        update { words ->
            words.filterNot { it.word.equals(clean, ignoreCase = true) } + SolvedWord(clean, nowSec())
        }
        return true
    }

    /** Forgets everything: a new sprint starts with an empty lesson. */
    fun clear() = update { emptyList() }

    suspend fun trySend(): CheckInOutcome = sending.withLock {
        try {
            send()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            CheckInOutcome.Failed(e)
        }
    }

    private suspend fun send(): CheckInOutcome {
        val address = wallet.address.value ?: return CheckInOutcome.NotStaked
        // Not even the shortest lesson is done: no reason to ask the chain.
        if (box.load().size < DemoWords) return CheckInOutcome.NeedMore(box.load().size, DemoWords)

        val sprint = chain.sprint(address) ?: return CheckInOutcome.NotStaked
        val now = nowSec()
        if (sprint.status != SprintStatus.Active || sprint.endsAt <= now) return CheckInOutcome.NotStaked

        val maxAge = if (sprint.plan == StakePlan.Demo) DemoMaxAgeSec else MonthMaxAgeSec
        update { words -> words.filter { now - it.atSec <= maxAge } }
        val words = box.load()
        val need = wordsNeeded(sprint.plan, dailyGoal())
        if (words.size < need) return CheckInOutcome.NeedMore(words.size, need)
        if (!sprint.windowOpen(now)) return CheckInOutcome.Waiting(sprint.opensAt)

        val key = wallet.key() ?: return CheckInOutcome.NotStaked
        val batch = words.takeLast(MaxCheckInWords)
        chain.checkIn(key, sprint.plan, batch.map { it.word })
        update { current -> current - batch.toSet() }
        _sent.tryEmit(batch.size)
        return CheckInOutcome.Sent(batch.size)
    }

    private fun update(change: (List<SolvedWord>) -> List<SolvedWord>) = synchronized(lock) {
        val words = change(box.load()).takeLast(BoxSize)
        box.save(words)
        _collected.value = words.size
    }

    private companion object {
        const val BoxSize = 24
        const val DemoMaxAgeSec = 600L
        const val MonthMaxAgeSec = 36 * 3_600L
    }
}
