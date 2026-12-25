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

/**
 * Pure-Kotlin resource calculator & 3:1 alchemy engine for Characters and Weapons:
 *  - Supports ANY exact level 1..90 + explicit unascended / ascended boundaries (20/20+, 40/40+, 50/50+, 60/60+, 70/70+, 80/80+, 90).
 *  - Official exact 90-level Genshin Character EXP curve with Hero's Wit (20,000 EXP) + Adventurer's Experience (5,000 EXP) breakdown.
 *  - Explicit 90 / 95 / 100 cap target ("Блуждающая Удача" / Masterless Stella Fortuna: 95 -> 1x, 100 -> 3x).
 *  - Individual current/target levels (1..10) for all 3 character talents (auto/skill/burst).
 *  - Full 3:1 Alchemy cascade across craftFromId chains used inside Planner goals.
 */
object ResourceCalculatorEngine {

    const val MORA_ID = "202"
    const val HERO_WIT_ID = "104003"
    const val ADVENTURER_EXP_ID = "104002"
    const val MYSTIC_ORE_ID = "104013"
    const val MASTERLESS_FORTUNA_ID = "masterless_stella_fortuna"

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

    private fun estimateResin(
        needs: List<CalculatorMaterialNeed>,
        missingMora: Int,
        missingHeroWits: Int,
        missingAdvExp: Int,
    ): Int {
        var resin = 0.0
        val bossMissing = needs.filter { it.category == "boss" }.sumOf { it.missingAfterAlchemy }
        if (bossMissing > 0) resin += ceil(bossMissing / 2.55) * 40.0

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

    /** Creates a PlannerTask + concrete subtasks from a CalculationResult (NO duplicate resin line in notes!). */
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
                ),
            )
        }
        return task to subtasks
    }
}
