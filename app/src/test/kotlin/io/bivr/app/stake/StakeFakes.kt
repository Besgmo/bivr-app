package io.bivr.app.stake

import io.bivr.core.chain.CheckInEntry
import io.bivr.core.chain.GnoKey
import io.bivr.core.chain.PoolInfo
import io.bivr.core.chain.SprintInfo
import io.bivr.core.chain.SprintStatus
import io.bivr.core.chain.StakePlan
import io.bivr.core.chain.Wallet
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

const val Gnot = 1_000_000L

fun pool(plan: StakePlan) = PoolInfo(
    plan = plan,
    lengthSec = if (plan == StakePlan.Demo) 600 else 30 * 86_400,
    cooldownSec = if (plan == StakePlan.Demo) 60 else 12 * 3_600,
    windowSec = if (plan == StakePlan.Demo) 180 else 36 * 3_600,
    minStake = Gnot,
    maxStake = 5 * Gnot,
    penaltyBps = 500,
    floorBps = 5_000,
    quitFeeBps = 1_500,
    bonusFeeBps = 1_500,
    staked = 0,
    lost = 0,
    active = 0,
    finished = 0,
)

fun sprint(
    plan: StakePlan = StakePlan.Demo,
    status: SprintStatus = SprintStatus.Active,
    claimed: Boolean = false,
    stake: Long = 5 * Gnot,
    left: Long = stake,
    bonus: Long = 0,
    claimable: Long = 0,
    startedAt: Long = 1_000,
    opensAt: Long = 0,
    misses: Int = 0,
    log: List<CheckInEntry> = emptyList(),
    done: Set<Int> = emptySet(),
) = SprintInfo(
    plan = plan,
    status = status,
    claimed = claimed,
    stake = stake,
    left = left,
    bonus = bonus,
    claimable = claimable,
    payout = 0,
    startedAt = startedAt,
    endsAt = startedAt + if (plan == StakePlan.Demo) 600 else 30 * 86_400,
    opensAt = opensAt,
    missAt = 0,
    checkIns = log.size,
    misses = misses,
    log = log,
    done = done,
)

class FakeWallet(private var secret: GnoKey? = GnoKey(ByteArray(32) { 7 })) : Wallet {
    override val address: StateFlow<String?> get() = flow
    private val flow = MutableStateFlow(secret?.address)

    override fun key(): GnoKey? = secret

    override fun create(): GnoKey = secret ?: GnoKey(ByteArray(32) { 9 }).also {
        secret = it
        flow.value = it.address
    }
}

class FakeChain(
    var sprint: SprintInfo? = null,
    var balance: Long = 10 * Gnot,
) : StakeChain {
    /** Set to make the next calls fail. */
    var failure: Exception? = null
    val checkIns = mutableListOf<List<String>>()
    val joins = mutableListOf<Pair<StakePlan, Long>>()
    var claims = 0
    var quits = 0
    val transfers = mutableListOf<Pair<String, Long>>()
    var fee = 5_000L

    override suspend fun pools(): List<PoolInfo> = answer { StakePlan.entries.map { pool(it) } }

    override suspend fun balance(address: String): Long = answer { balance }

    override suspend fun sprint(address: String): SprintInfo? = answer { sprint }

    override suspend fun join(key: GnoKey, plan: StakePlan, stakeUgnot: Long) = answer {
        joins += plan to stakeUgnot
        sprint = sprint(plan = plan, stake = stakeUgnot)
    }

    override suspend fun checkIn(key: GnoKey, plan: StakePlan, words: List<String>) = answer {
        checkIns += words
        Unit
    }

    override suspend fun quit(key: GnoKey, plan: StakePlan) = answer {
        quits++
        sprint = sprint?.copy(status = SprintStatus.Quit, claimed = true)
    }

    override suspend fun claim(key: GnoKey, plan: StakePlan) = answer {
        claims++
        // As the realm does: the sprint remembers what it paid.
        sprint = sprint?.let { it.copy(claimed = true, payout = it.claimable) }
    }

    override suspend fun transfer(key: GnoKey, to: String, ugnot: Long) = answer {
        transfers += to to ugnot
        balance -= ugnot + fee
    }

    override suspend fun transferFee(key: GnoKey, to: String, ugnot: Long): Long = answer { fee }

    private fun <T> answer(value: () -> T): T {
        failure?.let { throw it }
        return value()
    }
}

class MemoryWordBox : WordBox {
    private var words = emptyList<SolvedWord>()
    override fun load(): List<SolvedWord> = words
    override fun save(words: List<SolvedWord>) {
        this.words = words
    }
}
