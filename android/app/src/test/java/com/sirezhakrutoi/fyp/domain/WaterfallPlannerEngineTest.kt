package com.sirezhakrutoi.fyp.domain

import com.sirezhakrutoi.fyp.data.local.ArtifactSlotPlan
import com.sirezhakrutoi.fyp.data.local.GoalMeta
import com.sirezhakrutoi.fyp.data.local.PlannerSubtaskEntity
import com.sirezhakrutoi.fyp.data.local.PlannerTaskEntity
import com.sirezhakrutoi.fyp.data.local.PlannerTaskWithSubtasks
import com.sirezhakrutoi.fyp.data.local.WeaponBuildMeta
import com.sirezhakrutoi.fyp.data.local.WeeklyBossStatusEntity
import com.sirezhakrutoi.fyp.data.model.ArtifactSetRecord
import com.sirezhakrutoi.fyp.data.model.BossGuideRecord
import com.sirezhakrutoi.fyp.data.model.CharacterRecord
import com.sirezhakrutoi.fyp.data.model.DungeonsDataset
import com.sirezhakrutoi.fyp.data.model.LoadedDataset
import com.sirezhakrutoi.fyp.data.model.MaterialRecord
import com.sirezhakrutoi.fyp.data.model.WeaponRecord
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.Instant

class WaterfallPlannerEngineTest {

    private fun testDataset(): LoadedDataset {
        val mats = mapOf(
            "202" to MaterialRecord("202", "Mora", "Мора", "Mora", 3, "currency"),
            "104003" to MaterialRecord("104003", "HerosWit", "Опыт героя", "Hero's Wit", 4, "exp"),
            "104002" to MaterialRecord("104002", "AdventurersExperience", "Опыт искателя", "Adventurer's Exp", 3, "exp"),
            "104001" to MaterialRecord("104001", "WanderersAdvice", "Опыт странника", "Wanderer's Advice", 2, "exp"),
            "113053" to MaterialRecord("113053", "FontemerUnihorn", "Рог Фонтмера", "Fontemer Unihorn", 4, "boss"),
            "113060" to MaterialRecord("113060", "FadingCandle", "Угасающая свеча", "Fading Candle", 5, "weekly"),
            "104341" to MaterialRecord("104341", "TeachingsOfJustice", "Учения о «Справедливости»", "Teachings of Justice", 2, "book", days = listOf(2, 5, 7), dungeonNameRu = "Бледный забытый цветок"),
            "104342" to MaterialRecord("104342", "GuideToJustice", "Указания о «Справедливости»", "Guide to Justice", 3, "book", days = listOf(2, 5, 7), craftFromId = "104341", dungeonNameRu = "Бледный забытый цветок"),
            "104343" to MaterialRecord("104343", "PhilosophiesOfJustice", "Философия о «Справедливости»", "Philosophies of Justice", 4, "book", days = listOf(2, 5, 7), craftFromId = "104342", dungeonNameRu = "Бледный забытый цветок"),
            "114053" to MaterialRecord("114053", "BrokenGoblet", "Разбитая чаша", "Broken Goblet", 2, "weapon", days = listOf(2, 5, 7), dungeonNameRu = "Эхо глубоких приливов"),
        )
        return LoadedDataset(
            charactersRu = listOf(
                CharacterRecord(id = "c1", goodKey = "Chasca", name = "Часка", rarity = 5),
                CharacterRecord(id = "c2", goodKey = "Iansan", name = "Иансан", rarity = 4),
                CharacterRecord(id = "c3", goodKey = "Mizuki", name = "Мидзуки", rarity = 5),
            ),
            weaponsRu = listOf(
                WeaponRecord(id = "w1", goodKey = "SkywardHarp", name = "Небесное крыло", rarity = 5),
                WeaponRecord(id = "w2", goodKey = "Widsith", name = "Песнь странника", rarity = 4),
            ),
            artifactSets = listOf(
                ArtifactSetRecord(id = "a1", nameRu = "Сердце горна", nameEn = "Heart of the Hearth"),
            ),
            bosses = listOf(
                BossGuideRecord(id = "boss_arlecchino", nameRu = "Слуга", nameEn = "The Knave", category = "weekly", dropMaterialIds = listOf("113060")),
                BossGuideRecord(id = "boss_seahorse", nameRu = "Морской конёк тысячелетней жемчужины", nameEn = "Millennial Pearl Seahorse", category = "world", dropMaterialIds = listOf("113053")),
            ),
            materials = mats,
            dungeons = DungeonsDataset(
                materialDays = mapOf(
                    "104341" to listOf(2, 5, 7),
                    "104342" to listOf(2, 5, 7),
                    "104343" to listOf(2, 5, 7),
                    "114053" to listOf(2, 5, 7),
                ),
            ),
        )
    }

    @Test
    fun `cascades Mora (Long), repeating boss drops, and unified 3-book Character XP pool top-down by priority`() {
        val ds = testDataset()
        // Goal P2 created with lower sortOrder (0), Goal P1 created later (sortOrder 1) -> P1 MUST eat warehouse FIRST!
        val goalP1 = PlannerTaskWithSubtasks(
            task = PlannerTaskEntity(id = "t_p1", title = "Часка", priority = "P1", category = "characters", sortOrder = 1, characterId = "c1"),
            subtasks = listOf(
                PlannerSubtaskEntity("p1_mora", "t_p1", "Мора", target = 4_000_000, materialId = "202", sourceGroup = "character"),
                PlannerSubtaskEntity("p1_boss", "t_p1", "Рог", target = 20, materialId = "113053", sourceGroup = "character"),
                // P1 needs 200 Hero's Wit = 4,000,000 XP
                PlannerSubtaskEntity("p1_exp", "t_p1", "Опыт героя", target = 200, materialId = "104003", sourceGroup = "character"),
            ),
        )
        val goalP2 = PlannerTaskWithSubtasks(
            task = PlannerTaskEntity(id = "t_p2", title = "Иансан", priority = "P2", category = "characters", sortOrder = 0, characterId = "c2"),
            subtasks = listOf(
                PlannerSubtaskEntity("p2_mora", "t_p2", "Мора", target = 1_000_000, materialId = "202", sourceGroup = "character"),
                PlannerSubtaskEntity("p2_boss", "t_p2", "Рог", target = 46, materialId = "113053", sourceGroup = "character"),
                // P2 needs 50 Hero's Wit + 2 Adventurer's = 1,010,000 XP
                PlannerSubtaskEntity("p2_exp1", "t_p2", "Опыт героя", target = 50, materialId = "104003", sourceGroup = "character"),
                PlannerSubtaskEntity("p2_exp2", "t_p2", "Опыт искателя", target = 2, materialId = "104002", sourceGroup = "character"),
            ),
        )

        val accountStock = mapOf(
            "202" to 4_100_000L, // 4.1M Mora -> P1 gets 4.0M (covered!), P2 gets 100k!
            "113053" to 49L,     // 49 boss drops -> P1 gets 20/20, P2 gets 29/46 (17 missing)!
            // Total XP = 180*20k + 120*5k + 500*1k = 3,600,000 + 600,000 + 500,000 = 4,700,000 XP
            // P1 takes 4,000,000 XP (covered!), P2 gets remaining 700,000 XP out of 1,010,000 XP!
            "104003" to 180L,
            "104002" to 120L,
            "104001" to 500L,
        )

        val result = WaterfallPlannerEngine.compute(
            tasks = listOf(goalP2, goalP1),
            accountStock = accountStock,
            weeklyBossStatuses = emptyMap(),
            dataset = ds,
            server = "EU",
            lang = "ru",
        )

        assertEquals(listOf("t_p1", "t_p2"), result.orderedActiveTaskIds)

        // Mora cascade verification
        val p1Mora = result.byTaskId["t_p1"]!!.bySubtaskId["p1_mora"]!!
        assertTrue(p1Mora.isCovered)
        assertEquals(4_000_000L, p1Mora.effectiveCovered)
        assertEquals(0L, p1Mora.takenByHigher)

        val p2Mora = result.byTaskId["t_p2"]!!.bySubtaskId["p2_mora"]!!
        assertFalse(p2Mora.isCovered)
        assertEquals(4_100_000L, p2Mora.accountTotal)
        assertEquals(4_000_000L, p2Mora.takenByHigher)
        assertEquals(100_000L, p2Mora.availableForGoal)
        assertEquals(100_000L, p2Mora.effectiveCovered)
        assertEquals(900_000L, p2Mora.missing)

        // Boss drops cascade: 49 -> P1 20/20, P2 29/46
        val p1Boss = result.byTaskId["t_p1"]!!.bySubtaskId["p1_boss"]!!
        assertTrue(p1Boss.isCovered)
        assertEquals(20L, p1Boss.effectiveCovered)

        val p2Boss = result.byTaskId["t_p2"]!!.bySubtaskId["p2_boss"]!!
        assertFalse(p2Boss.isCovered)
        assertEquals(49L, p2Boss.accountTotal)
        assertEquals(20L, p2Boss.takenByHigher)
        assertEquals(29L, p2Boss.availableForGoal)
        assertEquals(29L, p2Boss.effectiveCovered)
        assertEquals(17L, p2Boss.missing)

        // Unified 3-book XP pool cascade: 4.7M XP -> P1 takes 4.0M (100% covered), P2 gets 700k / 1.01M
        val p1Xp = result.byTaskId["t_p1"]!!.xpAllocation!!
        assertTrue(p1Xp.isCovered)
        assertEquals(4_000_000L, p1Xp.coveredXp)
        assertEquals(0, p1Xp.missingResin)

        val p2Xp = result.byTaskId["t_p2"]!!.xpAllocation!!
        assertFalse(p2Xp.isCovered)
        assertEquals(4_700_000L, p2Xp.accountTotalXp)
        assertEquals(4_000_000L, p2Xp.takenByHigherXp)
        assertEquals(700_000L, p2Xp.availableXpForGoal)
        assertEquals(700_000L, p2Xp.coveredXp)
        assertEquals(310_000L, p2Xp.missingXp)
        assertTrue(p2Xp.missingResin > 0)

        // Totals bar check
        assertEquals(4_100_000L, result.warehouseTotals.ownedMora)
        assertEquals(5_000_000L, result.warehouseTotals.requiredPlanMora)
        assertEquals(900_000L, result.warehouseTotals.missingMora)
        assertEquals(4_700_000L, result.warehouseTotals.ownedTotalXp)
        assertEquals(5_010_000L, result.warehouseTotals.requiredPlanXp)
    }

    @Test
    fun `handles Long Mora balances exceeding Int MAX_VALUE without overflow`() {
        val ds = testDataset()
        val goal = PlannerTaskWithSubtasks(
            task = PlannerTaskEntity(id = "t1", title = "Богач", priority = "P1", category = "characters"),
            subtasks = listOf(PlannerSubtaskEntity("s1", "t1", "Мора", target = 7_000_000, materialId = "202")),
        )
        val result = WaterfallPlannerEngine.compute(
            tasks = listOf(goal),
            accountStock = mapOf("202" to 5_000_000_000L), // 5 Billion > Int.MAX_VALUE!
            weeklyBossStatuses = emptyMap(),
            dataset = ds,
            server = "EU",
            lang = "ru",
        )
        assertEquals(5_000_000_000L, result.warehouseTotals.ownedMora)
        assertTrue(result.byTaskId["t1"]!!.bySubtaskId["s1"]!!.isCovered)
        assertEquals(0L, result.warehouseTotals.missingMora)
    }

    @Test
    fun `cascades 3-to-1 alchemy across priorities and separates attached weapon materials`() {
        val ds = testDataset()
        // P1 has character needing 10 gold Justice books AND attached weapon needing 5 Broken Goblets
        val g1 = PlannerTaskWithSubtasks(
            task = PlannerTaskEntity(
                id = "g1",
                title = "Часка",
                priority = "P1",
                category = "characters",
                characterId = "c1",
                weaponId = "w1",
                goalMetaJson = GoalMeta(weaponBuild = WeaponBuildMeta(needsUpgrade = true, currentLevel = 1, targetLevel = 90)).toJson(),
            ),
            subtasks = listOf(
                PlannerSubtaskEntity("g1_gold", "g1", "Философия", target = 10, materialId = "104343", sourceGroup = "character"),
                PlannerSubtaskEntity("g1_weap", "g1", "Чаша", target = 5, materialId = "114053", sourceGroup = "weapon"),
            ),
        )
        val g2 = PlannerTaskWithSubtasks(
            task = PlannerTaskEntity(id = "g2", title = "Иансан", priority = "P2", category = "characters", characterId = "c2"),
            subtasks = listOf(
                PlannerSubtaskEntity("g2_gold", "g2", "Философия", target = 6, materialId = "104343", sourceGroup = "character"),
            ),
        )
        // Warehouse has 4 gold + 30 blue -> 4 direct + 6 crafted (18 blue) cover g1 (10/10); remaining 12 blue craft 4 gold for g2 (4/6)!
        val res = WaterfallPlannerEngine.compute(
            tasks = listOf(g1, g2),
            accountStock = mapOf("104343" to 4L, "104342" to 30L, "114053" to 2L),
            weeklyBossStatuses = emptyMap(),
            dataset = ds,
            server = "EU",
            lang = "ru",
        )

        val snap1 = res.byTaskId["g1"]!!
        assertTrue(snap1.bySubtaskId["g1_gold"]!!.isCovered)
        assertEquals(6L, snap1.bySubtaskId["g1_gold"]!!.craftedFromLower)
        assertEquals(1, snap1.weaponSubtasksTotal)
        assertEquals(0, snap1.weaponSubtasksDone)
        assertTrue(snap1.weaponRemainingResin > 0)

        val snap2 = res.byTaskId["g2"]!!
        assertFalse(snap2.bySubtaskId["g2_gold"]!!.isCovered)
        assertEquals(4L, snap2.bySubtaskId["g2_gold"]!!.craftedFromLower)
        assertEquals(2L, snap2.bySubtaskId["g2_gold"]!!.missing)
    }

    @Test
    fun `groups Farmable Now across 3 characters, formats weapon labels, and syncs global Weekly Boss lock with Monday reset`() {
        val ds = testDataset()
        // Tuesday 2026-12-22 12:00 UTC -> EU serverDay == 2 (Justice & Broken Goblet open!), weekKey = EU:2026-12-21
        val tuesday = Instant.parse("2026-12-22T12:00:00Z")
        val nextMondayAfterReset = Instant.parse("2026-12-28T05:00:00Z") // EU reset passed (04:00 UTC+1 = 03:00 UTC)

        val t1 = PlannerTaskWithSubtasks(
            task = PlannerTaskEntity(
                id = "t1", title = "Часка", priority = "P1", category = "characters",
                characterId = "c1", weaponId = "w1", artifactSetIdsCsv = "a1",
                goalMetaJson = GoalMeta(
                    weaponBuild = WeaponBuildMeta(needsUpgrade = true),
                    artifactSlots = GoalMeta.defaultArtifactSlots(),
                ).toJson(),
            ),
            subtasks = listOf(
                PlannerSubtaskEntity("s1_b", "t1", "Книги", target = 12, materialId = "104343", sourceGroup = "character"),
                PlannerSubtaskEntity("s1_w", "t1", "Свеча", target = 6, materialId = "113060", sourceGroup = "character"),
                PlannerSubtaskEntity("s1_wp", "t1", "Чаша", target = 5, materialId = "114053", sourceGroup = "weapon"),
            ),
        )
        val t2 = PlannerTaskWithSubtasks(
            task = PlannerTaskEntity(
                id = "t2", title = "Иансан", priority = "P2", category = "characters",
                characterId = "c2", artifactSetIdsCsv = "a1",
                goalMetaJson = GoalMeta(
                    artifactSlots = GoalMeta.ALL_SLOTS.map { ArtifactSlotPlan(it, state = 2) }, // 5/5 DONE -> excluded!
                ).toJson(),
            ),
            subtasks = listOf(
                PlannerSubtaskEntity("s2_b", "t2", "Книги", target = 10, materialId = "104343", sourceGroup = "character"),
                PlannerSubtaskEntity("s2_w", "t2", "Свеча", target = 4, materialId = "113060", sourceGroup = "character"),
            ),
        )
        val t3 = PlannerTaskWithSubtasks(
            task = PlannerTaskEntity(id = "t3", title = "Мидзуки", priority = "P3", category = "characters", characterId = "c3"),
            subtasks = listOf(
                PlannerSubtaskEntity("s3_b", "t3", "Книги", target = 8, materialId = "104343", sourceGroup = "character"),
                PlannerSubtaskEntity("s3_w", "t3", "Свеча", target = 2, materialId = "113060", sourceGroup = "character"),
            ),
        )
        val tStandaloneWeapon = PlannerTaskWithSubtasks(
            task = PlannerTaskEntity(id = "t4", title = "Песнь странника", priority = "P3", category = "weapons", weaponId = "w2"),
            subtasks = listOf(
                PlannerSubtaskEntity("s4_wp", "t4", "Чаша", target = 4, materialId = "114053", sourceGroup = "weapon"),
            ),
        )

        val unlocked = WaterfallPlannerEngine.compute(
            tasks = listOf(t1, t2, t3, tStandaloneWeapon),
            accountStock = emptyMap(),
            weeklyBossStatuses = emptyMap(),
            dataset = ds,
            server = "EU",
            lang = "ru",
            nowInstant = tuesday,
        )

        // Justice domain grouped across all 3 characters!
        val justiceItem = unlocked.farmableNow.firstOrNull { it.category == FarmableCategory.DOMAIN && it.materialId == "104343" }
        assertNotNull(justiceItem)
        assertEquals(listOf("Часка", "Иансан", "Мидзуки"), justiceItem!!.beneficiaries)
        assertEquals(30L, justiceItem.missingCount)

        // Weapon domain formats attached as "<Weapon> для <Char>" AND standalone as "<Weapon>"!
        val weapDomain = unlocked.farmableNow.firstOrNull { it.category == FarmableCategory.DOMAIN && it.materialId == "114053" }
        assertNotNull(weapDomain)
        assertEquals(listOf("Небесное крыло для Часка", "Песнь странника"), weapDomain!!.beneficiaries)

        // Weekly boss grouped across all 3 characters
        val weeklyItem = unlocked.farmableNow.firstOrNull { it.category == FarmableCategory.WEEKLY_BOSS }
        assertNotNull(weeklyItem)
        assertEquals("boss_arlecchino", weeklyItem!!.bossId)
        assertEquals(listOf("Часка", "Иансан", "Мидзуки"), weeklyItem.beneficiaries)

        // Artifact set only lists Часка (Иансан has 5/5 state==2 so excluded!)
        val artItem = unlocked.farmableNow.firstOrNull { it.category == FarmableCategory.ARTIFACT_SET }
        assertNotNull(artItem)
        assertEquals(listOf("Часка"), artItem!!.beneficiaries)

        // Global Weekly Boss Lock: locking boss_arlecchino locks it across ALL 3 goals and removes from Farmable Now!
        val curWeekKey = TodayDungeonResolver.currentServerWeekKey("EU", tuesday)
        val locked = WaterfallPlannerEngine.compute(
            tasks = listOf(t1, t2, t3),
            accountStock = emptyMap(),
            weeklyBossStatuses = mapOf("boss_arlecchino" to WeeklyBossStatusEntity("boss_arlecchino", curWeekKey)),
            dataset = ds,
            server = "EU",
            lang = "ru",
            nowInstant = tuesday,
        )
        assertTrue(locked.byTaskId["t1"]!!.bySubtaskId["s1_w"]!!.isWeeklyLocked)
        assertTrue(locked.byTaskId["t2"]!!.bySubtaskId["s2_w"]!!.isWeeklyLocked)
        assertTrue(locked.byTaskId["t3"]!!.bySubtaskId["s3_w"]!!.isWeeklyLocked)
        assertNull(locked.farmableNow.firstOrNull { it.category == FarmableCategory.WEEKLY_BOSS })

        // Monday 04:00 EU server reset unlocks it automatically!
        val afterReset = WaterfallPlannerEngine.compute(
            tasks = listOf(t1, t2, t3),
            accountStock = emptyMap(),
            weeklyBossStatuses = mapOf("boss_arlecchino" to WeeklyBossStatusEntity("boss_arlecchino", curWeekKey)),
            dataset = ds,
            server = "EU",
            lang = "ru",
            nowInstant = nextMondayAfterReset,
        )
        assertFalse(afterReset.byTaskId["t1"]!!.bySubtaskId["s1_w"]!!.isWeeklyLocked)
        assertNotNull(afterReset.farmableNow.firstOrNull { it.category == FarmableCategory.WEEKLY_BOSS })
    }

    @Test
    fun `seed bosses json maps all live world and weekly boss drops cleanly without mislinking gems`() {
        val seedDir = listOf(
            File("src/main/assets/seed"),
            File("app/src/main/assets/seed"),
            File("android/app/src/main/assets/seed"),
        ).firstOrNull { it.exists() }
        assertNotNull("Seed directory must exist for integrity test", seedDir)
        val json = Json { ignoreUnknownKeys = true; isLenient = true }
        val bosses = json.decodeFromString<List<BossGuideRecord>>(File(seedDir!!, "bosses.json").readText())
        val mats = json.decodeFromString<Map<String, MaterialRecord>>(File(seedDir, "materials.json").readText())
        val ds = LoadedDataset(bosses = bosses, materials = mats)

        // Newly added world bosses + weekly bosses MUST resolve cleanly!
        assertNotNull("Primo Geovishap drop 113016", ds.findBossByMaterialId("113016"))
        assertNotNull("Perpetual Mechanical Array drop 113023", ds.findBossByMaterialId("113023"))
        assertNotNull("Whisperer of Nightmares drop 113083", ds.findBossByMaterialId("113083"))
        assertNotNull("Fontemer Unihorn 113053", ds.findBossByMaterialId("113053"))
        assertNotNull("Fading Candle weekly 113060", ds.findBossByMaterialId("113060"))

        // Ascension gems must NEVER link to a single arbitrary boss!
        val pyroGem = mats.values.firstOrNull { it.category == "gem" }
        assertNotNull(pyroGem)
        assertNull("Gems must never resolve to a single boss", ds.findBossByMaterialId(pyroGem!!.id))
    }
}
