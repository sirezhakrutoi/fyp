package com.sirezhakrutoi.fyp.domain

import com.sirezhakrutoi.fyp.data.local.PlannerTaskWithSubtasks
import com.sirezhakrutoi.fyp.data.model.DungeonsDataset
import com.sirezhakrutoi.fyp.data.model.MaterialRecord
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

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
 * Resolves the active Genshin server day (with 04:00 AM daily reset) and weekly cycle
 * (Monday 04:00 AM reset) for EU (UTC+1), Asia (UTC+8), and NA (UTC-5), converts the server
 * reset time accurately into the user's device local timezone, and extracts domain-gated
 * planner subtasks farmable today.
 */
object TodayDungeonResolver {

    private val DUNGEON_PREFIX_REGEX = Regex(
        "^(?:Подземелье\\s+(?:воли|мастерства|благословения)\\s*[:：]\\s*|Domain\\s+of\\s+(?:Forgery|Mastery|Blessing)\\s*[:：]\\s*)",
        RegexOption.IGNORE_CASE,
    )

    fun serverOffset(server: String): ZoneOffset = when (server.uppercase()) {
        "ASIA" -> ZoneOffset.ofHours(8)
        "NA", "AMERICA" -> ZoneOffset.ofHours(-5)
        else -> ZoneOffset.ofHours(1) // EU (always fixed UTC+1, no DST)
    }

    /** Strips verbose domain prefixes like "Подземелье воли: " / "Domain of Mastery: " for crisp compact UI. */
    fun cleanDungeonName(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return raw.trim().replace(DUNGEON_PREFIX_REGEX, "").trim()
    }

    /** Returns ISO day of week 1 (Monday) .. 7 (Sunday) accounting for 04:00 server reset. */
    fun currentServerDayOfWeek(server: String, nowInstant: Instant = Instant.now()): Int {
        val serverTime: ZonedDateTime = nowInstant.atOffset(serverOffset(server)).toZonedDateTime()
        val effective = if (serverTime.hour < 4) serverTime.minusDays(1) else serverTime
        return effective.dayOfWeek.value // 1=Mon..7=Sun
    }

    /**
     * Returns a stable daily key (e.g. "EU:2026-12-27") representing the current Genshin server day,
     * automatically flipping at 04:00 AM of the chosen server (EU UTC+1, Asia UTC+8, NA UTC-5).
     */
    fun currentServerDayKey(server: String, nowInstant: Instant = Instant.now()): String {
        val serverCode = when (server.uppercase()) {
            "ASIA" -> "ASIA"
            "NA", "AMERICA" -> "NA"
            else -> "EU"
        }
        val serverTime = nowInstant.atOffset(serverOffset(serverCode))
        val effectiveDate = (if (serverTime.hour < 4) serverTime.minusDays(1) else serverTime).toLocalDate()
        return "$serverCode:$effectiveDate"
    }

    /**
     * Returns true when the user has not yet tapped HoYoLAB daily check-in during the current server day.
     */
    fun isHoyolabCheckInPending(
        lastCheckInDayKey: String,
        server: String,
        nowInstant: Instant = Instant.now(),
    ): Boolean {
        return lastCheckInDayKey.trim() != currentServerDayKey(server, nowInstant)
    }

    /**
     * Returns a stable weekly key (e.g. "EU:2026-12-21") representing the Monday date of the
     * current server week, automatically flipping at Monday 04:00 AM of the chosen server!
     */
    fun currentServerWeekKey(server: String, nowInstant: Instant = Instant.now()): String {
        val serverCode = when (server.uppercase()) {
            "ASIA" -> "ASIA"
            "NA", "AMERICA" -> "NA"
            else -> "EU"
        }
        val serverTime = nowInstant.atOffset(serverOffset(serverCode))
        val effectiveDate = (if (serverTime.hour < 4) serverTime.minusDays(1) else serverTime).toLocalDate()
        val monday = effectiveDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return "$serverCode:$monday"
    }

    /** Returns the exact Instant of the next 04:00 daily reset for the selected server. */
    fun nextResetInstant(server: String, nowInstant: Instant = Instant.now()): Instant {
        val offset = serverOffset(server)
        val serverNow = nowInstant.atOffset(offset)
        val todayReset = serverNow.toLocalDate().atTime(4, 0).atOffset(offset)
        val next = if (serverNow.isBefore(todayReset)) todayReset else todayReset.plusDays(1)
        return next.toInstant()
    }

    /**
     * Converts the server's 04:00 daily reset into the user's local device clock (e.g. "08:00" in UTC+5 for EU).
     */
    fun localResetClockText(
        server: String,
        deviceZone: ZoneId = ZoneId.systemDefault(),
        nowInstant: Instant = Instant.now(),
    ): String {
        val nextLocal = nextResetInstant(server, nowInstant).atZone(deviceZone)
        return nextLocal.format(DateTimeFormatter.ofPattern("HH:mm"))
    }

    /** Formats remaining time until next server daily reset (e.g. "14ч 20м" / "14h 20m"). */
    fun nextResetCountdown(server: String, lang: String, nowInstant: Instant = Instant.now()): String {
        val minsTotal = Duration.between(nowInstant, nextResetInstant(server, nowInstant)).toMinutes().coerceAtLeast(0)
        val h = minsTotal / 60
        val m = minsTotal % 60
        return if (lang == "ru") {
            if (h > 0) "${h}ч ${m}м" else "${m}м"
        } else {
            if (h > 0) "${h}h ${m}m" else "${m}m"
        }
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
        extraStock: Map<String, Int> = emptyMap(),
    ): List<TodayDungeonItem> {
        val today = currentServerDayOfWeek(server, nowInstant)
        val result = mutableListOf<TodayDungeonItem>()

        for (tws in tasks) {
            if (tws.task.completed) continue
            val alchemy = ResourceCalculatorEngine.resolvePlannerGoalAlchemy(
                subtasks = tws.sortedSubtasks,
                extraStock = extraStock,
                catalog = materials,
                lang = lang,
            )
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
                    val coveredByAlchemy = sub.materialId != null && alchemy.byMaterialId[sub.materialId]?.missingAfterAlchemy == 0
                    val isDone = sub.done || sub.current >= sub.target || coveredByAlchemy
                    result.add(
                        TodayDungeonItem(
                            taskId = tws.task.id,
                            taskTitle = tws.task.title,
                            subtaskId = sub.id,
                            materialId = sub.materialId,
                            materialName = mat?.localizedName(lang) ?: sub.title,
                            iconUrl = mat?.iconUrl ?: "",
                            rarity = mat?.rarity ?: 4,
                            dungeonName = cleanDungeonName(mat?.localizedDungeon(lang)).ifBlank { null },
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
        val names = entries.take(3).map { cleanDungeonName(if (lang == "ru") it.nameRu else it.nameEn) }.filter { it.isNotBlank() }.distinct()
        return if (lang == "ru") {
            "Сегодня (${dayName(day, lang)}, $server): открыты ${names.joinToString(", ")}."
        } else {
            "Today (${dayName(day, lang)}, $server): ${names.joinToString(", ")}."
        }
    }
}
