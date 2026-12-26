package com.sirezhakrutoi.fyp.domain

import com.sirezhakrutoi.fyp.data.local.PlannerSubtaskEntity
import com.sirezhakrutoi.fyp.data.local.PlannerTaskEntity
import com.sirezhakrutoi.fyp.data.model.CharacterRecord
import com.sirezhakrutoi.fyp.data.model.MaterialRecord
import com.sirezhakrutoi.fyp.data.model.WeaponRecord
import java.util.UUID
import kotlin.math.ceil
import kotlin.math.max

data class CalculatorMaterialNeed(
    val materialId: String,
    val name: String,
    val rarity: Int,
    val category: String,
    val iconUrl: String,
    val requiredTotal: Int,
    val ownedDirect: Int,
    val craftedFromLower: Int,
    val missingAfterAlchemy: Int,
    val days: List<Int>,
    val dungeonName: String?,
)

data class AlchemyStep(
    val fromMaterialId: String,
    val fromName: String,
    val toMaterialId: String,
    val toName: String,
    val craftCount: Int,
    val consumedLower: Int,
)

data class CalculationResult(
    val title: String,
    val materials: List<CalculatorMaterialNeed>,
    val alchemySteps: List<AlchemyStep>,
    val totalMora: Int,
    val missingMora: Int,
    val totalExp: Long,
    val heroWitCount: Int,
    val missingHeroWit: Int,
    val adventurerExpCount: Int,
    val missingAdventurerExp: Int,
    val mysticOreCount: Int,
    val missingMysticOre: Int,
    val masterlessStellaFortuna: Int, // 0 for <=90, 1 for 95, 3 for 100
    val estimatedResin: Int,
    val estimatedDays: Int,
)

data class PlannerSubtaskAlchemyInfo(
    val materialId: String,
    val ownedDirect: Int,
    val craftedFromLower: Int,
    val effectiveTotal: Int,
    val target: Int,
    val missingAfterAlchemy: Int,
    val coveredWithAlchemy: Boolean,
)

data class PlannerGoalAlchemyReport(
    val byMaterialId: Map<String, PlannerSubtaskAlchemyInfo>,
    val steps: List<AlchemyStep>,
    val allCoveredByAlchemy: Boolean,
)

data class GoalResinSummary(
    val totalRemainingResin: Int,
    val actionableNowResin: Int,
    val actionableDays: Int,
    val totalRemainingDays: Int,
    val hasPendingResinItems: Boolean,
    val hasPendingActionableResinItems: Boolean,
    val hasPendingResinlessItems: Boolean,
    val onlyWeeklyLockedRemains: Boolean,
)

/**
 * Pure-Kotlin resource calculator & 3:1 alchemy engine for Characters and Weapons:
 *  - Supports ANY exact level 1..90 + explicit unascended / ascended boundaries (20/20+, 40/40+, 50/50+, 60/60+, 70/70+, 80/80+, 90).
 *  - Official exact 90-level Genshin Character EXP curve with Hero's Wit (20,000 EXP) + Adventurer's Experience (5,000 EXP) breakdown.
 *  - Exact Mora calculation & shorthand parser (k/к, m/м) for Calculator and Planner goals.
 *  - Dynamic remaining resin calculator accounting for stocks, checkmarks, 3:1 alchemy, attached weapons, and weekly boss resets.
 *  - Resin vs Resinless classification for fast filtering.
 */
object ResourceCalculatorEngine {

    const val MORA_ID = "202"
    const val HERO_WIT_ID = "104003"
    const val ADVENTURER_EXP_ID = "104002"
    const val WANDERER_ADVICE_ID = "104001"
    const val MYSTIC_ORE_ID = "104013"
    const val MASTERLESS_FORTUNA_ID = "masterless_stella_fortuna"

    const val XP_HERO_WIT = 20_000L
    const val XP_ADVENTURER = 5_000L
    const val XP_WANDERER = 1_000L
    val EXP_BOOK_IDS = setOf(HERO_WIT_ID, ADVENTURER_EXP_ID, WANDERER_ADVICE_ID)

    val ASCENSION_BOUNDARIES = setOf(20, 40, 50, 60, 70, 80)

    /** Official cumulative Genshin Impact Character EXP for levels 1..90 (index = level - 1). */
    val CHAR_EXP_CUMULATIVE = longArrayOf(
        0L, 1000L, 2325L, 4025L, 6175L, 8800L, 11950L, 15675L, 20025L, 25025L,
        30725L, 37175L, 44400L, 52450L, 61375L, 71200L, 81950L, 93675L, 106400L, 120175L,
        135050L, 151850L, 169850L, 189100L, 209650L, 231525L, 254775L, 279425L, 305525L, 333100L,
        362200L, 392850L, 425100L, 458975L, 494525L, 531775L, 570750L, 611500L, 654075L, 698500L,
        744800L, 795425L, 848125L, 902900L, 959800L, 1018875L, 1080150L, 1143675L, 1209475L, 1277600L,
        1348075L, 1424575L, 1503625L, 1585275L, 1669550L, 1756500L, 1846150L, 1938550L, 2033725L, 2131725L,
        2232600L, 2341550L, 2453600L, 2568775L, 2687100L, 2808625L, 2933400L, 3061475L, 3192875L, 3327650L,
        3465825L, 3614525L, 3766900L, 3922975L, 4082800L, 4246400L, 4413825L, 4585125L, 4760350L, 4939525L,
        5122700L, 5338925L, 5581950L, 5855050L, 6161850L, 6506450L, 6893400L, 7327825L, 7815450L, 8362650L,
    )

    fun isAscensionBoundary(level: Int): Boolean = level in ASCENSION_BOUNDARIES

    /** Exact ascension stage (0..6) for a given level and ascended flag at boundary levels. */
    fun ascensionStageFor(level: Int, ascended: Boolean = false): Int {
        val l = level.coerceIn(1, 90)
        return when {
            l < 20 -> 0
            l == 20 -> if (ascended) 1 else 0
            l < 40 -> 1
            l == 40 -> if (ascended) 2 else 1
            l < 50 -> 2
            l == 50 -> if (ascended) 3 else 2
            l < 60 -> 3
            l == 60 -> if (ascended) 4 else 3
            l < 70 -> 4
            l == 70 -> if (ascended) 5 else 4
            l < 80 -> 5
            l == 80 -> if (ascended) 6 else 5
            else -> 6
        }
    }

    /** Derives whether a GOOD (level, ascension) pair is ascended at a boundary level. */
    fun isAscendedAtBoundary(level: Int, ascension: Int): Boolean {
        if (level !in ASCENSION_BOUNDARIES) return false
        val minStageForLevel = ascensionStageFor(level, ascended = false)
        return ascension > minStageForLevel
    }

    fun formatLevel(level: Int, ascended: Boolean): String =
        if (ascended && level in ASCENSION_BOUNDARIES) "${level}+" else "$level"

    /** Returns Triple(totalExp, heroWitCount, adventurerExpCount) between exact character levels 1..90. */
    fun characterExpBreakdown(currentLevel: Int, targetLevel: Int): Triple<Long, Int, Int> {
        val c = currentLevel.coerceIn(1, 90)
        val t = targetLevel.coerceIn(c, 90)
        if (t <= c) return Triple(0L, 0, 0)
        val neededExp = max(0L, CHAR_EXP_CUMULATIVE[t - 1] - CHAR_EXP_CUMULATIVE[c - 1])
        var heroWits = (neededExp / 20_000L).toInt()
        val remainder = neededExp % 20_000L
        var advExp = if (remainder > 0L) ceil(remainder / 5_000.0).toInt() else 0
        if (advExp >= 4) {
            heroWits += advExp / 4
            advExp %= 4
        }
        return Triple(neededExp, heroWits, advExp)
    }

    private fun weaponMysticOreBetween(rarity: Int, currentLevel: Int, targetLevel: Int): Int {
        val c = currentLevel.coerceIn(1, 90)
        val t = targetLevel.coerceIn(c, 90)
        if (t <= c) return 0
        val totalOre90 = when (rarity) {
            5 -> 907
            4 -> 605
            else -> 399
        }
        val fracC = (c - 1) * (c - 1) / (89.0 * 89.0)
        val fracT = (t - 1) * (t - 1) / (89.0 * 89.0)
        return ceil(totalOre90 * (fracT - fracC)).toInt().coerceAtLeast(1)
    }

    fun calculateCharacter(
        character: CharacterRecord,
        currentLevel: Int,
        targetLevel: Int,
        highCapTarget: Int = 90, // 90, 95, or 100
        currentTalents: Triple<Int, Int, Int> = Triple(1, 1, 1),
        targetTalents: Triple<Int, Int, Int> = Triple(1, 10, 10),
        inventory: Map<String, Int> = emptyMap(),
        materialsCatalog: Map<String, MaterialRecord>,
        useInventory: Boolean = false,
        lang: String = "ru",
        currentAscended: Boolean = false,
        targetAscended: Boolean = false,
        displayNameOverride: String? = null,
    ): CalculationResult {
        val curLvl = currentLevel.coerceIn(1, 90)
        val tgtLvl = targetLevel.coerceIn(curLvl, 90)
        val effCurAsc = currentAscended && isAscensionBoundary(curLvl)
        val effTgtAsc = if (tgtLvl == curLvl) (targetAscended || effCurAsc) && isAscensionBoundary(tgtLvl)
        else targetAscended && isAscensionBoundary(tgtLvl)

        val curAsc = ascensionStageFor(curLvl, effCurAsc)
        val tgtAsc = maxOf(curAsc, ascensionStageFor(tgtLvl, effTgtAsc))

        val requiredMap = linkedMapOf<String, Int>()
        var mora = 0

        // Ascension stages strictly between curAsc and tgtAsc
        for (stage in character.ascensionCosts) {
            if (stage.promoteLevel in (curAsc + 1)..tgtAsc) {
                mora += stage.mora
                for ((mid, qty) in stage.items) {
                    requiredMap[mid] = (requiredMap[mid] ?: 0) + qty
                }
            }
        }

        // Exact Character EXP breakdown (Hero's Wit + Adventurer's Experience) & exact EXP Mora (1 Mora per 5 EXP)
        val (neededExp, heroWits, advExps) = characterExpBreakdown(curLvl, tgtLvl)
        mora += ((neededExp + 4L) / 5L).toInt()

        // Talent upgrades for all 3 combat talents individually
        val pairs = listOf(
            currentTalents.first.coerceIn(1, 10) to targetTalents.first.coerceIn(1, 10),
            currentTalents.second.coerceIn(1, 10) to targetTalents.second.coerceIn(1, 10),
            currentTalents.third.coerceIn(1, 10) to targetTalents.third.coerceIn(1, 10),
        )
        val costsByLvl = character.talentCosts.associateBy { it.level }
        for ((curT, tgtT) in pairs) {
            for (lvl in (curT + 1)..tgtT) {
                val tc = costsByLvl[lvl] ?: continue
                mora += tc.mora
                for ((mid, qty) in tc.items) {
                    requiredMap[mid] = (requiredMap[mid] ?: 0) + qty
                }
            }
        }

        val stellaFortuna = when (highCapTarget) {
            95 -> 1
            100 -> 3
            else -> 0
        }

        val effectiveInv = if (useInventory) inventory else emptyMap()
        val (needs, alchemySteps) = resolveNeedsWithAlchemy(requiredMap, effectiveInv, materialsCatalog, lang)

        val ownedMora = effectiveInv[MORA_ID] ?: 0
        val missingMora = max(0, mora - ownedMora)
        val ownedWits = effectiveInv[HERO_WIT_ID] ?: 0
        val missingWits = max(0, heroWits - ownedWits)
        val ownedAdv = effectiveInv[ADVENTURER_EXP_ID] ?: 0
        val missingAdv = max(0, advExps - ownedAdv)

        val resin = estimateResin(needs, missingMora, missingWits, missingAdv)
        val days = ceil(resin / 180.0).toInt()

        val curLabel = formatLevel(curLvl, effCurAsc)
        val tgtLabel = if (highCapTarget > 90) "$highCapTarget" else formatLevel(tgtLvl, effTgtAsc)
        val charName = displayNameOverride?.takeIf { it.isNotBlank() } ?: character.name
        val title = if (lang == "ru") {
            "Прокачать $charName ($curLabel→$tgtLabel, ${targetTalents.first}/${targetTalents.second}/${targetTalents.third})"
        } else {
            "Build $charName ($curLabel→$tgtLabel, ${targetTalents.first}/${targetTalents.second}/${targetTalents.third})"
        }

        return CalculationResult(
            title = title,
            materials = needs,
            alchemySteps = alchemySteps,
            totalMora = mora,
            missingMora = missingMora,
            totalExp = neededExp,
            heroWitCount = heroWits,
            missingHeroWit = missingWits,
            adventurerExpCount = advExps,
            missingAdventurerExp = missingAdv,
            mysticOreCount = 0,
            missingMysticOre = 0,
            masterlessStellaFortuna = stellaFortuna,
            estimatedResin = resin,
            estimatedDays = days,
        )
    }

    fun calculateWeapon(
        weapon: WeaponRecord,
        currentLevel: Int,
        targetLevel: Int,
        inventory: Map<String, Int> = emptyMap(),
        materialsCatalog: Map<String, MaterialRecord>,
        useInventory: Boolean = false,
        lang: String = "ru",
        currentAscended: Boolean = false,
        targetAscended: Boolean = false,
    ): CalculationResult {
        val curLvl = currentLevel.coerceIn(1, 90)
        val tgtLvl = targetLevel.coerceIn(curLvl, 90)
        val effCurAsc = currentAscended && isAscensionBoundary(curLvl)
        val effTgtAsc = if (tgtLvl == curLvl) (targetAscended || effCurAsc) && isAscensionBoundary(tgtLvl)
        else targetAscended && isAscensionBoundary(tgtLvl)

        val curAsc = ascensionStageFor(curLvl, effCurAsc)
        val tgtAsc = maxOf(curAsc, ascensionStageFor(tgtLvl, effTgtAsc))

        val requiredMap = linkedMapOf<String, Int>()
        var mora = 0

        for (stage in weapon.ascensionCosts) {
            if (stage.promoteLevel in (curAsc + 1)..tgtAsc) {
                mora += stage.mora
                for ((mid, qty) in stage.items) {
                    requiredMap[mid] = (requiredMap[mid] ?: 0) + qty
                }
            }
        }

        val mysticOres = weaponMysticOreBetween(weapon.rarity, curLvl, tgtLvl)
        mora += mysticOres * 1000

        val effectiveInv = if (useInventory) inventory else emptyMap()
        val (needs, alchemySteps) = resolveNeedsWithAlchemy(requiredMap, effectiveInv, materialsCatalog, lang)

        val ownedMora = effectiveInv[MORA_ID] ?: 0
        val missingMora = max(0, mora - ownedMora)
        val ownedOres = effectiveInv[MYSTIC_ORE_ID] ?: 0
        val missingOres = max(0, mysticOres - ownedOres)

        val resin = estimateResin(needs, missingMora, 0, 0)
        val days = ceil(resin / 180.0).toInt()

        val curLabel = formatLevel(curLvl, effCurAsc)
        val tgtLabel = formatLevel(tgtLvl, effTgtAsc)
        val title = if (lang == "ru") {
            "Прокачать ${weapon.name} ($curLabel→$tgtLabel)"
        } else {
            "Upgrade ${weapon.name} ($curLabel→$tgtLabel)"
        }

        return CalculationResult(
            title = title,
            materials = needs,
            alchemySteps = alchemySteps,
            totalMora = mora,
            missingMora = missingMora,
            totalExp = 0L,
            heroWitCount = 0,
            missingHeroWit = 0,
            adventurerExpCount = 0,
            missingAdventurerExp = 0,
            mysticOreCount = mysticOres,
            missingMysticOre = missingOres,
            masterlessStellaFortuna = 0,
            estimatedResin = resin,
            estimatedDays = days,
        )
    }

    /** Returns the full contiguous craftable chain (lowest rarity -> highest rarity) containing [materialId]. */
    fun craftChainFor(materialId: String, catalog: Map<String, MaterialRecord>): List<MaterialRecord> {
        val start = catalog[materialId] ?: return emptyList()
        // Walk down to base tier
        var base = start
        var guard = 0
        while (base.craftFromId != null && guard < 6) {
            val prev = catalog[base.craftFromId] ?: break
            base = prev
            guard++
        }
        // Walk up collecting children
        val chain = mutableListOf(base)
        var cur = base
        guard = 0
        while (guard < 6) {
            val next = catalog.values.firstOrNull { it.craftFromId == cur.id } ?: break
            chain.add(next)
            cur = next
            guard++
        }
        return chain
    }

    /**
     * Computes live 3:1 auto-alchemy across all material subtasks of a Planner goal.
     * Uses real stock entered on each subtask (`subtask.current`, which may exceed `subtask.target`!)
     * plus `extraStock` for any lower-tier material in a craft chain not directly required as a subtask.
     */
    fun resolvePlannerGoalAlchemy(
        subtasks: List<PlannerSubtaskEntity>,
        extraStock: Map<String, Int>,
        catalog: Map<String, MaterialRecord>,
        lang: String,
    ): PlannerGoalAlchemyReport {
        val required = linkedMapOf<String, Int>()
        val subtaskStock = HashMap<String, Int>()
        for (sub in subtasks) {
            val mid = sub.materialId ?: continue
            if (mid !in catalog) continue
            required[mid] = (required[mid] ?: 0) + sub.target.coerceAtLeast(1)
            val effectiveDirect = if (sub.done && sub.current < sub.target) sub.target else sub.current.coerceAtLeast(0)
            subtaskStock[mid] = maxOf(subtaskStock[mid] ?: 0, effectiveDirect)
        }
        val stock = HashMap<String, Int>(extraStock)
        stock.putAll(subtaskStock)
        if (required.isEmpty()) {
            return PlannerGoalAlchemyReport(emptyMap(), emptyList(), allCoveredByAlchemy = false)
        }
        val (needs, steps) = resolveNeedsWithAlchemy(required, stock, catalog, lang)
        val map = needs.associate { n ->
            val covered = n.missingAfterAlchemy == 0 && n.craftedFromLower > 0
            n.materialId to PlannerSubtaskAlchemyInfo(
                materialId = n.materialId,
                ownedDirect = n.ownedDirect,
                craftedFromLower = n.craftedFromLower,
                effectiveTotal = n.ownedDirect + n.craftedFromLower,
                target = n.requiredTotal,
                missingAfterAlchemy = n.missingAfterAlchemy,
                coveredWithAlchemy = covered,
            )
        }
        val allCovered = needs.isNotEmpty() && needs.all { it.missingAfterAlchemy == 0 }
        return PlannerGoalAlchemyReport(map, steps, allCovered)
    }

    /**
     * Resolves 3:1 alchemy cascading bottom-up across contiguous craftFromId chains
     * (e.g. Sliver -> Fragment -> Chunk -> Gemstone; Teachings -> Guide -> Philosophies).
     * Never consumes lower-tier items that are themselves still needed directly!
     */
    fun resolveNeedsWithAlchemy(
        required: Map<String, Int>,
        inventory: Map<String, Int>,
        catalog: Map<String, MaterialRecord>,
        lang: String,
    ): Pair<List<CalculatorMaterialNeed>, List<AlchemyStep>> {
        val touchedIds = linkedSetOf<String>()
        for (mid in required.keys) {
            var cur: String? = mid
            var guard = 0
            while (cur != null && guard < 6) {
                touchedIds.add(cur)
                cur = catalog[cur]?.craftFromId
                guard++
            }
        }

        val orderedIds = touchedIds.sortedBy { catalog[it]?.rarity ?: 0 }
        val pool = HashMap<String, Int>()
        val directOwned = HashMap<String, Int>()
        val crafted = HashMap<String, Int>()
        val alchemySteps = mutableListOf<AlchemyStep>()

        for (id in orderedIds) {
            val own = (inventory[id] ?: 0).coerceAtLeast(0)
            directOwned[id] = own
            pool[id] = own
        }

        val remainingNeed = HashMap<String, Int>()
        for (id in orderedIds) {
            val req = required[id] ?: 0
            val avail = pool[id] ?: 0
            val used = minOf(req, avail)
            pool[id] = avail - used
            remainingNeed[id] = req - used
        }

        for (id in orderedIds) {
            val mat = catalog[id] ?: continue
            val lowerId = mat.craftFromId ?: continue
            val lowerSurplus = pool[lowerId] ?: 0
            if (lowerSurplus < 3) continue

            val needHere = remainingNeed[id] ?: 0
            val needAbove = computeUpwardNeed(id, remainingNeed, catalog)
            val totalDemand = needHere + needAbove
            if (totalDemand <= 0) continue

            val craftable = minOf(lowerSurplus / 3, totalDemand)
            if (craftable > 0) {
                pool[lowerId] = lowerSurplus - craftable * 3
                val usedDirectly = minOf(craftable, needHere)
                remainingNeed[id] = needHere - usedDirectly
                pool[id] = (pool[id] ?: 0) + (craftable - usedDirectly)
                crafted[id] = (crafted[id] ?: 0) + craftable
                val lowerMat = catalog[lowerId]
                alchemySteps.add(
                    AlchemyStep(
                        fromMaterialId = lowerId,
                        fromName = lowerMat?.localizedName(lang) ?: lowerId,
                        toMaterialId = id,
                        toName = mat.localizedName(lang),
                        craftCount = craftable,
                        consumedLower = craftable * 3,
                    ),
                )
            }
        }

        val needs = required.entries
            .map { (id, req) ->
                val mat = catalog[id]
                CalculatorMaterialNeed(
                    materialId = id,
                    name = mat?.localizedName(lang) ?: id,
                    rarity = mat?.rarity ?: 1,
                    category = mat?.category ?: "other",
                    iconUrl = mat?.iconUrl ?: "",
                    requiredTotal = req,
                    ownedDirect = directOwned[id] ?: 0,
                    craftedFromLower = crafted[id] ?: 0,
                    missingAfterAlchemy = (remainingNeed[id] ?: 0).coerceAtLeast(0),
                    days = mat?.days ?: emptyList(),
                    dungeonName = mat?.localizedDungeon(lang),
                )
            }
            .sortedWith(compareByDescending<CalculatorMaterialNeed> { it.rarity }.thenBy { it.category }.thenBy { it.name })

        return needs to alchemySteps
    }

    private fun computeUpwardNeed(
        matId: String,
        remainingNeed: Map<String, Int>,
        catalog: Map<String, MaterialRecord>,
    ): Int {
        var total = 0
        for ((parentId, parentMat) in catalog) {
            if (parentMat.craftFromId == matId) {
                val direct = remainingNeed[parentId] ?: 0
                val above = computeUpwardNeed(parentId, remainingNeed, catalog)
                total += (direct + above) * 3
            }
        }
        return total
    }

    /**
     * Parses human-friendly numbers with k/к/тыс and m/м/млн suffixes into a non-negative Long
     * (prevents Int overflow on large Mora / XP sums):
     * e.g. "4m" -> 4_000_000L, "4.5м" -> 4_500_000L, "750k" -> 750_000L, "1 250 000" -> 1_250_000L.
     */
    fun parseShorthandLong(raw: String): Long? {
        val cleaned = raw.trim()
            .lowercase()
            .replace('\u00A0', ' ')
            .replace("_", "")
        if (cleaned.isBlank()) return null

        val match = Regex("^([0-9][0-9\\s.,]*)\\s*(млн|тыс|[kmкм])?$").find(cleaned) ?: return null
        val numPartRaw = match.groupValues[1].trim()
        val suffix = match.groupValues[2].trim()

        val multiplier = when (suffix) {
            "m", "м", "млн" -> 1_000_000.0
            "k", "к", "тыс" -> 1_000.0
            else -> 1.0
        }

        val normalizedNum = if (multiplier > 1.0) {
            numPartRaw.replace(" ", "").replace(',', '.')
        } else {
            val noSpaces = numPartRaw.replace(" ", "")
            when {
                Regex("^\\d{1,3}([.,]\\d{3})+$").matches(noSpaces) -> noSpaces.replace(".", "").replace(",", "")
                else -> noSpaces.replace(',', '.')
            }
        }

        val parsed = normalizedNum.toDoubleOrNull() ?: return null
        if (parsed.isNaN() || parsed.isInfinite() || parsed < 0.0) return null
        val scaled = kotlin.math.round(parsed * multiplier)
        return scaled.coerceIn(0.0, 999_999_999_999.0).toLong()
    }

    fun parseShorthandNumber(raw: String): Int? =
        parseShorthandLong(raw)?.coerceIn(0L, Int.MAX_VALUE.toLong())?.toInt()

    /** Formats large Long counts cleanly for compact tiles & top bar (e.g. 4_100_000 -> "4.1м"/"4.1m", 750_000 -> "750к"/"750k"). */
    fun formatCompactLong(value: Long, lang: String = "ru"): String {
        val v = value.coerceAtLeast(0L)
        val mUnit = if (lang == "ru") "м" else "m"
        val kUnit = if (lang == "ru") "к" else "k"
        return when {
            v >= 1_000_000L -> {
                val m = v / 1_000_000.0
                val s = if (v % 1_000_000L == 0L) "${v / 1_000_000L}" else String.format(java.util.Locale.US, "%.1f", m).removeSuffix(".0")
                "$s$mUnit"
            }
            v >= 10_000L -> {
                val k = v / 1_000.0
                val s = if (v % 1_000L == 0L) "${v / 1_000L}" else String.format(java.util.Locale.US, "%.1f", k).removeSuffix(".0")
                "$s$kUnit"
            }
            else -> "$v"
        }
    }

    fun formatCompactCount(value: Int, lang: String = "ru"): String =
        formatCompactLong(value.toLong(), lang)

    fun isResinMaterialCategory(category: String): Boolean =
        category in setOf("book", "weapon", "boss", "weekly", "gem", "exp", "currency")

    /** True if this subtask requires Original Resin right now (excludes weekly bosses already collected this week). */
    fun isResinSubtask(
        sub: PlannerSubtaskEntity,
        material: MaterialRecord?,
        taskCategory: String,
        currentWeekKey: String,
    ): Boolean {
        if (sub.materialId == MASTERLESS_FORTUNA_ID) return false
        if (material != null) {
            if (material.category == "weekly" && sub.isCollectedThisWeek(currentWeekKey)) return false
            return isResinMaterialCategory(material.category)
        }
        return taskCategory == "artifacts"
    }

    /** True if this subtask can be farmed or completed WITHOUT spending resin (mob drops, specialties, ore, manual tasks). */
    fun isResinlessSubtask(
        sub: PlannerSubtaskEntity,
        material: MaterialRecord?,
        taskCategory: String,
    ): Boolean {
        if (sub.materialId == MASTERLESS_FORTUNA_ID) return true
        if (material != null) return !isResinMaterialCategory(material.category)
        return taskCategory != "artifacts"
    }

    /**
     * Dynamically computes the REAL remaining resin for a Planner goal from currently missing materials
     * (after subtracting entered stocks, checked subtasks, 3:1 alchemy across tiers, and attached weapons).
     * Separately excludes weekly bosses already collected this week from `actionableNowResin`.
     */
    fun computeRemainingGoalResin(
        task: PlannerTaskEntity,
        subs: List<PlannerSubtaskEntity>,
        extraStock: Map<String, Int>,
        catalog: Map<String, MaterialRecord>,
        currentWeekKey: String,
        lang: String = "ru",
    ): GoalResinSummary {
        if (task.completed) {
            return GoalResinSummary(0, 0, 0, 0, false, false, false, false)
        }

        val alchemy = resolvePlannerGoalAlchemy(subs, extraStock, catalog, lang)

        fun isSubDone(s: PlannerSubtaskEntity): Boolean {
            if (s.done || s.current >= s.target) return true
            val a = s.materialId?.let { alchemy.byMaterialId[it] }
            return a != null && a.missingAfterAlchemy == 0
        }

        val matSubs = subs.filter { it.materialId != null && it.materialId in catalog }
        val nonMatSubs = subs.filter { it.materialId == null || it.materialId !in catalog }

        var hasPendingResin = false
        var hasPendingActionableResin = false
        var hasPendingResinless = false
        var hasPendingWeeklyLocked = false

        val totalNeeds = mutableListOf<CalculatorMaterialNeed>()
        val actionableNeeds = mutableListOf<CalculatorMaterialNeed>()
        var missingMora = 0
        var missingHeroWit = 0
        var missingAdvExp = 0

        // Group material subtasks by materialId so multi-source (e.g. char + weapon Mora) sums cleanly!
        val subsByMat = matSubs.groupBy { it.materialId!! }
        for ((mid, list) in subsByMat) {
            val mat = catalog[mid] ?: continue
            val allCheckedDone = list.all { it.done }
            val aInfo = alchemy.byMaterialId[mid]
            val missing = if (allCheckedDone) 0 else (aInfo?.missingAfterAlchemy ?: max(0, list.sumOf { it.target } - list.sumOf { it.current }))

            if (missing <= 0) continue

            val isWeekly = mat.category == "weekly"
            val weeklyCollectedNow = isWeekly && list.all { it.isCollectedThisWeek(currentWeekKey) }
            val isResinCat = isResinMaterialCategory(mat.category)

            if (isResinCat) {
                hasPendingResin = true
                if (weeklyCollectedNow) {
                    hasPendingWeeklyLocked = true
                } else {
                    hasPendingActionableResin = true
                }
            } else {
                hasPendingResinless = true
            }

            when (mid) {
                MORA_ID -> missingMora += missing
                HERO_WIT_ID -> missingHeroWit += missing
                ADVENTURER_EXP_ID -> missingAdvExp += missing
                else -> {
                    val need = CalculatorMaterialNeed(
                        materialId = mid,
                        name = mat.localizedName(lang),
                        rarity = mat.rarity,
                        category = mat.category,
                        iconUrl = mat.iconUrl,
                        requiredTotal = list.sumOf { it.target },
                        ownedDirect = aInfo?.ownedDirect ?: 0,
                        craftedFromLower = aInfo?.craftedFromLower ?: 0,
                        missingAfterAlchemy = missing,
                        days = mat.days,
                        dungeonName = mat.localizedDungeon(lang),
                    )
                    totalNeeds.add(need)
                    if (!weeklyCollectedNow) actionableNeeds.add(need)
                }
            }
        }

        // Check non-material subtasks (e.g., artifact domain runs or manual checklist steps)
        var nonMatResin = 0
        for (s in nonMatSubs) {
            if (isSubDone(s)) continue
            if (task.category == "artifacts") {
                hasPendingResin = true
                hasPendingActionableResin = true
                val rem = max(0, s.target - s.current)
                // If target looks like domain runs (<= 500), estimate 20 resin/run; otherwise scale proportionally
                if (s.target in 2..500 && task.estimatedResin == 0) {
                    nonMatResin += rem * 20
                }
            } else {
                hasPendingResinless = true
            }
        }

        // Artifact goals with 5-slot checklist and incomplete slots also count as actionable resin target!
        val meta = task.parsedMeta()
        val hasIncompleteArtifactSlots = (task.category == "artifacts" || task.artifactSetIds().isNotEmpty()) &&
            meta.artifactSlots.any { it.state < 2 }
        if (task.category == "artifacts" && hasIncompleteArtifactSlots) {
            hasPendingResin = true
            hasPendingActionableResin = true
        }

        val totalMatResin = estimateResin(totalNeeds, missingMora, missingHeroWit, missingAdvExp)
        val actionableMatResin = estimateResin(actionableNeeds, missingMora, missingHeroWit, missingAdvExp)

        // Fallback for legacy artifact/custom goals that only set static estimatedResin and have no DB materials
        val fallbackScaledResin = if (matSubs.isEmpty() && task.estimatedResin > 0 && nonMatSubs.isNotEmpty()) {
            val totalTgt = nonMatSubs.sumOf { it.target.coerceAtLeast(1) }.coerceAtLeast(1)
            val totalDone = nonMatSubs.sumOf { if (it.done) it.target else it.current.coerceIn(0, it.target) }
            val remRatio = ((totalTgt - totalDone).coerceAtLeast(0)).toDouble() / totalTgt.toDouble()
            (task.estimatedResin * remRatio).toInt()
        } else if (matSubs.isEmpty() && nonMatSubs.isEmpty() && task.category == "artifacts" && task.estimatedResin > 0) {
            task.estimatedResin
        } else {
            nonMatResin
        }

        val totalResin = totalMatResin + fallbackScaledResin
        val actionableResin = actionableMatResin + fallbackScaledResin
        val onlyWeeklyLocked = hasPendingWeeklyLocked && !hasPendingActionableResin && actionableResin == 0

        return GoalResinSummary(
            totalRemainingResin = totalResin,
            actionableNowResin = actionableResin,
            actionableDays = if (actionableResin > 0) ceil(actionableResin / 180.0).toInt().coerceAtLeast(1) else 0,
            totalRemainingDays = if (totalResin > 0) ceil(totalResin / 180.0).toInt().coerceAtLeast(1) else 0,
            hasPendingResinItems = hasPendingResin,
            hasPendingActionableResinItems = hasPendingActionableResin,
            hasPendingResinlessItems = hasPendingResinless,
            onlyWeeklyLockedRemains = onlyWeeklyLocked,
        )
    }

    internal fun estimateResin(
        needs: List<CalculatorMaterialNeed>,
        missingMora: Int,
        missingHeroWits: Int,
        missingAdvExp: Int,
    ): Int {
        var resin = 0.0
        val bossMissing = needs.filter { it.category == "boss" }.sumOf { it.missingAfterAlchemy }
        if (bossMissing > 0) {
            resin += ceil(bossMissing / 2.55) * 40.0
        } else {
            // Only count gem resin separately when world boss drops are already finished (avoids double-counting)
            val gemFragmentEquiv = needs.filter { it.category == "gem" }.sumOf {
                when (it.rarity) {
                    5 -> it.missingAfterAlchemy * 9.0
                    4 -> it.missingAfterAlchemy * 3.0
                    3 -> it.missingAfterAlchemy.toDouble()
                    else -> it.missingAfterAlchemy / 3.0
                }
            }
            if (gemFragmentEquiv > 0.0) resin += ceil(gemFragmentEquiv / 3.1) * 40.0
        }

        val weeklyMissing = needs.filter { it.category == "weekly" }.sumOf { it.missingAfterAlchemy }
        if (weeklyMissing > 0) resin += ceil(weeklyMissing / 2.4) * 30.0

        val bookPurpleEquiv = needs.filter { it.category == "book" }.sumOf {
            when (it.rarity) {
                4 -> it.missingAfterAlchemy.toDouble()
                3 -> it.missingAfterAlchemy / 3.0
                else -> it.missingAfterAlchemy / 9.0
            }
        }
        if (bookPurpleEquiv > 0) resin += ceil(bookPurpleEquiv / 0.99) * 20.0

        val weapGoldEquiv = needs.filter { it.category == "weapon" }.sumOf {
            when (it.rarity) {
                5 -> it.missingAfterAlchemy.toDouble()
                4 -> it.missingAfterAlchemy / 3.0
                3 -> it.missingAfterAlchemy / 9.0
                else -> it.missingAfterAlchemy / 27.0
            }
        }
        if (weapGoldEquiv > 0) resin += ceil(weapGoldEquiv / 0.68) * 20.0

        if (missingMora > 0) resin += ceil(missingMora / 60_000.0) * 20.0
        val witEquiv = missingHeroWits + missingAdvExp * 0.25
        if (witEquiv > 0.0) resin += ceil(witEquiv / 6.1) * 20.0

        return resin.toInt()
    }

    /** Creates a PlannerTask + concrete subtasks from a CalculationResult (includes Mora, EXP books, and sourceGroup!). */
    fun toPlannerGoal(
        result: CalculationResult,
        category: String,
        characterId: String?,
        weaponId: String?,
        sortOrder: Int,
        lang: String,
        priority: String = "P1",
        artifactSetIds: List<String> = emptyList(),
        extraNotes: String = "",
        goalMetaJson: String = "",
        existingTaskId: String? = null,
        sourceGroup: String = "",
    ): Pair<PlannerTaskEntity, List<PlannerSubtaskEntity>> {
        val taskId = existingTaskId ?: UUID.randomUUID().toString()
        val notesParts = mutableListOf<String>()
        if (result.masterlessStellaFortuna > 0) {
            notesParts.add(
                if (lang == "ru") "Блуждающая Удача ×${result.masterlessStellaFortuna}"
                else "Masterless Stella Fortuna ×${result.masterlessStellaFortuna}",
            )
        }
        if (extraNotes.isNotBlank()) notesParts.add(extraNotes.trim())

        val task = PlannerTaskEntity(
            id = taskId,
            title = result.title,
            notes = notesParts.joinToString(" · "),
            priority = priority,
            category = category,
            sortOrder = sortOrder,
            completed = false,
            characterId = characterId,
            weaponId = weaponId,
            artifactSetId = artifactSetIds.firstOrNull(),
            artifactSetIdsCsv = artifactSetIds.distinct().joinToString(","),
            goalMetaJson = goalMetaJson,
            estimatedResin = result.estimatedResin,
        )

        val subtasks = mutableListOf<PlannerSubtaskEntity>()
        var idx = 0
        for (m in result.materials) {
            if (m.requiredTotal <= 0) continue
            subtasks.add(
                PlannerSubtaskEntity(
                    id = UUID.randomUUID().toString(),
                    taskId = taskId,
                    title = m.name,
                    current = 0,
                    target = m.requiredTotal,
                    done = false,
                    materialId = m.materialId,
                    dungeonDaysCsv = m.days.joinToString(","),
                    sortOrder = idx++,
                    sourceGroup = sourceGroup,
                ),
            )
        }
        if (result.heroWitCount > 0) {
            subtasks.add(
                PlannerSubtaskEntity(
                    id = UUID.randomUUID().toString(),
                    taskId = taskId,
                    title = if (lang == "ru") "Опыт героя" else "Hero's Wit",
                    current = 0,
                    target = result.heroWitCount,
                    done = false,
                    materialId = HERO_WIT_ID,
                    sortOrder = idx++,
                    sourceGroup = sourceGroup,
                ),
            )
        }
        if (result.adventurerExpCount > 0) {
            subtasks.add(
                PlannerSubtaskEntity(
                    id = UUID.randomUUID().toString(),
                    taskId = taskId,
                    title = if (lang == "ru") "Опыт искателя приключений" else "Adventurer's Experience",
                    current = 0,
                    target = result.adventurerExpCount,
                    done = false,
                    materialId = ADVENTURER_EXP_ID,
                    sortOrder = idx++,
                    sourceGroup = sourceGroup,
                ),
            )
        }
        if (result.mysticOreCount > 0) {
            subtasks.add(
                PlannerSubtaskEntity(
                    id = UUID.randomUUID().toString(),
                    taskId = taskId,
                    title = if (lang == "ru") "Волшебная руда усиления" else "Mystic Enhancement Ore",
                    current = 0,
                    target = result.mysticOreCount,
                    done = false,
                    materialId = MYSTIC_ORE_ID,
                    sortOrder = idx++,
                    sourceGroup = sourceGroup,
                ),
            )
        }
        if (result.totalMora > 0) {
            subtasks.add(
                PlannerSubtaskEntity(
                    id = UUID.randomUUID().toString(),
                    taskId = taskId,
                    title = if (lang == "ru") "Мора" else "Mora",
                    current = 0,
                    target = result.totalMora,
                    done = false,
                    materialId = MORA_ID,
                    sortOrder = idx++,
                    sourceGroup = sourceGroup,
                ),
            )
        }
        if (result.masterlessStellaFortuna > 0) {
            subtasks.add(
                PlannerSubtaskEntity(
                    id = UUID.randomUUID().toString(),
                    taskId = taskId,
                    title = if (lang == "ru") "Блуждающая Удача" else "Masterless Stella Fortuna",
                    current = 0,
                    target = result.masterlessStellaFortuna,
                    done = false,
                    materialId = MASTERLESS_FORTUNA_ID,
                    sortOrder = idx++,
                    sourceGroup = sourceGroup,
                ),
            )
        }
        return task to subtasks
    }
}
