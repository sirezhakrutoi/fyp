package com.sirezhakrutoi.fyp.domain

import com.sirezhakrutoi.fyp.data.local.PlannerSubtaskEntity
import com.sirezhakrutoi.fyp.data.local.PlannerTaskEntity
import com.sirezhakrutoi.fyp.data.local.PlannerTaskWithSubtasks
import com.sirezhakrutoi.fyp.data.model.ArtifactSetRecord
import com.sirezhakrutoi.fyp.data.model.CharacterRecord
import com.sirezhakrutoi.fyp.data.model.LoadedDataset
import com.sirezhakrutoi.fyp.data.model.MaterialRecord
import com.sirezhakrutoi.fyp.data.model.WeaponRecord
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.util.UUID
import kotlin.math.max
import kotlin.math.min

@Serializable
data class PlanDocumentDto(
    val format: String = "fyp-plan-v1",
    val exportedAt: String? = null,
    val tasks: List<PlanTaskDto> = emptyList(),
)

@Serializable
data class PlanTaskDto(
    val id: String? = null,
    val title: String,
    val notes: String = "",
    val priority: String = "P2",
    val category: String = "characters",
    val sortOrder: Int = 0,
    val completed: Boolean = false,
    val characterId: String? = null,
    val characterName: String? = null,
    val weaponId: String? = null,
    val weaponName: String? = null,
    val artifactSetId: String? = null,
    val artifactSetIds: List<String> = emptyList(),
    val artifactSetName: String? = null,
    val artifactSetNames: List<String> = emptyList(),
    val currentLevel: Int? = null,
    val targetLevel: Int? = null,
    val currentAscended: Boolean = false,
    val targetAscended: Boolean = false,
    val currentTalents: List<Int>? = null,
    val targetTalents: List<Int>? = null,
    val estimatedResin: Int = 0,
    val subtasks: List<PlanSubtaskDto> = emptyList(),
)

@Serializable
data class PlanSubtaskDto(
    val title: String,
    val current: Int = 0,
    val target: Int = 1,
    val done: Boolean = false,
    val materialId: String? = null,
    val dungeonDays: List<Int> = emptyList(),
)

/**
 * Import & Export codec for `fyp-plan-v1` JSON (matches `skills/fyp-planner/schema.json`).
 *  - Tolerates JSON wrapped inside Markdown ```json ... ``` fences pasted directly from an AI chat.
 *  - Resilient database fuzzy matching for characters, weapons, artifact sets, and materials
 *    even when AI omits Yatta IDs or slightly misspells a RU/EN name.
 *  - Auto-populates domain days from database and can auto-calculate exact materials when levels/talents are supplied.
 */
object PlanJsonCodec {

    private val VALID_PRIORITIES = setOf("P1", "P2", "P3", "P4")
    private val VALID_CATEGORIES = setOf("characters", "weapons", "artifacts", "content", "personal")

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        prettyPrint = true
        encodeDefaults = true
    }

    fun exportToJson(tasksWithSubtasks: List<PlannerTaskWithSubtasks>): String {
        val dto = PlanDocumentDto(
            format = "fyp-plan-v1",
            exportedAt = Instant.now().toString(),
            tasks = tasksWithSubtasks.sortedBy { it.task.sortOrder }.map { tws ->
                val artIds = tws.task.artifactSetIds()
                PlanTaskDto(
                    id = tws.task.id,
                    title = tws.task.title,
                    notes = tws.task.notes,
                    priority = tws.task.priority,
                    category = normalizeCategory(tws.task.category),
                    sortOrder = tws.task.sortOrder,
                    completed = tws.task.completed,
                    characterId = tws.task.characterId,
                    weaponId = tws.task.weaponId,
                    artifactSetId = artIds.firstOrNull(),
                    artifactSetIds = artIds,
                    estimatedResin = tws.task.estimatedResin,
                    subtasks = tws.sortedSubtasks.map { s ->
                        PlanSubtaskDto(
                            title = s.title,
                            current = s.current,
                            target = s.target,
                            done = s.done,
                            materialId = s.materialId,
                            dungeonDays = s.dungeonDays(),
                        )
                    },
                )
            },
        )
        return json.encodeToString(dto)
    }

    fun importFromJson(
        rawInput: String,
        startingSortOrder: Int = 0,
        dataset: LoadedDataset? = null,
        lang: String = "ru",
    ): Result<List<Pair<PlannerTaskEntity, List<PlannerSubtaskEntity>>>> =
        runCatching {
            val cleaned = stripMarkdownFence(rawInput)
            val doc = json.decodeFromString<PlanDocumentDto>(cleaned)
            require(doc.format == "fyp-plan-v1") { "Неверный формат плана (ожидается fyp-plan-v1)" }
            require(doc.tasks.isNotEmpty()) { "В плане нет ни одной задачи" }

            val allChars = if (dataset != null) (dataset.charactersRu + dataset.charactersEn) else emptyList()
            val allWeapons = if (dataset != null) (dataset.weaponsRu + dataset.weaponsEn) else emptyList()
            val allArtifacts = dataset?.artifactSets.orEmpty()
            val materialsMap = dataset?.materials.orEmpty()

            doc.tasks.mapIndexed { idx, t ->
                require(t.title.isNotBlank()) { "Задача #${idx + 1} имеет пустой заголовок" }
                val priority = t.priority.uppercase().takeIf { it in VALID_PRIORITIES } ?: "P2"
                val rawCat = t.category.lowercase().takeIf { it in VALID_CATEGORIES } ?: "personal"
                val category = normalizeCategory(rawCat)
                val taskId = t.id?.ifBlank { null } ?: UUID.randomUUID().toString()

                // Resilient matching against dataset (by ID, explicit name, or title mention!)
                val matchedChar = resolveCharacter(
                    id = t.characterId,
                    name = t.characterName,
                    titleHint = if (category == "characters" || category == "artifacts") t.title else null,
                    catalog = allChars,
                )
                val matchedWeapon = resolveWeapon(
                    id = t.weaponId,
                    name = t.weaponName,
                    titleHint = if (category == "weapons") t.title else null,
                    catalog = allWeapons,
                )
                val requestedArtQueries = buildList {
                    t.artifactSetId?.takeIf { it.isNotBlank() }?.let { add(it) }
                    t.artifactSetIds.filter { it.isNotBlank() }.forEach { add(it) }
                    t.artifactSetName?.takeIf { it.isNotBlank() }?.let { add(it) }
                    t.artifactSetNames.filter { it.isNotBlank() }.forEach { add(it) }
                }
                val matchedArtifactIds = linkedSetOf<String>()
                for (q in requestedArtQueries) {
                    resolveArtifactSet(q, allArtifacts)?.let { matchedArtifactIds.add(it.id) }
                }
                if (matchedArtifactIds.isEmpty() && category == "artifacts") {
                    resolveArtifactSetFromTitle(t.title, allArtifacts)?.let { matchedArtifactIds.add(it.id) }
                }

                val resolvedCharId = matchedChar?.id ?: t.characterId?.ifBlank { null }
                val resolvedWeaponId = matchedWeapon?.id ?: t.weaponId?.ifBlank { null }
                val artIdList = matchedArtifactIds.toList().ifEmpty {
                    (listOfNotNull(t.artifactSetId?.ifBlank { null }) + t.artifactSetIds.filter { it.isNotBlank() }).distinct()
                }

                var estimatedResin = t.estimatedResin.coerceAtLeast(0)

                // Build subtasks: if explicit subtasks provided, resolve materials & dungeon days from DB;
                // if subtasks are empty AND levels/talents are provided for a matched character/weapon, auto-calculate from DB!
                val subs: List<PlannerSubtaskEntity> = if (t.subtasks.isEmpty() && dataset != null && (t.targetLevel != null || t.targetTalents != null)) {
                    val autoCalc = when {
                        matchedChar != null -> {
                            val charInLang = dataset.characters(lang, true).firstOrNull { it.id == matchedChar.id } ?: matchedChar
                            val curT = t.currentTalents?.takeIf { it.size == 3 }?.let { Triple(it[0], it[1], it[2]) } ?: Triple(1, 1, 1)
                            val tgtT = t.targetTalents?.takeIf { it.size == 3 }?.let { Triple(it[0], it[1], it[2]) } ?: Triple(1, 9, 9)
                            ResourceCalculatorEngine.calculateCharacter(
                                character = charInLang,
                                currentLevel = t.currentLevel ?: 1,
                                targetLevel = t.targetLevel ?: 90,
                                currentTalents = curT,
                                targetTalents = tgtT,
                                materialsCatalog = materialsMap,
                                lang = lang,
                                currentAscended = t.currentAscended,
                                targetAscended = t.targetAscended,
                            )
                        }
                        matchedWeapon != null -> {
                            val weapInLang = dataset.weapons(lang, true).firstOrNull { it.id == matchedWeapon.id } ?: matchedWeapon
                            ResourceCalculatorEngine.calculateWeapon(
                                weapon = weapInLang,
                                currentLevel = t.currentLevel ?: 1,
                                targetLevel = t.targetLevel ?: 90,
                                materialsCatalog = materialsMap,
                                lang = lang,
                                currentAscended = t.currentAscended,
                                targetAscended = t.targetAscended,
                            )
                        }
                        else -> null
                    }
                    if (autoCalc != null) {
                        if (estimatedResin == 0) estimatedResin = autoCalc.estimatedResin
                        ResourceCalculatorEngine.toPlannerGoal(
                            result = autoCalc,
                            category = category,
                            characterId = resolvedCharId,
                            weaponId = resolvedWeaponId,
                            sortOrder = startingSortOrder + idx,
                            lang = lang,
                            priority = priority,
                            artifactSetIds = artIdList,
                            existingTaskId = taskId,
                        ).second
                    } else {
                        emptyList()
                    }
                } else {
                    t.subtasks.mapIndexed { sIdx, s ->
                        val matchedMat = resolveMaterial(s.materialId, s.title, materialsMap)
                        val resolvedMatId = matchedMat?.id ?: s.materialId?.ifBlank { null }
                        val resolvedDays = when {
                            matchedMat != null && matchedMat.days.isNotEmpty() -> matchedMat.days
                            resolvedMatId != null && dataset?.dungeons?.materialDays?.get(resolvedMatId)?.isNotEmpty() == true ->
                                dataset.dungeons.materialDays[resolvedMatId].orEmpty()
                            else -> s.dungeonDays.filter { it in 1..7 }.distinct().sorted()
                        }
                        val tgt = s.target.coerceAtLeast(1)
                        val cur = s.current.coerceAtLeast(0)
                        PlannerSubtaskEntity(
                            id = UUID.randomUUID().toString(),
                            taskId = taskId,
                            title = matchedMat?.localizedName(lang) ?: s.title.trim().ifBlank { "Шаг ${sIdx + 1}" },
                            current = if (s.done && cur < tgt) tgt else cur,
                            target = tgt,
                            done = s.done || cur >= tgt,
                            materialId = resolvedMatId,
                            dungeonDaysCsv = resolvedDays.joinToString(","),
                            sortOrder = sIdx,
                        )
                    }
                }

                // Strip redundant resin notes if duplicated
                val cleanedNotes = t.notes.trim()

                val entity = PlannerTaskEntity(
                    id = taskId,
                    title = t.title.trim(),
                    notes = cleanedNotes,
                    priority = priority,
                    category = category,
                    sortOrder = startingSortOrder + idx,
                    completed = t.completed,
                    characterId = resolvedCharId,
                    weaponId = resolvedWeaponId,
                    artifactSetId = artIdList.firstOrNull(),
                    artifactSetIdsCsv = artIdList.joinToString(","),
                    estimatedResin = estimatedResin,
                )
                entity to subs
            }
        }

    fun normalizeCategory(raw: String): String = when (raw.lowercase()) {
        "characters", "weapons", "artifacts" -> raw.lowercase()
        else -> "personal" // merges legacy "content" into Notes ("personal")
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

    private fun resolveCharacter(
        id: String?,
        name: String?,
        titleHint: String?,
        catalog: List<CharacterRecord>,
    ): CharacterRecord? {
        if (catalog.isEmpty()) return null
        if (!id.isNullOrBlank()) {
            catalog.firstOrNull { it.id == id.trim() }?.let { return it }
            val nId = norm(id)
            catalog.firstOrNull { norm(it.goodKey) == nId || norm(it.name) == nId }?.let { return it }
        }
        val queries = listOfNotNull(name?.takeIf { it.isNotBlank() }, id?.takeIf { it.isNotBlank() && !it.all { ch -> ch.isDigit() } })
        for (q in queries) {
            val nq = norm(q)
            if (nq.length < 2) continue
            catalog.firstOrNull { norm(it.name) == nq || norm(it.goodKey) == nq }?.let { return it }
            val best = catalog.maxByOrNull { max(similarity(nq, norm(it.name)), similarity(nq, norm(it.goodKey))) }
            if (best != null && max(similarity(nq, norm(best.name)), similarity(nq, norm(best.goodKey))) >= 0.72) {
                return best
            }
        }
        if (!titleHint.isNullOrBlank()) {
            val nt = " ${norm(titleHint)} "
            val byNameLen = catalog.sortedByDescending { norm(it.name).length }
            for (c in byNameLen) {
                val cn = norm(c.name)
                if (cn.length >= 4 && nt.contains(" $cn ")) return c
            }
            // Also check stem match for Russian declensions (e.g. "Клоринду" -> "Клоринда", "Фурину" -> "Фурина")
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
        // Substring check for exact material name inside verbose subtask title (e.g. "Вечный янтарь (Апеп)")
        val sorted = values.sortedByDescending { max(norm(it.nameRu).length, norm(it.nameEn).length) }
        for (m in sorted) {
            val mr = norm(m.nameRu)
            val me = norm(m.nameEn)
            if (mr.length >= 6 && (nq.contains(mr) || mr.contains(nq))) return m
            if (me.length >= 6 && (nq.contains(me) || me.contains(nq))) return m
        }
        // Fuzzy Levenshtein fallback (catches minor AI typos like "Философия о Справедливости" vs "Философия о «Справедливости»")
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
