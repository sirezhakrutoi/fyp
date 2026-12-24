package com.sirezhakrutoi.fyp.domain

import com.sirezhakrutoi.fyp.data.local.WishRecordEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CapturingRadianceTest {

    @Test
    fun `default Event banner starts at radiance 1 since 5_0 and allows all 3 outcomes`() {
        val state = CapturingRadianceEngine.defaultState(CapturingRadianceEngine.BANNER_EVENT)
        assertEquals(1, state.radianceCounter)
        assertFalse(state.guaranteed)

        val choices = CapturingRadianceEngine.availableOutcomes(state)
        assertEquals(
            listOf(FiveStarOutcome.WIN_50_50, FiveStarOutcome.CAPTURING_RADIANCE, FiveStarOutcome.LOSE_50_50),
            choices.allowed,
        )
        assertFalse(choices.isRadianceLocked)
        assertTrue(choices.canToggleStatusManually)
    }

    @Test
    fun `losing 50-50 increments radiance, sets guaranteed, and locks out second consecutive loss`() {
        var state = CapturingRadianceEngine.defaultState(CapturingRadianceEngine.BANNER_EVENT) // rc=1
        state = CapturingRadianceEngine.applyFiveStarOutcome(state, FiveStarOutcome.LOSE_50_50)
        assertEquals(2, state.radianceCounter)
        assertTrue(state.guaranteed)
        assertEquals(0, state.pity5)

        // Guard: when guaranteed == true, ONLY GUARANTEED_100 is allowed (cannot lose twice in a row!)
        val choices = CapturingRadianceEngine.availableOutcomes(state)
        assertEquals(listOf(FiveStarOutcome.GUARANTEED_100), choices.allowed)
        assertTrue(choices.isGuaranteedLocked)

        val threwOnLoss = runCatching {
            CapturingRadianceEngine.applyFiveStarOutcome(state, FiveStarOutcome.LOSE_50_50)
        }.isFailure
        assertTrue("Must forbid losing 50/50 while 100% guarantee is active", threwOnLoss)

        // Regular 100% guarantee does NOT change radiance counter (stays 2!)
        state = CapturingRadianceEngine.applyFiveStarOutcome(state, FiveStarOutcome.GUARANTEED_100)
        assertFalse(state.guaranteed)
        assertEquals(2, state.radianceCounter)
    }

    @Test
    fun `winning 50-50 decrements radiance by 1 (2 to 1, 1 to 0, 0 stays 0)`() {
        var state = CapturingRadianceEngine.defaultState(CapturingRadianceEngine.BANNER_EVENT).copy(radianceCounter = 2)
        state = CapturingRadianceEngine.applyFiveStarOutcome(state, FiveStarOutcome.WIN_50_50)
        assertEquals(1, state.radianceCounter) // 2 -> 1, NOT reset to 0!

        state = CapturingRadianceEngine.applyFiveStarOutcome(state, FiveStarOutcome.WIN_50_50)
        assertEquals(0, state.radianceCounter)

        state = CapturingRadianceEngine.applyFiveStarOutcome(state, FiveStarOutcome.WIN_50_50)
        assertEquals(0, state.radianceCounter)
    }

    @Test
    fun `reaching radiance 3 locks next 50-50 to guaranteed Capturing Radiance and resets strictly to 1`() {
        // Start at 1 -> Lose (2, guar) -> Guar (2) -> Lose (3, guar) -> Guar (3, 50/50!)
        var s = CapturingRadianceEngine.defaultState(CapturingRadianceEngine.BANNER_EVENT)
        s = CapturingRadianceEngine.applyFiveStarOutcome(s, FiveStarOutcome.LOSE_50_50)      // rc=2, guar=true
        s = CapturingRadianceEngine.applyFiveStarOutcome(s, FiveStarOutcome.GUARANTEED_100)  // rc=2, guar=false
        s = CapturingRadianceEngine.applyFiveStarOutcome(s, FiveStarOutcome.LOSE_50_50)      // rc=3, guar=true
        s = CapturingRadianceEngine.applyFiveStarOutcome(s, FiveStarOutcome.GUARANTEED_100)  // rc=3, guar=false

        assertEquals(3, s.radianceCounter)
        assertFalse(s.guaranteed)

        // At 3 on 50/50: ONLY CAPTURING_RADIANCE is allowed, toggleStatus cannot cancel it!
        val choices = CapturingRadianceEngine.availableOutcomes(s)
        assertEquals(listOf(FiveStarOutcome.CAPTURING_RADIANCE), choices.allowed)
        assertTrue(choices.isRadianceLocked)
        assertFalse(choices.canToggleStatusManually)
        assertEquals(s, CapturingRadianceEngine.toggleStatus(s))

        assertTrue(runCatching { CapturingRadianceEngine.applyFiveStarOutcome(s, FiveStarOutcome.LOSE_50_50) }.isFailure)
        assertTrue(runCatching { CapturingRadianceEngine.applyFiveStarOutcome(s, FiveStarOutcome.WIN_50_50) }.isFailure)

        // Triggering Radiance resets counter strictly to 1
        s = CapturingRadianceEngine.applyFiveStarOutcome(s, FiveStarOutcome.CAPTURING_RADIANCE)
        assertEquals(1, s.radianceCounter)
        assertFalse(s.guaranteed)
    }

    @Test
    fun `radiance never applies to Weapon Standard Chronicled or Novice and Fate Point 1 locks loss`() {
        val weapon = CapturingRadianceEngine.defaultState(CapturingRadianceEngine.BANNER_WEAPON)
        assertEquals(0, weapon.radianceCounter)
        assertEquals(80, CapturingRadianceEngine.hardPityFor(CapturingRadianceEngine.BANNER_WEAPON))

        val afterMiss = CapturingRadianceEngine.applyFiveStarOutcome(weapon, FiveStarOutcome.FATE_POINT_LOSE)
        assertEquals(1, afterMiss.fatePoints)
        assertEquals(0, afterMiss.radianceCounter)

        // With Fate Point 1/1, FATE_POINT_LOSE is locked out!
        val choices = CapturingRadianceEngine.availableOutcomes(afterMiss)
        assertEquals(listOf(FiveStarOutcome.FATE_POINT_WIN), choices.allowed)
        assertTrue(runCatching { CapturingRadianceEngine.applyFiveStarOutcome(afterMiss, FiveStarOutcome.FATE_POINT_LOSE) }.isFailure)

        val afterWin = CapturingRadianceEngine.applyFiveStarOutcome(afterMiss, FiveStarOutcome.FATE_POINT_WIN)
        assertEquals(0, afterWin.fatePoints)

        // Chronicled banner also uses Fate Point 1/1 and 90 hard pity
        val chron = CapturingRadianceEngine.defaultState(CapturingRadianceEngine.BANNER_CHRONICLED).copy(fatePoints = 1)
        assertEquals(90, CapturingRadianceEngine.hardPityFor(CapturingRadianceEngine.BANNER_CHRONICLED))
        assertEquals(listOf(FiveStarOutcome.FATE_POINT_WIN), CapturingRadianceEngine.availableOutcomes(chron).allowed)

        // Novice banner cap is 20
        assertEquals(20, CapturingRadianceEngine.hardPityFor(CapturingRadianceEngine.BANNER_NOVICE))
    }

    @Test
    fun `chronological recalculation from patch 5_0 accurately tracks radiance counter`() {
        val stdNames = setOf("qiqi", "diluc", "jean", "mona", "keqing", "tighnari", "dehya", "mizuki")
        val history = listOf(
            WishRecordEntity("1", "301", "301", "Qiqi", "Character", 5, "2024-09-01 10:00:00"),        // lose -> rc 2, guar
            WishRecordEntity("2", "301", "301", "Mualani", "Character", 5, "2024-09-05 10:00:00"),     // guar -> rc 2
            WishRecordEntity("3", "301", "301", "Diluc", "Character", 5, "2024-10-10 10:00:00"),       // lose -> rc 3, guar
            WishRecordEntity("4", "301", "301", "Xilonen", "Character", 5, "2024-10-12 10:00:00"),     // guar -> rc 3
            WishRecordEntity("5", "301", "301", "Mavuika", "Character", 5, "2025-01-01 10:00:00"),     // at rc=3 -> Radiance -> rc 1!
        )
        val (state, annotated) = CapturingRadianceEngine.recalculateFromHistory("301", history, stdNames)
        assertEquals(1, state.radianceCounter)
        assertFalse(state.guaranteed)
        assertEquals(FiveStarOutcome.LOSE_50_50.code, annotated[0].outcome)
        assertEquals(FiveStarOutcome.GUARANTEED_100.code, annotated[1].outcome)
        assertEquals(FiveStarOutcome.LOSE_50_50.code, annotated[2].outcome)
        assertEquals(FiveStarOutcome.GUARANTEED_100.code, annotated[3].outcome)
        assertEquals(FiveStarOutcome.CAPTURING_RADIANCE.code, annotated[4].outcome)
    }
}
