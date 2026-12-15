package io.bivr.app.stake

import io.bivr.core.chain.CheckInEntry
import io.bivr.core.chain.SprintStatus
import io.bivr.core.chain.StakePlan
import org.junit.Assert.assertEquals
import org.junit.Test

class StakePhaseTest {

    @Test
    fun `without a wallet nothing else matters`() {
        assertEquals(StakePhase.NoWallet, stakePhase(false, 50 * Gnot, sprint(), Gnot))
    }

    @Test
    fun `a wallet needs the smallest stake plus the fee reserve`() {
        assertEquals(StakePhase.NeedsCoins, stakePhase(true, Gnot + GasReserveUgnot - 1, null, Gnot))
        assertEquals(StakePhase.Joinable, stakePhase(true, Gnot + GasReserveUgnot, null, Gnot))
    }

    @Test
    fun `a wallet that had a sprint needs a smaller reserve`() {
        val paid = sprint(status = SprintStatus.Finished, claimed = true)
        assertEquals(StakePhase.NeedsCoins, stakePhase(true, Gnot + RejoinReserveUgnot - 1, paid, Gnot))
        assertEquals(StakePhase.Joinable, stakePhase(true, Gnot + RejoinReserveUgnot, paid, Gnot))
        // The wallet that was stuck on the screen: 1.33 GNOT and a minimum stake of 0.1.
        assertEquals(StakePhase.Joinable, stakePhase(true, 1_332_800, paid, 100_000))
    }

    @Test
    fun `a running sprint shows even with an empty wallet`() {
        val running = sprint()
        assertEquals(StakePhase.Active(running), stakePhase(true, 0, running, Gnot))
    }

    @Test
    fun `money left on the chain comes before a new stake`() {
        val finished = sprint(status = SprintStatus.Finished)
        val out = sprint(status = SprintStatus.Eliminated)
        assertEquals(StakePhase.Claimable(finished), stakePhase(true, 50 * Gnot, finished, Gnot))
        assertEquals(StakePhase.Claimable(out), stakePhase(true, 50 * Gnot, out, Gnot))
    }

    @Test
    fun `a paid out or quit sprint leaves the learner free to join`() {
        val paid = sprint(status = SprintStatus.Finished, claimed = true)
        val quit = sprint(status = SprintStatus.Quit)
        assertEquals(StakePhase.Joinable, stakePhase(true, 50 * Gnot, paid, Gnot))
        assertEquals(StakePhase.Joinable, stakePhase(true, 50 * Gnot, quit, Gnot))
    }

    @Test
    fun `the demo strip counts minutes and marks the ones with a check-in`() {
        val running = sprint(
            startedAt = 1_000,
            done = setOf(1, 3),
        )
        val strip = sprintStrip(running, nowSec = 1_200)
        assertEquals(10, strip.total)
        assertEquals(4, strip.current)
        assertEquals(setOf(1, 3), strip.done)
    }

    @Test
    fun `the month strip counts days and stops at the last one`() {
        val running = sprint(plan = StakePlan.Month, startedAt = 0)
        val strip = sprintStrip(running, nowSec = 45 * 86_400L)
        assertEquals(30, strip.total)
        assertEquals(30, strip.current)
    }

    @Test
    fun `a miss and a quit cost their shares`() {
        val running = sprint(stake = 10 * Gnot, left = 8 * Gnot)
        assertEquals(Gnot / 2, missCost(running, pool(StakePlan.Demo)))
        assertEquals(1_200_000L, quitFee(running, pool(StakePlan.Demo)))
    }

    @Test
    fun `amounts read as GNOT`() {
        assertEquals("5.00", gnot(5 * Gnot))
        assertEquals("0.25", gnot(250_000))
        assertEquals("0.00", gnot(0))
        assertEquals("0.000125", gnot(125))
    }

    @Test
    fun `countdowns pick their unit`() {
        assertEquals("05:09", countdown(309))
        assertEquals("11:20:05", countdown(11 * 3_600 + 20 * 60 + 5))
        assertEquals("29d 4h", countdown(29 * 86_400 + 4 * 3_600 + 10))
        assertEquals("00:00", countdown(-3))
    }
}
