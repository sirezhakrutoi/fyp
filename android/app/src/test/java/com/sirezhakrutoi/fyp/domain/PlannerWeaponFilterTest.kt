package com.sirezhakrutoi.fyp.domain

import com.sirezhakrutoi.fyp.data.model.WeaponRecord
import com.sirezhakrutoi.fyp.ui.CalcConfigState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlannerWeaponFilterTest {

    private val catalog = listOf(
        WeaponRecord(id = "12511", goodKey = "BeaconOfTheReedSea", name = "Маяк тростникового моря", rarity = 5, weaponType = "Claymore"),
        WeaponRecord(id = "12401", goodKey = "FavoniusGreatsword", name = "Двуручный меч Фавония", rarity = 4, weaponType = "Claymore"),
        WeaponRecord(id = "15502", goodKey = "AmosBow", name = "Лук Амоса", rarity = 5, weaponType = "Bow"),
        WeaponRecord(id = "15401", goodKey = "FavoniusWarbow", name = "Боевой лук Фавония", rarity = 4, weaponType = "Bow"),
        WeaponRecord(id = "11521", goodKey = "ExaiphanesBlade", name = "Клинок озарения", rarity = 5, weaponType = "Sword"),
        WeaponRecord(id = "13509", goodKey = "EngulfingLightning", name = "Сияющая жатва", rarity = 5, weaponType = "Polearm"),
        WeaponRecord(id = "14502", goodKey = "LostPrayerToTheSacredWinds", name = "Молитва святым ветрам", rarity = 5, weaponType = "Catalyst"),
    )

    @Test
    fun `claymore character picker strictly shows only claymores even with cross-type query or KQM ids`() {
        val result = PlannerWeaponFilter.filterForPicker(
            weapons = catalog,
            requiredWeaponType = "Claymore",
            query = "",
            kqmRecommendedIds = listOf("12511", "15502"), // includes a Bow ID on purpose to test strict guard
        )

        assertEquals(listOf("12511"), result.recommended.map { it.id })
        assertEquals(listOf("12401"), result.others.map { it.id })
        val allShown = result.recommended + result.others
        assertTrue("All shown weapons must be Claymores", allShown.all { it.weaponType == "Claymore" })
        assertFalse("Bows must never appear for a Claymore character", allShown.any { it.weaponType == "Bow" })

        // Searching "Лук" while attaching to a Claymore character must return empty, not leak Bows
        val bowSearch = PlannerWeaponFilter.filterForPicker(
            weapons = catalog,
            requiredWeaponType = "Claymore",
            query = "Лук",
            kqmRecommendedIds = listOf("12511"),
        )
        assertTrue(bowSearch.recommended.isEmpty())
        assertTrue(bowSearch.others.isEmpty())
    }

    @Test
    fun `standalone weapon goal without character keeps all weapon types available`() {
        val result = PlannerWeaponFilter.filterForPicker(
            weapons = catalog,
            requiredWeaponType = null,
            query = "",
            kqmRecommendedIds = listOf("12511"),
        )

        assertTrue("Standalone weapon picker has no character-specific KQM recs", result.recommended.isEmpty())
        assertEquals(catalog.size, result.others.size)
        assertEquals(
            setOf("Claymore", "Bow", "Sword", "Polearm", "Catalyst"),
            result.others.map { it.weaponType }.toSet(),
        )

        // Searching "Фавония" in standalone mode finds both Claymore and Bow Favonius weapons
        val favSearch = PlannerWeaponFilter.filterForPicker(
            weapons = catalog,
            requiredWeaponType = "",
            query = "Фавония",
        )
        assertEquals(setOf("12401", "15401"), favSearch.others.map { it.id }.toSet())
    }

    @Test
    fun `isCompatibleWithCharacter validates weapon type case-insensitively`() {
        val claymore = catalog.first { it.id == "12511" }
        val bow = catalog.first { it.id == "15502" }

        assertTrue(PlannerWeaponFilter.isCompatibleWithCharacter(claymore, "Claymore"))
        assertTrue(PlannerWeaponFilter.isCompatibleWithCharacter(claymore, "claymore"))
        assertFalse(PlannerWeaponFilter.isCompatibleWithCharacter(bow, "Claymore"))
        assertTrue(PlannerWeaponFilter.isCompatibleWithCharacter(null, "Claymore"))
        assertTrue(PlannerWeaponFilter.isCompatibleWithCharacter(bow, null))
    }

    @Test
    fun `calculator starts clean with no preselected character or weapon`() {
        val fresh = CalcConfigState()
        assertNull("Fresh Calculator must not preselect a character", fresh.selectedCharacterId)
        assertNull("Fresh Calculator must not preselect a weapon", fresh.selectedWeaponId)
        assertEquals("", fresh.moraOwnedInput)
    }
}
