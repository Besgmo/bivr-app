package io.bivr.core.chain

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Signs and sends real transactions to a local chain. Skipped unless these are
 * set, with the realm path that scripts/localnet.mjs printed and a key that has
 * coins on that chain:
 *
 *   BIVR_TEST_REALM=gno.land/r/g1.../bivr/v2
 *   BIVR_TEST_KEY=<64 hex characters of a throwaway key>
 */
class LocalChainTest {

    private val realmPath = System.getenv("BIVR_TEST_REALM").orEmpty()
    private val secret = System.getenv("BIVR_TEST_KEY").orEmpty()

    @Test
    fun `a learner joins, checks in and leaves`() = runBlocking {
        assumeTrue("no local chain configured", realmPath.isNotEmpty() && secret.length == 64)
        val client = GnoClient(System.getenv("BIVR_TEST_RPC") ?: "http://127.0.0.1:26657", "dev")
        val realm = BivrRealm(client, realmPath)
        val key = GnoKey(secret.chunked(2).map { it.toInt(16).toByte() }.toByteArray())

        assertEquals(listOf(StakePlan.Month, StakePlan.Demo), realm.pools().map { it.plan })
        val before = realm.balanceUgnot(key.address)
        assertTrue("the test key has no coins: start the node with BIVR_FUND=${key.address}", before > 0)

        realm.join(key, StakePlan.Demo, 2_000_000)
        val joined = realm.sprint(key.address)!!
        assertEquals(SprintStatus.Active, joined.status)
        assertEquals(2_000_000, joined.stake)

        realm.checkIn(key, listOf("meerkat", "stand up", "кіт", "won't"))
        val checked = realm.sprint(key.address)!!
        assertEquals(1, checked.checkIns)
        assertEquals(listOf("meerkat", "stand up", "кіт", "won't"), checked.log.single().words)

        val tooSoon = runCatching { realm.checkIn(key, listOf("owl")) }.exceptionOrNull()
        assertTrue("$tooSoon", tooSoon is GnoError.Rejected && "too soon" in tooSoon.reason)

        realm.quit(key)
        val left = realm.sprint(key.address)!!
        assertEquals(SprintStatus.Quit, left.status)
        assertEquals(1_700_000, left.payout)

        assertEquals(1, left.record?.sprints)
        assertEquals(1, left.record?.checkIns)
        assertEquals(4, left.record?.words)
        assertEquals(0, left.record?.streak)
        assertEquals(setOf(1), left.done)

        // Coins go out to another account for the fee the estimate names.
        val other = GnoKey.generate()
        val fee = realm.transferFee(key, other.address, 500_000)
        val have = realm.balanceUgnot(key.address)
        realm.transfer(key, other.address, 500_000)
        assertEquals(500_000, realm.balanceUgnot(other.address))
        assertEquals(have - 500_000 - fee, realm.balanceUgnot(key.address))
        assertTrue("a plain transfer is cheap, not $fee ugnot", fee < 20_000)

        val stranger = runCatching { realm.claim(GnoKey.generate()) }.exceptionOrNull()
        assertTrue("$stranger", stranger is GnoError.NotEnoughCoins)
    }
}
