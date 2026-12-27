package com.sirezhakrutoi.fyp.domain

import com.sirezhakrutoi.fyp.data.local.PlannerSubtaskEntity
import com.sirezhakrutoi.fyp.data.local.PlannerTaskEntity
import com.sirezhakrutoi.fyp.data.local.PlannerTaskWithSubtasks
import com.sirezhakrutoi.fyp.data.model.DungeonsDataset
import com.sirezhakrutoi.fyp.data.model.MaterialRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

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
    fun `weekly boss key flips strictly at Monday 04_00 for EU, Asia, and NA`() {
        // 2026-12-28 is Monday.
        // EU (UTC+1): Monday 03:59 = 02:59 UTC -> STILL previous week (2026-12-21)!
        assertEquals("EU:2026-12-21", TodayDungeonResolver.currentServerWeekKey("EU", Instant.parse("2026-12-28T02:59:00Z")))
        // EU (UTC+1): Monday 04:00 = 03:00 UTC -> FLIPS to new week (2026-12-28)!
        assertEquals("EU:2026-12-28", TodayDungeonResolver.currentServerWeekKey("EU", Instant.parse("2026-12-28T03:00:00Z")))

        // Asia (UTC+8): Monday 03:59 = Sunday 19:59 UTC -> previous week; Monday 04:00 = Sunday 20:00 UTC -> new week!
        assertEquals("ASIA:2026-12-21", TodayDungeonResolver.currentServerWeekKey("Asia", Instant.parse("2026-12-27T19:59:00Z")))
        assertEquals("ASIA:2026-12-28", TodayDungeonResolver.currentServerWeekKey("Asia", Instant.parse("2026-12-27T20:00:00Z")))

        // NA (UTC-5): Monday 03:59 = Monday 08:59 UTC -> previous week; Monday 04:00 = Monday 09:00 UTC -> new week!
        assertEquals("NA:2026-12-21", TodayDungeonResolver.currentServerWeekKey("NA", Instant.parse("2026-12-28T08:59:00Z")))
        assertEquals("NA:2026-12-28", TodayDungeonResolver.currentServerWeekKey("NA", Instant.parse("2026-12-28T09:00:00Z")))

        assertNotEquals(
            TodayDungeonResolver.currentServerWeekKey("EU", Instant.parse("2026-12-28T02:59:00Z")),
            TodayDungeonResolver.currentServerWeekKey("EU", Instant.parse("2026-12-28T03:00:00Z")),
        )
    }

    @Test
    fun `converts 04_00 server reset accurately to device local timezone and strips verbose dungeon prefixes`() {
        val now = Instant.parse("2026-12-24T10:00:00Z")
        // EU 04:00 (UTC+1) == 03:00 UTC == 08:00 in Asia/Almaty (UTC+5) and 06:00 in Europe/Moscow (UTC+3)
        assertEquals("08:00", TodayDungeonResolver.localResetClockText("EU", ZoneId.of("Asia/Almaty"), now))
        assertEquals("06:00", TodayDungeonResolver.localResetClockText("EU", ZoneId.of("Europe/Moscow"), now))
        // Asia 04:00 (UTC+8) == 20:00 UTC == 01:00 in Asia/Almaty (UTC+5)
        assertEquals("01:00", TodayDungeonResolver.localResetClockText("Asia", ZoneId.of("Asia/Almaty"), now))
        // NA 04:00 (UTC-5) == 09:00 UTC == 14:00 in Asia/Almaty (UTC+5)
        assertEquals("14:00", TodayDungeonResolver.localResetClockText("NA", ZoneId.of("Asia/Almaty"), now))

        assertEquals("Бледный забытый цветок", TodayDungeonResolver.cleanDungeonName("Подземелье мастерства: Бледный забытый цветок"))
        assertEquals("Сад Сесилии", TodayDungeonResolver.cleanDungeonName("Подземелье воли: Сад Сесилии"))
        assertEquals("Pale Forgotten Glory", TodayDungeonResolver.cleanDungeonName("Domain of Mastery: Pale Forgotten Glory"))
    }

    @Test
    fun `Clorinde Justice books appear on Tue Fri Sun and reflect 3-to-1 alchemy coverage`() {
        val mats = mapOf(
            "104342" to MaterialRecord("104342", "GuideToJustice", "Указания о Справедливости", "Guide to Justice", 3, "book", days = listOf(2, 5, 7)),
            "104343" to MaterialRecord("104343", "PhilosophiesOfJustice", "Философия о Справедливости", "Philosophies of Justice", 4, "book", craftFromId = "104342", days = listOf(2, 5, 7)),
        )
        val dungeons = DungeonsDataset(materialDays = mapOf("104342" to listOf(2, 5, 7), "104343" to listOf(2, 5, 7)))
        val task = PlannerTaskWithSubtasks(
            PlannerTaskEntity("t1", "Клоринда"),
            listOf(PlannerSubtaskEntity("s1", "t1", "Философия", 10, null, 15, false, "104343", "2,5,7", 0)),
        )

        // Thursday noon EU -> NOT farmable today!
        val thursdayItems = TodayDungeonResolver.resolveTodayItems(listOf(task), dungeons, mats, "EU", "ru", Instant.parse("2026-12-24T12:00:00Z"))
        assertTrue("Justice books must NOT appear on Thursday", thursdayItems.isEmpty())

        // Friday noon EU -> farmable!
        val fridayItems = TodayDungeonResolver.resolveTodayItems(listOf(task), dungeons, mats, "EU", "ru", Instant.parse("2026-12-25T12:00:00Z"))
        assertEquals(1, fridayItems.size)
        assertEquals(false, fridayItems[0].completed)

        // With 15 surplus Guides in extraStock -> 5 Philosophies crafted -> covered 15/15 -> completed=true!
        val coveredFriday = TodayDungeonResolver.resolveTodayItems(
            listOf(task), dungeons, mats, "EU", "ru", Instant.parse("2026-12-25T12:00:00Z"),
            extraStock = mapOf("104342" to 15),
        )
        assertTrue(coveredFriday[0].completed)

        // Sunday noon EU -> all domains open!
        val sundayItems = TodayDungeonResolver.resolveTodayItems(listOf(task), dungeons, mats, "EU", "ru", Instant.parse("2026-12-27T12:00:00Z"))
        assertEquals(1, sundayItems.size)
    }

    @Test
    fun `HoYoLAB daily check-in indicator clears on tap and re-activates at 04_00 server reset`() {
        // Before first check-in -> always pending
        val euBeforeReset = Instant.parse("2026-12-27T02:59:00Z") // EU 03:59 Sun -> still Sat 2026-12-26
        val euAtReset = Instant.parse("2026-12-27T03:00:00Z")     // EU 04:00 Sun -> flips to Sun 2026-12-27
        assertEquals("EU:2026-12-26", TodayDungeonResolver.currentServerDayKey("EU", euBeforeReset))
        assertEquals("EU:2026-12-27", TodayDungeonResolver.currentServerDayKey("EU", euAtReset))
        assertTrue(TodayDungeonResolver.isHoyolabCheckInPending("", "EU", euBeforeReset))

        // User checks in at 03:59 EU -> saved key "EU:2026-12-26" -> indicator turns OFF
        val savedKey = TodayDungeonResolver.currentServerDayKey("EU", euBeforeReset)
        assertEquals(false, TodayDungeonResolver.isHoyolabCheckInPending(savedKey, "EU", euBeforeReset))

        // One minute later at 04:00 EU -> daily reset occurred -> indicator lights up AGAIN
        assertTrue(TodayDungeonResolver.isHoyolabCheckInPending(savedKey, "EU", euAtReset))

        // Asia (UTC+8): 19:59 UTC is 03:59 next day -> still previous day; 20:00 UTC is 04:00 -> flips!
        assertEquals("ASIA:2026-12-26", TodayDungeonResolver.currentServerDayKey("Asia", Instant.parse("2026-12-26T19:59:00Z")))
        assertEquals("ASIA:2026-12-27", TodayDungeonResolver.currentServerDayKey("Asia", Instant.parse("2026-12-26T20:00:00Z")))

        // NA (UTC-5): 08:59 UTC is 03:59 -> still previous day; 09:00 UTC is 04:00 -> flips!
        assertEquals("NA:2026-12-26", TodayDungeonResolver.currentServerDayKey("NA", Instant.parse("2026-12-27T08:59:00Z")))
        assertEquals("NA:2026-12-27", TodayDungeonResolver.currentServerDayKey("NA", Instant.parse("2026-12-27T09:00:00Z")))

        // Switching server re-evaluates check-in independently
        assertTrue(TodayDungeonResolver.isHoyolabCheckInPending(savedKey, "Asia", euBeforeReset))
    }
}

