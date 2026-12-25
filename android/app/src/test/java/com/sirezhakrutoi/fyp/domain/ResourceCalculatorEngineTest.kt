package com.sirezhakrutoi.fyp.domain

import com.sirezhakrutoi.fyp.data.local.PlannerSubtaskEntity
import com.sirezhakrutoi.fyp.data.local.PlannerTaskEntity
import com.sirezhakrutoi.fyp.data.model.AscensionStage
import com.sirezhakrutoi.fyp.data.model.CharacterRecord
import com.sirezhakrutoi.fyp.data.model.MaterialRecord
import com.sirezhakrutoi.fyp.data.model.TalentLevelCost
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ResourceCalculatorEngineTest {

    private val catalog = mapOf(
        "202" to MaterialRecord("202", "Mora", "Мора", "Mora", 3, "currency"),
        "104003" to MaterialRecord("104003", "HerosWit", "Опыт героя", "Hero's Wit", 4, "exp"),
        "104002" to MaterialRecord("104002", "AdventurersExperience", "Опыт искателя", "Adventurer's Exp", 3, "exp"),
        "104013" to MaterialRecord("104013", "MysticOre", "Волшебная руда", "Mystic Ore", 3, "weapon_exp"),
        "104341" to MaterialRecord("104341", "TeachingsOfJustice", "Учения", "Teachings", 2, "book", craftFromId = null, days = listOf(2, 5, 7)),
        "104342" to MaterialRecord("104342", "GuideToJustice", "Указания", "Guide", 3, "book", craftFromId = "104341", days = listOf(2, 5, 7)),
        "104343" to MaterialRecord("104343", "PhilosophiesOfJustice", "Философия", "Philosophies", 4, "book", craftFromId = "104342", days = listOf(2, 5, 7)),
        "104161" to MaterialRecord("104161", "ShivadaSliver", "Осколок", "Sliver", 2, "gem"),
        "104162" to MaterialRecord("104162", "ShivadaFragment", "Фрагмент", "Fragment", 3, "gem", craftFromId = "104161"),
        "104163" to MaterialRecord("104163", "ShivadaChunk", "Кусок", "Chunk", 4, "gem", craftFromId = "104162"),
        "104164" to MaterialRecord("104164", "ShivadaGemstone", "Драгоценный", "Gemstone", 5, "gem", craftFromId = "104163"),
        "113093" to MaterialRecord("113093", "WorldBossMat", "Мировой босс", "World Boss Mat", 4, "boss"),
        "113095" to MaterialRecord("113095", "WeeklyBossMat", "Венец сияющей иллюзии", "Weekly Boss Mat", 5, "weekly"),
        "101273" to MaterialRecord("101273", "LocalSpecialty", "Полынь альвов", "Local Specialty", 1, "local"),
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
    fun `character calculator includes Mora subtask in toPlannerGoal and supports 90 95 100 Masterless Stella Fortuna`() {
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
        assertTrue(res100.totalMora > 0)
        assertTrue(res100.estimatedResin > 0)

        val (task, subs) = ResourceCalculatorEngine.toPlannerGoal(res100, "characters", ch.id, null, 0, "ru", sourceGroup = "character")
        assertTrue(task.title.contains("100"))
        assertFalse("Notes must not duplicate resin line", task.notes.contains("Оценка смолы"))
        assertTrue(subs.any { it.materialId == ResourceCalculatorEngine.MASTERLESS_FORTUNA_ID && it.target == 3 })
        assertTrue("Mora subtask must be added automatically", subs.any { it.materialId == ResourceCalculatorEngine.MORA_ID && it.target == res100.totalMora })
        assertTrue(subs.all { it.sourceGroup == "character" })
    }

    @Test
    fun `dynamic remaining resin recomputes from real progress, 3-to-1 alchemy, and excludes collected-this-week weekly boss`() {
        val weekKey = "EU:2026-12-21"
        val task = PlannerTaskEntity(
            id = "anastasya",
            title = "Прокачать Анастасия (1→90, 1/9/9)",
            category = "characters",
            characterId = "10000149",
            estimatedResin = 4800, // stale static resin from initial creation!
        )
        val subs = listOf(
            // Gems covered 100% by 3:1 alchemy surplus!
            PlannerSubtaskEntity("g1", "anastasya", "Осколок", current = 97, target = 1, done = true, materialId = "104161"),
            PlannerSubtaskEntity("g2", "anastasya", "Фрагмент", current = 77, target = 9, done = true, materialId = "104162"),
            PlannerSubtaskEntity("g3", "anastasya", "Кусок", current = 6, target = 9, done = false, materialId = "104163"),
            PlannerSubtaskEntity("g4", "anastasya", "Драгоценный", current = 0, target = 6, done = false, materialId = "104164"),
            // World boss already complete (49/46)
            PlannerSubtaskEntity("wb", "anastasya", "Мировой босс", current = 49, target = 46, done = true, materialId = "113093"),
            // Books: 51/6 + 86/42 -> crafts 19 gold -> 29/44 -> only 15 gold left (320 resin)
            PlannerSubtaskEntity("b1", "anastasya", "Учения", current = 51, target = 6, done = true, materialId = "104341"),
            PlannerSubtaskEntity("b2", "anastasya", "Указания", current = 86, target = 42, done = true, materialId = "104342"),
            PlannerSubtaskEntity("b3", "anastasya", "Философия", current = 10, target = 44, done = false, materialId = "104343"),
            // Weekly boss: 2/8 (6 left = 90 resin)
            PlannerSubtaskEntity("wk", "anastasya", "Венец", current = 2, target = 8, done = false, materialId = "113095"),
            // Local specialty (resinless!)
            PlannerSubtaskEntity("loc", "anastasya", "Полынь", current = 0, target = 168, done = false, materialId = "101273"),
            // EXP done
            PlannerSubtaskEntity("exp", "anastasya", "Опыт героя", current = 421, target = 418, done = true, materialId = "104003"),
        )

        val live = ResourceCalculatorEngine.computeRemainingGoalResin(task, subs, emptyMap(), catalog, weekKey, "ru")
        // Must be ~410 resin (320 books + 90 weekly), NOT stale 4800!
        assertEquals(410, live.totalRemainingResin)
        assertEquals(410, live.actionableNowResin)
        assertTrue(live.hasPendingActionableResinItems)
        assertTrue(live.hasPendingResinlessItems)
        assertFalse(live.onlyWeeklyLockedRemains)

        // Mark weekly boss collected this week -> actionableNowResin drops by 90 (to 320)!
        val withWeeklyDone = subs.map { if (it.id == "wk") it.copy(weeklyCollectedWeekKey = weekKey) else it }
        val liveWeeklyLocked = ResourceCalculatorEngine.computeRemainingGoalResin(task, withWeeklyDone, emptyMap(), catalog, weekKey, "ru")
        assertEquals(410, liveWeeklyLocked.totalRemainingResin)
        assertEquals(320, liveWeeklyLocked.actionableNowResin)
        assertFalse(liveWeeklyLocked.onlyWeeklyLockedRemains)

        // Now complete books too -> ONLY locked weekly boss remains -> actionableNowResin == 0 & onlyWeeklyLockedRemains == true!
        val onlyWeeklyLeft = withWeeklyDone.map { if (it.id == "b3") it.copy(current = 44, done = true) else it }
        val lockedSummary = ResourceCalculatorEngine.computeRemainingGoalResin(task, onlyWeeklyLeft, emptyMap(), catalog, weekKey, "ru")
        assertEquals(0, lockedSummary.actionableNowResin)
        assertFalse(lockedSummary.hasPendingActionableResinItems)
        assertTrue(lockedSummary.onlyWeeklyLockedRemains)

        // Next Monday (new weekKey) -> weekly boss automatically unlocks as actionable resin again!
        val nextWeekSummary = ResourceCalculatorEngine.computeRemainingGoalResin(task, onlyWeeklyLeft, emptyMap(), catalog, "EU:2026-12-28", "ru")
        assertEquals(90, nextWeekSummary.actionableNowResin)
        assertTrue(nextWeekSummary.hasPendingActionableResinItems)
        assertFalse(nextWeekSummary.onlyWeeklyLockedRemains)
    }

    @Test
    fun `parses shorthand Mora inputs with k and m suffixes and classifies resin vs resinless subtasks`() {
        assertEquals(4_000_000, ResourceCalculatorEngine.parseShorthandNumber("4m"))
        assertEquals(4_500_000, ResourceCalculatorEngine.parseShorthandNumber("4.5м"))
        assertEquals(4_500_000, ResourceCalculatorEngine.parseShorthandNumber("4,5 млн"))
        assertEquals(750_000, ResourceCalculatorEngine.parseShorthandNumber("750k"))
        assertEquals(750_000, ResourceCalculatorEngine.parseShorthandNumber("750к"))
        assertEquals(1_250_000, ResourceCalculatorEngine.parseShorthandNumber("1 250 000"))
        assertEquals(1_250_000, ResourceCalculatorEngine.parseShorthandNumber("1,250,000"))
        assertNull(ResourceCalculatorEngine.parseShorthandNumber("abc"))
        assertNull(ResourceCalculatorEngine.parseShorthandNumber(""))

        assertEquals("4.5м", ResourceCalculatorEngine.formatCompactCount(4_500_000, "ru"))
        assertEquals("4.5m", ResourceCalculatorEngine.formatCompactCount(4_500_000, "en"))
        assertEquals("750к", ResourceCalculatorEngine.formatCompactCount(750_000, "ru"))
        assertEquals("750k", ResourceCalculatorEngine.formatCompactCount(750_000, "en"))

        val weekKey = "EU:2026-12-21"
        val moraSub = PlannerSubtaskEntity("m", "t", "Мора", materialId = "202")
        val localSub = PlannerSubtaskEntity("l", "t", "Полынь", materialId = "101273")
        val oreSub = PlannerSubtaskEntity("o", "t", "Руда", materialId = "104013")
        val weeklyLockedSub = PlannerSubtaskEntity("w", "t", "Венец", materialId = "113095", weeklyCollectedWeekKey = weekKey)

        assertTrue(ResourceCalculatorEngine.isResinSubtask(moraSub, catalog["202"], "characters", weekKey))
        assertFalse(ResourceCalculatorEngine.isResinlessSubtask(moraSub, catalog["202"], "characters"))

        assertFalse(ResourceCalculatorEngine.isResinSubtask(localSub, catalog["101273"], "characters", weekKey))
        assertTrue(ResourceCalculatorEngine.isResinlessSubtask(localSub, catalog["101273"], "characters"))

        assertFalse(ResourceCalculatorEngine.isResinSubtask(oreSub, catalog["104013"], "weapons", weekKey))
        assertTrue(ResourceCalculatorEngine.isResinlessSubtask(oreSub, catalog["104013"], "weapons"))

        assertFalse(ResourceCalculatorEngine.isResinSubtask(weeklyLockedSub, catalog["113095"], "characters", weekKey))
        assertTrue(ResourceCalculatorEngine.isResinSubtask(weeklyLockedSub, catalog["113095"], "characters", "EU:2026-12-28"))
    }
}
