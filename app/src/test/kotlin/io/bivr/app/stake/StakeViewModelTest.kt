package io.bivr.app.stake

import io.bivr.core.data.preferences.GamePreferences
import io.bivr.core.data.repository.MiniGameProgressRepository
import io.bivr.core.analytics.AnalyticsLogger
import io.bivr.core.chain.GnoError
import io.bivr.core.chain.SprintStatus
import io.bivr.core.chain.StakePlan
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StakeViewModelTest {

    private val chain = FakeChain()
    private val preferences = mockk<GamePreferences>(relaxed = true)
    private val progress = mockk<MiniGameProgressRepository>()
    private val analytics = mockk<AnalyticsLogger>(relaxed = true)
    private val seenResult = MutableStateFlow(0L)

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        every { preferences.stakePlan() } returns "demo"
        every { preferences.dailyWordGoal } returns MutableStateFlow(10)
        every { preferences.stakeGateSkipped } returns MutableStateFlow(false)
        every { preferences.seenResult } returns seenResult
        coEvery { progress.learnedWords() } returns setOf("fox", "owl")
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(wallet: FakeWallet = FakeWallet()) = StakeViewModel(
        chain = chain,
        wallet = wallet,
        lesson = LessonCheckIn(MemoryWordBox(), wallet, chain, { 10 }, { 1_100 }),
        preferences = preferences,
        progress = progress,
        analytics = analytics,
    )

    @Test
    fun `a new learner goes from no wallet to joinable`() {
        val model = viewModel(FakeWallet(secret = null))
        assertEquals(StakePhase.NoWallet, model.state.value.phase)
        assertTrue(model.state.value.offersStake)

        model.createWallet()
        assertEquals(StakePhase.Joinable, model.state.value.phase)
    }

    @Test
    fun `joining starts a sprint with the picked plan`() {
        val model = viewModel()
        model.join(5 * Gnot)

        assertEquals(listOf(StakePlan.Demo to 5 * Gnot), chain.joins)
        assertTrue(model.state.value.phase is StakePhase.Active)
        assertNull(model.state.value.busy)
        verify { preferences.setStakeGateSkipped(false) }
    }

    @Test
    fun `a refusal is shown in the realm's words`() {
        val model = viewModel()
        chain.failure = GnoError.Rejected("you already have a running sprint")
        model.join(5 * Gnot)

        assertEquals(StakeError.Refused("you already have a running sprint"), model.state.value.error)
        assertNull(model.state.value.busy)
    }

    @Test
    fun `with no network a first load says so`() {
        chain.failure = GnoError.Network()
        val model = viewModel()

        assertEquals(StakePhase.Offline, model.state.value.phase)
        assertEquals(StakeError.Network, model.state.value.error)

        chain.failure = null
        model.refresh()
        assertEquals(StakePhase.Joinable, model.state.value.phase)
        assertNull(model.state.value.error)
    }

    @Test
    fun `quitting returns the learner to joinable`() {
        chain.sprint = sprint()
        val model = viewModel()
        model.quit()

        assertEquals(1, chain.quits)
        assertEquals(StakePhase.Joinable, model.state.value.phase)
    }

    @Test
    fun `a survived sprint shows its result until dismissed`() {
        chain.sprint = sprint(status = SprintStatus.Finished, claimable = 6 * Gnot, bonus = Gnot)
        val model = viewModel()
        val result = model.state.value.result!!
        assertEquals(2, result.wordsLearned)

        model.claim()
        assertEquals(1, chain.claims)
        assertEquals(true, model.state.value.result?.sprint?.claimed)
        assertEquals(6 * Gnot, model.state.value.result?.sprint?.payout)

        model.dismissResult()
        assertNull(model.state.value.result)
        verify { preferences.setSeenResult(1_000) }
    }

    @Test
    fun `a result already seen stays away`() {
        seenResult.value = 1_000
        chain.sprint = sprint(status = SprintStatus.Finished, claimable = 5 * Gnot)
        val model = viewModel()

        assertNull(model.state.value.result)
        assertTrue(model.state.value.phase is StakePhase.Claimable)
    }

    @Test
    fun `sending everything leaves only the fee behind`() {
        chain.balance = 3 * Gnot
        val model = viewModel()

        model.withdraw("g1other", null)

        assertEquals(listOf("g1other" to 3 * Gnot - chain.fee - 1_000), chain.transfers)
        assertEquals(1_000L, model.state.value.balance)
        assertNull(model.state.value.busy)
    }

    @Test
    fun `sending an amount sends exactly it`() {
        val model = viewModel()

        model.withdraw("g1other", 250_000)

        assertEquals(listOf("g1other" to 250_000L), chain.transfers)
    }

    @Test
    fun `a wallet that cannot cover the fee sends nothing`() {
        chain.balance = 2_000
        val model = viewModel()

        model.withdraw("g1other", null)

        assertTrue(chain.transfers.isEmpty())
        assertEquals(StakeError.NotEnoughCoins, model.state.value.error)
    }

    @Test
    fun `a typed amount becomes whole ugnot`() {
        assertEquals(1_500_000L, parseGnot(" 1,5 "))
        assertEquals(1L, parseGnot("0.000001"))
        assertNull(parseGnot("0.0000001"))
        assertNull(parseGnot("-1"))
        assertNull(parseGnot("0"))
        assertNull(parseGnot("all"))
    }
}
