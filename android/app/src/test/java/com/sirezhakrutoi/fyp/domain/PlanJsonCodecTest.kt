package com.sirezhakrutoi.fyp.domain

import com.sirezhakrutoi.fyp.data.local.PlannerTaskWithSubtasks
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
}
