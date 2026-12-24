package com.sirezhakrutoi.fyp.domain

import com.sirezhakrutoi.fyp.data.local.PlannerSubtaskEntity
import com.sirezhakrutoi.fyp.data.local.PlannerTaskEntity
import com.sirezhakrutoi.fyp.data.local.PlannerTaskWithSubtasks
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.util.UUID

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
    val weaponId: String? = null,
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
 * Also tolerates JSON wrapped inside Markdown ```json ... ``` fences pasted directly from an AI chat.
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
                PlanTaskDto(
                    id = tws.task.id,
                    title = tws.task.title,
                    notes = tws.task.notes,
                    priority = tws.task.priority,
                    category = tws.task.category,
                    sortOrder = tws.task.sortOrder,
                    completed = tws.task.completed,
                    characterId = tws.task.characterId,
                    weaponId = tws.task.weaponId,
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

    fun importFromJson(rawInput: String, startingSortOrder: Int = 0): Result<List<Pair<PlannerTaskEntity, List<PlannerSubtaskEntity>>>> =
        runCatching {
            val cleaned = stripMarkdownFence(rawInput)
            val doc = json.decodeFromString<PlanDocumentDto>(cleaned)
            require(doc.format == "fyp-plan-v1") { "Неверный формат плана (ожидается fyp-plan-v1)" }
            require(doc.tasks.isNotEmpty()) { "В плане нет ни одной задачи" }

            doc.tasks.mapIndexed { idx, t ->
                require(t.title.isNotBlank()) { "Задача #${idx + 1} имеет пустой заголовок" }
                val priority = t.priority.uppercase().takeIf { it in VALID_PRIORITIES } ?: "P2"
                val category = t.category.lowercase().takeIf { it in VALID_CATEGORIES } ?: "personal"
                val taskId = t.id?.ifBlank { null } ?: UUID.randomUUID().toString()

                val entity = PlannerTaskEntity(
                    id = taskId,
                    title = t.title.trim(),
                    notes = t.notes.trim(),
                    priority = priority,
                    category = category,
                    sortOrder = startingSortOrder + idx,
                    completed = t.completed,
                    characterId = t.characterId,
                    weaponId = t.weaponId,
                    estimatedResin = t.estimatedResin.coerceAtLeast(0),
                )

                val subs = t.subtasks.mapIndexed { sIdx, s ->
                    val tgt = s.target.coerceAtLeast(1)
                    val cur = s.current.coerceIn(0, tgt)
                    PlannerSubtaskEntity(
                        id = UUID.randomUUID().toString(),
                        taskId = taskId,
                        title = s.title.trim().ifBlank { "Шаг ${sIdx + 1}" },
                        current = if (s.done) tgt else cur,
                        target = tgt,
                        done = s.done || cur >= tgt,
                        materialId = s.materialId,
                        dungeonDaysCsv = s.dungeonDays.filter { it in 1..7 }.distinct().sorted().joinToString(","),
                        sortOrder = sIdx,
                    )
                }
                entity to subs
            }
        }

    private fun stripMarkdownFence(raw: String): String {
        val trimmed = raw.trim()
        val fenceRegex = Regex("```(?:json)?\\s*([\\s\\S]*?)```", RegexOption.IGNORE_CASE)
        val match = fenceRegex.find(trimmed)
        return (match?.groupValues?.getOrNull(1) ?: trimmed).trim()
    }
}
