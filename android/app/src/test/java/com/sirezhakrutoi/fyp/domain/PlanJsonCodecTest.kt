package com.sirezhakrutoi.fyp.domain

import com.sirezhakrutoi.fyp.data.local.ArtifactSlotPlan
import com.sirezhakrutoi.fyp.data.local.GoalMeta
import com.sirezhakrutoi.fyp.data.local.PlannerTaskWithSubtasks
import com.sirezhakrutoi.fyp.data.local.WeaponBuildMeta
import com.sirezhakrutoi.fyp.data.model.ArtifactSetRecord
import com.sirezhakrutoi.fyp.data.model.AscensionStage
import com.sirezhakrutoi.fyp.data.model.CharacterRecord
import com.sirezhakrutoi.fyp.data.model.LoadedDataset
import com.sirezhakrutoi.fyp.data.model.MaterialRecord
import com.sirezhakrutoi.fyp.data.model.TalentLevelCost
import com.sirezhakrutoi.fyp.data.model.WeaponRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanJsonCodecTest {

    @Test
    fun `imports fenced AI json plan and round trips cleanly without null fields`() {
        val aiResponse = """
            ```json
            {
              "format": "fyp-plan-v1",
              "tasks": [
                {
                  "id": "t1",
                  "title": "Прокачать Клоринду",
                  "priority": "P1",
                  "category": "characters",
                  "currentLevel": 70,
                  "currentAscended": true,
                  "targetLevel": 90,
                  "currentTalents": [1, 8, 8],
                  "targetTalents": [1, 10, 10],
                  "subtasks": [
                    {"title": "Философия о Справедливости", "current": 14, "target": 76, "materialId": "104343", "dungeonDays": [2, 5, 7]}
                  ]
                },
                {
                  "title": "Купить кофе",
                  "priority": "P4",
                  "category": "personal"
                }
              ]
            }
            ```
        """.trimIndent()

        val imported = PlanJsonCodec.importFromJson(aiResponse).getOrThrow()
        assertEquals(2, imported.size)
        assertEquals("P1", imported[0].first.priority)
        assertEquals("2,5,7", imported[0].second[0].dungeonDaysCsv)
        assertEquals("personal", imported[1].first.category)
        val parsedMeta = imported[0].first.parsedMeta()
        assertEquals(70, parsedMeta.currentLevel)
        assertEquals(90, parsedMeta.targetLevel)
        assertTrue(parsedMeta.currentAscended)
        assertEquals(listOf(1, 8, 8), parsedMeta.currentTalents)
        assertEquals(listOf(1, 10, 10), parsedMeta.targetTalents)

        val exported = PlanJsonCodec.exportToJson(imported.map { PlannerTaskWithSubtasks(it.first, it.second) })
        assertTrue(exported.contains("\"fyp-plan-v1\""))
        assertFalse("Export must never emit literal null fields!", exported.contains(": null"))
        assertTrue(exported.contains("\"priority\": \"P1\""))
        assertTrue(exported.contains("\"category\": \"characters\""))
        assertTrue(exported.contains("\"currentLevel\": 70"))
        assertTrue(exported.contains("\"targetLevel\": 90"))

        val reimported = PlanJsonCodec.importFromJson(exported).getOrThrow()
        assertEquals(2, reimported.size)
        assertEquals(listOf(2, 5, 7), reimported[0].second[0].dungeonDays())
        assertEquals(70, reimported[0].first.parsedMeta().currentLevel)
        assertEquals(listOf(1, 10, 10), reimported[0].first.parsedMeta().targetTalents)
    }

    @Test
    fun `fuzzy matches misspelled AI names to database IDs and preserves content category`() {
        val ds = LoadedDataset(
            charactersRu = listOf(CharacterRecord(id = "10000098", goodKey = "Clorinde", name = "Клоринда", rarity = 5)),
            weaponsRu = listOf(WeaponRecord(id = "11515", goodKey = "Absolution", name = "Отпущение грехов", rarity = 5)),
            artifactSets = listOf(ArtifactSetRecord(id = "15035", nameRu = "Фрагмент гармонической фантазии", nameEn = "Fragment of Harmonic Whimsy")),
            materials = mapOf(
                "104343" to MaterialRecord("104343", "PhilosophiesOfJustice", "Философия о Справедливости", "Philosophies of Justice", 4, "book", days = listOf(2, 5, 7)),
            ),
        )
        val raw = """
            {
              "format": "fyp-plan-v1",
              "tasks": [
                {
                  "title": "Собрать Клоринду",
                  "category": "characters",
                  "characterName": "Клориндa",
                  "weaponName": "Отпущение грехoв",
                  "artifactSetNames": ["Фрагмент гармонической фантазии"],
                  "subtasks": [
                    {"title": "Философия о Справедливости", "target": 38}
                  ]
                },
                {
                  "title": "Витая Бездна 12 этаж",
                  "category": "content"
                }
              ]
            }
        """.trimIndent()

        val imported = PlanJsonCodec.importFromJson(raw, dataset = ds, lang = "ru").getOrThrow()
        val charTask = imported[0].first
        assertEquals("10000098", charTask.characterId)
        assertEquals("11515", charTask.weaponId)
        assertEquals(listOf("15035"), charTask.artifactSetIds())
        assertEquals("104343", imported[0].second[0].materialId)
        assertEquals(listOf(2, 5, 7), imported[0].second[0].dungeonDays())
        assertEquals("content", imported[1].first.category)
    }

    @Test
    fun `imports real 9-task problematic AI json cleanly without crash, preserves manual subtasks, and resolves Cryo Traveler`() {
        val ds = LoadedDataset(
            charactersRu = listOf(
                CharacterRecord(id = "10000149", goodKey = "Anastasya", name = "Анастасия", element = "Cryo", rarity = 5),
                CharacterRecord(id = "10000130", goodKey = "Sandrone", name = "Сандроне", element = "Geo", rarity = 5),
                CharacterRecord(id = "10000135", goodKey = "Mitya", name = "Митя", element = "Pyro", rarity = 4),
                CharacterRecord(id = "10000076", goodKey = "Faruzan", name = "Фарузан", element = "Anemo", rarity = 4),
                CharacterRecord(id = "10000005-anemo", goodKey = "TravelerAnemo", name = "Путешественник (Анемо)", element = "Anemo", rarity = 5, isTraveler = true),
                CharacterRecord(id = "10000005-cryo", goodKey = "TravelerCryo", name = "Путешественник (Крио)", element = "Cryo", rarity = 5, isTraveler = true),
                CharacterRecord(id = "10000007-anemo", goodKey = "TravelerAnemo", name = "Путешественница (Анемо)", element = "Anemo", rarity = 5, isTraveler = true),
                CharacterRecord(id = "10000007-cryo", goodKey = "TravelerCryo", name = "Путешественница (Крио)", element = "Cryo", rarity = 5, isTraveler = true),
            ),
            weaponsRu = listOf(
                WeaponRecord(id = "15501", goodKey = "SkywardHarp", name = "Небесное крыло", weaponType = "Bow", rarity = 5),
                WeaponRecord(id = "15401", goodKey = "FavoniusWarbow", name = "Боевой лук Фавония", weaponType = "Bow", rarity = 4),
            ),
            artifactSets = listOf(
                ArtifactSetRecord(id = "15048", nameRu = "Сердце горна", nameEn = "Heart of the Hearth"),
                ArtifactSetRecord(id = "15049", nameRu = "Багряное доказательство", nameEn = "Crimson Proof"),
                ArtifactSetRecord(id = "15050", nameRu = "Эпохальное пришествие", nameEn = "Epochal Advent"),
                ArtifactSetRecord(id = "15002", nameRu = "Изумрудная тень", nameEn = "Viridescent Venerer"),
            ),
            materials = mapOf(
                "202" to MaterialRecord("202", "Mora", "Мора", "Mora", 3, "currency"),
                "104367" to MaterialRecord("104367", "PhilosophiesOfMercy", "Философия о «Милосердии»", "Philosophies of Mercy", 4, "book", days = listOf(1, 4, 7)),
                "101273" to MaterialRecord("101273", "AlvWormwood", "Полынь альвов", "Alv Wormwood", 1, "local"),
            ),
        )

        val problematic9TasksJson = """
            {
              "format": "fyp-plan-v1",
              "exportedAt": "2026-12-25T06:05:00Z",
              "tasks": [
                {
                  "id": "tsaritsa-prefarm-90-1-9-9",
                  "title": "Префарм Царицы: 90 ур. и 1/9/9 (цель 1/10/10)",
                  "notes": "Мировой босс (49/46) и Небесное крыло 90 ур. уже готовы.",
                  "priority": "P1",
                  "category": "characters",
                  "sortOrder": 0,
                  "completed": false,
                  "characterName": "Царица",
                  "weaponName": "Небесное крыло",
                  "artifactSetNames": ["Сердце горна"],
                  "currentLevel": 1,
                  "targetLevel": 90,
                  "currentAscended": false,
                  "targetAscended": false,
                  "currentTalents": [1, 1, 1],
                  "targetTalents": [1, 9, 9],
                  "subtasks": [
                    {"title": "Корона небесного порядка", "current": 2, "target": 8, "done": false},
                    {"title": "Ядра химер", "current": 0, "target": 63, "done": false},
                    {"title": "Полынь альвов", "current": 0, "target": 62, "done": false},
                    {"title": "Философия о «Милосердии»", "current": 0, "target": 15, "done": false},
                    {"title": "Мора", "current": 0, "target": 4000000, "done": false},
                    {"title": "Опыт героя (запас под 90 ур.)", "current": 0, "target": 1, "done": false}
                  ]
                },
                {
                  "id": "favonius-warbow-90-faruzan",
                  "title": "Боевой лук Фавония → 90 ур. (для Фарузан)",
                  "priority": "P1",
                  "category": "weapons",
                  "sortOrder": 1,
                  "completed": false,
                  "weaponName": "Боевой лук Фавония",
                  "targetLevel": 90,
                  "subtasks": [
                    {"title": "Докачать Боевой лук Фавония до 90 ур.", "current": 0, "target": 1, "done": false}
                  ]
                },
                {
                  "id": "sandrone-skill-8-10",
                  "title": "Сандроне: докачать E-шку (8 → 9/10)",
                  "priority": "P1",
                  "category": "characters",
                  "sortOrder": 2,
                  "completed": false,
                  "characterName": "Сандроне",
                  "subtasks": [
                    {"title": "Элементальный навык 8 → 9", "current": 0, "target": 1, "done": false},
                    {"title": "Элементальный навык 9 → 10 (опционально)", "current": 0, "target": 1, "done": false}
                  ]
                },
                {
                  "id": "mitya-skill-6-8",
                  "title": "Митя: докачать E-шку (6 → 8)",
                  "priority": "P1",
                  "category": "characters",
                  "sortOrder": 3,
                  "completed": false,
                  "characterName": "Митя",
                  "subtasks": [
                    {"title": "Элементальный навык 6 → 8", "current": 6, "target": 8, "done": false}
                  ]
                },
                {
                  "id": "cryo-traveler-talents-1-8-8",
                  "title": "Крио ГГ: таланты E и Q (1/4/4 → 1/8/8)",
                  "priority": "P2",
                  "category": "characters",
                  "sortOrder": 4,
                  "completed": false,
                  "characterName": "Путешественник (Крио)",
                  "artifactSetNames": ["Эпохальное пришествие"],
                  "currentTalents": [1, 4, 4],
                  "targetTalents": [1, 8, 8],
                  "subtasks": [
                    {"title": "Элементальный навык 4 → 8", "current": 4, "target": 8, "done": false},
                    {"title": "Взрыв стихии 4 → 8", "current": 4, "target": 8, "done": false}
                  ]
                },
                {
                  "id": "domain-1-hearth-and-crimson",
                  "title": "Данж 1: «Сердце горна» + «Багряное»",
                  "priority": "P2",
                  "category": "artifacts",
                  "sortOrder": 5,
                  "completed": false,
                  "artifactSetNames": ["Сердце горна", "Багряное доказательство"],
                  "subtasks": [
                    {"title": "Царица: 4 куска «Сердце горна»", "current": 0, "target": 4, "done": false}
                  ]
                },
                {
                  "id": "domain-2-epochal-advent",
                  "title": "Данж 2: «Эпохальное пришествие»",
                  "priority": "P2",
                  "category": "artifacts",
                  "sortOrder": 6,
                  "completed": false,
                  "artifactSetNames": ["Эпохальное пришествие"],
                  "subtasks": [
                    {"title": "Одетта: 4 куска «Эпохальное пришествие»", "current": 0, "target": 4, "done": false}
                  ]
                },
                {
                  "id": "strongbox-vv-faruzan",
                  "title": "Верстак: «Изумрудная тень» на Фарузан",
                  "priority": "P2",
                  "category": "artifacts",
                  "sortOrder": 7,
                  "completed": false,
                  "characterName": "Фарузан",
                  "artifactSetNames": ["Изумрудная тень"],
                  "subtasks": [
                    {"title": "Собрать 4 куска «Изумрудная тень»", "current": 0, "target": 4, "done": false}
                  ]
                },
                {
                  "id": "reference-teams-and-resin-stoplist",
                  "title": "Карта сетов отрядов и стоп-лист смолы",
                  "priority": "P4",
                  "category": "personal",
                  "sortOrder": 8,
                  "completed": false,
                  "subtasks": [
                    {"title": "Гарантированно забрать Царицу", "current": 0, "target": 1, "done": false}
                  ]
                }
              ]
            }
        """.trimIndent()

        val outcome = PlanJsonCodec.importDetailedFromJson(
            rawInput = problematic9TasksJson,
            dataset = ds,
            lang = "ru",
            travelerTwin = "lumine",
        ).getOrThrow()

        // ALL 9 tasks imported with ZERO skipped errors!
        assertEquals(0, outcome.skippedTaskErrors.size)
        assertEquals(9, outcome.tasks.size)

        // Task 1: Unmatched "Царица" must keep ALL 6 subtasks, warn transparently, and NOT corrupt characterId
        val (t1, s1) = outcome.tasks[0]
        assertNull(t1.characterId)
        assertEquals("15501", t1.weaponId)
        assertEquals(6, s1.size)
        assertTrue(outcome.warnings.any { it.contains("Царица") })
        assertEquals("104367", s1[3].materialId)
        assertEquals("202", s1[4].materialId)
        assertNull("Unmatched manual subtask must stay preserved with null materialId", s1[0].materialId)

        // Task 2: targetLevel=90 without currentLevel defaults cleanly to currentLevel=1
        val (t2, _) = outcome.tasks[1]
        assertEquals("15401", t2.weaponId)
        assertEquals(1, t2.parsedMeta().currentLevel)
        assertEquals(90, t2.parsedMeta().targetLevel)

        // Task 5: "Путешественник (Крио)" matches Lumine Cryo (NOT Anemo!), levels stay null
        val (t5, _) = outcome.tasks[4]
        assertEquals("10000007-cryo", t5.characterId)
        assertNull(t5.parsedMeta().currentLevel)
        assertNull(t5.parsedMeta().targetLevel)
        assertEquals(listOf(1, 4, 4), t5.parsedMeta().currentTalents)
        assertEquals(listOf(1, 8, 8), t5.parsedMeta().targetTalents)

        // Same JSON with Aether twin resolves to 10000005-cryo!
        val outcomeAether = PlanJsonCodec.importDetailedFromJson(
            rawInput = problematic9TasksJson,
            dataset = ds,
            lang = "ru",
            travelerTwin = "aether",
        ).getOrThrow()
        assertEquals("10000005-cryo", outcomeAether.tasks[4].first.characterId)
    }

    @Test
    fun `auto-calculates character with upgrading weapon, materialStocks overlay, and talents-only goal without levels`() {
        val ds = LoadedDataset(
            charactersRu = listOf(
                CharacterRecord(
                    id = "10000098",
                    goodKey = "Clorinde",
                    name = "Клоринда",
                    element = "Electro",
                    rarity = 5,
                    ascensionCosts = listOf(AscensionStage(6, 90, 120000, mapOf("113053" to 20))),
                    talentCosts = listOf(
                        TalentLevelCost(7, 120000, mapOf("104343" to 4)),
                        TalentLevelCost(8, 260000, mapOf("104343" to 6)),
                    ),
                ),
            ),
            weaponsRu = listOf(
                WeaponRecord(
                    id = "11515",
                    goodKey = "Absolution",
                    name = "Отпущение грехов",
                    rarity = 5,
                    ascensionCosts = listOf(AscensionStage(1, 40, 10000, mapOf("114053" to 5))),
                ),
            ),
            artifactSets = listOf(ArtifactSetRecord(id = "15035", nameRu = "Фрагмент гармонической фантазии", nameEn = "Fragment of Harmonic Whimsy")),
            materials = mapOf(
                "202" to MaterialRecord("202", "Mora", "Мора", "Mora", 3, "currency"),
                "104003" to MaterialRecord("104003", "HerosWit", "Опыт героя", "Hero's Wit", 4, "exp"),
                "104013" to MaterialRecord("104013", "MysticOre", "Волшебная руда усиления", "Mystic Enhancement Ore", 3, "weapon_exp"),
                "113053" to MaterialRecord("113053", "FontemerUnihorn", "Рог Фонтмера", "Fontemer Unihorn", 4, "boss"),
                "104343" to MaterialRecord("104343", "PhilosophiesOfJustice", "Философия о «Справедливости»", "Philosophies of Justice", 4, "book", days = listOf(2, 5, 7)),
                "114053" to MaterialRecord("114053", "BrokenGoblet", "Разбитая чаша", "Broken Goblet", 2, "weapon", days = listOf(3, 6, 7)),
            ),
        )

        val json = """
            {
              "format": "fyp-plan-v1",
              "tasks": [
                {
                  "id": "clorinde-talents-and-weapon",
                  "title": "Клоринда таланты + сигна",
                  "priority": "P1",
                  "category": "characters",
                  "characterName": "Клоринда",
                  "currentTalents": [1, 6, 6],
                  "targetTalents": [1, 8, 8],
                  "weaponName": "Отпущение грехов",
                  "weaponBuild": {
                    "needsUpgrade": true,
                    "currentLevel": 1,
                    "targetLevel": 40
                  },
                  "artifactSetNames": ["Фрагмент гармонической фантазии"],
                  "artifactNote": "КШ/КУ > АТК%",
                  "artifactSlots": [
                    {"slot": "flower", "state": 2},
                    {"slot": "sands", "state": 1, "desiredStat": "АТК%"}
                  ],
                  "materialStocks": {
                    "Философия о «Справедливости»": 8
                  }
                }
              ]
            }
        """.trimIndent()

        val outcome = PlanJsonCodec.importDetailedFromJson(json, dataset = ds, lang = "ru").getOrThrow()
        assertEquals(1, outcome.tasks.size)
        val (task, subs) = outcome.tasks[0]

        // Talents-only -> MUST NOT contain boss/EXP materials from ascension!
        assertFalse("Talents-only must not add boss mats", subs.any { it.materialId == "113053" })
        assertFalse("Talents-only must not add Hero's Wit", subs.any { it.materialId == "104003" })

        // Talent books present & materialStocks applied (8 owned out of 20 required!)
        val bookSub = subs.firstOrNull { it.materialId == "104343" }
        assertNotNull(bookSub)
        assertEquals(20, bookSub?.target)
        assertEquals(8, bookSub?.current)

        // Nested weapon upgrade subtasks tagged sourceGroup="weapon"!
        assertTrue(subs.any { it.materialId == "114053" && it.sourceGroup == "weapon" })
        assertTrue(subs.any { it.materialId == "202" && it.sourceGroup == "character" })
        assertTrue(subs.any { it.materialId == "202" && it.sourceGroup == "weapon" })

        // Artifact 5-slot metadata & note persisted cleanly (legacy "АТК%" normalized to canonical "ATK%")!
        val meta = task.parsedMeta()
        assertEquals("КШ/КУ > АТК%", meta.artifactNote)
        assertEquals(5, meta.artifactSlots.size)
        assertEquals(2, meta.artifactSlots.first { it.slot == "flower" }.state)
        val sandsSlot = meta.artifactSlots.first { it.slot == "sands" }
        assertEquals("ATK%", sandsSlot.effectiveMainStatCode())
        assertEquals("АТК%", sandsSlot.displayStatLabel(ru = true))

        // Clean export preserves GoalMeta with ZERO nulls
        val exported = PlanJsonCodec.exportToJson(listOf(PlannerTaskWithSubtasks(task, subs)), dataset = ds)
        assertFalse(exported.contains(": null"))
        assertTrue(exported.contains("\"weaponBuild\""))
        assertTrue(exported.contains("\"artifactSlots\""))
        assertTrue(exported.contains("\"artifactNote\": \"КШ/КУ > АТК%\""))

        val sampleFile = java.io.File("build/tmp/fyp_exported_plan_sample.json")
        sampleFile.parentFile?.mkdirs()
        sampleFile.writeText(exported, Charsets.UTF_8)
    }

    @Test
    fun `v104 round-trip preserves Long materialInventory, weeklyBossCollected, structured artifact mainStat and substats across all goal types`() {
        val ds = LoadedDataset(
            charactersRu = listOf(CharacterRecord(id = "10000098", goodKey = "Clorinde", name = "Клоринда", rarity = 5)),
            weaponsRu = listOf(WeaponRecord(id = "11515", goodKey = "Absolution", name = "Отпущение грехов", rarity = 5)),
            artifactSets = listOf(ArtifactSetRecord(id = "15035", nameRu = "Фрагмент гармонической фантазии", nameEn = "Fragment of Harmonic Whimsy")),
            materials = mapOf(
                "202" to MaterialRecord("202", "Mora", "Мора", "Mora", 3, "currency"),
                "104003" to MaterialRecord("104003", "HerosWit", "Опыт героя", "Hero's Wit", 4, "exp"),
                "104002" to MaterialRecord("104002", "AdventurersExperience", "Опыт искателя приключений", "Adventurer's Exp", 3, "exp"),
                "104001" to MaterialRecord("104001", "WanderersAdvice", "Опыт странника", "Wanderer's Advice", 2, "exp"),
            ),
        )
        val fullV104Json = """
            {
              "format": "fyp-plan-v1",
              "materialInventory": {
                "Мора": 5000000000,
                "Опыт героя": 420,
                "Опыт искателя приключений": 180,
                "Опыт странника": 95
              },
              "weeklyBossCollected": ["boss_arlecchino"],
              "tasks": [
                {
                  "id": "char-1",
                  "title": "Прокачать Клоринду",
                  "priority": "P1",
                  "category": "characters",
                  "characterName": "Клоринда",
                  "currentLevel": 70,
                  "currentAscended": true,
                  "targetLevel": 90,
                  "currentTalents": [1, 8, 8],
                  "targetTalents": [1, 10, 10],
                  "weaponName": "Отпущение грехов",
                  "weaponBuild": {"needsUpgrade": true, "currentLevel": 1, "targetLevel": 90},
                  "artifactSetNames": ["Фрагмент гармонической фантазии"],
                  "artifactSubStats": ["CRIT_RATE", "CRIT_DMG", "ATK%", "ER%"],
                  "artifactNote": "ВЭ 120%+",
                  "artifactSlots": [
                    {"slot": "flower", "state": 2, "mainStat": "HP"},
                    {"slot": "plume", "state": 2, "mainStat": "ATK"},
                    {"slot": "sands", "state": 1, "mainStat": "ATK%"},
                    {"slot": "goblet", "state": 0, "mainStat": "ELECTRO_DMG"},
                    {"slot": "circlet", "state": 1, "mainStat": "CRIT_DMG"}
                  ]
                },
                {
                  "id": "art-1",
                  "title": "Фарм Фрагмента",
                  "priority": "P2",
                  "category": "artifacts",
                  "artifactSetNames": ["Фрагмент гармонической фантазии"],
                  "artifactSubStats": ["CRIT_RATE", "CRIT_DMG"],
                  "artifactSlots": [
                    {"slot": "sands", "state": 1, "mainStat": "ATK%"},
                    {"slot": "goblet", "state": 0, "mainStat": "ELECTRO_DMG"}
                  ]
                },
                {
                  "id": "content-1",
                  "title": "Витая Бездна",
                  "priority": "P3",
                  "category": "content",
                  "subtasks": [{"title": "12 этаж", "current": 0, "target": 1}]
                },
                {
                  "id": "personal-1",
                  "title": "Личное дело",
                  "priority": "P4",
                  "category": "personal",
                  "subtasks": [{"title": "Сделать задачу", "current": 1, "target": 2}]
                }
              ]
            }
        """.trimIndent()

        val imported = PlanJsonCodec.importDetailedFromJson(fullV104Json, dataset = ds, lang = "ru").getOrThrow()
        assertEquals(4, imported.tasks.size)
        assertEquals(0, imported.skippedTaskErrors.size)
        assertEquals(5_000_000_000L, imported.accountWarehouseUpdates["202"])
        assertEquals(420L, imported.accountWarehouseUpdates["104003"])
        assertEquals(180L, imported.accountWarehouseUpdates["104002"])
        assertEquals(95L, imported.accountWarehouseUpdates["104001"])
        assertEquals(listOf("boss_arlecchino"), imported.weeklyBossCollectedKeys)

        val charMeta = imported.tasks[0].first.parsedMeta()
        assertEquals(listOf("CRIT_RATE", "CRIT_DMG", "ATK%", "ER%"), charMeta.artifactSubStats)
        assertEquals("ELECTRO_DMG", charMeta.artifactSlots.first { it.slot == "goblet" }.mainStat)

        val currentWeek = TodayDungeonResolver.currentServerWeekKey("EU")
        val exported = PlanJsonCodec.exportToJson(
            tasksWithSubtasks = imported.tasks.map { PlannerTaskWithSubtasks(it.first, it.second) },
            dataset = ds,
            accountStock = imported.accountWarehouseUpdates,
            weeklyBossStatuses = mapOf(
                "boss_arlecchino" to com.sirezhakrutoi.fyp.data.local.WeeklyBossStatusEntity("boss_arlecchino", currentWeek),
            ),
            currentWeekKey = currentWeek,
            server = "EU",
            lang = "ru",
        )
        assertFalse("Export must never emit literal nulls", exported.contains(": null"))
        assertTrue(exported.contains("\"materialInventory\""))
        assertTrue(exported.contains("5000000000"))
        assertTrue(exported.contains("\"weeklyBossCollected\""))
        assertTrue(exported.contains("\"artifactSubStats\""))
        assertTrue(exported.contains("\"mainStat\": \"ELECTRO_DMG\""))

        // Re-import exported JSON and verify full fidelity!
        val reimported = PlanJsonCodec.importDetailedFromJson(exported, dataset = ds, lang = "ru").getOrThrow()
        assertEquals(4, reimported.tasks.size)
        assertEquals(5_000_000_000L, reimported.accountWarehouseUpdates["202"])
        assertEquals(listOf("boss_arlecchino"), reimported.weeklyBossCollectedKeys)
        assertEquals(listOf("CRIT_RATE", "CRIT_DMG", "ATK%", "ER%"), reimported.tasks[0].first.parsedMeta().artifactSubStats)

        // Write real v1.0.4 exported sample for Python jsonschema validation against schema.json!
        val v104Sample = java.io.File("build/tmp/fyp_v104_exported_sample.json")
        v104Sample.parentFile?.mkdirs()
        v104Sample.writeText(exported, Charsets.UTF_8)
    }

    @Test
    fun `stress test handles legacy dungeonRuns, negative stocks, unknown fields, and isolated malformed tasks without crashing`() {
        val stressJson = """
            {
              "format": "fyp-plan-v1",
              "unknownTopField": true,
              "materialInventory": {
                "202": -500,
                "104003": 5000000000
              },
              "tasks": [
                {
                  "title": "",
                  "priority": "P1",
                  "category": "personal"
                },
                {
                  "id": "legacy-art",
                  "title": "Старые артефакты v1.0.2",
                  "priority": "P2",
                  "category": "artifacts",
                  "dungeonRuns": 40,
                  "unknownNested": {"a": 1},
                  "artifactSlots": [
                    {"slot": "sands", "state": 99, "desiredStat": "ВЭ%"},
                    {"slot": "goblet", "state": -3, "desiredStat": "Крио"},
                    {"slot": "circlet", "state": 2, "desiredStat": "КШ%"}
                  ],
                  "materialStocks": {
                    "202": -100
                  }
                },
                {
                  "id": "valid-note",
                  "title": "Корректная заметка",
                  "priority": "INVALID_PRIO",
                  "category": "weird_cat",
                  "subtasks": []
                }
              ]
            }
        """.trimIndent()

        val outcome = PlanJsonCodec.importDetailedFromJson(stressJson, dataset = null, lang = "ru").getOrThrow()
        assertEquals("Empty-title task skipped in isolation", 1, outcome.skippedTaskErrors.size)
        assertEquals("Both valid/legacy tasks imported", 2, outcome.tasks.size)
        assertEquals("Negative Mora clamped to 0", 0L, outcome.accountWarehouseUpdates["202"])
        assertEquals("Large Long value preserved", 5_000_000_000L, outcome.accountWarehouseUpdates["104003"])

        val legacyMeta = outcome.tasks[0].first.parsedMeta()
        val sands = legacyMeta.artifactSlots.first { it.slot == "sands" }
        val goblet = legacyMeta.artifactSlots.first { it.slot == "goblet" }
        val circlet = legacyMeta.artifactSlots.first { it.slot == "circlet" }
        assertEquals(2, sands.state) // clamped from 99
        assertEquals("ER%", sands.effectiveMainStatCode())
        assertEquals(0, goblet.state) // clamped from -3
        assertEquals("CRYO_DMG", goblet.effectiveMainStatCode())
        assertEquals("CRIT_RATE", circlet.effectiveMainStatCode())

        assertEquals("P2", outcome.tasks[1].first.priority)
        assertEquals("personal", outcome.tasks[1].first.category)
    }
}

