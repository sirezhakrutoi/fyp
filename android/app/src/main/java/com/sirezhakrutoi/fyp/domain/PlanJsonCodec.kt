package com.sirezhakrutoi.fyp.domain

import com.sirezhakrutoi.fyp.data.local.ArtifactSlotPlan
import com.sirezhakrutoi.fyp.data.local.ArtifactStatCatalog
import com.sirezhakrutoi.fyp.data.local.GoalMeta
import com.sirezhakrutoi.fyp.data.local.PlannerSubtaskEntity
import com.sirezhakrutoi.fyp.data.local.PlannerTaskEntity
import com.sirezhakrutoi.fyp.data.local.PlannerTaskWithSubtasks
import com.sirezhakrutoi.fyp.data.local.WeaponBuildMeta
import com.sirezhakrutoi.fyp.data.local.WeeklyBossStatusEntity
import com.sirezhakrutoi.fyp.data.model.ArtifactSetRecord
import com.sirezhakrutoi.fyp.data.model.CharacterRecord
import com.sirezhakrutoi.fyp.data.model.LoadedDataset
import com.sirezhakrutoi.fyp.data.model.MaterialRecord
import com.sirezhakrutoi.fyp.data.model.WeaponRecord
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.time.Instant
import java.util.UUID
import kotlin.math.max
import kotlin.math.min

@Serializable
data class PlanDocumentDto(
    val format: String,
    val exportedAt: String? = null,
    val materialInventory: Map<String, Long>? = null,
    val weeklyBossCollected: List<String>? = null,
    val tasks: List<PlanTaskDto>,
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class PlanTaskDto(
    val id: String? = null,
    val title: String,
    val notes: String? = null,
    @EncodeDefault val priority: String = "P2",
    @EncodeDefault val category: String = "characters",
    val sortOrder: Int? = null,
    val completed: Boolean? = null,
    val characterId: String? = null,
    val characterName: String? = null,
    val weaponId: String? = null,
    val weaponName: String? = null,
    val weaponBuild: WeaponBuildMeta? = null,
    val artifactSetId: String? = null,
    val artifactSetIds: List<String>? = null,
    val artifactSetName: String? = null,
    val artifactSetNames: List<String>? = null,
    val artifactSlots: List<ArtifactSlotPlan>? = null,
    val artifactSubStats: List<String>? = null,
    val artifactNote: String? = null,
    val currentLevel: Int? = null,
    val targetLevel: Int? = null,
    val currentAscended: Boolean? = null,
    val targetAscended: Boolean? = null,
    val highCapTarget: Int? = null,
    val currentTalents: List<Int>? = null,
    val targetTalents: List<Int>? = null,
    val materialStocks: Map<String, Long>? = null,
    val estimatedResin: Int? = null,
    val subtasks: List<PlanSubtaskDto>? = null,
)

@Serializable
data class PlanSubtaskDto(
    val title: String,
    val current: Long? = null,
    val target: Long? = null,
    val done: Boolean? = null,
    val materialId: String? = null,
    val dungeonDays: List<Int>? = null,
    val sourceGroup: String? = null,
)

data class PlanImportOutcome(
    val tasks: List<Pair<PlannerTaskEntity, List<PlannerSubtaskEntity>>>,
    val accountWarehouseUpdates: Map<String, Long> = emptyMap(),
    val extraMaterialStocks: Map<String, Int> = emptyMap(),
    val weeklyBossCollectedKeys: List<String> = emptyList(),
    val skippedTaskErrors: List<String> = emptyList(),
    val warnings: List<String> = emptyList(),
)

/**
 * Import & Export codec for `fyp-plan-v1` JSON (100% aligned with `skills/fyp-planner/schema.json`):
 *  - Export omits all null / redundant optional fields (`explicitNulls = false`), includes Long-safe account
 *    `materialInventory` and `weeklyBossCollected`, preserves full GoalMeta (levels, ascensions, talents,
 *    weaponBuild, 5-slot artifact checklist with structured `mainStat` + `artifactSubStats`), and computes live
 *    Waterfall remaining resin.
 *  - Import parses every task in isolation (never crashes on partial/missing/malformed optional fields),
 *    clamps negative/overflow values safely, ignores legacy fields like `dungeonRuns`, merges account stock
 *    into `accountWarehouseUpdates`, supports Traveler element+twin matching, and preserves all manual subtasks.
 */
object PlanJsonCodec {

    private val VALID_PRIORITIES = setOf("P1", "P2", "P3", "P4")
    private val VALID_CATEGORIES = setOf("characters", "weapons", "artifacts", "content", "personal")
    private const val MAX_SAFE_LONG_STOCK = 9_999_999_999L

    @OptIn(ExperimentalSerializationApi::class)
    private val exportJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
        prettyPrint = true
        encodeDefaults = false
        explicitNulls = false
    }

    private val importJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    fun exportToJson(
        tasksWithSubtasks: List<PlannerTaskWithSubtasks>,
        dataset: LoadedDataset? = null,
        accountStock: Map<String, Long> = emptyMap(),
        weeklyBossStatuses: Map<String, WeeklyBossStatusEntity> = emptyMap(),
        extraStock: Map<String, Int> = emptyMap(),
        currentWeekKey: String = "",
        server: String = "EU",
        lang: String = "ru",
    ): String {
        val mergedStock = linkedMapOf<String, Long>()
        extraStock.forEach { (k, v) -> if (v > 0) mergedStock[k] = v.toLong() }
        accountStock.forEach { (k, v) -> mergedStock[k] = v.coerceIn(0L, MAX_SAFE_LONG_STOCK) }

        val effectiveWeekKey = currentWeekKey.ifBlank { TodayDungeonResolver.currentServerWeekKey(server) }
        val waterfall = if (dataset != null) {
            WaterfallPlannerEngine.compute(
                tasks = tasksWithSubtasks,
                accountStock = mergedStock,
                weeklyBossStatuses = weeklyBossStatuses,
                dataset = dataset,
                server = server,
                lang = lang,
            )
        } else null

        val activeWeeklyCollected = weeklyBossStatuses.values
            .filter { it.isCollectedThisWeek(effectiveWeekKey) }
            .map { it.bossId }
            .distinct()
            .sorted()

        val exportInventory = mergedStock
            .filterValues { it > 0L }
            .toSortedMap()

        val dto = PlanDocumentDto(
            format = "fyp-plan-v1",
            exportedAt = Instant.now().toString(),
            materialInventory = exportInventory.takeIf { it.isNotEmpty() },
            weeklyBossCollected = activeWeeklyCollected.takeIf { it.isNotEmpty() },
            tasks = tasksWithSubtasks.sortedWith(WaterfallPlannerEngine.WATERFALL_COMPARATOR).map { tws ->
                val task = tws.task
                val meta = task.parsedMeta()
                val artIds = task.artifactSetIds()
                val dynamicResin = waterfall?.byTaskId?.get(task.id)?.resinSummary?.totalRemainingResin
                    ?: task.estimatedResin

                val normalizedSlots = meta.normalizedArtifactSlots()
                val hasMeaningfulSlots = normalizedSlots.any { sl ->
                    sl.state > 0 ||
                        (ArtifactStatCatalog.fixedMainStatForSlot(sl.slot) == null && sl.mainStat.isNotBlank()) ||
                        sl.desiredStat.isNotBlank()
                }
                val cleanSubStats = meta.artifactSubStats
                    .mapNotNull { ArtifactStatCatalog.normalizeStatCode(it).ifBlank { null } }
                    .distinct()

                PlanTaskDto(
                    id = task.id.takeIf { it.isNotBlank() },
                    title = task.title,
                    notes = task.notes.takeIf { it.isNotBlank() },
                    priority = task.priority.uppercase().takeIf { it in VALID_PRIORITIES } ?: "P2",
                    category = normalizeCategoryForExport(task.category),
                    sortOrder = task.sortOrder.coerceAtLeast(0),
                    completed = task.completed.takeIf { it },
                    characterId = task.characterId?.takeIf { it.isNotBlank() },
                    weaponId = task.weaponId?.takeIf { it.isNotBlank() },
                    weaponBuild = if (task.characterId != null && task.weaponId != null) meta.weaponBuild else null,
                    artifactSetId = artIds.firstOrNull(),
                    artifactSetIds = artIds.takeIf { it.isNotEmpty() },
                    artifactSlots = if (hasMeaningfulSlots) normalizedSlots else null,
                    artifactSubStats = cleanSubStats.takeIf { it.isNotEmpty() },
                    artifactNote = meta.artifactNote.takeIf { it.isNotBlank() },
                    currentLevel = meta.currentLevel?.coerceIn(1, 90),
                    targetLevel = meta.targetLevel?.coerceIn(1, 90),
                    currentAscended = meta.currentAscended.takeIf { it },
                    targetAscended = meta.targetAscended.takeIf { it },
                    highCapTarget = meta.highCapTarget.takeIf { it == 95 || it == 100 },
                    currentTalents = meta.currentTalents?.takeIf { it.size == 3 },
                    targetTalents = meta.targetTalents?.takeIf { it.size == 3 },
                    estimatedResin = dynamicResin.takeIf { it > 0 },
                    subtasks = tws.sortedSubtasks.takeIf { it.isNotEmpty() }?.map { s ->
                        val days = s.dungeonDays()
                        PlanSubtaskDto(
                            title = s.title,
                            current = s.current.coerceAtLeast(0).toLong(),
                            target = s.target.coerceAtLeast(1).toLong(),
                            done = s.done,
                            materialId = s.materialId?.takeIf { it.isNotBlank() },
                            dungeonDays = days.takeIf { it.isNotEmpty() },
                            sourceGroup = s.sourceGroup.takeIf { it.isNotBlank() },
                        )
                    },
                )
            },
        )
        return exportJson.encodeToString(dto)
    }

    fun importFromJson(
        rawInput: String,
        startingSortOrder: Int = 0,
        dataset: LoadedDataset? = null,
        lang: String = "ru",
        travelerTwin: String = "aether",
    ): Result<List<Pair<PlannerTaskEntity, List<PlannerSubtaskEntity>>>> =
        importDetailedFromJson(rawInput, startingSortOrder, dataset, lang, travelerTwin).map { it.tasks }

    fun importDetailedFromJson(
        rawInput: String,
        startingSortOrder: Int = 0,
        dataset: LoadedDataset? = null,
        lang: String = "ru",
        travelerTwin: String = "aether",
    ): Result<PlanImportOutcome> = runCatching {
        val cleaned = stripMarkdownFence(rawInput)
        val rootElem = importJson.parseToJsonElement(cleaned)
        val rootObj = rootElem as? JsonObject
            ?: error("JSON должен быть объектом формата fyp-plan-v1")
        val format = rootObj["format"]?.jsonPrimitive?.content.orEmpty()
        require(format == "fyp-plan-v1") { "Неверный формат плана (ожидается fyp-plan-v1)" }

        val rawTasks = rootObj["tasks"] as? JsonArray
            ?: error("Отсутствует массив tasks")
        require(rawTasks.isNotEmpty()) { "В плане нет ни одной задачи" }

        val allChars = if (dataset != null) (dataset.charactersRu + dataset.charactersEn) else emptyList()
        val allWeapons = if (dataset != null) (dataset.weaponsRu + dataset.weaponsEn) else emptyList()
        val allArtifacts = dataset?.artifactSets.orEmpty()
        val materialsMap = dataset?.materials.orEmpty()

        val importedPairs = mutableListOf<Pair<PlannerTaskEntity, List<PlannerSubtaskEntity>>>()
        val warehouseUpdates = linkedMapOf<String, Long>()
        val extraStocks = linkedMapOf<String, Int>()
        val skippedErrors = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        // Document-level Long-safe account warehouse (`materialInventory`)
        (rootObj["materialInventory"] as? JsonObject)?.forEach { (rawKey, elem) ->
            val prim = elem as? JsonPrimitive ?: return@forEach
            val parsedQty = prim.longOrNull
                ?: prim.doubleOrNull?.toLong()
                ?: ResourceCalculatorEngine.parseShorthandLong(prim.content)
                ?: return@forEach
            val safeQty = parsedQty.coerceIn(0L, MAX_SAFE_LONG_STOCK)
            val resolvedId = resolveMaterial(rawKey, rawKey, materialsMap)?.id
                ?: rawKey.trim().takeIf { it.isNotBlank() && materialsMap.isEmpty() }
            if (resolvedId != null) {
                warehouseUpdates[resolvedId] = maxOf(warehouseUpdates[resolvedId] ?: 0L, safeQty)
            }
        }

        // Document-level global weekly boss lock keys (`weeklyBossCollected`)
        val weeklyCollectedKeys = (rootObj["weeklyBossCollected"] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.content?.trim()?.ifBlank { null } }
            ?.distinct()
            .orEmpty()

        rawTasks.forEachIndexed { idx, taskElem ->
            val singleResult = runCatching {
                val t = importJson.decodeFromJsonElement(PlanTaskDto.serializer(), taskElem)
                convertSingleTask(
                    t = t,
                    sortOrder = startingSortOrder + importedPairs.size,
                    dataset = dataset,
                    allChars = allChars,
                    allWeapons = allWeapons,
                    allArtifacts = allArtifacts,
                    materialsMap = materialsMap,
                    lang = lang,
                    travelerTwin = travelerTwin,
                    warehouseUpdatesOut = warehouseUpdates,
                    extraStocksOut = extraStocks,
                    warningsOut = warnings,
                )
            }
            singleResult
                .onSuccess { importedPairs.add(it) }
                .onFailure { err ->
                    skippedErrors.add("Задача #${idx + 1}: ${err.message ?: "ошибка разбора"}")
                }
        }

        require(importedPairs.isNotEmpty()) {
            skippedErrors.firstOrNull() ?: "Не удалось импортировать ни одной задачи"
        }

        PlanImportOutcome(
            tasks = importedPairs,
            accountWarehouseUpdates = warehouseUpdates,
            extraMaterialStocks = extraStocks,
            weeklyBossCollectedKeys = weeklyCollectedKeys,
            skippedTaskErrors = skippedErrors,
            warnings = warnings,
        )
    }

    private fun convertSingleTask(
        t: PlanTaskDto,
        sortOrder: Int,
        dataset: LoadedDataset?,
        allChars: List<CharacterRecord>,
        allWeapons: List<WeaponRecord>,
        allArtifacts: List<ArtifactSetRecord>,
        materialsMap: Map<String, MaterialRecord>,
        lang: String,
        travelerTwin: String,
        warehouseUpdatesOut: MutableMap<String, Long>,
        extraStocksOut: MutableMap<String, Int>,
        warningsOut: MutableList<String>,
    ): Pair<PlannerTaskEntity, List<PlannerSubtaskEntity>> {
        val cleanTitle = t.title.trim()
        require(cleanTitle.isNotBlank()) { "пустой заголовок" }

        val priority = t.priority.uppercase().takeIf { it in VALID_PRIORITIES } ?: "P2"
        val rawCat = t.category.lowercase().takeIf { it in VALID_CATEGORIES } ?: "personal"
        val category = normalizeCategory(rawCat)
        val taskId = t.id?.trim()?.ifBlank { null } ?: UUID.randomUUID().toString()

        // Resilient matching against dataset (by ID, explicit name, or title mention — with Traveler element+twin support!)
        val matchedChar = resolveCharacter(
            id = t.characterId,
            name = t.characterName,
            titleHint = if (category == "characters" || category == "artifacts") cleanTitle else null,
            catalog = allChars,
            travelerTwin = travelerTwin,
        )
        val matchedWeapon = resolveWeapon(
            id = t.weaponId,
            name = t.weaponName,
            titleHint = if (category == "weapons") cleanTitle else null,
            catalog = allWeapons,
        )
        val requestedArtQueries = buildList {
            t.artifactSetId?.takeIf { it.isNotBlank() }?.let { add(it) }
            t.artifactSetIds.orEmpty().filter { it.isNotBlank() }.forEach { add(it) }
            t.artifactSetName?.takeIf { it.isNotBlank() }?.let { add(it) }
            t.artifactSetNames.orEmpty().filter { it.isNotBlank() }.forEach { add(it) }
        }
        val matchedArtifactIds = linkedSetOf<String>()
        for (q in requestedArtQueries) {
            resolveArtifactSet(q, allArtifacts)?.let { matchedArtifactIds.add(it.id) }
        }
        if (matchedArtifactIds.isEmpty() && category == "artifacts") {
            resolveArtifactSetFromTitle(cleanTitle, allArtifacts)?.let { matchedArtifactIds.add(it.id) }
        }

        if (category == "characters" && matchedChar == null && !t.characterName.isNullOrBlank()) {
            warningsOut.add("Персонаж «${t.characterName}» не найден в базе")
        }

        val resolvedCharId = matchedChar?.id ?: t.characterId?.trim()?.ifBlank { null }
        val resolvedWeaponId = matchedWeapon?.id ?: t.weaponId?.trim()?.ifBlank { null }
        val artIdList = matchedArtifactIds.toList().ifEmpty {
            (listOfNotNull(t.artifactSetId?.trim()?.ifBlank { null }) + t.artifactSetIds.orEmpty().map { it.trim() }.filter { it.isNotBlank() }).distinct()
        }

        // Resolve optional materialStocks overlay (ID or RU/EN material name -> Long-safe owned count)
        val resolvedStocks = linkedMapOf<String, Long>()
        t.materialStocks.orEmpty().forEach { (k, v) ->
            val cleanQty = v.coerceIn(0L, MAX_SAFE_LONG_STOCK)
            val matId = resolveMaterial(k, k, materialsMap)?.id
                ?: k.trim().takeIf { it.isNotBlank() && materialsMap.isEmpty() }
            if (matId != null) {
                resolvedStocks[matId] = cleanQty
                warehouseUpdatesOut[matId] = maxOf(warehouseUpdatesOut[matId] ?: 0L, cleanQty)
            }
        }

        // Parse partial level / talent specs safely (never crash on missing currentLevel or missing targetLevel!)
        val hasLevelSpec = t.currentLevel != null ||
            t.targetLevel != null ||
            t.currentAscended == true ||
            t.targetAscended == true ||
            (t.highCapTarget != null && t.highCapTarget > 90)
        val hasTalentSpec = (t.currentTalents != null && t.currentTalents.size == 3) ||
            (t.targetTalents != null && t.targetTalents.size == 3)

        val safeCurLevel = when {
            t.currentLevel != null -> t.currentLevel.coerceIn(1, 90)
            hasLevelSpec -> 1
            else -> null
        }
        val safeTgtLevel = when {
            t.targetLevel != null -> t.targetLevel.coerceIn(safeCurLevel ?: 1, 90)
            t.currentLevel != null && t.targetAscended == true -> t.currentLevel.coerceIn(1, 90)
            hasLevelSpec -> maxOf(safeCurLevel ?: 1, 90)
            else -> null
        }
        val safeCurAsc = t.currentAscended == true
        val safeTgtAsc = t.targetAscended == true
        val safeHighCap = when (t.highCapTarget) {
            95, 100 -> t.highCapTarget
            else -> 90
        }
        val safeCurTalents = t.currentTalents?.takeIf { it.size == 3 }?.map { it.coerceIn(1, 10) }
        val safeTgtTalents = t.targetTalents?.takeIf { it.size == 3 }?.map { it.coerceIn(1, 10) }

        val safeWeaponBuild: WeaponBuildMeta? = when {
            category == "characters" && resolvedWeaponId != null -> {
                val wb = t.weaponBuild
                if (wb != null) {
                    val wc = wb.currentLevel.coerceIn(1, 90)
                    val wt = wb.targetLevel.coerceIn(wc, 90)
                    wb.copy(currentLevel = wc, targetLevel = wt)
                } else {
                    WeaponBuildMeta(needsUpgrade = false, currentLevel = 90, targetLevel = 90)
                }
            }
            else -> null
        }

        val normalizedArtSlots = when {
            !t.artifactSlots.isNullOrEmpty() -> GoalMeta(artifactSlots = t.artifactSlots).normalizedArtifactSlots()
            category == "artifacts" || artIdList.isNotEmpty() -> GoalMeta.defaultArtifactSlots()
            else -> emptyList()
        }
        val normalizedArtSubStats = t.artifactSubStats.orEmpty()
            .mapNotNull { ArtifactStatCatalog.normalizeStatCode(it).ifBlank { null } }
            .distinct()

        val goalMeta = GoalMeta(
            currentLevel = safeCurLevel,
            currentAscended = safeCurAsc,
            targetLevel = safeTgtLevel,
            targetAscended = safeTgtAsc,
            highCapTarget = safeHighCap,
            currentTalents = safeCurTalents,
            targetTalents = safeTgtTalents,
            weaponBuild = safeWeaponBuild,
            artifactSlots = normalizedArtSlots,
            artifactSubStats = normalizedArtSubStats,
            artifactNote = t.artifactNote?.trim().orEmpty(),
        )

        val rawSubtasks = t.subtasks.orEmpty()
        var estimatedResin = (t.estimatedResin ?: 0).coerceAtLeast(0)

        // Auto-calculate exact materials from DB when subtasks are omitted on matched character/weapon goals!
        // IMPORTANT: On category=="characters" with unmatched characterName (e.g. "Царица"), NEVER hijack attached weapon!
        val subs: List<PlannerSubtaskEntity> = if (rawSubtasks.isEmpty() && dataset != null) {
            val generated = mutableListOf<PlannerSubtaskEntity>()
            var autoResinSum = 0

            if (category == "characters" && matchedChar != null) {
                val charInLang = dataset.characters(lang, true).firstOrNull { it.id == matchedChar.id } ?: matchedChar
                if (hasLevelSpec || hasTalentSpec) {
                    val calcCurL = if (hasLevelSpec) (safeCurLevel ?: 1) else 90
                    val calcTgtL = if (hasLevelSpec) (safeTgtLevel ?: 90) else 90
                    val calcCurAsc = if (hasLevelSpec) safeCurAsc else false
                    val calcTgtAsc = if (hasLevelSpec) safeTgtAsc else false
                    val calcCurT = if (hasTalentSpec) {
                        val c = safeCurTalents ?: listOf(1, 1, 1)
                        Triple(c[0], c[1], c[2])
                    } else {
                        Triple(1, 1, 1)
                    }
                    val calcTgtT = if (hasTalentSpec) {
                        val tg = safeTgtTalents ?: safeCurTalents ?: listOf(1, 9, 9)
                        Triple(maxOf(calcCurT.first, tg[0]), maxOf(calcCurT.second, tg[1]), maxOf(calcCurT.third, tg[2]))
                    } else {
                        Triple(1, 1, 1)
                    }
                    val charCalc = ResourceCalculatorEngine.calculateCharacter(
                        character = charInLang,
                        currentLevel = calcCurL,
                        targetLevel = calcTgtL,
                        highCapTarget = safeHighCap,
                        currentTalents = calcCurT,
                        targetTalents = calcTgtT,
                        materialsCatalog = materialsMap,
                        lang = lang,
                        currentAscended = calcCurAsc,
                        targetAscended = calcTgtAsc,
                    )
                    autoResinSum += charCalc.estimatedResin
                    generated.addAll(
                        ResourceCalculatorEngine.toPlannerGoal(
                            result = charCalc,
                            category = category,
                            characterId = resolvedCharId,
                            weaponId = resolvedWeaponId,
                            sortOrder = sortOrder,
                            lang = lang,
                            priority = priority,
                            artifactSetIds = artIdList,
                            existingTaskId = taskId,
                            sourceGroup = "character",
                        ).second,
                    )
                }

                // Optional attached weapon upgrade inside character goal!
                if (matchedWeapon != null && safeWeaponBuild?.needsUpgrade == true) {
                    val weapInLang = dataset.weapons(lang, true).firstOrNull { it.id == matchedWeapon.id } ?: matchedWeapon
                    val wCalc = ResourceCalculatorEngine.calculateWeapon(
                        weapon = weapInLang,
                        currentLevel = safeWeaponBuild.currentLevel,
                        targetLevel = safeWeaponBuild.targetLevel,
                        materialsCatalog = materialsMap,
                        lang = lang,
                        currentAscended = safeWeaponBuild.currentAscended,
                        targetAscended = safeWeaponBuild.targetAscended,
                    )
                    autoResinSum += wCalc.estimatedResin
                    val wSubs = ResourceCalculatorEngine.toPlannerGoal(
                        result = wCalc,
                        category = "weapons",
                        characterId = null,
                        weaponId = matchedWeapon.id,
                        sortOrder = sortOrder,
                        lang = lang,
                        existingTaskId = taskId,
                        sourceGroup = "weapon",
                    ).second
                    generated.addAll(wSubs)
                }
            } else if (category == "weapons" && matchedWeapon != null && hasLevelSpec) {
                val weapInLang = dataset.weapons(lang, true).firstOrNull { it.id == matchedWeapon.id } ?: matchedWeapon
                val wCalc = ResourceCalculatorEngine.calculateWeapon(
                    weapon = weapInLang,
                    currentLevel = safeCurLevel ?: 1,
                    targetLevel = safeTgtLevel ?: 90,
                    materialsCatalog = materialsMap,
                    lang = lang,
                    currentAscended = safeCurAsc,
                    targetAscended = safeTgtAsc,
                )
                autoResinSum += wCalc.estimatedResin
                generated.addAll(
                    ResourceCalculatorEngine.toPlannerGoal(
                        result = wCalc,
                        category = "weapons",
                        characterId = null,
                        weaponId = matchedWeapon.id,
                        sortOrder = sortOrder,
                        lang = lang,
                        priority = priority,
                        existingTaskId = taskId,
                        sourceGroup = "weapon",
                    ).second,
                )
            }

            if (estimatedResin == 0 && autoResinSum > 0) estimatedResin = autoResinSum

            // Apply materialStocks overlay to auto-calculated subtasks & record extra lower-tier stocks for 3:1 alchemy
            val matchedInSubs = mutableSetOf<String>()
            val stocked = generated.mapIndexed { sIdx, sub ->
                val mid = sub.materialId
                val stock = mid?.let { resolvedStocks[it] }
                if (mid != null && stock != null) {
                    matchedInSubs.add(mid)
                    val stockInt = stock.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                    sub.copy(
                        current = stockInt,
                        done = stock >= sub.target.toLong(),
                        sortOrder = sIdx,
                    )
                } else {
                    sub.copy(sortOrder = sIdx)
                }
            }
            resolvedStocks.forEach { (mid, qty) ->
                if (mid !in matchedInSubs) extraStocksOut[mid] = qty.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            }
            stocked
        } else {
            // Explicit subtasks provided: ALWAYS preserve EVERY subtask (even unmatched ones with materialId == null!)
            val matchedInSubs = mutableSetOf<String>()
            val parsedSubs = rawSubtasks.mapIndexed { sIdx, s ->
                val rawSubTitle = s.title.trim().ifBlank { "Шаг ${sIdx + 1}" }
                val matchedMat = resolveMaterial(s.materialId, rawSubTitle, materialsMap)
                val resolvedMatId = matchedMat?.id ?: s.materialId?.trim()?.ifBlank { null }
                val resolvedDays = when {
                    matchedMat != null && matchedMat.days.isNotEmpty() -> matchedMat.days
                    resolvedMatId != null && dataset?.dungeons?.materialDays?.get(resolvedMatId)?.isNotEmpty() == true ->
                        dataset.dungeons.materialDays[resolvedMatId].orEmpty()
                    else -> s.dungeonDays.orEmpty().filter { it in 1..7 }.distinct().sorted()
                }
                val tgtLong = (s.target ?: 1L).coerceIn(1L, Int.MAX_VALUE.toLong())
                val tgt = tgtLong.toInt()
                val stockOverride = resolvedMatId?.let { resolvedStocks[it] }
                if (resolvedMatId != null && stockOverride != null) matchedInSubs.add(resolvedMatId)
                val rawCurLong = (s.current ?: 0L).coerceIn(0L, MAX_SAFE_LONG_STOCK)
                val effectiveCurLong = if (rawCurLong == 0L && stockOverride != null) stockOverride else rawCurLong
                if (resolvedMatId != null && effectiveCurLong > 0L) {
                    warehouseUpdatesOut[resolvedMatId] = maxOf(warehouseUpdatesOut[resolvedMatId] ?: 0L, effectiveCurLong)
                }
                val curInt = effectiveCurLong.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                val isDone = (s.done == true) || effectiveCurLong >= tgtLong
                PlannerSubtaskEntity(
                    id = UUID.randomUUID().toString(),
                    taskId = taskId,
                    title = matchedMat?.localizedName(lang) ?: rawSubTitle,
                    current = if (s.done == true && curInt < tgt) tgt else curInt,
                    target = tgt,
                    done = isDone,
                    materialId = resolvedMatId,
                    dungeonDaysCsv = resolvedDays.joinToString(","),
                    sortOrder = sIdx,
                    sourceGroup = s.sourceGroup?.trim().orEmpty(),
                )
            }
            resolvedStocks.forEach { (mid, qty) ->
                if (mid !in matchedInSubs) extraStocksOut[mid] = qty.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            }
            parsedSubs
        }

        val entity = PlannerTaskEntity(
            id = taskId,
            title = cleanTitle,
            notes = t.notes?.trim().orEmpty(),
            priority = priority,
            category = category,
            sortOrder = sortOrder,
            completed = t.completed == true,
            characterId = resolvedCharId,
            weaponId = resolvedWeaponId,
            artifactSetId = artIdList.firstOrNull(),
            artifactSetIdsCsv = artIdList.joinToString(","),
            goalMetaJson = goalMeta.toJson(),
            estimatedResin = estimatedResin,
        )
        return entity to subs
    }

    fun normalizeCategory(raw: String): String = when (raw.lowercase()) {
        "characters", "weapons", "artifacts", "content" -> raw.lowercase()
        else -> "personal"
    }

    private fun normalizeCategoryForExport(raw: String): String = when (raw.lowercase()) {
        "characters", "weapons", "artifacts", "content", "personal" -> raw.lowercase()
        else -> "personal"
    }

    internal fun norm(s: String): String =
        s.lowercase()
            .replace('ё', 'е')
            .replace(Regex("[«»\"'()\\[\\]:;,.!?.—–\\-]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    internal fun similarity(a: String, b: String): Double {
        if (a == b) return 1.0
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val maxLen = max(a.length, b.length)
        val dist = levenshtein(a, b)
        return 1.0 - (dist.toDouble() / maxLen.toDouble())
    }

    private fun levenshtein(a: String, b: String): Int {
        val m = a.length
        val n = b.length
        var prev = IntArray(n + 1) { it }
        var cur = IntArray(n + 1)
        for (i in 1..m) {
            cur[0] = i
            for (j in 1..n) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = min(min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
            }
            val tmp = prev
            prev = cur
            cur = tmp
        }
        return prev[n]
    }

    private fun extractTravelerElement(text: String): String? {
        val nt = " ${norm(text)} "
        return when {
            nt.contains(" крио ") || nt.contains(" cryo ") -> "cryo"
            nt.contains(" пиро ") || nt.contains(" pyro ") -> "pyro"
            nt.contains(" гидро ") || nt.contains(" hydro ") -> "hydro"
            nt.contains(" дендро ") || nt.contains(" dendro ") -> "dendro"
            nt.contains(" электро ") || nt.contains(" electro ") -> "electro"
            nt.contains(" гео ") || nt.contains(" geo ") -> "geo"
            nt.contains(" анемо ") || nt.contains(" anemo ") -> "anemo"
            else -> null
        }
    }

    private fun isTravelerQuery(text: String): Boolean {
        val nt = " ${norm(text)} "
        return nt.contains(" путешественник") ||
            nt.contains(" traveler") ||
            nt.contains(" гг ") ||
            nt.contains(" люмин") ||
            nt.contains(" lumine") ||
            nt.contains(" итер") ||
            nt.contains(" aether")
    }

    private fun resolveCharacter(
        id: String?,
        name: String?,
        titleHint: String?,
        catalog: List<CharacterRecord>,
        travelerTwin: String = "aether",
    ): CharacterRecord? {
        if (catalog.isEmpty()) return null
        if (!id.isNullOrBlank()) {
            catalog.firstOrNull { it.id == id.trim() }?.let { return it }
            val nId = norm(id)
            catalog.firstOrNull { norm(it.goodKey) == nId || norm(it.name) == nId }?.let { return it }
        }

        // Dedicated Traveler matcher (handles "Путешественник (Крио)", "Крио ГГ", "Traveler (Cryo)", twin preference!)
        val combinedHints = listOfNotNull(name, id, titleHint)
        for (hint in combinedHints) {
            if (isTravelerQuery(hint)) {
                val el = extractTravelerElement(hint) ?: extractTravelerElement(titleHint.orEmpty())
                val nh = " ${norm(hint)} "
                val wantsLumine = nh.contains(" люмин") || nh.contains(" lumine") || nh.contains(" путешественниц") ||
                    (!nh.contains(" итер") && !nh.contains(" aether") && travelerTwin == "lumine")
                val preferredPrefix = if (wantsLumine) "10000007" else "10000005"
                if (el != null) {
                    catalog.firstOrNull { it.id == "$preferredPrefix-$el" }?.let { return it }
                    catalog.firstOrNull { it.isTraveler && it.element.equals(el, ignoreCase = true) }?.let { return it }
                }
            }
        }

        val queries = listOfNotNull(name?.takeIf { it.isNotBlank() }, id?.takeIf { it.isNotBlank() && !it.all { ch -> ch.isDigit() } })
        for (q in queries) {
            val nq = norm(q)
            if (nq.length < 2) continue
            catalog.firstOrNull { !it.isTraveler && (norm(it.name) == nq || norm(it.goodKey) == nq) }?.let { return it }
            val best = catalog.filter { !it.isTraveler }
                .maxByOrNull { max(similarity(nq, norm(it.name)), similarity(nq, norm(it.goodKey))) }
            if (best != null && max(similarity(nq, norm(best.name)), similarity(nq, norm(best.goodKey))) >= 0.74) {
                return best
            }
        }
        if (!titleHint.isNullOrBlank()) {
            val nt = " ${norm(titleHint)} "
            val byNameLen = catalog.filter { !it.isTraveler }.sortedByDescending { norm(it.name).length }
            for (c in byNameLen) {
                val cn = norm(c.name)
                if (cn.length >= 4 && nt.contains(" $cn ")) return c
            }
            for (c in byNameLen) {
                val cn = norm(c.name)
                if (cn.length >= 5) {
                    val stem = cn.dropLast(1)
                    if (nt.contains(" $stem")) return c
                }
            }
        }
        return null
    }

    private fun resolveWeapon(
        id: String?,
        name: String?,
        titleHint: String?,
        catalog: List<WeaponRecord>,
    ): WeaponRecord? {
        if (catalog.isEmpty()) return null
        if (!id.isNullOrBlank()) {
            catalog.firstOrNull { it.id == id.trim() }?.let { return it }
            val nId = norm(id)
            catalog.firstOrNull { norm(it.goodKey) == nId || norm(it.name) == nId }?.let { return it }
        }
        val queries = listOfNotNull(name?.takeIf { it.isNotBlank() }, id?.takeIf { it.isNotBlank() && !it.all { ch -> ch.isDigit() } })
        for (q in queries) {
            val nq = norm(q)
            if (nq.length < 3) continue
            catalog.firstOrNull { norm(it.name) == nq || norm(it.goodKey) == nq }?.let { return it }
            val best = catalog.maxByOrNull { max(similarity(nq, norm(it.name)), similarity(nq, norm(it.goodKey))) }
            if (best != null && max(similarity(nq, norm(best.name)), similarity(nq, norm(best.goodKey))) >= 0.75) {
                return best
            }
        }
        if (!titleHint.isNullOrBlank()) {
            val nt = " ${norm(titleHint)} "
            for (w in catalog.sortedByDescending { norm(it.name).length }) {
                val wn = norm(w.name)
                if (wn.length >= 5 && nt.contains(" $wn ")) return w
            }
        }
        return null
    }

    private fun resolveArtifactSet(query: String, catalog: List<ArtifactSetRecord>): ArtifactSetRecord? {
        if (catalog.isEmpty() || query.isBlank()) return null
        catalog.firstOrNull { it.id == query.trim() }?.let { return it }
        val nq = norm(query)
        if (nq.length < 3) return null
        catalog.firstOrNull { norm(it.nameRu) == nq || norm(it.nameEn) == nq || norm(it.goodKey) == nq }?.let { return it }
        val best = catalog.maxByOrNull {
            maxOf(similarity(nq, norm(it.nameRu)), similarity(nq, norm(it.nameEn)), similarity(nq, norm(it.goodKey)))
        }
        if (best != null) {
            val score = maxOf(similarity(nq, norm(best.nameRu)), similarity(nq, norm(best.nameEn)), similarity(nq, norm(best.goodKey)))
            if (score >= 0.72) return best
        }
        return null
    }

    private fun resolveArtifactSetFromTitle(title: String, catalog: List<ArtifactSetRecord>): ArtifactSetRecord? {
        if (catalog.isEmpty()) return null
        val nt = " ${norm(title)} "
        for (a in catalog.sortedByDescending { max(norm(it.nameRu).length, norm(it.nameEn).length) }) {
            val nr = norm(a.nameRu)
            val ne = norm(a.nameEn)
            if (nr.length >= 5 && nt.contains(nr)) return a
            if (ne.length >= 5 && nt.contains(ne)) return a
        }
        return null
    }

    private fun resolveMaterial(
        materialId: String?,
        title: String,
        catalog: Map<String, MaterialRecord>,
    ): MaterialRecord? {
        if (catalog.isEmpty()) return null
        if (!materialId.isNullOrBlank()) {
            catalog[materialId.trim()]?.let { return it }
        }
        val nq = norm(title.replace(Regex("\\([^)]*\\)"), " "))
        if (nq.length < 3) return null
        val values = catalog.values
        values.firstOrNull { norm(it.nameRu) == nq || norm(it.nameEn) == nq || norm(it.goodKey) == nq }?.let { return it }
        val sorted = values.sortedByDescending { max(norm(it.nameRu).length, norm(it.nameEn).length) }
        for (m in sorted) {
            val mr = norm(m.nameRu)
            val me = norm(m.nameEn)
            if (mr.length >= 6 && (nq.contains(mr) || mr.contains(nq))) return m
            if (me.length >= 6 && (nq.contains(me) || me.contains(nq))) return m
        }
        var best: MaterialRecord? = null
        var bestScore = 0.0
        for (m in values) {
            val s = maxOf(similarity(nq, norm(m.nameRu)), similarity(nq, norm(m.nameEn)))
            if (s > bestScore) {
                bestScore = s
                best = m
            }
        }
        return if (bestScore >= 0.78) best else null
    }

    private fun stripMarkdownFence(raw: String): String {
        val trimmed = raw.trim()
        val fenceRegex = Regex("```(?:json)?\\s*([\\s\\S]*?)```", RegexOption.IGNORE_CASE)
        val match = fenceRegex.find(trimmed)
        return (match?.groupValues?.getOrNull(1) ?: trimmed).trim()
    }
}
