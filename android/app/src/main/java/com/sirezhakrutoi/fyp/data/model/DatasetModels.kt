package com.sirezhakrutoi.fyp.data.model

import kotlinx.serialization.Serializable

@Serializable
data class ManifestRecord(
    val schemaVersion: Int = 1,
    val generatedAt: String = "",
    val dataVersion: String = "",
    val lunarisBetaVersion: String? = null,
    val counts: Map<String, Int> = emptyMap(),
    val files: List<String> = emptyList(),
)

@Serializable
data class AppConfigRecord(
    val schemaVersion: Int = 1,
    val canonicalYattaBase: String = "https://gi.yatta.moe",
    val skowtBase: String = "https://pack.skowt.cc",
    val lunarisBase: String = "https://api.lunaris.moe",
    val promoCodesUrl: String = "https://hoyo-codes.seria.moe/codes?game=genshin",
    val defaultTravelerWeaponId: String = "11521",
    val standard5StarIds: List<String> = emptyList(),
    val temperThyselfIds: List<String> = emptyList(),
    val standard5StarWeaponIds: List<String> = emptyList(),
)

@Serializable
data class CharacterStats90(
    val hp: Double = 0.0,
    val atk: Double = 0.0,
    val def: Double = 0.0,
    val ascensionStatName: String = "",
    val ascensionStatValue: String = "",
)

@Serializable
data class AscensionStage(
    val promoteLevel: Int,
    val unlockMaxLevel: Int = 90,
    val mora: Int = 0,
    val items: Map<String, Int> = emptyMap(),
)

@Serializable
data class TalentLevelCost(
    val level: Int,
    val mora: Int = 0,
    val items: Map<String, Int> = emptyMap(),
)

@Serializable
data class ScalingRow(
    val label: String,
    val value: String,
)

@Serializable
data class TalentEntry(
    val slot: String = "passive", // normal, skill, burst, passive, sprint
    val talentIndex: Int = 0,     // 1=normal, 2=skill, 9=burst, 0=passive
    val name: String = "",
    val description: String = "",
    val icon: String = "",
    val scalings10: List<ScalingRow> = emptyList(),
    val scalings13: List<ScalingRow> = emptyList(),
)

@Serializable
data class ConstellationEntry(
    val index: Int,
    val name: String = "",
    val description: String = "",
    val icon: String = "",
    val extraTalentIndex: Int? = null,
)

@Serializable
data class DictionaryTerm(
    val id: String,
    val name: String,
    val description: String,
    val scope: String = "both", // talent, constellation, both
)

@Serializable
data class CharacterRecord(
    val id: String,
    val goodKey: String = "",
    val name: String,
    val title: String = "",
    val rarity: Int = 4,
    val element: String = "None",
    val weaponType: String = "Sword",
    val region: String = "",
    val icon: String = "",
    val iconUrl: String = "",
    val beta: Boolean = false,
    val isStandard: Boolean = false,
    val isTemperThyself: Boolean = false,
    val isTraveler: Boolean = false,
    val release: Long = 0L,
    val stats90: CharacterStats90 = CharacterStats90(),
    val ascensionCosts: List<AscensionStage> = emptyList(),
    val talentCosts: List<TalentLevelCost> = emptyList(),
    val talents: List<TalentEntry> = emptyList(),
    val constellations: List<ConstellationEntry> = emptyList(),
    val dictionary: List<DictionaryTerm> = emptyList(),
)

@Serializable
data class WeaponRecord(
    val id: String,
    val goodKey: String = "",
    val name: String,
    val rarity: Int = 3,
    val weaponType: String = "Sword",
    val icon: String = "",
    val iconUrl: String = "",
    val beta: Boolean = false,
    val isStandard: Boolean = false,
    val baseAtk90: Int = 0,
    val subStatName: String = "",
    val subStatValue90: String = "",
    val passiveName: String = "",
    val passiveR1: String = "",
    val passiveR5: String = "",
    val passiveR1R5: String = "",
    val ascensionCosts: List<AscensionStage> = emptyList(),
)

@Serializable
data class MaterialRecord(
    val id: String,
    val goodKey: String = "",
    val nameRu: String = "",
    val nameEn: String = "",
    val rarity: Int = 1,
    val category: String = "other",
    val icon: String = "",
    val iconUrl: String = "",
    val craftFromId: String? = null,
    val days: List<Int> = emptyList(),
    val dungeonNameRu: String? = null,
    val dungeonNameEn: String? = null,
) {
    fun localizedName(lang: String): String = if (lang == "ru") nameRu.ifBlank { nameEn } else nameEn.ifBlank { nameRu }
    fun localizedDungeon(lang: String): String? = if (lang == "ru") dungeonNameRu ?: dungeonNameEn else dungeonNameEn ?: dungeonNameRu
}

@Serializable
data class DungeonEntry(
    val id: String,
    val nameRu: String,
    val nameEn: String,
    val city: Int = 0,
    val rewardIds: List<String> = emptyList(),
)

@Serializable
data class DungeonsDataset(
    val byDay: Map<String, List<DungeonEntry>> = emptyMap(),
    val materialDays: Map<String, List<Int>> = emptyMap(),
)

@Serializable
data class RawKqmSection(
    val heading: String,
    val content: String,
)

@Serializable
data class KqmGuideRecord(
    val characterId: String,
    val slug: String,
    val url: String,
    val title: String,
    val updatedVersion: String? = null,
    val fallbackTier: Int = 3,
    val infographicUrl: String? = null,
    val pros: List<String> = emptyList(),
    val cons: List<String> = emptyList(),
    val talentPriority: String = "",
    val erRequirements: String = "",
    val artifactStats: String = "",
    val artifactSets: List<String> = emptyList(),
    val weapons: List<String> = emptyList(),
    val teams: List<String> = emptyList(),
    val combos: String = "",
    val rawSections: List<RawKqmSection> = emptyList(),
)

@Serializable
data class BossGuideRecord(
    val id: String,
    val nameRu: String,
    val nameEn: String,
    val category: String = "world", // weekly, world, legend
    val region: String = "",
    val iconUrl: String = "",
    val descriptionRu: String = "",
    val descriptionEn: String = "",
    val resistances: Map<String, Int> = emptyMap(),
    val mechanicsRu: String = "",
    val mechanicsEn: String = "",
    val tacticsRu: String = "",
    val tacticsEn: String = "",
    val dropMaterialIds: List<String> = emptyList(),
    val characterIds: List<String> = emptyList(),
) {
    fun localizedName(lang: String): String = if (lang == "ru") nameRu.ifBlank { nameEn } else nameEn.ifBlank { nameRu }
    fun localizedDesc(lang: String): String = if (lang == "ru") descriptionRu.ifBlank { descriptionEn } else descriptionEn.ifBlank { descriptionRu }
    fun localizedMechanics(lang: String): String = if (lang == "ru") mechanicsRu.ifBlank { mechanicsEn } else mechanicsEn.ifBlank { mechanicsRu }
    fun localizedTactics(lang: String): String = if (lang == "ru") tacticsRu.ifBlank { tacticsEn } else tacticsEn.ifBlank { tacticsRu }
}

@Serializable
data class PromoCodeRecord(
    val code: String,
    val rewards: List<String> = emptyList(),
    val status: String = "active",
)

data class LoadedDataset(
    val manifest: ManifestRecord = ManifestRecord(),
    val config: AppConfigRecord = AppConfigRecord(),
    val charactersRu: List<CharacterRecord> = emptyList(),
    val charactersEn: List<CharacterRecord> = emptyList(),
    val weaponsRu: List<WeaponRecord> = emptyList(),
    val weaponsEn: List<WeaponRecord> = emptyList(),
    val materials: Map<String, MaterialRecord> = emptyMap(),
    val dungeons: DungeonsDataset = DungeonsDataset(),
    val kqmGuides: Map<String, KqmGuideRecord> = emptyMap(),
    val bosses: List<BossGuideRecord> = emptyList(),
    val promoCodes: List<PromoCodeRecord> = emptyList(),
) {
    fun characters(lang: String, showBeta: Boolean): List<CharacterRecord> {
        val list = if (lang == "ru") charactersRu else charactersEn
        return if (showBeta) list else list.filter { !it.beta }
    }

    fun weapons(lang: String, showBeta: Boolean): List<WeaponRecord> {
        val list = if (lang == "ru") weaponsRu else weaponsEn
        return if (showBeta) list else list.filter { !it.beta }
    }
}
