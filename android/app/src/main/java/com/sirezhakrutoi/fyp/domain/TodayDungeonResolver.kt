package com.sirezhakrutoi.fyp.domain

import com.sirezhakrutoi.fyp.data.local.PlannerTaskWithSubtasks
import com.sirezhakrutoi.fyp.data.model.DungeonsDataset
import com.sirezhakrutoi.fyp.data.model.MaterialRecord
import java.time.Instant
import java.time.ZoneOffset
import java.time.ZonedDateTime

data class TodayDungeonItem(
    val taskId: String,
    val taskTitle: String,
    val subtaskId: String,
    val materialId: String?,
    val materialName: String,
    val iconUrl: String,
    val rarity: Int,
    val dungeonName: String?,
    val current: Int,
    val target: Int,
    val completed: Boolean,
)

/**
 * Resolves the active Genshin server day (with 04:00 AM daily reset)
 * for EU (UTC+1), Asia (UTC+8), and NA (UTC-5), and extracts all domain-gated
 * planner subtasks farmable today.
 */
object TodayDungeonResolver {

    fun serverOffset(server: String): ZoneOffset = when (server.uppercase()) {
        "ASIA" -> ZoneOffset.ofHours(8)
        "NA", "AMERICA" -> ZoneOffset.ofHours(-5)
        else -> ZoneOffset.ofHours(1) // EU
    }

    /** Returns ISO day of week 1 (Monday) .. 7 (Sunday) accounting for 04:00 server reset. */
    fun currentServerDayOfWeek(server: String, nowInstant: Instant = Instant.now()): Int {
        val serverTime: ZonedDateTime = nowInstant.atOffset(serverOffset(server)).toZonedDateTime()
        val effective = if (serverTime.hour < 4) serverTime.minusDays(1) else serverTime
        return effective.dayOfWeek.value // 1=Mon..7=Sun
    }

    fun dayName(dayOfWeek: Int, lang: String): String {
        val ru = lang == "ru"
        return when (dayOfWeek) {
            1 -> if (ru) "Понедельник" else "Monday"
            2 -> if (ru) "Вторник" else "Tuesday"
            3 -> if (ru) "Среда" else "Wednesday"
            4 -> if (ru) "Четверг" else "Thursday"
            5 -> if (ru) "Пятница" else "Friday"
            6 -> if (ru) "Суббота" else "Saturday"
            else -> if (ru) "Воскресенье (все данжи)" else "Sunday (All Domains)"
        }
    }

    fun dayKey(dayOfWeek: Int): String = when (dayOfWeek) {
        1 -> "monday"
        2 -> "tuesday"
        3 -> "wednesday"
        4 -> "thursday"
        5 -> "friday"
        6 -> "saturday"
        else -> "sunday"
    }

    fun formatDaysShort(days: List<Int>, lang: String): String {
        if (days.isEmpty()) return ""
        val labels = if (lang == "ru") {
            mapOf(1 to "Пн", 2 to "Вт", 3 to "Ср", 4 to "Чт", 5 to "Пт", 6 to "Сб", 7 to "Вс")
        } else {
            mapOf(1 to "Mon", 2 to "Tue", 3 to "Wed", 4 to "Thu", 5 to "Fri", 6 to "Sat", 7 to "Sun")
        }
        return days.sorted().mapNotNull { labels[it] }.joinToString(" / ")
    }

    fun resolveTodayItems(
        tasks: List<PlannerTaskWithSubtasks>,
        dungeons: DungeonsDataset,
        materials: Map<String, MaterialRecord>,
        server: String,
        lang: String,
        nowInstant: Instant = Instant.now(),
    ): List<TodayDungeonItem> {
        val today = currentServerDayOfWeek(server, nowInstant)
        val result = mutableListOf<TodayDungeonItem>()

        for (tws in tasks) {
            if (tws.task.completed) continue
            for (sub in tws.sortedSubtasks) {
                val mat = sub.materialId?.let { materials[it] }
                val days = when {
                    sub.materialId != null && dungeons.materialDays[sub.materialId]?.isNotEmpty() == true ->
                        dungeons.materialDays[sub.materialId].orEmpty()
                    mat?.days?.isNotEmpty() == true -> mat.days
                    else -> sub.dungeonDays()
                }
                if (days.isEmpty()) continue
                if (today == 7 || today in days) {
                    val isDone = sub.done || sub.current >= sub.target
                    result.add(
                        TodayDungeonItem(
                            taskId = tws.task.id,
                            taskTitle = tws.task.title,
                            subtaskId = sub.id,
                            materialId = sub.materialId,
                            materialName = mat?.localizedName(lang) ?: sub.title,
                            iconUrl = mat?.iconUrl ?: "",
                            rarity = mat?.rarity ?: 4,
                            dungeonName = mat?.localizedDungeon(lang),
                            current = sub.current,
                            target = sub.target,
                            completed = isDone,
                        ),
                    )
                }
            }
        }
        return result.sortedWith(compareBy<TodayDungeonItem> { it.completed }.thenByDescending { it.rarity })
    }

    /** Generates a real dynamic loading tip pulled strictly from dungeons.json (never hardcoded!). */
    fun dynamicDungeonLoadingTip(dungeons: DungeonsDataset, server: String, lang: String): String {
        val day = currentServerDayOfWeek(server)
        val entries = dungeons.byDay[dayKey(day)].orEmpty()
        if (entries.isEmpty()) {
            return if (lang == "ru") "Загрузка локального каталога Тейвата..." else "Loading local Teyvat dataset..."
        }
        val names = entries.take(3).map { if (lang == "ru") it.nameRu else it.nameEn }.distinct()
        return if (lang == "ru") {
            "Сегодня (${dayName(day, lang)}, $server): открыты ${names.joinToString(", ")}."
        } else {
            "Today (${dayName(day, lang)}, $server): ${names.joinToString(", ")}."
        }
    }
}
