package com.sirezhakrutoi.fyp.domain

import com.sirezhakrutoi.fyp.data.local.PlannerSubtaskEntity
import com.sirezhakrutoi.fyp.data.local.PlannerTaskWithSubtasks
import com.sirezhakrutoi.fyp.data.local.TravelerProfileEntity
import com.sirezhakrutoi.fyp.data.local.WeeklyBossStatusEntity
import com.sirezhakrutoi.fyp.data.model.LoadedDataset
import com.sirezhakrutoi.fyp.data.model.MaterialRecord
import java.time.Instant
import kotlin.math.ceil

/**
 * Waterfall allocation snapshot for one material subtask inside a Planner goal.
 * Shows full account transparency: total on account, amount reserved by higher-priority goals,
 * amount available here (direct + 3:1 alchemy), and exact remaining deficit.
 */
data class WaterfallSubtaskAllocation(
    val subtaskId: String,
    val materialId: String,
    val sourceGroup: String,
    val required: Long,
    val accountTotal: Long,
    val takenByHigher: Long,
    val availableForGoal: Long,
    val directAllocated: Long,
    val craftedFromLower: Long,
    val effectiveCovered: Long,
    val missing: Long,
    val isCovered: Boolean,
    val isWeeklyLocked: Boolean,
    val weeklyBossKey: String? = null,
)

/** Unified Character EXP pool allocation for a single goal (merges Hero's Wit + Adventurer's Exp + Wanderer's Advice). */
data class WaterfallXpAllocation(
    val requiredXp: Long,
    val accountTotalXp: Long,
    val takenByHigherXp: Long,
    val availableXpForGoal: Long,
    val coveredXp: Long,
    val missingXp: Long,
    val coveredHeroWitEquiv: Long,
    val requiredHeroWitEquiv: Long,
    val missingHeroWitEquiv: Long,
    val missingResin: Int,
    val isCovered: Boolean,
)

data class GoalWaterfallSnapshot(
    val taskId: String,
    val bySubtaskId: Map<String, WaterfallSubtaskAllocation>,
    val xpAllocation: WaterfallXpAllocation?,
    val characterAlchemySteps: List<AlchemyStep>,
    val weaponAlchemySteps: List<AlchemyStep>,
    val weaponSubtasksTotal: Int,
    val weaponSubtasksDone: Int,
    val weaponRemainingResin: Int,
    val totalProgressUnits: Int,
    val doneProgressUnits: Int,
    val progressFraction: Float,
    val resinSummary: GoalResinSummary,
)

data class AccountWarehouseTotals(
    val ownedMora: Long,
    val requiredPlanMora: Long,
    val ownedHeroWit: Long,
    val ownedAdvExp: Long,
    val ownedWanderer: Long,
    val ownedTotalXp: Long,
    val requiredPlanXp: Long,
) {
    val moraDelta: Long get() = ownedMora - requiredPlanMora // >= 0 means enough for whole plan!
    val xpDelta: Long get() = ownedTotalXp - requiredPlanXp     // >= 0 means enough for whole plan!
    val missingMora: Long get() = (requiredPlanMora - ownedMora).coerceAtLeast(0L)
    val missingXp: Long get() = (requiredPlanXp - ownedTotalXp).coerceAtLeast(0L)
}

enum class FarmableCategory { DOMAIN, WEEKLY_BOSS, ARTIFACT_SET }

data class FarmableNowItem(
    val id: String,
    val category: FarmableCategory,
    val title: String,
    val subtitle: String,
    val iconUrl: String,
    val rarity: Int,
    val beneficiaries: List<String>,
    val missingCount: Long,       // total missing items/slots across active goals
    val bossId: String? = null,   // set for WEEKLY_BOSS (enables global toggle + Archive boss jump!)
    val materialId: String? = null,
    val artifactSetId: String? = null,
    val dungeonDays: List<Int> = emptyList(),
)

data class PlanWaterfallResult(
    val orderedActiveTaskIds: List<String>,
    val byTaskId: Map<String, GoalWaterfallSnapshot>,
    val warehouseTotals: AccountWarehouseTotals,
    val farmableNow: List<FarmableNowItem>,
)

/**
 * Pure-Kotlin v1.0.4 Waterfall Priority Resource Allocation Engine:
 *  - Single account-wide warehouse (`material_inventory: materialId -> Long`).
 *  - Active goals sorted strictly by priority (P1 -> P2 -> P3 -> P4) then list order (`sortOrder ASC`).
 *  - Cascades Mora (`202`), unified Character XP pool (Hero's Wit 20k + Adventurer's 5k + Wanderer's 1k),
 *    and all regular/craftable materials with live 3:1 Auto-Alchemy top-down from highest priority goal to lowest.
 *  - Supports global Weekly Boss lock by `bossId` (auto-reset Monday 04:00 server time) and grouped "Можно пофармить".
 */
object WaterfallPlannerEngine {

    private fun priorityRank(priority: String): Int = when (priority.uppercase()) {
        "P1" -> 0
        "P2" -> 1
        "P3" -> 2
        else -> 3
    }

    /** Comparator used everywhere for priority-first Waterfall ordering. */
    val WATERFALL_COMPARATOR: Comparator<PlannerTaskWithSubtasks> =
        compareBy<PlannerTaskWithSubtasks> { it.task.completed }
            .thenBy { priorityRank(it.task.priority) }
            .thenBy { it.task.sortOrder }
            .thenBy { it.task.createdAt }

    fun compute(
        tasks: List<PlannerTaskWithSubtasks>,
        accountStock: Map<String, Long>,
        weeklyBossStatuses: Map<String, WeeklyBossStatusEntity>,
        dataset: LoadedDataset,
        server: String,
        lang: String,
        traveler: TravelerProfileEntity? = null,
        nowInstant: Instant = Instant.now(),
    ): PlanWaterfallResult {
        val ru = lang == "ru"
        val catalog = dataset.materials
        val currentWeekKey = TodayDungeonResolver.currentServerWeekKey(server, nowInstant)
        val serverDay = TodayDungeonResolver.currentServerDayOfWeek(server, nowInstant)

        val orderedAll = tasks.sortedWith(WATERFALL_COMPARATOR)
        val activeOrdered = orderedAll.filter { !it.task.completed }

        // Global account stock pools (Long arithmetic — zero Int overflow!)
        val ownedMora = (accountStock[ResourceCalculatorEngine.MORA_ID] ?: 0L).coerceAtLeast(0L)
        val ownedHeroWit = (accountStock[ResourceCalculatorEngine.HERO_WIT_ID] ?: 0L).coerceAtLeast(0L)
        val ownedAdvExp = (accountStock[ResourceCalculatorEngine.ADVENTURER_EXP_ID] ?: 0L).coerceAtLeast(0L)
        val ownedWanderer = (accountStock[ResourceCalculatorEngine.WANDERER_ADVICE_ID] ?: 0L).coerceAtLeast(0L)
        val ownedTotalXp = ownedHeroWit * ResourceCalculatorEngine.XP_HERO_WIT +
            ownedAdvExp * ResourceCalculatorEngine.XP_ADVENTURER +
            ownedWanderer * ResourceCalculatorEngine.XP_WANDERER

        var remainingMora = ownedMora
        var remainingXp = ownedTotalXp
        var totalPlanMoraReq = 0L
        var totalPlanXpReq = 0L

        val originalMatPool = HashMap<String, Long>()
        val remainingMatPool = HashMap<String, Long>()
        accountStock.forEach { (mid, qty) ->
            if (mid != ResourceCalculatorEngine.MORA_ID && mid !in ResourceCalculatorEngine.EXP_BOOK_IDS) {
                val safe = qty.coerceAtLeast(0L)
                originalMatPool[mid] = safe
                remainingMatPool[mid] = safe
            }
        }

        val snapshots = linkedMapOf<String, GoalWaterfallSnapshot>()

        // Helper: check global weekly lock (explicit global WeeklyBossStatusEntity overrides legacy subtask weekKey)
        fun isWeeklyBossLocked(bossKey: String, sub: PlannerSubtaskEntity): Boolean {
            val globalEntry = weeklyBossStatuses[bossKey]
            return if (globalEntry != null) {
                globalEntry.isCollectedThisWeek(currentWeekKey)
            } else {
                sub.isCollectedThisWeek(currentWeekKey)
            }
        }

        // Process active goals top-down in strict P1 -> P2 -> P3 -> P4 -> sortOrder waterfall!
        for (tws in activeOrdered) {
            val task = tws.task
            val subs = tws.sortedSubtasks
            val meta = task.parsedMeta()

            val bySubId = linkedMapOf<String, WaterfallSubtaskAllocation>()

            // 1. Unified Character XP Pool allocation for this goal (merges all 3 EXP book subtasks!)
            val expSubs = subs.filter { it.materialId in ResourceCalculatorEngine.EXP_BOOK_IDS }
            val requiredGoalXp = expSubs.sumOf { s ->
                val tgt = s.target.coerceAtLeast(0).toLong()
                when (s.materialId) {
                    ResourceCalculatorEngine.HERO_WIT_ID -> tgt * ResourceCalculatorEngine.XP_HERO_WIT
                    ResourceCalculatorEngine.ADVENTURER_EXP_ID -> tgt * ResourceCalculatorEngine.XP_ADVENTURER
                    ResourceCalculatorEngine.WANDERER_ADVICE_ID -> tgt * ResourceCalculatorEngine.XP_WANDERER
                    else -> 0L
                }
            }
            val xpAlloc: WaterfallXpAllocation? = if (requiredGoalXp > 0L) {
                totalPlanXpReq += requiredGoalXp
                val availXp = remainingXp
                val takenByHigher = (ownedTotalXp - availXp).coerceAtLeast(0L)
                val coveredXp = minOf(requiredGoalXp, availXp)
                val missingXp = (requiredGoalXp - coveredXp).coerceAtLeast(0L)
                remainingXp = (availXp - coveredXp).coerceAtLeast(0L)
                val reqWitEquiv = ceil(requiredGoalXp / ResourceCalculatorEngine.XP_HERO_WIT.toDouble()).toLong()
                val covWitEquiv = if (missingXp == 0L) reqWitEquiv else (coveredXp / ResourceCalculatorEngine.XP_HERO_WIT)
                val missWitEquiv = ceil(missingXp / ResourceCalculatorEngine.XP_HERO_WIT.toDouble()).toLong()
                val missResin = if (missingXp > 0L) {
                    ceil((missingXp / ResourceCalculatorEngine.XP_HERO_WIT.toDouble()) / 6.1).toInt() * 20
                } else 0
                WaterfallXpAllocation(
                    requiredXp = requiredGoalXp,
                    accountTotalXp = ownedTotalXp,
                    takenByHigherXp = takenByHigher,
                    availableXpForGoal = availXp,
                    coveredXp = coveredXp,
                    missingXp = missingXp,
                    coveredHeroWitEquiv = covWitEquiv,
                    requiredHeroWitEquiv = reqWitEquiv,
                    missingHeroWitEquiv = missWitEquiv,
                    missingResin = missResin,
                    isCovered = missingXp == 0L,
                )
            } else null

            // Mirror unified XP coverage onto underlying EXP subtasks for compatibility
            if (xpAlloc != null) {
                expSubs.forEach { s ->
                    bySubId[s.id] = WaterfallSubtaskAllocation(
                        subtaskId = s.id,
                        materialId = s.materialId!!,
                        sourceGroup = s.sourceGroup,
                        required = s.target.toLong(),
                        accountTotal = accountStock[s.materialId] ?: 0L,
                        takenByHigher = 0L,
                        availableForGoal = accountStock[s.materialId] ?: 0L,
                        directAllocated = if (xpAlloc.isCovered) s.target.toLong() else 0L,
                        craftedFromLower = 0L,
                        effectiveCovered = if (xpAlloc.isCovered) s.target.toLong() else 0L,
                        missing = if (xpAlloc.isCovered) 0L else s.target.toLong(),
                        isCovered = xpAlloc.isCovered,
                        isWeeklyLocked = false,
                    )
                }
            }

            // Split non-EXP DB material subtasks cleanly into Character group vs Weapon group!
            val charMatSubs = subs.filter {
                val mid = it.materialId
                mid != null && mid !in ResourceCalculatorEngine.EXP_BOOK_IDS && mid in catalog && it.sourceGroup != "weapon"
            }
            val weaponMatSubs = subs.filter {
                val mid = it.materialId
                mid != null && mid !in ResourceCalculatorEngine.EXP_BOOK_IDS && mid in catalog && it.sourceGroup == "weapon"
            }

            fun allocateGroup(groupSubs: List<PlannerSubtaskEntity>): List<AlchemyStep> {
                if (groupSubs.isEmpty()) return emptyList()

                // Allocate Mora first from global remainingMora
                for (s in groupSubs) {
                    if (s.materialId != ResourceCalculatorEngine.MORA_ID) continue
                    val req = s.target.coerceAtLeast(1).toLong()
                    totalPlanMoraReq += req
                    val avail = remainingMora
                    val taken = (ownedMora - avail).coerceAtLeast(0L)
                    val alloc = minOf(req, avail)
                    val miss = (req - alloc).coerceAtLeast(0L)
                    remainingMora = (avail - alloc).coerceAtLeast(0L)
                    bySubId[s.id] = WaterfallSubtaskAllocation(
                        subtaskId = s.id,
                        materialId = ResourceCalculatorEngine.MORA_ID,
                        sourceGroup = s.sourceGroup,
                        required = req,
                        accountTotal = ownedMora,
                        takenByHigher = taken,
                        availableForGoal = avail,
                        directAllocated = alloc,
                        craftedFromLower = 0L,
                        effectiveCovered = alloc,
                        missing = miss,
                        isCovered = miss == 0L,
                        isWeeklyLocked = false,
                    )
                }

                val regularSubs = groupSubs.filter { it.materialId != ResourceCalculatorEngine.MORA_ID }
                if (regularSubs.isEmpty()) return emptyList()

                // Gather all touched craft-chain material IDs
                val touchedIds = linkedSetOf<String>()
                for (s in regularSubs) {
                    var cur: String? = s.materialId
                    var guard = 0
                    while (cur != null && guard < 6) {
                        touchedIds.add(cur)
                        cur = catalog[cur]?.craftFromId
                        guard++
                    }
                }
                val orderedChainIds = touchedIds.sortedBy { catalog[it]?.rarity ?: 0 }

                // Snapshot availability BEFORE this group consumes anything (for transparent UI breakdown!)
                val availBefore = orderedChainIds.associateWith { remainingMatPool[it] ?: 0L }

                // Sum requirements by materialId inside this group
                val reqByMat = linkedMapOf<String, Long>()
                for (s in regularSubs) {
                    val mid = s.materialId!!
                    reqByMat[mid] = (reqByMat[mid] ?: 0L) + s.target.coerceAtLeast(1).toLong()
                }

                // Step A: Direct allocation from remainingMatPool
                val directByMat = HashMap<String, Long>()
                val remNeed = HashMap<String, Long>()
                for (id in orderedChainIds) {
                    val req = reqByMat[id] ?: 0L
                    val avail = remainingMatPool[id] ?: 0L
                    val used = minOf(req, avail)
                    remainingMatPool[id] = (avail - used).coerceAtLeast(0L)
                    directByMat[id] = used
                    remNeed[id] = (req - used).coerceAtLeast(0L)
                }

                // Step B: Bottom-up 3:1 Auto-Alchemy cascade from remaining lower-tier surplus
                val craftedByMat = HashMap<String, Long>()
                val alchemySteps = mutableListOf<AlchemyStep>()
                for (id in orderedChainIds) {
                    val mat = catalog[id] ?: continue
                    val lowerId = mat.craftFromId ?: continue
                    val lowerSurplus = remainingMatPool[lowerId] ?: 0L
                    if (lowerSurplus < 3L) continue

                    val needHere = remNeed[id] ?: 0L
                    val needAbove = computeUpwardNeedLong(id, remNeed, catalog)
                    val totalDemand = needHere + needAbove
                    if (totalDemand <= 0L) continue

                    val craftable = minOf(lowerSurplus / 3L, totalDemand)
                    if (craftable > 0L) {
                        remainingMatPool[lowerId] = (lowerSurplus - craftable * 3L).coerceAtLeast(0L)
                        val usedDirectly = minOf(craftable, needHere)
                        remNeed[id] = (needHere - usedDirectly).coerceAtLeast(0L)
                        remainingMatPool[id] = (remainingMatPool[id] ?: 0L) + (craftable - usedDirectly)
                        craftedByMat[id] = (craftedByMat[id] ?: 0L) + craftable
                        val lowerMat = catalog[lowerId]
                        alchemySteps.add(
                            AlchemyStep(
                                fromMaterialId = lowerId,
                                fromName = lowerMat?.localizedName(lang) ?: lowerId,
                                toMaterialId = id,
                                toName = mat.localizedName(lang),
                                craftCount = craftable.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                                consumedLower = (craftable * 3L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                            ),
                        )
                    }
                }

                // Distribute group's material allocation back onto individual subtask rows
                val remDirectForSub = HashMap(directByMat)
                val remCraftForSub = HashMap(craftedByMat)
                for (s in regularSubs) {
                    val mid = s.materialId!!
                    val mat = catalog[mid]
                    val req = s.target.coerceAtLeast(1).toLong()
                    val directAvail = remDirectForSub[mid] ?: 0L
                    val directUsed = minOf(req, directAvail)
                    remDirectForSub[mid] = (directAvail - directUsed).coerceAtLeast(0L)

                    val afterDirect = (req - directUsed).coerceAtLeast(0L)
                    val craftAvail = remCraftForSub[mid] ?: 0L
                    val craftUsed = minOf(afterDirect, craftAvail)
                    remCraftForSub[mid] = (craftAvail - craftUsed).coerceAtLeast(0L)

                    val eff = (directUsed + craftUsed).coerceAtMost(req)
                    val miss = (req - eff).coerceAtLeast(0L)
                    val acctTot = originalMatPool[mid] ?: 0L
                    val availGoal = availBefore[mid] ?: 0L
                    val takenHigher = (acctTot - availGoal).coerceAtLeast(0L)
                    val bossKey = if (mat?.category == "weekly") dataset.weeklyBossKeyForMaterial(mid) else null
                    val wkLocked = bossKey != null && isWeeklyBossLocked(bossKey, s)

                    bySubId[s.id] = WaterfallSubtaskAllocation(
                        subtaskId = s.id,
                        materialId = mid,
                        sourceGroup = s.sourceGroup,
                        required = req,
                        accountTotal = acctTot,
                        takenByHigher = takenHigher,
                        availableForGoal = availGoal,
                        directAllocated = directUsed,
                        craftedFromLower = craftUsed,
                        effectiveCovered = eff,
                        missing = miss,
                        isCovered = miss == 0L,
                        isWeeklyLocked = wkLocked,
                        weeklyBossKey = bossKey,
                    )
                }
                return alchemySteps
            }

            val charAlchemy = allocateGroup(charMatSubs)
            val weaponAlchemy = allocateGroup(weaponMatSubs)

            // Compute live remaining resin for this goal (Character + Attached Weapon + Unified XP + Mora)!
            val resinSummary = computeGoalResinFromAllocations(
                tws = tws,
                bySubId = bySubId,
                xpAlloc = xpAlloc,
                catalog = catalog,
                lang = lang,
            )

            // Weapon mini-progress & weapon remaining resin (for collapsible Weapon pill!)
            val weaponDoneCount = weaponMatSubs.count { bySubId[it.id]?.isCovered == true }
            val weaponResin = computeWeaponGroupResin(weaponMatSubs, bySubId, catalog, lang)

            // Unified progress units:
            //  - Regular non-EXP material subtasks (both char & weapon)
            //  - +1 unified Character XP unit (instead of double-counting Hero's Wit + Adventurer's Exp!)
            //  - +manual non-DB subtasks (materialId == null || materialId !in catalog)
            //  - +1 ready attached weapon bonus if weapon is attached & "Уже готово"
            //  - +5 artifact slots if standalone "artifacts" goal
            val nonMatSubs = subs.filter { it.materialId == null || it.materialId !in catalog }
            val hasWeaponUpgradeSubs = weaponMatSubs.isNotEmpty()
            val weaponIsReadyAttached = task.category == "characters" &&
                !task.weaponId.isNullOrBlank() &&
                meta.weaponBuild?.needsUpgrade != true &&
                !hasWeaponUpgradeSubs
            val artifactSlots = meta.normalizedArtifactSlots()
            val includeArtSlots = task.category == "artifacts"

            val matCount = charMatSubs.size + weaponMatSubs.size
            val xpUnitCount = if (xpAlloc != null) 1 else 0
            val readyWeaponUnit = if (weaponIsReadyAttached) 1 else 0
            val artUnits = if (includeArtSlots) 5 else 0
            val totalUnits = matCount + xpUnitCount + nonMatSubs.size + readyWeaponUnit + artUnits

            val matDone = charMatSubs.count { bySubId[it.id]?.isCovered == true } + weaponDoneCount
            val xpDone = if (xpAlloc?.isCovered == true) 1 else 0
            val nonMatDone = nonMatSubs.count { it.done || it.current >= it.target }
            val artDone = if (includeArtSlots) artifactSlots.count { it.state == 2 } else 0
            val doneUnits = matDone + xpDone + nonMatDone + readyWeaponUnit + artDone

            val frac = if (totalUnits == 0) {
                0f
            } else {
                var ratioSum = 0.0
                for (s in charMatSubs + weaponMatSubs) {
                    val a = bySubId[s.id]
                    ratioSum += if (a == null) 0.0 else if (a.isCovered) 1.0 else (a.effectiveCovered.toDouble() / a.required.coerceAtLeast(1L).toDouble())
                }
                if (xpAlloc != null) {
                    ratioSum += if (xpAlloc.isCovered) 1.0 else (xpAlloc.coveredXp.toDouble() / xpAlloc.requiredXp.coerceAtLeast(1L).toDouble())
                }
                for (s in nonMatSubs) {
                    val tgt = s.target.coerceAtLeast(1)
                    ratioSum += if (s.done || s.current >= tgt) 1.0 else (s.current.coerceIn(0, tgt).toDouble() / tgt.toDouble())
                }
                ratioSum += readyWeaponUnit.toDouble()
                if (includeArtSlots) {
                    ratioSum += artifactSlots.sumOf { sl ->
                        when (sl.state) {
                            2 -> 1.0
                            1 -> 0.5
                            else -> 0.0
                        }
                    }
                }
                (ratioSum / totalUnits.toDouble()).toFloat().coerceIn(0f, 1f)
            }

            snapshots[task.id] = GoalWaterfallSnapshot(
                taskId = task.id,
                bySubtaskId = bySubId,
                xpAllocation = xpAlloc,
                characterAlchemySteps = charAlchemy,
                weaponAlchemySteps = weaponAlchemy,
                weaponSubtasksTotal = weaponMatSubs.size,
                weaponSubtasksDone = weaponDoneCount,
                weaponRemainingResin = weaponResin,
                totalProgressUnits = totalUnits,
                doneProgressUnits = doneUnits,
                progressFraction = frac,
                resinSummary = resinSummary,
            )
        }

        // Completed tasks get clean 100% snapshots without consuming warehouse stock
        for (tws in orderedAll.filter { it.task.completed }) {
            snapshots[tws.task.id] = GoalWaterfallSnapshot(
                taskId = tws.task.id,
                bySubtaskId = emptyMap(),
                xpAllocation = null,
                characterAlchemySteps = emptyList(),
                weaponAlchemySteps = emptyList(),
                weaponSubtasksTotal = 0,
                weaponSubtasksDone = 0,
                weaponRemainingResin = 0,
                totalProgressUnits = tws.sortedSubtasks.size,
                doneProgressUnits = tws.sortedSubtasks.size,
                progressFraction = 1f,
                resinSummary = GoalResinSummary(0, 0, 0, 0, false, false, false, false),
            )
        }

        // Build grouped "Можно пофармить" across all active goals!
        val farmableNow = buildFarmableNow(
            activeGoals = activeOrdered,
            snapshots = snapshots,
            weeklyBossStatuses = weeklyBossStatuses,
            dataset = dataset,
            serverDay = serverDay,
            currentWeekKey = currentWeekKey,
            lang = lang,
            traveler = traveler,
        )

        return PlanWaterfallResult(
            orderedActiveTaskIds = activeOrdered.map { it.task.id },
            byTaskId = snapshots,
            warehouseTotals = AccountWarehouseTotals(
                ownedMora = ownedMora,
                requiredPlanMora = totalPlanMoraReq,
                ownedHeroWit = ownedHeroWit,
                ownedAdvExp = ownedAdvExp,
                ownedWanderer = ownedWanderer,
                ownedTotalXp = ownedTotalXp,
                requiredPlanXp = totalPlanXpReq,
            ),
            farmableNow = farmableNow,
        )
    }

    private fun computeUpwardNeedLong(
        matId: String,
        remainingNeed: Map<String, Long>,
        catalog: Map<String, MaterialRecord>,
    ): Long {
        var total = 0L
        for ((parentId, parentMat) in catalog) {
            if (parentMat.craftFromId == matId) {
                val direct = remainingNeed[parentId] ?: 0L
                val above = computeUpwardNeedLong(parentId, remainingNeed, catalog)
                total += (direct + above) * 3L
            }
        }
        return total
    }

    private fun computeWeaponGroupResin(
        weaponSubs: List<PlannerSubtaskEntity>,
        bySubId: Map<String, WaterfallSubtaskAllocation>,
        catalog: Map<String, MaterialRecord>,
        lang: String,
    ): Int {
        val needs = mutableListOf<CalculatorMaterialNeed>()
        var missingMora = 0L
        for (s in weaponSubs) {
            val alloc = bySubId[s.id] ?: continue
            if (alloc.missing <= 0L) continue
            val mat = catalog[alloc.materialId] ?: continue
            if (alloc.materialId == ResourceCalculatorEngine.MORA_ID) {
                missingMora += alloc.missing
            } else {
                needs.add(
                    CalculatorMaterialNeed(
                        materialId = alloc.materialId,
                        name = mat.localizedName(lang),
                        rarity = mat.rarity,
                        category = mat.category,
                        iconUrl = mat.iconUrl,
                        requiredTotal = alloc.required.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                        ownedDirect = alloc.directAllocated.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                        craftedFromLower = alloc.craftedFromLower.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                        missingAfterAlchemy = alloc.missing.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                        days = mat.days,
                        dungeonName = mat.localizedDungeon(lang),
                    ),
                )
            }
        }
        val baseResin = ResourceCalculatorEngine.estimateResin(needs, 0, 0, 0)
        val moraResin = if (missingMora > 0L) ceil(missingMora / 60_000.0).toInt() * 20 else 0
        return baseResin + moraResin
    }

    private fun computeGoalResinFromAllocations(
        tws: PlannerTaskWithSubtasks,
        bySubId: Map<String, WaterfallSubtaskAllocation>,
        xpAlloc: WaterfallXpAllocation?,
        catalog: Map<String, MaterialRecord>,
        lang: String,
    ): GoalResinSummary {
        val task = tws.task
        val subs = tws.sortedSubtasks

        var hasPendingResin = false
        var hasPendingActionableResin = false
        var hasPendingResinless = false
        var hasPendingWeeklyLocked = false

        val totalNeeds = mutableListOf<CalculatorMaterialNeed>()
        val actionableNeeds = mutableListOf<CalculatorMaterialNeed>()
        var missingMoraTotal = 0L

        for ((_, alloc) in bySubId) {
            if (alloc.materialId in ResourceCalculatorEngine.EXP_BOOK_IDS) continue
            if (alloc.missing <= 0L) continue
            val mat = catalog[alloc.materialId] ?: continue
            val isResinCat = ResourceCalculatorEngine.isResinMaterialCategory(mat.category)
            if (isResinCat) {
                hasPendingResin = true
                if (alloc.isWeeklyLocked) {
                    hasPendingWeeklyLocked = true
                } else {
                    hasPendingActionableResin = true
                }
            } else {
                hasPendingResinless = true
            }

            if (alloc.materialId == ResourceCalculatorEngine.MORA_ID) {
                missingMoraTotal += alloc.missing
            } else {
                val need = CalculatorMaterialNeed(
                    materialId = alloc.materialId,
                    name = mat.localizedName(lang),
                    rarity = mat.rarity,
                    category = mat.category,
                    iconUrl = mat.iconUrl,
                    requiredTotal = alloc.required.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                    ownedDirect = alloc.directAllocated.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                    craftedFromLower = alloc.craftedFromLower.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                    missingAfterAlchemy = alloc.missing.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                    days = mat.days,
                    dungeonName = mat.localizedDungeon(lang),
                )
                totalNeeds.add(need)
                if (!alloc.isWeeklyLocked) actionableNeeds.add(need)
            }
        }

        // Unified Character XP resin
        val xpResin = xpAlloc?.missingResin ?: 0
        if (xpAlloc != null && xpAlloc.missingXp > 0L) {
            hasPendingResin = true
            hasPendingActionableResin = true
        }

        // Manual non-DB subtasks
        val nonMatSubs = subs.filter { it.materialId == null || it.materialId !in catalog }
        for (s in nonMatSubs) {
            if (s.done || s.current >= s.target) continue
            if (task.category == "artifacts") {
                hasPendingResin = true
                hasPendingActionableResin = true
            } else {
                hasPendingResinless = true
            }
        }

        // Artifact goals with incomplete 5-slot checklist count as actionable resin target!
        val meta = task.parsedMeta()
        val hasIncompleteArtifactSlots = task.category == "artifacts" && meta.normalizedArtifactSlots().any { it.state < 2 }
        if (hasIncompleteArtifactSlots) {
            hasPendingResin = true
            hasPendingActionableResin = true
        }

        val moraResin = if (missingMoraTotal > 0L) ceil(missingMoraTotal / 60_000.0).toInt() * 20 else 0
        val totalResin = ResourceCalculatorEngine.estimateResin(totalNeeds, 0, 0, 0) + moraResin + xpResin
        val actionableResin = ResourceCalculatorEngine.estimateResin(actionableNeeds, 0, 0, 0) + moraResin + xpResin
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

    private fun buildFarmableNow(
        activeGoals: List<PlannerTaskWithSubtasks>,
        snapshots: Map<String, GoalWaterfallSnapshot>,
        weeklyBossStatuses: Map<String, WeeklyBossStatusEntity>,
        dataset: LoadedDataset,
        serverDay: Int,
        currentWeekKey: String,
        lang: String,
        traveler: TravelerProfileEntity?,
    ): List<FarmableNowItem> {
        val ru = lang == "ru"
        val catalog = dataset.materials

        fun resolveCharDisplayName(charId: String?): String? {
            if (charId.isNullOrBlank()) return null
            val ch = dataset.characters(lang, showBeta = true).firstOrNull { it.id == charId } ?: return null
            if (!ch.isTraveler || traveler == null) return ch.name
            val base = traveler.customName.trim().ifBlank { ch.name }
            val elem = LlmCopyFormatter.localizeElement(ch.element, ru)
            return if (ch.element.equals("None", true) || ch.element.isBlank()) base else "$base ($elem)"
        }

        fun resolveWeaponName(weaponId: String?): String? {
            if (weaponId.isNullOrBlank()) return null
            return dataset.weapons(lang, showBeta = true).firstOrNull { it.id == weaponId }?.name
        }

        fun beneficiaryLabel(tws: PlannerTaskWithSubtasks, isWeaponMaterial: Boolean): String {
            val task = tws.task
            val charName = resolveCharDisplayName(task.characterId)
            val weaponName = resolveWeaponName(task.weaponId)
            return when {
                isWeaponMaterial && charName != null && weaponName != null -> {
                    if (ru) "$weaponName для $charName" else "$weaponName for $charName"
                }
                isWeaponMaterial && weaponName != null -> weaponName
                charName != null -> charName
                weaponName != null -> weaponName
                else -> task.title
            }
        }

        // 1. Today's Domain Materials (grouped by craft-chain root family so e.g. 2 characters needing Justice books combine!)
        class DomainBucket(
            val chainRootId: String,
            var representativeMat: MaterialRecord,
            val days: List<Int>,
            val beneficiaries: LinkedHashSet<String> = linkedSetOf(),
            var missingTotal: Long = 0L,
        )
        val domainBuckets = linkedMapOf<String, DomainBucket>()

        // 2. Available Weekly Bosses (grouped globally by bossId!)
        class WeeklyBucket(
            val bossKey: String,
            val bossId: String?,
            val title: String,
            val iconUrl: String,
            val beneficiaries: LinkedHashSet<String> = linkedSetOf(),
            var missingTotal: Long = 0L,
            var representativeMatId: String,
        )
        val weeklyBuckets = linkedMapOf<String, WeeklyBucket>()

        // 3. Needed Artifact Sets (grouped by artifactSetId, only where at least 1 of 5 slots has state < 2!)
        class ArtifactBucket(
            val setId: String,
            val title: String,
            val iconUrl: String,
            val rarity: Int,
            val beneficiaries: LinkedHashSet<String> = linkedSetOf(),
            var missingSlotsTotal: Long = 0L,
        )
        val artifactBuckets = linkedMapOf<String, ArtifactBucket>()

        for (tws in activeGoals) {
            val task = tws.task
            val snap = snapshots[task.id] ?: continue

            for (sub in tws.sortedSubtasks) {
                val alloc = snap.bySubtaskId[sub.id] ?: continue
                if (alloc.missing <= 0L) continue
                val mat = catalog[alloc.materialId] ?: continue

                // 1) Today's Domains (talent books & weapon ascension domains)
                val days = dataset.dungeons.materialDays[mat.id]?.takeIf { it.isNotEmpty() }
                    ?: mat.days.takeIf { it.isNotEmpty() }
                    ?: sub.dungeonDays()
                if (days.isNotEmpty() && (serverDay == 7 || serverDay in days)) {
                    val chain = ResourceCalculatorEngine.craftChainFor(mat.id, catalog)
                    val rootId = chain.firstOrNull()?.id ?: mat.id
                    val isWeaponSub = sub.sourceGroup == "weapon" || mat.category == "weapon" || task.category == "weapons"
                    val label = beneficiaryLabel(tws, isWeaponMaterial = isWeaponSub)
                    val bucket = domainBuckets.getOrPut(rootId) {
                        DomainBucket(rootId, mat, days)
                    }
                    // Prefer highest-rarity material as display representative
                    if (mat.rarity > bucket.representativeMat.rarity) {
                        bucket.representativeMat = mat
                    }
                    bucket.beneficiaries.add(label)
                    bucket.missingTotal += alloc.missing
                }

                // 2) Weekly Bosses (globally unlocked this week!)
                if (mat.category == "weekly") {
                    val boss = dataset.findBossByMaterialId(mat.id)
                    val bossKey = boss?.id ?: "mat:${mat.id}"
                    val globalEntry = weeklyBossStatuses[bossKey]
                    val locked = if (globalEntry != null) {
                        globalEntry.isCollectedThisWeek(currentWeekKey)
                    } else {
                        sub.isCollectedThisWeek(currentWeekKey)
                    }
                    if (!locked) {
                        val label = beneficiaryLabel(tws, isWeaponMaterial = false)
                        val bucket = weeklyBuckets.getOrPut(bossKey) {
                            WeeklyBucket(
                                bossKey = bossKey,
                                bossId = boss?.id,
                                title = boss?.localizedName(lang) ?: mat.localizedName(lang),
                                iconUrl = boss?.iconUrl?.ifBlank { mat.iconUrl } ?: mat.iconUrl,
                                representativeMatId = mat.id,
                            )
                        }
                        bucket.beneficiaries.add(label)
                        bucket.missingTotal += alloc.missing
                    }
                }
            }

            // 3) Artifact Sets (attached sets on character goals OR standalone artifact goals with incomplete slots!)
            val artSetIds = task.artifactSetIds()
            if (artSetIds.isNotEmpty()) {
                val slots = task.parsedMeta().normalizedArtifactSlots()
                val missingSlots = slots.count { it.state < 2 }.toLong()
                if (missingSlots > 0L) {
                    val label = resolveCharDisplayName(task.characterId) ?: task.title
                    for (setId in artSetIds) {
                        val setRec = dataset.artifactSetById(setId) ?: continue
                        val bucket = artifactBuckets.getOrPut(setRec.id) {
                            ArtifactBucket(
                                setId = setRec.id,
                                title = setRec.localizedName(lang),
                                iconUrl = setRec.iconUrl,
                                rarity = setRec.maxRarity,
                            )
                        }
                        bucket.beneficiaries.add(label)
                        bucket.missingSlotsTotal += missingSlots
                    }
                }
            }
        }

        val items = mutableListOf<FarmableNowItem>()

        domainBuckets.values
            .sortedWith(compareByDescending<DomainBucket> { it.beneficiaries.size }.thenByDescending { it.missingTotal })
            .forEach { b ->
                val cleanDungeon = TodayDungeonResolver.cleanDungeonName(b.representativeMat.localizedDungeon(lang))
                val daysShort = TodayDungeonResolver.formatDaysShort(b.days, lang)
                val subText = if (cleanDungeon.isNotBlank()) "$daysShort · $cleanDungeon" else daysShort
                items.add(
                    FarmableNowItem(
                        id = "domain:${b.chainRootId}",
                        category = FarmableCategory.DOMAIN,
                        title = b.representativeMat.localizedName(lang),
                        subtitle = subText,
                        iconUrl = b.representativeMat.iconUrl,
                        rarity = b.representativeMat.rarity,
                        beneficiaries = b.beneficiaries.toList(),
                        missingCount = b.missingTotal,
                        materialId = b.representativeMat.id,
                        dungeonDays = b.days,
                    ),
                )
            }

        weeklyBuckets.values
            .sortedWith(compareByDescending<WeeklyBucket> { it.beneficiaries.size }.thenByDescending { it.missingTotal })
            .forEach { b ->
                items.add(
                    FarmableNowItem(
                        id = "weekly:${b.bossKey}",
                        category = FarmableCategory.WEEKLY_BOSS,
                        title = b.title,
                        subtitle = if (ru) "Еженедельный босс · не хватает ${b.missingTotal}" else "Weekly Boss · need ${b.missingTotal}",
                        iconUrl = b.iconUrl,
                        rarity = 5,
                        beneficiaries = b.beneficiaries.toList(),
                        missingCount = b.missingTotal,
                        bossId = b.bossKey,
                        materialId = b.representativeMatId,
                    ),
                )
            }

        artifactBuckets.values
            .sortedWith(compareByDescending<ArtifactBucket> { it.beneficiaries.size }.thenByDescending { it.missingSlotsTotal })
            .forEach { b ->
                items.add(
                    FarmableNowItem(
                        id = "artifact:${b.setId}",
                        category = FarmableCategory.ARTIFACT_SET,
                        title = b.title,
                        subtitle = if (ru) "Сет артефактов · незакрыто слотов: ${b.missingSlotsTotal}" else "Artifact Set · open slots: ${b.missingSlotsTotal}",
                        iconUrl = b.iconUrl,
                        rarity = b.rarity,
                        beneficiaries = b.beneficiaries.toList(),
                        missingCount = b.missingSlotsTotal,
                        artifactSetId = b.setId,
                    ),
                )
            }

        return items
    }
}
