package io.bivr.app.stake

import io.bivr.core.chain.PoolInfo
import io.bivr.core.chain.SprintInfo
import io.bivr.core.chain.SprintStatus
import io.bivr.core.chain.StakePlan

/** Where the learner stands. Derived from the chain, never stored. */
sealed interface StakePhase {
    data object Loading : StakePhase

    /** The chain could not be read and there is nothing older to show. */
    data object Offline : StakePhase

    data object NoWallet : StakePhase

    /** A wallet exists but cannot cover the smallest stake. */
    data object NeedsCoins : StakePhase

    data object Joinable : StakePhase

    data class Active(val sprint: SprintInfo) : StakePhase

    /** The sprint is over and money still waits on the chain. */
    data class Claimable(val sprint: SprintInfo) : StakePhase
}

/**
 * ugnot kept aside next to a stake, so check-ins keep working: the chain takes a
 * storage deposit of about 0.9 GNOT for a first sprint, up to 0.4 more for the
 * first five check-ins, and a fee of about 0.01 per call.
 */
const val GasReserveUgnot = 1_500_000L

/**
 * For a wallet that has had a sprint before. Its first deposit and the check-in
 * deposits are already paid; a new join still has to lock about 0.9 GNOT for a
 * moment and gets most of it back, so a little less than a first join is enough.
 */
const val RejoinReserveUgnot = 1_100_000L

/** The team's demo accounts that join the 10-minute pool within seconds of a stake: two, 0.2 GNOT each. */
const val DemoAccounts = 2
const val DemoAccountStake = 200_000L

fun reserveUgnot(joinedBefore: Boolean): Long = if (joinedBefore) RejoinReserveUgnot else GasReserveUgnot

fun stakePhase(
    hasWallet: Boolean,
    balance: Long,
    sprint: SprintInfo?,
    minStake: Long,
): StakePhase = when {
    !hasWallet -> StakePhase.NoWallet
    sprint?.status == SprintStatus.Active -> StakePhase.Active(sprint)
    sprint?.waitsForClaim == true -> StakePhase.Claimable(sprint)
    balance < minStake + reserveUgnot(joinedBefore = sprint != null) -> StakePhase.NeedsCoins
    else -> StakePhase.Joinable
}

/** The strip's unit: a day for the month plan, a minute for the demo. */
val StakePlan.unitSeconds: Long
    get() = if (this == StakePlan.Demo) 60L else 86_400L

/** What the day strip shows. Units are 1-based. */
data class SprintStrip(val total: Int, val current: Int, val done: Set<Int>)

fun sprintStrip(sprint: SprintInfo, nowSec: Long): SprintStrip {
    val unit = sprint.plan.unitSeconds
    val total = ((sprint.endsAt - sprint.startedAt) / unit).toInt().coerceAtLeast(1)
    fun unitAt(time: Long) = ((time - sprint.startedAt) / unit).toInt().coerceIn(0, total - 1) + 1
    return SprintStrip(
        total = total,
        current = unitAt(nowSec),
        done = sprint.done,
    )
}

/** What one missed window takes from this sprint. */
fun missCost(sprint: SprintInfo, pool: PoolInfo?): Long {
    val bps = pool?.penaltyBps ?: 500
    return minOf(sprint.stake * bps / 10_000, sprint.left)
}

/** What quitting now keeps back for the others. */
fun quitFee(sprint: SprintInfo, pool: PoolInfo?): Long =
    sprint.left * (pool?.quitFeeBps ?: 1_500) / 10_000

/** The bonus as it will be paid: the realm keeps a fee out of it at claim. */
fun netBonus(bonus: Long, pool: PoolInfo?): Long =
    bonus - bonus * (pool?.bonusFeeBps ?: 1_500) / 10_000

/** True while a check-in would be accepted. */
fun SprintInfo.windowOpen(nowSec: Long): Boolean =
    status == SprintStatus.Active && opensAt <= nowSec && nowSec < endsAt
