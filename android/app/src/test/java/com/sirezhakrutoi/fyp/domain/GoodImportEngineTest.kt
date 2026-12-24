package com.sirezhakrutoi.fyp.domain

import com.sirezhakrutoi.fyp.data.model.CharacterRecord
import com.sirezhakrutoi.fyp.data.model.MaterialRecord
import com.sirezhakrutoi.fyp.data.model.WeaponRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GoodImportEngineTest {

    private val chars = listOf(
        CharacterRecord(id = "10000098", goodKey = "Clorinde", name = "Clorinde"),
        CharacterRecord(id = "10000005-pyro", goodKey = "TravelerPyro", name = "Traveler"),
    )
    private val weapons = listOf(
        WeaponRecord(id = "11521", goodKey = "ExaiphanesBlade", name = "Exaiphanes Blade"),
    )
    private val mats = mapOf(
        "104343" to MaterialRecord(id = "104343", goodKey = "PhilosophiesOfJustice", nameEn = "Philosophies of Justice"),
    )

    @Test
    fun `parses materials, characters, weapons, and artifacts while reporting unmapped keys and missing Traveler`() {
        val goodJson = """
            {
              "format": "GOOD",
              "version": 2,
              "source": "Inventory Kamera",
              "materials": {
                "PhilosophiesOfJustice": 24,
                "MysteryFutureMaterial": 5
              },
              "characters": [
                {"key": "Clorinde", "level": 80, "ascension": 5, "constellation": 1, "talent": {"auto": 1, "skill": 9, "burst": 8}},
                {"key": "UnknownNewHero", "level": 1, "ascension": 0}
              ],
              "weapons": [
                {"key": "ExaiphanesBlade", "level": 90, "ascension": 6, "refinement": 5, "location": ""}
              ],
              "artifacts": [
                {"setKey": "FragmentOfHarmonicWhimsy", "slotKey": "flower", "level": 20, "rarity": 5, "mainStatKey": "hp", "location": "Clorinde", "substats": [{"key": "critRate_", "value": 10.5}]}
              ]
            }
        """.trimIndent()

        val outcome = GoodImportEngine.parse(goodJson, chars, weapons, mats).getOrThrow()
        assertEquals(1, outcome.materials.size)
        assertEquals(24, outcome.materials[0].count)
        assertEquals(1, outcome.characters.size)
        assertEquals(9, outcome.characters[0].talentSkill)
        assertEquals(1, outcome.weapons.size)
        assertEquals("11521", outcome.weapons[0].weaponId)
        assertEquals(1, outcome.artifacts.size)
        assertEquals("flower", outcome.artifacts[0].slotKey)

        // Transparent unmapped report (never silently dropped)
        assertEquals(listOf("MysteryFutureMaterial"), outcome.report.unmappedMaterials)
        assertEquals(listOf("UnknownNewHero"), outcome.report.unmappedCharacters)
        // Traveler missing -> triggers Traveler Setup Wizard automatically!
        assertTrue(outcome.report.travelerMissing)
    }

    @Test
    fun `travelerMissing is false when Traveler is present in GOOD`() {
        val goodJson = """
            {
              "format": "GOOD",
              "version": 2,
              "characters": [
                {"key": "TravelerPyro", "level": 90, "ascension": 6, "constellation": 6}
              ]
            }
        """.trimIndent()
        val outcome = GoodImportEngine.parse(goodJson, chars, weapons, mats).getOrThrow()
        assertFalse(outcome.report.travelerMissing)
        assertEquals("10000005-pyro", outcome.characters[0].characterId)
    }
}
