package com.sirezhakrutoi.fyp.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Canonical artifact mainstat & substat options for FYP v1.0.4+ structured artifact planner.
 * Stored as stable language-independent codes and localized cleanly for RU / EN display.
 */
object ArtifactStatCatalog {
    val SANDS_MAIN_STATS = listOf("HP%", "ATK%", "DEF%", "EM", "ER%")
    val GOBLET_MAIN_STATS = listOf(
        "PYRO_DMG", "HYDRO_DMG", "ELECTRO_DMG", "CRYO_DMG",
        "ANEMO_DMG", "GEO_DMG", "DENDRO_DMG", "PHYS_DMG",
        "ATK%", "HP%", "DEF%", "EM",
    )
    val CIRCLET_MAIN_STATS = listOf("CRIT_RATE", "CRIT_DMG", "ATK%", "HP%", "DEF%", "EM", "HEAL_BONUS")
    val ALL_SUB_STATS = listOf("CRIT_RATE", "CRIT_DMG", "ATK%", "HP%", "DEF%", "ER%", "EM")

    fun optionsForSlot(slot: String): List<String> = when (slot.lowercase()) {
        "sands" -> SANDS_MAIN_STATS
        "goblet" -> GOBLET_MAIN_STATS
        "circlet" -> CIRCLET_MAIN_STATS
        else -> emptyList()
    }

    fun fixedMainStatForSlot(slot: String): String? = when (slot.lowercase()) {
        "flower" -> "HP"
        "plume" -> "ATK"
        else -> null
    }

    fun localizeStat(code: String, ru: Boolean, compact: Boolean = false): String {
        val c = code.trim()
        if (c.isBlank()) return ""
        return when (c.uppercase()) {
            "HP" -> "HP"
            "ATK" -> if (ru) "АТК" else "ATK"
            "HP%" -> "HP%"
            "ATK%" -> if (ru) "АТК%" else "ATK%"
            "DEF%" -> if (ru) (if (compact) "Защ%" else "Защита%") else "DEF%"
            "EM" -> if (ru) "МС" else "EM"
            "ER%" -> if (ru) "ВЭ%" else "ER%"
            "CRIT_RATE" -> if (ru) (if (compact) "КШ%" else "КШ%") else (if (compact) "CR%" else "CRIT Rate%")
            "CRIT_DMG" -> if (ru) (if (compact) "КУ%" else "КУ%") else (if (compact) "CD%" else "CRIT DMG%")
            "HEAL_BONUS" -> if (ru) (if (compact) "Леч%" else "Бонус лечения%") else (if (compact) "HB%" else "Healing Bonus%")
            "PYRO_DMG" -> if (ru) "Пиро" else "Pyro"
            "HYDRO_DMG" -> if (ru) "Гидро" else "Hydro"
            "ELECTRO_DMG" -> if (ru) "Электро" else "Electro"
            "CRYO_DMG" -> if (ru) "Крио" else "Cryo"
            "ANEMO_DMG" -> if (ru) "Анемо" else "Anemo"
            "GEO_DMG" -> if (ru) "Гео" else "Geo"
            "DENDRO_DMG" -> if (ru) "Дендро" else "Dendro"
            "PHYS_DMG" -> if (ru) "Физ" else "Phys"
            else -> c
        }
    }

    /** Best-effort normalizer mapping legacy RU/EN free-text desiredStat strings to canonical stat codes. */
    fun normalizeStatCode(raw: String): String {
        val s = raw.trim()
        if (s.isBlank()) return ""
        val up = s.uppercase()
        val known = setOf(
            "HP", "ATK", "HP%", "ATK%", "DEF%", "EM", "ER%",
            "CRIT_RATE", "CRIT_DMG", "HEAL_BONUS",
            "PYRO_DMG", "HYDRO_DMG", "ELECTRO_DMG", "CRYO_DMG",
            "ANEMO_DMG", "GEO_DMG", "DENDRO_DMG", "PHYS_DMG",
        )
        if (up in known) return up
        val low = s.lowercase()
        return when {
            low in setOf("кш", "кш%", "крит шанс", "шанс крита", "cr", "cr%", "crit rate", "crit rate%") -> "CRIT_RATE"
            low in setOf("ку", "ку%", "крит урон", "cd", "cd%", "crit dmg", "crit dmg%") -> "CRIT_DMG"
            low in setOf("атк%", "сила атаки%", "atk%", "atk") -> "ATK%"
            low in setOf("хп%", "hp%", "hp") -> "HP%"
            low in setOf("защ%", "защита%", "def%", "def") -> "DEF%"
            low in setOf("мс", "мастерство стихий", "em") -> "EM"
            low in setOf("вэ", "вэ%", "восст. энергии", "er", "er%", "energy recharge") -> "ER%"
            low in setOf("лечение", "бонус лечения", "бонус лечения%", "леч%", "hb", "hb%", "healing bonus", "healing bonus%") -> "HEAL_BONUS"
            low.startsWith("пиро") || low.startsWith("pyro") -> "PYRO_DMG"
            low.startsWith("гидро") || low.startsWith("hydro") -> "HYDRO_DMG"
            low.startsWith("электро") || low.startsWith("electro") -> "ELECTRO_DMG"
            low.startsWith("крио") || low.startsWith("cryo") -> "CRYO_DMG"
            low.startsWith("анемо") || low.startsWith("anemo") -> "ANEMO_DMG"
            low.startsWith("гео") || low.startsWith("geo") -> "GEO_DMG"
            low.startsWith("дендро") || low.startsWith("dendro") -> "DENDRO_DMG"
            low.startsWith("физ") || low.startsWith("phys") -> "PHYS_DMG"
            else -> ""
        }
    }
}

@Serializable
data class ArtifactSlotPlan(
    val slot: String,              // "flower" | "plume" | "sands" | "goblet" | "circlet"
    val state: Int = 0,            // 0 = empty, 1 = yellow '?' (temp/improvable), 2 = green check (good)
    val mainStat: String = "",     // structured code: fixed HP/ATK on flower/plume, dropdown code on sands/goblet/circlet
    val desiredStat: String = "",  // legacy v1.0.3 free-text fallback for backward compatibility
) {
    fun effectiveMainStatCode(): String {
        ArtifactStatCatalog.fixedMainStatForSlot(slot)?.let { return it }
        if (mainStat.isNotBlank()) return mainStat
        return ArtifactStatCatalog.normalizeStatCode(desiredStat)
    }

    fun displayStatLabel(ru: Boolean): String {
        val code = effectiveMainStatCode()
        if (code.isNotBlank()) return ArtifactStatCatalog.localizeStat(code, ru, compact = true)
        return desiredStat.trim()
    }
}

@Serializable
data class WeaponBuildMeta(
    val needsUpgrade: Boolean = false,
    val currentLevel: Int = 1,
    val currentAscended: Boolean = false,
    val targetLevel: Int = 90,
    val targetAscended: Boolean = false,
)

@Serializable
data class GoalMeta(
    val currentLevel: Int? = null,
    val currentAscended: Boolean = false,
    val targetLevel: Int? = null,
    val targetAscended: Boolean = false,
    val highCapTarget: Int = 90,
    val currentTalents: List<Int>? = null, // [auto, skill, burst]
    val targetTalents: List<Int>? = null,  // [auto, skill, burst]
    val weaponBuild: WeaponBuildMeta? = null,
    val artifactSlots: List<ArtifactSlotPlan> = emptyList(),
    val artifactSubStats: List<String> = emptyList(),
    val artifactNote: String = "",
) {
    @OptIn(ExperimentalSerializationApi::class)
    fun toJson(): String = META_JSON.encodeToString(this)

    fun normalizedArtifactSlots(): List<ArtifactSlotPlan> {
        val bySlot = artifactSlots.associateBy { it.slot.lowercase() }
        return ALL_SLOTS.map { s ->
            val found = bySlot[s]
            val fixed = ArtifactStatCatalog.fixedMainStatForSlot(s)
            val resolvedMain = fixed
                ?: found?.mainStat?.trim()?.ifBlank { null }?.let {
                    ArtifactStatCatalog.normalizeStatCode(it).ifBlank { it }
                }
                ?: found?.desiredStat?.let { ArtifactStatCatalog.normalizeStatCode(it) }.orEmpty()
            val legacyFallback = if (resolvedMain.isBlank()) found?.desiredStat?.trim().orEmpty() else ""
            ArtifactSlotPlan(
                slot = s,
                state = (found?.state ?: 0).coerceIn(0, 2),
                mainStat = resolvedMain,
                desiredStat = legacyFallback,
            )
        }
    }

    companion object {
        val ALL_SLOTS = listOf("flower", "plume", "sands", "goblet", "circlet")

        @OptIn(ExperimentalSerializationApi::class)
        private val META_JSON = Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
            encodeDefaults = false
            explicitNulls = false
        }

        fun defaultArtifactSlots(): List<ArtifactSlotPlan> =
            ALL_SLOTS.map {
                ArtifactSlotPlan(
                    slot = it,
                    state = 0,
                    mainStat = ArtifactStatCatalog.fixedMainStatForSlot(it).orEmpty(),
                    desiredStat = "",
                )
            }

        fun parse(raw: String?): GoalMeta {
            if (raw.isNullOrBlank()) return GoalMeta()
            return runCatching { META_JSON.decodeFromString<GoalMeta>(raw) }.getOrDefault(GoalMeta())
        }
    }
}

@Entity(tableName = "planner_tasks")
@Serializable
data class PlannerTaskEntity(
    @PrimaryKey val id: String,
    val title: String,
    val notes: String = "",
    val priority: String = "P2",         // P1, P2, P3, P4
    val category: String = "characters", // characters, weapons, artifacts, personal, content
    val sortOrder: Int = 0,
    val completed: Boolean = false,
    val characterId: String? = null,
    val weaponId: String? = null,
    val artifactSetId: String? = null,
    val artifactSetIdsCsv: String = "",  // e.g. "15046,15026" for attached artifact set(s)
    val goalMetaJson: String = "",       // serialized GoalMeta (levels/talents/weaponBuild/artifactSlots)
    val estimatedResin: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
) {
    fun artifactSetIds(): List<String> {
        val list = linkedSetOf<String>()
        if (!artifactSetId.isNullOrBlank()) list.add(artifactSetId)
        artifactSetIdsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }.forEach { list.add(it) }
        return list.toList()
    }

    fun parsedMeta(): GoalMeta = GoalMeta.parse(goalMetaJson)
}

@Entity(
    tableName = "planner_subtasks",
    foreignKeys = [
        ForeignKey(
            entity = PlannerTaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("taskId")],
)
@Serializable
data class PlannerSubtaskEntity(
    @PrimaryKey val id: String,
    val taskId: String,
    val title: String,
    val current: Int = 0,
    val previousCurrent: Int? = null, // remembered for manual checklist undo
    val target: Int = 1,
    val done: Boolean = false,
    val materialId: String? = null,
    val dungeonDaysCsv: String = "",       // e.g. "2,5,7"
    val sortOrder: Int = 0,
    val sourceGroup: String = "",          // "", "character", "weapon"
    val weeklyCollectedWeekKey: String = "", // legacy v1.0.3 field; v1.0.4+ uses global WeeklyBossStatusEntity!
) {
    fun dungeonDays(): List<Int> =
        dungeonDaysCsv.split(",").mapNotNull { it.trim().toIntOrNull() }.filter { it in 1..7 }

    fun isCollectedThisWeek(currentServerWeekKey: String): Boolean =
        weeklyCollectedWeekKey.isNotBlank() && weeklyCollectedWeekKey == currentServerWeekKey
}

data class PlannerTaskWithSubtasks(
    @Embedded val task: PlannerTaskEntity,
    @Relation(parentColumn = "id", entityColumn = "taskId")
    val subtasks: List<PlannerSubtaskEntity>,
) {
    val sortedSubtasks: List<PlannerSubtaskEntity> get() = subtasks.sortedBy { it.sortOrder }
}

/**
 * Unified account-wide material stock table (v1.0.4+): single source of truth for Waterfall
 * allocation across all active goals sorted by priority (P1 -> P2 -> P3 -> P4) and list order.
 * Uses Long so large Mora / EXP sums never overflow Int.
 */
@Entity(tableName = "material_inventory")
@Serializable
data class MaterialInventoryEntity(
    @PrimaryKey val materialId: String,
    val ownedCount: Long = 0L,
)

/**
 * Global Weekly Boss "Collected this week" tracker keyed by bossId (auto-resets Monday 04:00 server time).
 * Marking a boss collected on ANY goal or in "Можно пофармить" locks it across ALL goals needing its drops.
 */
@Entity(tableName = "weekly_boss_status")
@Serializable
data class WeeklyBossStatusEntity(
    @PrimaryKey val bossId: String,
    val collectedWeekKey: String = "", // e.g. "EU:2026-12-21"
) {
    fun isCollectedThisWeek(currentServerWeekKey: String): Boolean =
        collectedWeekKey.isNotBlank() && collectedWeekKey == currentServerWeekKey
}

@Entity(tableName = "inventory_materials")
@Serializable
data class InventoryMaterialEntity(
    @PrimaryKey val materialId: String,
    val goodKey: String = "",
    val count: Int = 0,
)

@Entity(tableName = "account_characters")
@Serializable
data class AccountCharacterEntity(
    @PrimaryKey val characterId: String,
    val goodKey: String,
    val level: Int = 1,
    val ascension: Int = 0,
    val constellation: Int = 0,
    val talentAuto: Int = 1,
    val talentSkill: Int = 1,
    val talentBurst: Int = 1,
)

@Entity(tableName = "account_weapons")
@Serializable
data class AccountWeaponEntity(
    @PrimaryKey val id: String,
    val weaponId: String,
    val goodKey: String,
    val level: Int = 1,
    val ascension: Int = 0,
    val refinement: Int = 1,
    val location: String = "",
    val locked: Boolean = false,
)

@Entity(tableName = "account_artifacts")
@Serializable
data class AccountArtifactEntity(
    @PrimaryKey val id: String,
    val setKey: String,
    val slotKey: String, // flower, plume, sands, goblet, circlet
    val level: Int = 0,
    val rarity: Int = 5,
    val mainStatKey: String = "",
    val location: String = "",
    val locked: Boolean = false,
    val substatsJson: String = "[]",
)

@Serializable
data class TravelerElementBuild(
    val element: String, // anemo, geo, electro, dendro, hydro, pyro, cryo
    val constellation: Int = 6,
    val talentAuto: Int = 1,
    val talentSkill: Int = 6,
    val talentBurst: Int = 6,
)

@Entity(tableName = "traveler_profile")
@Serializable
data class TravelerProfileEntity(
    @PrimaryKey val id: Int = 1,
    val twin: String = "aether", // "aether" | "lumine"
    val customName: String = "Путешественник",
    val level: Int = 90,
    val ascension: Int = 6,
    val weaponId: String = "11521", // Exaiphanes Blade ("Клинок озарения") default — NEVER 11412!
    val weaponLevel: Int = 90,
    val weaponRefinement: Int = 5,
    val flowerArtifactId: String? = null,
    val plumeArtifactId: String? = null,
    val sandsArtifactId: String? = null,
    val gobletArtifactId: String? = null,
    val circletArtifactId: String? = null,
    val elementBuildsJson: String = "[]", // JSON list of TravelerElementBuild for all 7 elements
)

@Entity(
    tableName = "wish_records",
    indices = [Index("bannerType"), Index("time")],
)
@Serializable
data class WishRecordEntity(
    @PrimaryKey val id: String,
    val bannerType: String,   // "301" (event), "302" (weapon), "200" (standard), "500" (chronicled), "100" (novice)
    val gachaType: String,    // raw HoYo gacha_type ("301", "400", "302", "200", "500", "100")
    val itemName: String,
    val itemType: String,     // "Character" | "Weapon"
    val rarity: Int,          // 3, 4, 5
    val time: String,         // "yyyy-MM-dd HH:mm:ss"
    val pity: Int = 1,
    val outcome: String = "", // "", "win5050", "lose5050", "guaranteed", "radiance", "fate_win", "fate_lose"
    val manual: Boolean = false,
)

@Entity(tableName = "banner_pity_states")
@Serializable
data class BannerPityStateEntity(
    @PrimaryKey val bannerType: String, // "301", "302", "200", "500", "100"
    val pity5: Int = 0,
    val pity4: Int = 0,
    val guaranteed: Boolean = false,    // 100% guarantee on Event banner ("301")
    val radianceCounter: Int = 1,       // Capturing Radiance 0..3 (Event "301" ONLY; base since 5.0 is 1)
    val fatePoints: Int = 0,            // 0..1 on Weapon ("302") & Chronicled ("500")
    val totalPulls: Int = 0,
)

@Entity(tableName = "redeemed_codes")
@Serializable
data class RedeemedCodeEntity(
    @PrimaryKey val code: String,
    val redeemedAt: Long = System.currentTimeMillis(),
)
