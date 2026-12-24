package com.sirezhakrutoi.fyp.domain

import com.sirezhakrutoi.fyp.data.model.BossGuideRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BossGuideModelTest {

    @Test
    fun localizedRegionTranslatesAllLocalLegendRegionsToRussian() {
        val cases = mapOf(
            "Mondstadt" to "Мондштадт",
            "Liyue" to "Ли Юэ",
            "Inazuma" to "Инадзума",
            "Sumeru" to "Сумеру",
            "Fontaine" to "Фонтейн",
            "Natlan" to "Натлан",
            "Nod-Krai" to "Нод-Край",
            "Temple of Space" to "Храм Пространства",
            "Snezhnaya" to "Снежная",
        )
        cases.forEach { (en, ru) ->
            val rec = BossGuideRecord(id = "test_$en", nameRu = "Тест", nameEn = "Test", region = en)
            assertEquals(ru, rec.localizedRegion("ru"))
            assertEquals(en, rec.localizedRegion("en"))
        }
    }

    @Test
    fun immuneBossesExposeTrueImmunitiesWithout100PercentResistAndWikiFallback() {
        val vivianne = BossGuideRecord(
            id = "legend_vivianne",
            nameRu = "Вивианна Озёрная",
            nameEn = "Vivianne of the Lake",
            category = "legend",
            region = "Fontaine",
            resistances = mapOf("Pyro" to 10, "Electro" to 10),
            immunities = listOf("Hydro"),
            wikiUrlEn = "https://genshin-impact.fandom.com/wiki/Tainted_Water-Spouting_Phantasm",
            wikiUrlRu = "",
        )
        assertTrue("Hydro" in vivianne.immunities)
        assertFalse(vivianne.resistances.containsKey("Hydro"))
        assertEquals("Фонтейн", vivianne.localizedRegion("ru"))
        assertEquals(vivianne.wikiUrlEn, vivianne.localizedWikiUrl("ru"))
    }
}
