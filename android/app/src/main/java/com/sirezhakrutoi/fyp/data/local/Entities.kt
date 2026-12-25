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

@Serializable
data class ArtifactSlotPlan(
    val slot: String,        // "flower" | "plume" | "sands" | "goblet" | "circlet"
    val state: Int = 0,      // 0 = empty, 1 = yellow '?' (temp/improvable), 2 = green check (good)
    val desiredStat: String = "",
)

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
    val artifactNote: String = "",
) {
    @OptIn(ExperimentalSerializationApi::class)
    fun toJson(): String = META_JSON.encodeToString(this)

    fun normalizedArtifactSlots(): List<ArtifactSlotPlan> {
        val bySlot = artifactSlots.associateBy { it.slot.lowercase() }
        return ALL_SLOTS.map { s ->
            val found = bySlot[s]
            ArtifactSlotPlan(
                slot = s,
                state = (found?.state ?: 0).coerceIn(0, 2),
                desiredStat = found?.desiredStat?.trim().orEmpty(),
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
            ALL_SLOTS.map { ArtifactSlotPlan(slot = it, state = 0, desiredStat = "") }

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
    val previousCurrent: Int? = null, // remembered when completing an incomplete quantitative subtask so unchecking restores it!
    val target: Int = 1,
    val done: Boolean = false,
    val materialId: String? = null,
    val dungeonDaysCsv: String = "",       // e.g. "2,5,7"
    val sortOrder: Int = 0,
    val sourceGroup: String = "",          // "", "character", "weapon"
    val weeklyCollectedWeekKey: String = "", // e.g. "EU:2026-12-21"; auto-resets Mon 04:00 server time!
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
