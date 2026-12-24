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
    val heroWitCount: Int,
    val missingHeroWit: Int,
    val mysticOreCount: Int,
    val missingMysticOre: Int,
    val masterlessStellaFortuna: Int, // 0 for <=90, 1 for 95, 3 for 100
    val estimatedResin: Int,
    val estimatedDays: Int,
)

/**
 * Pure-Kotlin resource calculator for Characters and Weapons:
 *  - Supports editing BOTH current and target levels (1..90) + explicit 90 / 95 / 100 target
 *    ("Блуждающая Удача" / Masterless Stella Fortuna: 95 -> 1x, 100 -> 3x).
 *  - Individual current/target levels (1..10) for all 3 character talents (auto/skill/burst).
 *  - Full 3:1 Alchemy cascade across craftFromId chains (gems, books, weapon mats, common drops)
 *    using owned inventory from GOOD + manual adjustments.
 *  - Estimates resin and farming days (180 resin/day) and generates ready-to-save Planner tasks.
 */
object ResourceCalculatorEngine {

    const val MORA_ID = "202"
    const val HERO_WIT_ID = "104003"
    const val MYSTIC_ORE_ID = "104013"
    const val MASTERLESS_FORTUNA_ID = "masterless_stella_fortuna"

    // Cumulative Hero's Wit (20,000 EXP each) approximations for level brackets 1..90
    private fun characterExpBooksBetween(currentLevel: Int, targetLevel: Int): Int {
        val c = currentLevel.coerceIn(1, 90)
        val t = targetLevel.coerceIn(c, 90)
        if (t <= c) return 0
        // Accurate piecewise EXP curve (total 1->90 = 8,362,650 EXP ~= 419 Hero's Wit)
        fun cumExp(lvl: Int): Long = when {
            lvl <= 20 -> ((lvl - 1) * 6322L)
            lvl <= 40 -> 120_175L + ((lvl - 20) * 28_916L)
            lvl <= 50 -> 698_500L + ((lvl - 40) * 57_910L)
            lvl <= 60 -> 1_277_600L + ((lvl - 50) * 85_412L)
            lvl <= 70 -> 2_131_725L + ((lvl - 60) * 119_592L)
            lvl <= 80 -> 3_327_650L + ((lvl - 70) * 161_187L)
            else -> 4_939_525L + ((lvl - 80) * 342_312L)
        }
        val neededExp = max(0L, cumExp(t) - cumExp(c))
        return ceil(neededExp / 20_000.0).toInt()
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

    private fun ascensionStageForLevel(level: Int): Int = when {
        level <= 20 -> 0
        level <= 40 -> 1
        level <= 50 -> 2
        level <= 60 -> 3
        level <= 70 -> 4
        level <= 80 -> 5
        else -> 6
    }

    fun calculateCharacter(
        character: CharacterRecord,
        currentLevel: Int,
        targetLevel: Int,
        highCapTarget: Int, // 90, 95, or 100
        currentTalents: Triple<Int, Int, Int>,
        targetTalents: Triple<Int, Int, Int>,
        inventory: Map<String, Int>,
        materialsCatalog: Map<String, MaterialRecord>,
        useInventory: Boolean,
        lang: String,
    ): CalculationResult {
        val curLvl = currentLevel.coerceIn(1, 90)
        val tgtLvl = targetLevel.coerceIn(curLvl, 90)
        val curAsc = ascensionStageForLevel(curLvl)
        val tgtAsc = ascensionStageForLevel(tgtLvl)

        val requiredMap = linkedMapOf<String, Int>()
        var mora = 0

        // Ascension stages
        for (stage in character.ascensionCosts) {
            if (stage.promoteLevel in (curAsc + 1)..tgtAsc) {
                mora += stage.mora
                for ((mid, qty) in stage.items) {
                    requiredMap[mid] = (requiredMap[mid] ?: 0) + qty
                }
            }
        }

        // Character EXP books + EXP Mora (4000 Mora per Hero's Wit)
        val heroWits = characterExpBooksBetween(curLvl, tgtLvl)
        mora += heroWits * 4000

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

        // Masterless Stella Fortuna ("Блуждающая Удача"): 95 -> 1x, 100 -> 3x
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

        val resin = estimateResin(needs, missingMora, missingWits)
        val days = ceil(resin / 180.0).toInt()

        val capLabel = if (highCapTarget > 90) "$highCapTarget" else "$tgtLvl"
        val title = if (lang == "ru") {
            "Прокачать ${character.name} ($curLvl→$capLabel, ${targetTalents.first}/${targetTalents.second}/${targetTalents.third})"
        } else {
            "Build ${character.name} ($curLvl→$capLabel, ${targetTalents.first}/${targetTalents.second}/${targetTalents.third})"
        }

        return CalculationResult(
            title = title,
            materials = needs,
            alchemySteps = alchemySteps,
            totalMora = mora,
            missingMora = missingMora,
            heroWitCount = heroWits,
            missingHeroWit = missingWits,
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
        inventory: Map<String, Int>,
        materialsCatalog: Map<String, MaterialRecord>,
        useInventory: Boolean,
        lang: String,
    ): CalculationResult {
        val curLvl = currentLevel.coerceIn(1, 90)
        val tgtLvl = targetLevel.coerceIn(curLvl, 90)
        val curAsc = ascensionStageForLevel(curLvl)
        val tgtAsc = ascensionStageForLevel(tgtLvl)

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

        val resin = estimateResin(needs, missingMora, 0)
        val days = ceil(resin / 180.0).toInt()

        val title = if (lang == "ru") {
            "Прокачать ${weapon.name} ($curLvl→$tgtLvl)"
        } else {
            "Upgrade ${weapon.name} ($curLvl→$tgtLvl)"
        }

        return CalculationResult(
            title = title,
            materials = needs,
            alchemySteps = alchemySteps,
            totalMora = mora,
            missingMora = missingMora,
            heroWitCount = 0,
            missingHeroWit = 0,
            mysticOreCount = mysticOres,
            missingMysticOre = missingOres,
            masterlessStellaFortuna = 0,
            estimatedResin = resin,
            estimatedDays = days,
        )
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
        // Track mutable surplus pool for every material in catalog chains touched by `required`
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

        // Order from lowest rarity to highest rarity so 3:1 crafting cascades cleanly upward!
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

        // First reserve direct requirements for lower tiers before allowing surplus to craft upward
        val remainingNeed = HashMap<String, Int>()
        for (id in orderedIds) {
            val req = required[id] ?: 0
            val avail = pool[id] ?: 0
            val used = minOf(req, avail)
            pool[id] = avail - used
            remainingNeed[id] = req - used
        }

        // Now cascade 3:1 alchemy bottom-up: surplus of craftFromId crafts into parent tier!
        // Because we iterate low -> high rarity, crafting intermediate tier can even feed the tier above it.
        for (id in orderedIds) {
            val mat = catalog[id] ?: continue
            val lowerId = mat.craftFromId ?: continue
            val lowerSurplus = pool[lowerId] ?: 0
            if (lowerSurplus < 3) continue

            // How many of `id` do we need directly OR could cascade upward to higher tiers that need it?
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
    ): Int {
        var resin = 0.0
        // World boss drops: ~2.55 drops per 40 resin
        val bossMissing = needs.filter { it.category == "boss" }.sumOf { it.missingAfterAlchemy }
        if (bossMissing > 0) resin += ceil(bossMissing / 2.55) * 40.0

        // Weekly boss drops: ~2.4 drops per 30 resin (or 60 after 3)
        val weeklyMissing = needs.filter { it.category == "weekly" }.sumOf { it.missingAfterAlchemy }
        if (weeklyMissing > 0) resin += ceil(weeklyMissing / 2.4) * 30.0

        // Talent books: 20 resin averages ~2.2 green + ~1.97 blue + ~0.23 purple ~= 0.99 purple equiv
        val bookPurpleEquiv = needs.filter { it.category == "book" }.sumOf {
            when (it.rarity) {
                4 -> it.missingAfterAlchemy.toDouble()
                3 -> it.missingAfterAlchemy / 3.0
                else -> it.missingAfterAlchemy / 9.0
            }
        }
        if (bookPurpleEquiv > 0) resin += ceil(bookPurpleEquiv / 0.99) * 20.0

        // Weapon domain mats: 20 resin averages ~0.68 gold equiv
        val weapGoldEquiv = needs.filter { it.category == "weapon" }.sumOf {
            when (it.rarity) {
                5 -> it.missingAfterAlchemy.toDouble()
                4 -> it.missingAfterAlchemy / 3.0
                3 -> it.missingAfterAlchemy / 9.0
                else -> it.missingAfterAlchemy / 27.0
            }
        }
        if (weapGoldEquiv > 0) resin += ceil(weapGoldEquiv / 0.68) * 20.0

        // Ley lines: 20 resin = 60,000 Mora or ~6.1 Hero's Wit equiv
        if (missingMora > 0) resin += ceil(missingMora / 60_000.0) * 20.0
        if (missingHeroWits > 0) resin += ceil(missingHeroWits / 6.1) * 20.0

        return resin.toInt()
    }

    /** Creates a PlannerTask + concrete subtasks from a CalculationResult. */
    fun toPlannerGoal(
        result: CalculationResult,
        category: String,
        characterId: String?,
        weaponId: String?,
        sortOrder: Int,
        lang: String,
    ): Pair<PlannerTaskEntity, List<PlannerSubtaskEntity>> {
        val taskId = UUID.randomUUID().toString()
        val notes = if (lang == "ru") {
            "Оценка смолы: ~${result.estimatedResin} (~${result.estimatedDays} дн.)" +
                if (result.masterlessStellaFortuna > 0) " • Блуждающая Удача ×${result.masterlessStellaFortuna}" else ""
        } else {
            "Est. resin: ~${result.estimatedResin} (~${result.estimatedDays}d)" +
                if (result.masterlessStellaFortuna > 0) " • Masterless Stella Fortuna ×${result.masterlessStellaFortuna}" else ""
        }

        val task = PlannerTaskEntity(
            id = taskId,
            title = result.title,
            notes = notes,
            priority = "P1",
            category = category,
            sortOrder = sortOrder,
            completed = false,
            characterId = characterId,
            weaponId = weaponId,
            estimatedResin = result.estimatedResin,
        )

        val subtasks = mutableListOf<PlannerSubtaskEntity>()
        var idx = 0
        for (m in result.materials) {
            if (m.requiredTotal <= 0) continue
            val currentHave = (m.requiredTotal - m.missingAfterAlchemy).coerceIn(0, m.requiredTotal)
            subtasks.add(
                PlannerSubtaskEntity(
                    id = UUID.randomUUID().toString(),
                    taskId = taskId,
                    title = m.name,
                    current = currentHave,
                    target = m.requiredTotal,
                    done = m.missingAfterAlchemy == 0,
                    materialId = m.materialId,
                    dungeonDaysCsv = m.days.joinToString(","),
                    sortOrder = idx++,
                ),
            )
        }
        if (result.heroWitCount > 0) {
            val have = (result.heroWitCount - result.missingHeroWit).coerceAtLeast(0)
            subtasks.add(
                PlannerSubtaskEntity(
                    id = UUID.randomUUID().toString(),
                    taskId = taskId,
                    title = if (lang == "ru") "Опыт героя" else "Hero's Wit",
                    current = have,
                    target = result.heroWitCount,
                    done = result.missingHeroWit == 0,
                    materialId = HERO_WIT_ID,
                    sortOrder = idx++,
                ),
            )
        }
        if (result.mysticOreCount > 0) {
            val have = (result.mysticOreCount - result.missingMysticOre).coerceAtLeast(0)
            subtasks.add(
                PlannerSubtaskEntity(
                    id = UUID.randomUUID().toString(),
                    taskId = taskId,
                    title = if (lang == "ru") "Волшебная руда усиления" else "Mystic Enhancement Ore",
                    current = have,
                    target = result.mysticOreCount,
                    done = result.missingMysticOre == 0,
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
