package com.sirezhakrutoi.fyp.domain

import com.sirezhakrutoi.fyp.data.model.CharacterRecord
import com.sirezhakrutoi.fyp.data.model.ConstellationEntry
import com.sirezhakrutoi.fyp.data.model.DictionaryTerm
import com.sirezhakrutoi.fyp.data.model.ScalingRow
import com.sirezhakrutoi.fyp.data.model.TalentEntry
import com.sirezhakrutoi.fyp.data.model.WeaponRecord
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LlmCopyFormatterTest {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private fun loadSeedCharsRu(): Map<String, CharacterRecord> {
        val file = File("src/main/assets/seed/characters_ru.json")
        if (!file.exists()) return emptyMap()
        return json.decodeFromString<List<CharacterRecord>>(file.readText(Charsets.UTF_8)).associateBy { it.id }
    }

    private fun loadSeedWeaponsRu(): Map<String, WeaponRecord> {
        val file = File("src/main/assets/seed/weapons_ru.json")
        if (!file.exists()) return emptyMap()
        return json.decodeFromString<List<WeaponRecord>>(file.readText(Charsets.UTF_8)).associateBy { it.id }
    }

    private fun assertNoMarkdown(text: String) {
        assertFalse("Must not contain bold markdown **", text.contains("**"))
        assertFalse("Must not contain code fences ```", text.contains("```"))
        assertFalse("Must not contain markdown headings ##", Regex("(?m)^#{1,6}\\s+").containsMatchIn(text))
    }

    @Test
    fun `4 star character uses 1 button with C1-C6 and Lv13 on C3 C5 boosted talents`() {
        val sample4Star = CharacterRecord(
            id = "10000032",
            name = "Беннет",
            rarity = 4,
            element = "Pyro",
            weaponType = "Sword",
            talents = listOf(
                TalentEntry("normal", 1, "Счастливый меч", "Обычные удары", scalings10 = listOf(ScalingRow("Удар 1", "88.0%")), scalings13 = listOf(ScalingRow("Удар 1", "105.0%"))),
                TalentEntry("skill", 2, "Чрезмерные стремления", "Пиро атака", scalings10 = listOf(ScalingRow("Нажатие", "248.0%")), scalings13 = listOf(ScalingRow("Нажатие", "292.0%"))),
                TalentEntry("burst", 9, "Волнительное приключение", "Поле вдохновения", scalings10 = listOf(ScalingRow("Бонус АТК", "101%")), scalings13 = listOf(ScalingRow("Бонус АТК", "119%"))),
            ),
            constellations = listOf(
                ConstellationEntry(1, "Мечты о приключениях", "Снимает ограничение HP"),
                ConstellationEntry(3, "Пылкая страсть", "Увеличивает навык на 3", extraTalentIndex = 2),
                ConstellationEntry(5, "Открытая душа", "Увеличивает взрыв на 3", extraTalentIndex = 9),
                ConstellationEntry(6, "Огненная храбрость", "Пиро инфузия"),
            ),
        )

        val buttons = LlmCopyFormatter.characterButtons(sample4Star, "ru")
        assertEquals(1, buttons.size)
        val out = buttons.first().content
        assertNoMarkdown(out)
        assertTrue(out.contains("88.0%"))   // Normal stayed Lv.10
        assertTrue(out.contains("292.0%"))  // Skill boosted to Lv.13
        assertTrue(out.contains("119%"))    // Burst boosted to Lv.13
        assertTrue(out.contains("C6 — Огненная храбрость"))
    }

    @Test
    fun `real seed verifies all 4 character rules, dictionary tooltips, Tartaglia Lyney extraData, and weapon rules`() {
        val chars = loadSeedCharsRu()
        val weapons = loadSeedWeaponsRu()
        if (chars.isEmpty() || weapons.isEmpty()) return

        // 1. Standard 5★ (Keqing 10000042) -> 1 button full kit + C1-C6
        val keqing = chars.getValue("10000042")
        assertEquals(CharacterCopyRule.SINGLE_FULL_C6, LlmCopyFormatter.ruleFor(keqing))
        val keqBtns = LlmCopyFormatter.characterButtons(keqing, "ru")
        assertEquals(1, keqBtns.size)
        assertNoMarkdown(keqBtns[0].content)
        assertTrue(keqBtns[0].content.contains("C6 —"))

        // 2. Temper Thyself 5★ (Clorinde 10000098) -> 2 buttons: Kit+C1 (Lv.10) & C2-C6 (Lv.13 inside C3/C5)
        val clorinde = chars.getValue("10000098")
        assertEquals(CharacterCopyRule.TEMPER_THYSELF_SPLIT, LlmCopyFormatter.ruleFor(clorinde))
        val clorBtns = LlmCopyFormatter.characterButtons(clorinde, "ru")
        assertEquals(2, clorBtns.size)
        assertNoMarkdown(clorBtns[0].content)
        assertNoMarkdown(clorBtns[1].content)
        assertTrue(clorBtns[0].content.contains("C1 —"))
        assertFalse(clorBtns[0].content.contains("C2 —"))
        assertTrue(clorBtns[1].content.contains("C2 —"))
        assertFalse(clorBtns[1].content.contains("C1 —"))
        assertTrue(clorBtns[1].content.contains("Скейлы 13 ур."))

        // 3. Limited 5★ NOT in Temper Thyself (Skirk 10000114) -> 2 buttons: Kit C0 & C1-C6 + Yatta dictionary tooltips!
        val skirk = chars.getValue("10000114")
        assertEquals(CharacterCopyRule.LIMITED_5_SPLIT, LlmCopyFormatter.ruleFor(skirk))
        val skirkBtns = LlmCopyFormatter.characterButtons(skirk, "ru")
        assertEquals(2, skirkBtns.size)
        assertNoMarkdown(skirkBtns[0].content)
        assertTrue("Skirk copy must include Yatta dictionary tooltips", skirkBtns[0].content.contains("ПОДСКАЗКИ ТЕРМИНОВ"))
        assertTrue(skirkBtns[1].content.contains("C1 —"))

        // 4. Lyney (10000084) C3 boosts Normal Attack (index 1) -> Lv.13 scalings of Normal Attack appear in C2-C6!
        val lyney = chars.getValue("10000084")
        val lyneyC3 = lyney.constellations.first { it.index == 3 }
        assertEquals(1, lyneyC3.extraTalentIndex)
        val lyneyCons = LlmCopyFormatter.characterButtons(lyney, "ru")[1].content
        assertTrue(lyneyCons.contains("Скейлы 13 ур."))

        // 5. Tartaglia (10000033) C3 boosts Skill (2), C5 boosts Burst (9)
        val childe = chars.getValue("10000033")
        assertEquals(2, childe.constellations.first { it.index == 3 }.extraTalentIndex)
        assertEquals(9, childe.constellations.first { it.index == 5 }.extraTalentIndex)

        // 6. Weapons: 4★ Favonius Sword (11401) -> R1/R5 slash; 5★ Exaiphanes Blade (11521) -> structural R1:/R5:
        val fav = weapons.getValue("11401")
        val favBtns = LlmCopyFormatter.weaponButtons(fav, "ru")
        assertEquals(1, favBtns.size)
        assertTrue(favBtns[0].content.contains("R1/R5"))
        assertTrue(favBtns[0].content.contains("/"))
        assertNoMarkdown(favBtns[0].content)

        val exa = weapons.getValue("11521")
        val exaBtns = LlmCopyFormatter.weaponButtons(exa, "ru")
        assertEquals(2, exaBtns.size) // Limited 5★ -> R1 + R1/R5
        assertTrue(exaBtns[1].content.contains("R1:"))
        assertTrue(exaBtns[1].content.contains("R5:"))
        assertNoMarkdown(exaBtns[1].content)

        // 7. Amos' Bow (15502) MUST be mapped as Bow ("Стрелковое"), NEVER Sword!
        val amos = weapons.getValue("15502")
        assertEquals("Bow", amos.weaponType)
        val amosBtns = LlmCopyFormatter.weaponButtons(amos, "ru")
        assertTrue("Amos' Bow must say Стрелковое", amosBtns[0].content.contains("Стрелковое"))
        assertFalse("Amos' Bow must NOT say Одноручный меч", amosBtns[0].content.contains("Одноручный меч"))
    }

    @Test
    fun `dictionary tooltips are included for matching scopes and custom Traveler name is respected`() {
        val ch = CharacterRecord(
            id = "10000007-pyro",
            name = "Путешественник",
            rarity = 5,
            isTraveler = true,
            talents = listOf(TalentEntry("skill", 2, "Skill", "Triggers Special State")),
            dictionary = listOf(DictionaryTerm("N1", "Special State", "Verbatim tooltip explanation", "talent")),
        )
        val text = LlmCopyFormatter.characterButtons(ch, "en", displayNameOverride = "Люмин").first().content
        assertTrue(text.startsWith("Люмин ("))
        assertTrue(text.contains("IN-GAME TERM TOOLTIPS"))
        assertTrue(text.contains("Special State: Verbatim tooltip explanation"))
        assertNoMarkdown(text)
    }
}
