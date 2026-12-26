package com.sirezhakrutoi.fyp.domain

import com.sirezhakrutoi.fyp.data.model.KqmGuideRecord
import com.sirezhakrutoi.fyp.data.model.KqmNamedItem
import com.sirezhakrutoi.fyp.data.model.KqmStatBuild
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class KqmGuideFormatterTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun localizeStatTextTranslatesCommonStatsToRuAndPreservesEn() {
        assertEquals(
            "ВЭ / АТК%",
            KqmGuideFormatter.localizeStatText("Energy Recharge or ATK%", ru = true),
        )
        assertEquals(
            "Электро урон% / МС",
            KqmGuideFormatter.localizeStatText("Electro DMG Bonus / Elemental Mastery", ru = true),
        )
        assertEquals(
            "Крит. шанс / Крит. урон / Бонус лечения",
            KqmGuideFormatter.localizeStatText("CRIT Rate / CRIT DMG / Healing Bonus", ru = true),
        )
        assertEquals(
            "ВЭ% (до нормы)",
            KqmGuideFormatter.localizeStatText("ER% (until requirements)", ru = true),
        )
        assertEquals(
            "Electro DMG Bonus / EM",
            KqmGuideFormatter.localizeStatText("Electro DMG Bonus / EM", ru = false),
        )
    }

    @Test
    fun localizeFlexLabelTranslatesElementsAndRoles() {
        assertEquals("Анемо / Гибкий", KqmGuideFormatter.localizeFlexLabel("Anemo / Flex", ru = true))
        assertEquals("Карман. Пиро", KqmGuideFormatter.localizeFlexLabel("Off-Field Pyro", ru = true))
        assertEquals("Хил / Щит", KqmGuideFormatter.localizeFlexLabel("Healer / Shielder", ru = true))
        assertEquals("Защита", KqmGuideFormatter.localizeFlexLabel("Defensive Utility", ru = true))
        assertEquals("Off-Field Pyro", KqmGuideFormatter.localizeFlexLabel("Off-Field Pyro", ru = false))
    }

    @Test
    fun localizePiecesBadgeFormatsRuAndEn() {
        assertEquals("4 шт.", KqmGuideFormatter.localizePiecesBadge("4pc", ru = true))
        assertEquals("4pc", KqmGuideFormatter.localizePiecesBadge("4pc", ru = false))
        assertEquals("2+2", KqmGuideFormatter.localizePiecesBadge("2+2", ru = true))
        assertEquals("4 / 2+2", KqmGuideFormatter.localizePiecesBadge("4pc / 2+2", ru = true))
    }

    @Test
    fun resolveTravelerTwinIdMapsBetweenAetherAndLumine() {
        assertEquals("10000007-dendro", KqmGuideFormatter.resolveTravelerTwinId("10000005-dendro", "lumine"))
        assertEquals("10000005-hydro", KqmGuideFormatter.resolveTravelerTwinId("10000007-hydro", "aether"))
        assertEquals("10000022", KqmGuideFormatter.resolveTravelerTwinId("10000022", "lumine"))
    }

    @Test
    fun parseSubstatPriorityLinesSplitsSingleAndMultiBuildChains() {
        val single = KqmGuideFormatter.parseSubstatPriorityLines("ER% (until req) > CRIT > ATK%", ru = true)
        assertEquals(1, single.size)
        assertEquals("", single[0].first)
        assertEquals(listOf("ВЭ% (до нормы)", "Криты", "АТК%"), single[0].second)

        val multi = KqmGuideFormatter.parseSubstatPriorityLines(
            "On-Field: EM > CRIT\nOff-Field: ER% > HP%",
            ru = true,
        )
        assertEquals(2, multi.size)
        assertEquals("On-Field", multi[0].first)
        assertEquals(listOf("МС", "Криты"), multi[0].second)
        assertEquals("Off-Field", multi[1].first)
        assertEquals(listOf("ВЭ%", "HP%"), multi[1].second)
    }

    @Test
    fun compactMainStatsLineJoinsLocalizedSlots() {
        val sb = KqmStatBuild(
            sands = "Energy Recharge / ATK%",
            goblet = "Anemo DMG Bonus",
            circlet = "CRIT Rate / CRIT DMG",
        )
        assertEquals(
            "ВЭ / АТК% · Анемо урон% · Крит. шанс / Крит. урон",
            KqmGuideFormatter.compactMainStatsLine(sb, ru = true),
        )
    }

    @Test
    fun effectiveBuildsAdaptsLegacyV2GuideCleanly() {
        val legacy = KqmGuideRecord(
            characterId = "10000046",
            slug = "legacy-char",
            url = "https://keqingmains.com/q/legacy-char-quickguide/",
            title = "Legacy Quick Guide",
            mainStatsSlots = mapOf("Sands" to "ATK%", "Goblet" to "Pyro DMG", "Circlet" to "CRIT"),
            substatsPriority = "CRIT > ATK%",
            artifactSetItems = listOf(KqmNamedItem(title = "4pc Crimson Witch", matchedId = "15006", details = "BiS")),
            weaponItems = listOf(KqmNamedItem(title = "Staff of Homa", matchedId = "13501", details = "Top pick")),
            teamItems = listOf(KqmNamedItem(title = "Vaporize", tag = "Vape", details = "Classic")),
        )
        val builds = KqmGuideFormatter.effectiveBuilds(legacy)
        assertEquals(1, builds.size)
        assertEquals(1, builds[0].statBuilds.size)
        assertEquals("ATK%", builds[0].statBuilds[0].sands)
        assertEquals(listOf("15006"), builds[0].artifactSets[0].setIds)
        assertEquals(listOf("13501"), builds[0].weapons[0].weaponIds)
        assertEquals("Vaporize", builds[0].teams[0].title)
    }

    @Test
    fun bundledSeedKqmGuidesV3DecodeCleanlyWithZeroWebJunk() {
        val candidates = listOf(
            File("src/main/assets/seed/kqm_guides.json"),
            File("android/app/src/main/assets/seed/kqm_guides.json"),
        )
        val seedFile = candidates.firstOrNull { it.exists() }
            ?: error("Could not locate bundled seed kqm_guides.json from ${File(".").absolutePath}")

        val guides = json.decodeFromString<Map<String, KqmGuideRecord>>(seedFile.readText(Charsets.UTF_8))
        assertTrue("Expected at least 125 KQM guides, got ${guides.size}", guides.size >= 125)

        // Multi-build modern guides: Venti (10000022) and Keqing (10000042)
        val venti = guides["10000022"] ?: error("Missing Venti KQM guide")
        assertEquals("quick", venti.guideType)
        assertTrue("Venti should have >= 2 builds, got ${venti.builds.size}", venti.builds.size >= 2)
        assertTrue(venti.builds.all { it.statBuilds.isNotEmpty() && it.artifactSets.isNotEmpty() && it.weapons.isNotEmpty() })

        val keqing = guides["10000042"] ?: error("Missing Keqing KQM guide")
        assertEquals("quick", keqing.guideType)
        assertTrue("Keqing should have >= 3 builds, got ${keqing.builds.size}", keqing.builds.size >= 3)

        // Classic era Quick Guides: Sara (10000056), Hu Tao (10000046), Yaoyao (10000077)
        for (cid in listOf("10000056", "10000046", "10000077")) {
            val g = guides[cid] ?: error("Missing classic guide $cid")
            assertEquals("quick", g.guideType)
            val builds = KqmGuideFormatter.effectiveBuilds(g)
            assertTrue("Classic guide $cid should have builds", builds.isNotEmpty())
            assertTrue("Classic guide $cid missing statBuilds", builds.any { it.statBuilds.isNotEmpty() })
            assertTrue("Classic guide $cid missing artifactSets", builds.any { it.artifactSets.isNotEmpty() })
            assertTrue("Classic guide $cid missing weapons", builds.any { it.weapons.isNotEmpty() })
            assertTrue("Classic guide $cid missing teams", builds.any { it.teams.isNotEmpty() })
        }
        val yaoyao = guides.getValue("10000077")
        assertTrue(
            "Yaoyao should preserve >= 2 stat builds separately",
            yaoyao.builds.sumOf { it.statBuilds.size } >= 2,
        )

        // Extended-only guides: Xinyan (10000044) & Anemo Traveler (10000005-anemo)
        for (cid in listOf("10000044", "10000005-anemo")) {
            val g = guides[cid] ?: error("Missing extended-only guide $cid")
            assertEquals("extended_only", g.guideType)
            assertTrue("Extended-only guide $cid should have official infographic", g.graphics.isNotEmpty())
        }

        // Cross-corpus quality invariants: grouped weapons, 2+2 sets, clickable team slots, zero web junk
        var groupedWeaponCount = 0
        var comboSetCount = 0
        var clickableTeamSlots = 0
        val junkPattern = Regex("Hover over artifact images|Table of Contents|Click to expand", RegexOption.IGNORE_CASE)
        val gluedStatPattern = Regex("Sands:.*Goblet|Goblet:.*Circlet", RegexOption.IGNORE_CASE)

        for ((id, g) in guides) {
            for (b in g.builds) {
                for (sb in b.statBuilds) {
                    assertFalse("Glued stats in $id: ${sb.sands}", gluedStatPattern.containsMatchIn(sb.sands))
                    assertFalse("Glued stats in $id: ${sb.goblet}", gluedStatPattern.containsMatchIn(sb.goblet))
                    assertFalse("Glued stats in $id: ${sb.circlet}", gluedStatPattern.containsMatchIn(sb.circlet))
                    assertFalse("Junk in $id stats", junkPattern.containsMatchIn(sb.substats))
                }
                for (a in b.artifactSets) {
                    if (a.setIds.size >= 2) comboSetCount++
                    assertFalse("Junk in $id artifact details", junkPattern.containsMatchIn(a.details))
                }
                for (w in b.weapons) {
                    if (w.weaponIds.size >= 2) groupedWeaponCount++
                    assertFalse("Junk in $id weapon details", junkPattern.containsMatchIn(w.details))
                }
                for (t in b.teams) {
                    clickableTeamSlots += t.slots.count { it.characterId != null }
                    assertFalse("Junk in $id team details", junkPattern.containsMatchIn(t.details))
                }
            }
        }
        assertTrue("Expected >= 100 grouped multi-weapon items, got $groupedWeaponCount", groupedWeaponCount >= 100)
        assertTrue("Expected >= 35 2+2 combo artifact sets, got $comboSetCount", comboSetCount >= 35)
        assertTrue("Expected >= 1000 clickable team slots, got $clickableTeamSlots", clickableTeamSlots >= 1000)
    }
}
