package com.sirezhakrutoi.fyp.domain

import com.sirezhakrutoi.fyp.data.local.PlannerTaskWithSubtasks
import com.sirezhakrutoi.fyp.data.model.ArtifactSetRecord
import com.sirezhakrutoi.fyp.data.model.CharacterRecord
import com.sirezhakrutoi.fyp.data.model.LoadedDataset
import com.sirezhakrutoi.fyp.data.model.MaterialRecord
import com.sirezhakrutoi.fyp.data.model.WeaponRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanJsonCodecTest {

    @Test
    fun `imports fenced AI json plan and round trips cleanly`() {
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

        val exported = PlanJsonCodec.exportToJson(imported.map { PlannerTaskWithSubtasks(it.first, it.second) })
        assertTrue(exported.contains("\"fyp-plan-v1\""))
        val reimported = PlanJsonCodec.importFromJson(exported).getOrThrow()
        assertEquals(2, reimported.size)
        assertEquals(listOf(2, 5, 7), reimported[0].second[0].dungeonDays())
    }

    @Test
    fun `fuzzy matches misspelled AI names to database IDs and normalizes legacy content category`() {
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
                  "title": "Старая задача контента",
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
        // Legacy "content" normalized to "personal" (Notes)
        assertEquals("personal", imported[1].first.category)
    }
}
