package com.sirezhakrutoi.fyp.domain

import com.sirezhakrutoi.fyp.data.local.PlannerSubtaskEntity
import com.sirezhakrutoi.fyp.data.local.PlannerTaskEntity
import com.sirezhakrutoi.fyp.data.local.PlannerTaskWithSubtasks
import com.sirezhakrutoi.fyp.data.model.DungeonsDataset
import com.sirezhakrutoi.fyp.data.model.MaterialRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class TodayDungeonResolverTest {

    @Test
    fun `respects 04_00 server reset boundary for EU, Asia, and NA`() {
        // 2026-12-24 is Thursday.
        // At 02:59 UTC -> EU (UTC+1) is 03:59 Thu -> still Wednesday (3)!
        val euBeforeReset = Instant.parse("2026-12-24T02:59:00Z")
        assertEquals(3, TodayDungeonResolver.currentServerDayOfWeek("EU", euBeforeReset))

        // At 03:00 UTC -> EU (UTC+1) is 04:00 Thu -> flips to Thursday (4)!
        val euAtReset = Instant.parse("2026-12-24T03:00:00Z")
        assertEquals(4, TodayDungeonResolver.currentServerDayOfWeek("EU", euAtReset))

        // Asia (UTC+8) at 02:59 UTC is 10:59 Thu -> already Thursday (4)!
        assertEquals(4, TodayDungeonResolver.currentServerDayOfWeek("Asia", euBeforeReset))

        // NA (UTC-5) at 08:59 UTC is 03:59 Thu -> still Wednesday (3)!
        assertEquals(3, TodayDungeonResolver.currentServerDayOfWeek("NA", Instant.parse("2026-12-24T08:59:00Z")))
    }

    @Test
    fun `Clorinde Justice books appear on Tue Fri Sun and NOT on Thursday`() {
        val mats = mapOf(
            "104343" to MaterialRecord("104343", "PhilosophiesOfJustice", "Философия о Справедливости", "Philosophies of Justice", 4, "book", days = listOf(2, 5, 7)),
        )
        val dungeons = DungeonsDataset(materialDays = mapOf("104343" to listOf(2, 5, 7)))
        val task = PlannerTaskWithSubtasks(
            PlannerTaskEntity("t1", "Клоринда"),
            listOf(PlannerSubtaskEntity("s1", "t1", "Философия", 10, null, 38, false, "104343", "2,5,7", 0)),
        )

        // Thursday noon EU -> NOT farmable today!
        val thursdayItems = TodayDungeonResolver.resolveTodayItems(listOf(task), dungeons, mats, "EU", "ru", Instant.parse("2026-12-24T12:00:00Z"))
        assertTrue("Justice books must NOT appear on Thursday", thursdayItems.isEmpty())

        // Friday noon EU -> farmable!
        val fridayItems = TodayDungeonResolver.resolveTodayItems(listOf(task), dungeons, mats, "EU", "ru", Instant.parse("2026-12-25T12:00:00Z"))
        assertEquals(1, fridayItems.size)

        // Sunday noon EU -> all domains open!
        val sundayItems = TodayDungeonResolver.resolveTodayItems(listOf(task), dungeons, mats, "EU", "ru", Instant.parse("2026-12-27T12:00:00Z"))
        assertEquals(1, sundayItems.size)
    }
}
