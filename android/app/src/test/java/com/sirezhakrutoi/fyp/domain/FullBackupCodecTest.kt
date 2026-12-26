package com.sirezhakrutoi.fyp.domain

import com.sirezhakrutoi.fyp.data.local.AccountArtifactEntity
import com.sirezhakrutoi.fyp.data.local.AppSettings
import com.sirezhakrutoi.fyp.data.local.BannerPityStateEntity
import com.sirezhakrutoi.fyp.data.local.MaterialInventoryEntity
import com.sirezhakrutoi.fyp.data.local.PlannerSubtaskEntity
import com.sirezhakrutoi.fyp.data.local.PlannerTaskEntity
import com.sirezhakrutoi.fyp.data.local.RedeemedCodeEntity
import com.sirezhakrutoi.fyp.data.local.TravelerProfileEntity
import com.sirezhakrutoi.fyp.data.local.WeeklyBossStatusEntity
import com.sirezhakrutoi.fyp.data.local.WishRecordEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FullBackupCodecTest {

    @Test
    fun `round trips all user data including Long materialInventory, weeklyBossStatuses, artifacts, Traveler 11521, and radianceCounter without authkey or cookies`() {
        val original = FullBackupPayload(
            settings = AppSettings(language = "ru", server = "EU", resinAmount = 145, showBeta = true),
            tasks = listOf(PlannerTaskEntity("t1", "Клоринда", priority = "P1")),
            subtasks = listOf(PlannerSubtaskEntity("s1", "t1", "Книги", current = 18, target = 26)),
            materialInventory = listOf(
                MaterialInventoryEntity("202", 4_100_000_000L),
                MaterialInventoryEntity("104003", 320L),
            ),
            weeklyBossStatuses = listOf(WeeklyBossStatusEntity("boss_arlecchino", "EU:2026-12-21")),
            accountArtifacts = listOf(AccountArtifactEntity("a1", "FragmentOfHarmonicWhimsy", "flower", 20, 5, "hp")),
            travelerProfile = TravelerProfileEntity(twin = "lumine", customName = "Люмин", weaponId = "11521"),
            wishes = listOf(WishRecordEntity("w1", "301", "301", "Clorinde", "Character", 5, "2025-05-01 10:00:00", 76, "radiance")),
            bannerPityStates = listOf(BannerPityStateEntity("301", pity5 = 12, pity4 = 4, guaranteed = false, radianceCounter = 3, totalPulls = 90)),
            redeemedCodes = listOf(RedeemedCodeEntity("GENSHINGIFT")),
        )

        val encoded = FullBackupCodec.encode(original)
        assertFalse("Backup must NEVER contain authkey", encoded.contains("authkey", ignoreCase = true))
        assertFalse("Backup must NEVER contain cookies", encoded.contains("cookie", ignoreCase = true))

        val decoded = FullBackupCodec.decode(encoded).getOrThrow()
        assertEquals(original.settings.resinAmount, decoded.settings.resinAmount)
        assertEquals(4_100_000_000L, decoded.materialInventory.first { it.materialId == "202" }.ownedCount)
        assertEquals("EU:2026-12-21", decoded.weeklyBossStatuses.single().collectedWeekKey)
        assertEquals(1, decoded.accountArtifacts.size)
        assertEquals("11521", decoded.travelerProfile?.weaponId)
        assertEquals(3, decoded.bannerPityStates.first().radianceCounter)
        assertEquals("GENSHINGIFT", decoded.redeemedCodes.first().code)
    }

    @Test
    fun `decodes legacy v103 backup without materialInventory or weeklyBossStatuses cleanly`() {
        val legacyJson = """
            {
              "format": "fyp-backup-v1",
              "appVersion": "1.0.3",
              "settings": {"language": "ru", "server": "EU", "resinAmount": 80},
              "tasks": [{"id": "t1", "title": "Старая цель", "priority": "P1", "category": "characters"}],
              "subtasks": [{"id": "s1", "taskId": "t1", "title": "Мора", "current": 1500000, "target": 4000000, "materialId": "202"}]
            }
        """.trimIndent()
        val decoded = FullBackupCodec.decode(legacyJson).getOrThrow()
        assertEquals(1, decoded.tasks.size)
        assertEquals(1, decoded.subtasks.size)
        assertTrue(decoded.materialInventory.isEmpty())
        assertTrue(decoded.weeklyBossStatuses.isEmpty())
    }
}

