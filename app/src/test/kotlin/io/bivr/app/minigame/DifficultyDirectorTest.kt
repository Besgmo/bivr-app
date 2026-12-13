package io.bivr.app.minigame

import io.bivr.core.model.GameplayConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The difficulty auto-mix: which sessions/cards get hardened and how much. */
class DifficultyDirectorTest {

    private val n = GameplayConfig.Difficulty.Daily.HardEverySessions

    @Test
    fun `every Nth session is hard`() {
        assertFalse(DifficultyDirector.isHardSession(0))
        assertFalse(DifficultyDirector.isHardSession(n - 1))
        assertTrue(DifficultyDirector.isHardSession(n))
        assertFalse(DifficultyDirector.isHardSession(n + 1))
        assertTrue(DifficultyDirector.isHardSession(n * 3))
    }

    @Test
    fun `plain sessions harden no cards`() {
        assertEquals(0, DifficultyDirector.dailyHardenedCount(n - 1, newCardCount = 9))
    }

    @Test
    fun `hard sessions harden a proportion of the pack but at least one card`() {
        val perHardened = GameplayConfig.Difficulty.Daily.CardsPerHardened
        assertEquals(0, DifficultyDirector.dailyHardenedCount(n, newCardCount = 0))
        assertEquals(1, DifficultyDirector.dailyHardenedCount(n, newCardCount = 1))
        assertEquals(3, DifficultyDirector.dailyHardenedCount(n, newCardCount = perHardened * 3))
    }

    @Test
    fun `daily difficulty escalates with hard-session tier`() {
        val cfg = GameplayConfig.Difficulty.Daily
        // Tier 1 — plain timer.
        assertEquals(cfg.TimerSeconds, DifficultyDirector.dailyDifficulty(n).timerSeconds)
        assertFalse(DifficultyDirector.dailyDifficulty(n).hideAllKeywords)
        // Tier 3+ — hide-all + fast timer.
        val late = DifficultyDirector.dailyDifficulty(n * 3)
        assertTrue(late.hideAllKeywords)
        assertEquals(cfg.FastTimerSeconds, late.timerSeconds)
    }

    @Test
    fun `review intensity escalates with the loop round`() {
        val cfg = GameplayConfig.Difficulty.Review
        assertEquals(cfg.TimerSeconds, DifficultyDirector.reviewIntensity(0).timerSeconds)
        assertFalse(DifficultyDirector.reviewIntensity(0).hideAllKeywords)
        val late = DifficultyDirector.reviewIntensity(2)
        assertTrue(late.hideAllKeywords)
        assertEquals(cfg.FastTimerSeconds, late.timerSeconds)
    }
}
