package com.sirezhakrutoi.fyp.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WishImportEngineTest {

    private val stdNames = setOf("qiqi", "diluc", "jean", "mona", "keqing", "tighnari", "dehya", "mizuki")

    @Test
    fun `extractAuthkeyUrl finds valid URL and ignores plain text`() {
        val valid = "Copied: https://public-operation-hk4e-sg.hoyoverse.com/gacha_info/api/getGachaLog?authkey_ver=1&authkey=abc123XYZ&gacha_type=301"
        assertNotNull(WishImportEngine.extractAuthkeyUrl(valid))
        assertNull(WishImportEngine.extractAuthkeyUrl("https://example.com/no-authkey"))
    }

    @Test
    fun `imports UIGF v3 and v4, deduplicates pulls, tracks 4 star pity, and exports round trip`() {
        val uigfV3 = """
            {
              "info": {"uid": "700000001", "lang": "en-us", "uigf_version": "v3.0"},
              "list": [
                {"id": "101", "gacha_type": "301", "uigf_gacha_type": "301", "name": "Cool Steel", "item_type": "Weapon", "rank_type": "3", "time": "2025-01-01 10:00:01"},
                {"id": "102", "gacha_type": "301", "uigf_gacha_type": "301", "name": "Bennett", "item_type": "Character", "rank_type": "4", "time": "2025-01-01 10:00:02"},
                {"id": "103", "gacha_type": "400", "uigf_gacha_type": "301", "name": "Clorinde", "item_type": "Character", "rank_type": "5", "time": "2025-01-01 10:00:03"},
                {"id": "104", "gacha_type": "301", "uigf_gacha_type": "301", "name": "Raven Bow", "item_type": "Weapon", "rank_type": "3", "time": "2025-01-01 10:00:04"}
              ]
            }
        """.trimIndent()

        val r1 = WishImportEngine.importFromJson(uigfV3, emptyList(), stdNames).getOrThrow()
        assertEquals(4, r1.newAddedCount)
        val evState = r1.updatedStates.first { it.bannerType == "301" }
        assertEquals(1, evState.pity5) // 1 pull after Clorinde
        assertEquals(2, evState.pity4) // 2 pulls after Bennett (Clorinde + Raven Bow)

        // Re-importing same file adds 0 duplicates!
        val r2 = WishImportEngine.importFromJson(uigfV3, r1.mergedRecords, stdNames).getOrThrow()
        assertEquals(0, r2.newAddedCount)
        assertEquals(4, r2.mergedRecords.size)

        // Export UIGF v4 and re-import cleanly
        val exportedV4 = WishImportEngine.exportUigfV4(r1.mergedRecords)
        val r3 = WishImportEngine.importFromJson(exportedV4, emptyList(), stdNames).getOrThrow()
        assertEquals("UIGF v4", r3.sourceLabel)
        assertEquals(4, r3.mergedRecords.size)
    }

    @Test
    fun `imports and exports Paimon moe backup JSON`() {
        val paimon = """
            {
              "wish-counter-character-event": {
                "total": 2,
                "pulls": [
                  {"id": "p1", "name": "Qiqi", "type": "character", "rarity": 5, "time": "2025-02-01 12:00:00"},
                  {"id": "p2", "name": "Slingshot", "type": "weapon", "rarity": 3, "time": "2025-02-01 12:00:01"}
                ]
              },
              "wish-counter-chronicled": {
                "total": 1,
                "pulls": [
                  {"id": "c1", "name": "Shenhe", "type": "character", "rarity": 5, "time": "2025-02-02 12:00:00"}
                ]
              }
            }
        """.trimIndent()

        val imported = WishImportEngine.importFromJson(paimon, emptyList(), stdNames).getOrThrow()
        assertEquals("Paimon.moe", imported.sourceLabel)
        assertEquals(3, imported.mergedRecords.size)

        val ev = imported.updatedStates.first { it.bannerType == "301" }
        assertTrue(ev.guaranteed)
        assertEquals(2, ev.radianceCounter)

        val exported = WishImportEngine.exportPaimonMoeJson(imported.mergedRecords, imported.updatedStates.associateBy { it.bannerType })
        assertTrue(exported.contains("wish-counter-character-event"))
        assertTrue(exported.contains("wish-counter-chronicled"))
    }

    @Test
    fun `Paimon moe duplicate item slug ids do not collapse distinct pulls`() {
        val paimonWithSlugs = """
            {
              "wish-counter-character-event": {
                "total": 3,
                "pulls": [
                  {"id": "cool_steel", "name": "Cool Steel", "type": "weapon", "rarity": 3, "time": "2025-03-01 12:00:00"},
                  {"id": "cool_steel", "name": "Cool Steel", "type": "weapon", "rarity": 3, "time": "2025-03-01 12:00:00"},
                  {"id": "cool_steel", "name": "Cool Steel", "type": "weapon", "rarity": 3, "time": "2025-03-01 12:05:00"}
                ]
              }
            }
        """.trimIndent()

        val r1 = WishImportEngine.importFromJson(paimonWithSlugs, emptyList(), stdNames).getOrThrow()
        assertEquals(3, r1.mergedRecords.size)
        assertEquals(3, r1.newAddedCount)

        // Re-importing the exact same Paimon.moe export must still add 0 duplicates
        val r2 = WishImportEngine.importFromJson(paimonWithSlugs, r1.mergedRecords, stdNames).getOrThrow()
        assertEquals(3, r2.mergedRecords.size)
        assertEquals(0, r2.newAddedCount)
    }
}
