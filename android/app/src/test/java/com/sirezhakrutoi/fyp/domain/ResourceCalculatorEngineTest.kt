package com.sirezhakrutoi.fyp.domain

import com.sirezhakrutoi.fyp.data.model.AscensionStage
import com.sirezhakrutoi.fyp.data.model.CharacterRecord
import com.sirezhakrutoi.fyp.data.model.MaterialRecord
import com.sirezhakrutoi.fyp.data.model.TalentLevelCost
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ResourceCalculatorEngineTest {

    private val catalog = mapOf(
        "104341" to MaterialRecord("104341", "TeachingsOfJustice", "Учения", "Teachings", 2, "book", craftFromId = null, days = listOf(2, 5, 7)),
        "104342" to MaterialRecord("104342", "GuideToJustice", "Указания", "Guide", 3, "book", craftFromId = "104341", days = listOf(2, 5, 7)),
        "104343" to MaterialRecord("104343", "PhilosophiesOfJustice", "Философия", "Philosophies", 4, "book", craftFromId = "104342", days = listOf(2, 5, 7)),
    )

    @Test
    fun `3-to-1 alchemy cascades bottom-up without stealing directly needed lower tier materials`() {
        // Need 3 Teachings (2*), 2 Guides (3*), 5 Philosophies (4*)
        // Own: 12 Teachings (3 used directly, 9 surplus -> crafts 3 Guides!), 5 Guides (2 direct + 3 surplus + 3 crafted = 6 surplus -> crafts 2 Philosophies!), 1 Philosophy
        val required = mapOf("104341" to 3, "104342" to 2, "104343" to 5)
        val inventory = mapOf("104341" to 12, "104342" to 5, "104343" to 1)

        val (needs, steps) = ResourceCalculatorEngine.resolveNeedsWithAlchemy(required, inventory, catalog, "en")
        val byId = needs.associateBy { it.materialId }

        assertEquals(0, byId.getValue("104341").missingAfterAlchemy)
        assertEquals(0, byId.getValue("104342").missingAfterAlchemy)
        // Philosophies needed 5: 1 owned directly + 2 crafted from 6 surplus Guides = 2 missing!
        assertEquals(2, byId.getValue("104343").craftedFromLower)
        assertEquals(2, byId.getValue("104343").missingAfterAlchemy)
        assertEquals(2, steps.size)
    }

    @Test
    fun `character calculator supports 90 95 100 Masterless Stella Fortuna and individual 3 talents`() {
        val ch = CharacterRecord(
            id = "10000098",
            name = "Clorinde",
            rarity = 5,
            ascensionCosts = listOf(
                AscensionStage(1, 40, 20000, mapOf("104341" to 3)),
                AscensionStage(6, 90, 120000, mapOf("104343" to 6)),
            ),
            talentCosts = listOf(
                TalentLevelCost(2, 12500, mapOf("104341" to 3)),
                TalentLevelCost(10, 700000, mapOf("104343" to 16)),
            ),
        )

        val res90 = ResourceCalculatorEngine.calculateCharacter(
            ch, 1, 90, 90, Triple(1, 1, 1), Triple(1, 10, 10), emptyMap(), catalog, false, "en",
        )
        val res95 = ResourceCalculatorEngine.calculateCharacter(
            ch, 1, 90, 95, Triple(1, 1, 1), Triple(1, 10, 10), emptyMap(), catalog, false, "en",
        )
        val res100 = ResourceCalculatorEngine.calculateCharacter(
            ch, 1, 90, 100, Triple(1, 1, 1), Triple(1, 10, 10), emptyMap(), catalog, false, "en",
        )

        assertEquals(0, res90.masterlessStellaFortuna)
        assertEquals(1, res95.masterlessStellaFortuna)
        assertEquals(3, res100.masterlessStellaFortuna)
        assertTrue(res100.estimatedResin > 0)

        val (task, subs) = ResourceCalculatorEngine.toPlannerGoal(res100, "characters", ch.id, null, 0, "ru")
        assertTrue(task.title.contains("100"))
        assertTrue(subs.any { it.materialId == ResourceCalculatorEngine.MASTERLESS_FORTUNA_ID && it.target == 3 })
    }
}
