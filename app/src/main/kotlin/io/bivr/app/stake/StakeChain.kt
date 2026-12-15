package io.bivr.app.stake

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.bivr.core.chain.BivrRealm
import io.bivr.core.chain.GnoError
import io.bivr.core.chain.GnoKey
import io.bivr.core.chain.PoolInfo
import io.bivr.core.chain.SprintInfo
import io.bivr.core.chain.StakePlan
import javax.inject.Inject

/** What the app needs from the chain. */
interface StakeChain {
    suspend fun pools(): List<PoolInfo>
    suspend fun balance(address: String): Long
    suspend fun sprint(address: String): SprintInfo?
    suspend fun join(key: GnoKey, plan: StakePlan, stakeUgnot: Long)
    suspend fun checkIn(key: GnoKey, plan: StakePlan, words: List<String>)
    suspend fun quit(key: GnoKey, plan: StakePlan)
    suspend fun claim(key: GnoKey, plan: StakePlan)

    /** Sends coins out of the app's wallet; [transferFee] is what that costs. */
    suspend fun transfer(key: GnoKey, to: String, ugnot: Long)
    suspend fun transferFee(key: GnoKey, to: String, ugnot: Long): Long
}

class RealmStakeChain @Inject constructor(
    private val realm: BivrRealm,
) : StakeChain {
    override suspend fun pools(): List<PoolInfo> = realm.pools()

    override suspend fun balance(address: String): Long = realm.balanceUgnot(address)

    override suspend fun transfer(key: GnoKey, to: String, ugnot: Long) {
        realm.transfer(key, to, ugnot)
    }

    override suspend fun transferFee(key: GnoKey, to: String, ugnot: Long): Long = realm.transferFee(key, to, ugnot)

    override suspend fun sprint(address: String): SprintInfo? = realm.sprint(address)

    override suspend fun join(key: GnoKey, plan: StakePlan, stakeUgnot: Long) {
        synced(key, plan) { realm.join(key, plan, stakeUgnot) }
        DemoBots.wakeAfterJoin(plan)
    }

    override suspend fun checkIn(key: GnoKey, plan: StakePlan, words: List<String>) {
        synced(key, plan) { realm.checkIn(key, words) }
    }

    override suspend fun quit(key: GnoKey, plan: StakePlan) {
        synced(key, plan) { realm.quit(key) }
    }

    override suspend fun claim(key: GnoKey, plan: StakePlan) {
        synced(key, plan) { realm.claim(key) }
    }

    /**
     * A pool nobody touched for a while has more due misses than one call may
     * replay; the realm then asks for [BivrRealm.sync] first. It names the
     * pool, which for a join can be the one of the previous sprint.
     */
    private suspend fun synced(key: GnoKey, plan: StakePlan, call: suspend () -> Unit) {
        repeat(MaxSyncs) {
            try {
                call()
                return
            } catch (e: GnoError.Rejected) {
                if (BehindMarker !in e.reason) throw e
                realm.sync(key, StakePlan.entries.firstOrNull { "pool ${it.id} is behind" in e.reason } ?: plan)
            }
        }
        call()
    }

    private companion object {
        const val BehindMarker = "call Sync first"
        const val MaxSyncs = 10
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class StakeModule {
    @Binds
    abstract fun chain(impl: RealmStakeChain): StakeChain

    @Binds
    abstract fun box(impl: PrefsWordBox): WordBox
}
