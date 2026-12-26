package com.sirezhakrutoi.fyp.domain

import com.sirezhakrutoi.fyp.data.local.AccountArtifactEntity
import com.sirezhakrutoi.fyp.data.local.AccountCharacterEntity
import com.sirezhakrutoi.fyp.data.local.AccountWeaponEntity
import com.sirezhakrutoi.fyp.data.local.AppSettings
import com.sirezhakrutoi.fyp.data.local.BannerPityStateEntity
import com.sirezhakrutoi.fyp.data.local.InventoryMaterialEntity
import com.sirezhakrutoi.fyp.data.local.MaterialInventoryEntity
import com.sirezhakrutoi.fyp.data.local.PlannerSubtaskEntity
import com.sirezhakrutoi.fyp.data.local.PlannerTaskEntity
import com.sirezhakrutoi.fyp.data.local.RedeemedCodeEntity
import com.sirezhakrutoi.fyp.data.local.TravelerProfileEntity
import com.sirezhakrutoi.fyp.data.local.WeeklyBossStatusEntity
import com.sirezhakrutoi.fyp.data.local.WishRecordEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant

@Serializable
data class FullBackupPayload(
    val format: String = "fyp-backup-v1",
    val appVersion: String = "1.0.4",
    val exportedAt: String = Instant.now().toString(),
    val settings: AppSettings = AppSettings(),
    val tasks: List<PlannerTaskEntity> = emptyList(),
    val subtasks: List<PlannerSubtaskEntity> = emptyList(),
    val materialInventory: List<MaterialInventoryEntity> = emptyList(),
    val weeklyBossStatuses: List<WeeklyBossStatusEntity> = emptyList(),
    val inventoryMaterials: List<InventoryMaterialEntity> = emptyList(),
    val accountCharacters: List<AccountCharacterEntity> = emptyList(),
    val accountWeapons: List<AccountWeaponEntity> = emptyList(),
    val accountArtifacts: List<AccountArtifactEntity> = emptyList(),
    val travelerProfile: TravelerProfileEntity? = null,
    val wishes: List<WishRecordEntity> = emptyList(),
    val bannerPityStates: List<BannerPityStateEntity> = emptyList(),
    val redeemedCodes: List<RedeemedCodeEntity> = emptyList(),
)

/**
 * Single-.json local backup codec (strictly excludes any authkey or browser cookies!).
 * Persists all user data including GOOD artifacts, Traveler profile, and Capturing Radiance counter.
 */
object FullBackupCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        prettyPrint = true
        encodeDefaults = true
    }

    fun encode(payload: FullBackupPayload): String {
        val clean = payload.copy(
            format = "fyp-backup-v1",
            exportedAt = payload.exportedAt.ifBlank { Instant.now().toString() },
        )
        return json.encodeToString(clean)
    }

    fun decode(rawJson: String): Result<FullBackupPayload> = runCatching {
        val parsed = json.decodeFromString<FullBackupPayload>(rawJson)
        require(parsed.format == "fyp-backup-v1") { "Неверный формат файла бэкапа FYP" }
        parsed
    }
}
