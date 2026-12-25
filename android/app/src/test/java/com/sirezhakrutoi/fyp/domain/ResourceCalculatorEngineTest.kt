package com.sirezhakrutoi.fyp.domain

import com.sirezhakrutoi.fyp.data.local.PlannerSubtaskEntity
import com.sirezhakrutoi.fyp.data.model.AscensionStage
import com.sirezhakrutoi.fyp.data.model.CharacterRecord
import com.sirezhakrutoi.fyp.data.model.MaterialRecord
import com.sirezhakrutoi.fyp.data.model.TalentLevelCost
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        val required = mapOf("104341" to 3, "104342" to 2, "104343" to 5)
        val inventory = mapOf("104341" to 12, "104342" to 5, "104343" to 1)

        val (needs, steps) = ResourceCalculatorEngine.resolveNeedsWithAlchemy(required, inventory, catalog, "en")
        val byId = needs.associateBy { it.materialId }

        assertEquals(0, byId.getValue("104341").missingAfterAlchemy)
        assertEquals(0, byId.getValue("104342").missingAfterAlchemy)
        assertEquals(2, byId.getValue("104343").craftedFromLower)
        assertEquals(2, byId.getValue("104343").missingAfterAlchemy)
        assertEquals(2, steps.size)
    }

    @Test
    fun `exact unascended vs ascended boundary levels avoid extra ascension materials and calculate exact EXP books`() {
        val ch = CharacterRecord(
            id = "10000098",
            name = "Clorinde",
            rarity = 5,
            ascensionCosts = listOf(
                AscensionStage(5, 80, 100000, mapOf("104342" to 12)),
                AscensionStage(6, 90, 120000, mapOf("104343" to 20)),
            ),
            talentCosts = emptyList(),
        )

        // 80+ -> 85: already ascended (stage 6), so NO Ascension 6 materials required!
        val from80AscTo85 = ResourceCalculatorEngine.calculateCharacter(
            character = ch,
            currentLevel = 80,
            targetLevel = 85,
            currentTalents = Triple(1, 1, 1),
            targetTalents = Triple(1, 1, 1),
            materialsCatalog = catalog,
            lang = "en",
            currentAscended = true,
            targetAscended = false,
        )
        assertTrue("80+ to 85 should require zero ascension materials", from80AscTo85.materials.isEmpty())
        assertTrue(from80AscTo85.heroWitCount > 0)
        assertEquals(1_222_325L, from80AscTo85.totalExp) // 6,161,850 - 4,939,525
        assertEquals(61, from80AscTo85.heroWitCount)
        assertEquals(1, from80AscTo85.adventurerExpCount)

        // 80 (unascended) -> 80+ (ascended): requires Ascension 6 materials, zero EXP books!
        val ascend80 = ResourceCalculatorEngine.calculateCharacter(
            character = ch,
            currentLevel = 80,
            targetLevel = 80,
            currentTalents = Triple(1, 1, 1),
            targetTalents = Triple(1, 1, 1),
            materialsCatalog = catalog,
            lang = "en",
            currentAscended = false,
            targetAscended = true,
        )
        assertEquals(0L, ascend80.totalExp)
        assertEquals(0, ascend80.heroWitCount)
        assertEquals(20, ascend80.materials.first { it.materialId == "104343" }.requiredTotal)
        assertTrue(ascend80.title.contains("80→80+"))
    }

    @Test
    fun `in-planner live 3-to-1 alchemy uses surplus lower-tier stock and respects subtask precedence`() {
        val subs = listOf(
            PlannerSubtaskEntity("s1", "t1", "Guide", current = 17, previousCurrent = null, target = 2, done = true, materialId = "104342"),
            PlannerSubtaskEntity("s2", "t1", "Philosophies", current = 0, previousCurrent = null, target = 5, done = false, materialId = "104343"),
        )
        // 17 Guides - 2 direct = 15 surplus -> crafts 5 Philosophies -> covers all 5!
        val report = ResourceCalculatorEngine.resolvePlannerGoalAlchemy(subs, emptyMap(), catalog, "en")
        val phil = report.byMaterialId.getValue("104343")
        assertEquals(5, phil.craftedFromLower)
        assertEquals(0, phil.missingAfterAlchemy)
        assertTrue(phil.coveredWithAlchemy)
        assertTrue(report.allCoveredByAlchemy)

        // Lowering Guide subtask stock to 2 overrides any higher stale extraStock
        val loweredSubs = listOf(subs[0].copy(current = 2), subs[1])
        val loweredReport = ResourceCalculatorEngine.resolvePlannerGoalAlchemy(loweredSubs, mapOf("104342" to 99), catalog, "en")
        assertFalse(loweredReport.byMaterialId.getValue("104343").coveredWithAlchemy)
        assertEquals(5, loweredReport.byMaterialId.getValue("104343").missingAfterAlchemy)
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
        assertFalse("Notes must not duplicate resin line", task.notes.contains("Оценка смолы"))
        assertTrue(subs.any { it.materialId == ResourceCalculatorEngine.MASTERLESS_FORTUNA_ID && it.target == 3 })
    }
}
