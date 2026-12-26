package com.sirezhakrutoi.fyp.domain

import com.sirezhakrutoi.fyp.data.model.KqmArtifactSetItem
import com.sirezhakrutoi.fyp.data.model.KqmBuild
import com.sirezhakrutoi.fyp.data.model.KqmGuideRecord
import com.sirezhakrutoi.fyp.data.model.KqmStatBuild
import com.sirezhakrutoi.fyp.data.model.KqmTeamItem
import com.sirezhakrutoi.fyp.data.model.KqmWeaponItem

/**
 * Pure presentation & localization helpers for the redesigned Archive KQM Guide screen.
 * Translates KQM stat strings, substat priorities, piece tags, and flex slot roles cleanly into RU/EN
 * while keeping legacy v2 guides seamlessly readable via [effectiveBuilds].
 */
object KqmGuideFormatter {

    private val statReplacementsRu: List<Pair<Regex, String>> = listOf(
        Regex("\\bEnergy\\s+Recharge\\b", RegexOption.IGNORE_CASE) to "ВЭ",
        Regex("\\bElemental\\s+Mastery\\b", RegexOption.IGNORE_CASE) to "МС",
        Regex("\\bHealing\\s+Bonus\\b", RegexOption.IGNORE_CASE) to "Бонус лечения",
        Regex("\\bPhysical\\s+DMG\\s*(?:Bonus|%)?", RegexOption.IGNORE_CASE) to "Физ. урон%",
        Regex("\\bPhys\\s+DMG\\s*(?:Bonus|%)?", RegexOption.IGNORE_CASE) to "Физ. урон%",
        Regex("\\bPyro\\s+DMG\\s*(?:Bonus|%)?", RegexOption.IGNORE_CASE) to "Пиро урон%",
        Regex("\\bHydro\\s+DMG\\s*(?:Bonus|%)?", RegexOption.IGNORE_CASE) to "Гидро урон%",
        Regex("\\bHydro%", RegexOption.IGNORE_CASE) to "Гидро урон%",
        Regex("\\bAnemo\\s+DMG\\s*(?:Bonus|%)?", RegexOption.IGNORE_CASE) to "Анемо урон%",
        Regex("\\bElectro\\s+DMG\\s*(?:Bonus|%)?", RegexOption.IGNORE_CASE) to "Электро урон%",
        Regex("\\bDendro\\s+DMG\\s*(?:Bonus|%)?", RegexOption.IGNORE_CASE) to "Дендро урон%",
        Regex("\\bCryo\\s+DMG\\s*(?:Bonus|%)?", RegexOption.IGNORE_CASE) to "Крио урон%",
        Regex("\\bGeo\\s+DMG\\s*(?:Bonus|%)?", RegexOption.IGNORE_CASE) to "Гео урон%",
        Regex("\\bCRIT\\s+Rate\\s*/\\s*DMG\\b", RegexOption.IGNORE_CASE) to "КШ / КУ",
        Regex("\\bCRIT\\s+Rate\\b", RegexOption.IGNORE_CASE) to "Крит. шанс",
        Regex("\\bCRIT\\s+DMG\\b", RegexOption.IGNORE_CASE) to "Крит. урон",
        Regex("\\bCRIT\\b", RegexOption.IGNORE_CASE) to "Криты",
        Regex("\\bFlat\\s+ATK\\b", RegexOption.IGNORE_CASE) to "АТК (числ.)",
        Regex("\\bFlat\\s+HP\\b", RegexOption.IGNORE_CASE) to "HP (числ.)",
        Regex("\\bFlat\\s+DEF\\b", RegexOption.IGNORE_CASE) to "Защ. (числ.)",
        Regex("\\bATK%", RegexOption.IGNORE_CASE) to "АТК%",
        Regex("\\bDEF%", RegexOption.IGNORE_CASE) to "Защ.%",
        Regex("\\bER%", RegexOption.IGNORE_CASE) to "ВЭ%",
        Regex("\\bER\\b") to "ВЭ",
        Regex("\\bEM\\b") to "МС",
        Regex("\\bATK\\b") to "АТК",
        Regex("\\bDEF\\b") to "Защ.",
        Regex("\\buntil\\s+requirements?\\b", RegexOption.IGNORE_CASE) to "до нормы",
        Regex("\\buntil\\s+req\\b", RegexOption.IGNORE_CASE) to "до нормы",
        Regex("\\bif\\s+Favonius\\b", RegexOption.IGNORE_CASE) to "с Фавонием",
        Regex("\\bAnything\\s+with\\b", RegexOption.IGNORE_CASE) to "Любой с",
        Regex("\\s+or\\s+", RegexOption.IGNORE_CASE) to " / ",
        Regex("\\bAny\\b") to "Любой",
    )

    private val flexReplacementsRu: List<Pair<Regex, String>> = listOf(
        Regex("\\bOff-?Field\\b", RegexOption.IGNORE_CASE) to "Карман.",
        Regex("\\bOn-?Field\\b", RegexOption.IGNORE_CASE) to "На поле",
        Regex("\\bAnemo\\b", RegexOption.IGNORE_CASE) to "Анемо",
        Regex("\\bPyro\\b", RegexOption.IGNORE_CASE) to "Пиро",
        Regex("\\bHydro\\b", RegexOption.IGNORE_CASE) to "Гидро",
        Regex("\\bElectro\\b", RegexOption.IGNORE_CASE) to "Электро",
        Regex("\\bDendro\\b", RegexOption.IGNORE_CASE) to "Дендро",
        Regex("\\bCryo\\b", RegexOption.IGNORE_CASE) to "Крио",
        Regex("\\bGeo\\b", RegexOption.IGNORE_CASE) to "Гео",
        Regex("\\bHealer\\b", RegexOption.IGNORE_CASE) to "Хил",
        Regex("\\bShielder\\b", RegexOption.IGNORE_CASE) to "Щит",
        Regex("\\bSustain\\b", RegexOption.IGNORE_CASE) to "Выжив.",
        Regex("\\bDefensive\\s+Utility\\b", RegexOption.IGNORE_CASE) to "Защита",
        Regex("\\bDefensive\\b", RegexOption.IGNORE_CASE) to "Защита",
        Regex("\\bOffensive\\s+Option\\b", RegexOption.IGNORE_CASE) to "Урон",
        Regex("\\bBuffer\\b", RegexOption.IGNORE_CASE) to "Баффер",
        Regex("\\bSupport\\b", RegexOption.IGNORE_CASE) to "Саппорт",
        Regex("\\bGrouper\\b", RegexOption.IGNORE_CASE) to "Стяжка",
        Regex("\\bBattery\\b", RegexOption.IGNORE_CASE) to "Батарейка",
        Regex("\\bFlex\\b", RegexOption.IGNORE_CASE) to "Гибкий",
        Regex("\\bAny\\b", RegexOption.IGNORE_CASE) to "Любой",
    )

    private val spaceCollapseRegex = Regex("[ \\t]+")

    fun localizeStatText(raw: String, ru: Boolean): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || !ru) return trimmed
        var out = trimmed
        for ((re, rep) in statReplacementsRu) {
            out = out.replace(re, rep)
        }
        return out.replace(spaceCollapseRegex, " ").trim()
    }

    fun localizeFlexLabel(raw: String, ru: Boolean): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || !ru) return trimmed
        var out = trimmed
        for ((re, rep) in flexReplacementsRu) {
            out = out.replace(re, rep)
        }
        return out.replace(spaceCollapseRegex, " ").trim()
    }

    fun localizePiecesBadge(piecesLabel: String, ru: Boolean): String = when (piecesLabel.trim().lowercase()) {
        "4pc" -> if (ru) "4 шт." else "4pc"
        "2+2" -> "2+2"
        "4pc / 2+2" -> if (ru) "4 / 2+2" else "4pc / 2+2"
        else -> piecesLabel.trim()
    }

    /**
     * Resolves canonical Traveler ID (`10000005-<elem>`) to the user's chosen twin (`aether` vs `lumine`),
     * so tapping Traveler inside any KQM team card opens the user's own twin with their custom name.
     */
    fun resolveTravelerTwinId(charId: String, travelerTwin: String): String {
        if (travelerTwin.equals("lumine", ignoreCase = true) && charId.startsWith("10000005-")) {
            return charId.replaceFirst("10000005-", "10000007-")
        }
        if (travelerTwin.equals("aether", ignoreCase = true) && charId.startsWith("10000007-")) {
            return charId.replaceFirst("10000007-", "10000005-")
        }
        return charId
    }

    /**
     * Returns structured v3 [KqmBuild] list, seamlessly adapting legacy v2 cached guides if present.
     */
    fun effectiveBuilds(guide: KqmGuideRecord): List<KqmBuild> {
        if (guide.builds.isNotEmpty()) return guide.builds
        // Graceful bridge if user still has an older cached v2 kqm_guides.json before sync
        val legacyStats = if (guide.mainStatsSlots.isNotEmpty() || guide.substatsPriority.isNotBlank()) {
            listOf(
                KqmStatBuild(
                    label = "",
                    sands = guide.mainStatsSlots["Sands"].orEmpty(),
                    goblet = guide.mainStatsSlots["Goblet"].orEmpty(),
                    circlet = guide.mainStatsSlots["Circlet"].orEmpty(),
                    substats = guide.substatsPriority,
                ),
            )
        } else {
            emptyList()
        }
        val legacySets = guide.artifactSetItems.map { item ->
            KqmArtifactSetItem(
                title = item.title,
                piecesLabel = if (item.title.contains("2pc", true)) "2+2" else "4pc",
                setIds = listOfNotNull(item.matchedId),
                details = item.details,
            )
        }
        val legacyWeapons = guide.weaponItems.map { item ->
            KqmWeaponItem(
                title = item.title,
                weaponIds = listOfNotNull(item.matchedId),
                details = item.details,
            )
        }
        val legacyTeams = guide.teamItems.map { item ->
            KqmTeamItem(
                title = item.title,
                archetype = item.tag,
                details = item.details,
            )
        }
        val hasAny = legacyStats.isNotEmpty() || legacySets.isNotEmpty() || legacyWeapons.isNotEmpty() || legacyTeams.isNotEmpty()
        return if (hasAny) {
            listOf(
                KqmBuild(
                    name = "",
                    statBuilds = legacyStats,
                    artifactSets = legacySets,
                    weapons = legacyWeapons,
                    teams = legacyTeams,
                ),
            )
        } else {
            emptyList()
        }
    }

    /**
     * Splits a substat priority string into clean ordered steps (preserving multi-line build variants).
     * Example: `"ER% (until req) > CRIT > ATK%"` -> `listOf("ВЭ% (до нормы)", "Криты", "АТК%")` (in RU).
     */
    fun parseSubstatPriorityLines(raw: String, ru: Boolean): List<Pair<String, List<String>>> {
        if (raw.isBlank()) return emptyList()
        return raw.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { line ->
                val colonIdx = line.indexOf(':')
                val (prefix, body) = if (colonIdx in 1..32 && !line.substring(0, colonIdx).contains('>')) {
                    line.substring(0, colonIdx).trim() to line.substring(colonIdx + 1).trim()
                } else {
                    "" to line
                }
                val localizedBody = localizeStatText(body, ru)
                val parts = localizedBody.split(">").map { it.trim() }.filter { it.isNotEmpty() }
                prefix to parts
            }
            .filter { it.second.isNotEmpty() }
    }

    /** Formats a concise 1-line summary of the build's main stats for the top TL;DR card. */
    fun compactMainStatsLine(statBuild: KqmStatBuild?, ru: Boolean): String {
        if (statBuild == null) return ""
        val parts = listOf(statBuild.sands, statBuild.goblet, statBuild.circlet)
            .filter { it.isNotBlank() }
            .map { localizeStatText(it, ru) }
        return parts.joinToString(" · ")
    }
}
