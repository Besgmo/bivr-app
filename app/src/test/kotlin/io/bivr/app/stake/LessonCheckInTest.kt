package io.bivr.app.stake

import io.bivr.core.chain.GnoError
import io.bivr.core.chain.SprintStatus
import io.bivr.core.chain.StakePlan
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LessonCheckInTest {

    private var now = 1_100L
    private val chain = FakeChain(sprint = sprint(startedAt = 1_000))
    private val lesson = LessonCheckIn(MemoryWordBox(), FakeWallet(), chain, { 10 }, { now })

    private fun solve(vararg words: String) = words.forEach { lesson.remember(it) }

    @Test
    fun `three words complete a demo lesson`() = runTest {
        solve("fox", "owl")
        assertEquals(CheckInOutcome.NeedMore(2, 3), lesson.trySend())
        solve("bear")
        assertEquals(CheckInOutcome.Sent(3), lesson.trySend())
        assertEquals(listOf(listOf("fox", "owl", "bear")), chain.checkIns)
        assertEquals(0, lesson.collected.value)
    }

    @Test
    fun `the month plan asks for the daily goal`() = runTest {
        chain.sprint = sprint(plan = StakePlan.Month, startedAt = 1_000)
        solve("one", "two", "three")
        assertEquals(CheckInOutcome.NeedMore(3, 10), lesson.trySend())
    }

    @Test
    fun `a lesson solved during the cooldown waits for the window`() = runTest {
        chain.sprint = sprint(startedAt = 1_000, opensAt = 1_150)
        solve("fox", "owl", "bear")
        assertEquals(CheckInOutcome.Waiting(1_150), lesson.trySend())
        assertEquals(3, lesson.collected.value)

        now = 1_150
        assertEquals(CheckInOutcome.Sent(3), lesson.trySend())
    }

    @Test
    fun `a failed send keeps the words for next time`() = runTest {
        solve("fox", "owl", "bear")
        chain.failure = GnoError.Network()
        assertTrue(lesson.trySend() is CheckInOutcome.Failed)
        assertEquals(3, lesson.collected.value)

        chain.failure = null
        assertEquals(CheckInOutcome.Sent(3), lesson.trySend())
    }

    @Test
    fun `without a running sprint nothing is sent`() = runTest {
        solve("fox", "owl", "bear")
        chain.sprint = null
        assertEquals(CheckInOutcome.NotStaked, lesson.trySend())
        chain.sprint = sprint(status = SprintStatus.Finished)
        assertEquals(CheckInOutcome.NotStaked, lesson.trySend())
        assertTrue(chain.checkIns.isEmpty())
    }

    @Test
    fun `a repeated word counts once and the realm's limit is respected`() = runTest {
        solve("Fox", "fox", "FOX")
        assertEquals(1, lesson.collected.value)

        solve(*(1..20).map { "word$it" }.toTypedArray())
        assertEquals(CheckInOutcome.Sent(12), lesson.trySend())
        assertEquals("word20", chain.checkIns.single().last())
    }

    @Test
    fun `words the realm would refuse are cleaned or dropped`() = runTest {
        solve("don’t stop!", "…", "ice-cream", "кіт")
        assertEquals(CheckInOutcome.Sent(3), lesson.trySend())
        assertEquals(listOf("don't stop", "ice-cream", "кіт"), chain.checkIns.single())
    }

    @Test
    fun `old words no longer count`() = runTest {
        solve("fox", "owl")
        now += 601
        chain.sprint = sprint(startedAt = now - 10)
        solve("bear")
        assertEquals(CheckInOutcome.NeedMore(1, 3), lesson.trySend())
    }
}
