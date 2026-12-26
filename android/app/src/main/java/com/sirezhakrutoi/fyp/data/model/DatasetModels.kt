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
    val isBetaNew: Boolean = false,
)

@Serializable
data class ConstellationEntry(
    val index: Int,
    val name: String = "",
    val description: String = "",
    val icon: String = "",
    val extraTalentIndex: Int? = null,
    val isBetaNew: Boolean = false,
)

@Serializable
data class DictionaryTerm(
    val id: String,
    val name: String,
    val description: String,
    val scope: String = "both", // talent, constellation, both
    val isBetaNew: Boolean = false,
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
    val hasBetaBuffs: Boolean = false,
    val betaVersion: String? = null,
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
    val betaTalents: List<TalentEntry> = emptyList(),
    val betaConstellations: List<ConstellationEntry> = emptyList(),
    val betaDictionary: List<DictionaryTerm> = emptyList(),
) {
    fun effectiveTalents(showBeta: Boolean): List<TalentEntry> =
        if (showBeta && betaTalents.isNotEmpty()) betaTalents else talents

    fun effectiveConstellations(showBeta: Boolean): List<ConstellationEntry> =
        if (showBeta && betaConstellations.isNotEmpty()) betaConstellations else constellations

    fun effectiveDictionary(showBeta: Boolean): List<DictionaryTerm> =
        if (showBeta && betaDictionary.isNotEmpty()) betaDictionary else dictionary

    /** Returns a CharacterRecord view with beta kit substituted when showBeta is true. */
    fun withEffectiveKit(showBeta: Boolean): CharacterRecord =
        if (!showBeta || (!hasBetaBuffs && betaTalents.isEmpty() && betaConstellations.isEmpty())) {
            this
        } else {
            copy(
                talents = effectiveTalents(true),
                constellations = effectiveConstellations(true),
                dictionary = effectiveDictionary(true),
            )
        }
}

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
data class ArtifactSetRecord(
    val id: String,
    val goodKey: String = "",
    val nameRu: String = "",
    val nameEn: String = "",
    val maxRarity: Int = 5,
    val iconUrl: String = "",
    val bonus2Ru: String = "",
    val bonus4Ru: String = "",
    val bonus2En: String = "",
    val bonus4En: String = "",
) {
    fun localizedName(lang: String): String = if (lang == "ru") nameRu.ifBlank { nameEn } else nameEn.ifBlank { nameRu }
    fun localizedBonus2(lang: String): String = if (lang == "ru") bonus2Ru.ifBlank { bonus2En } else bonus2En.ifBlank { bonus2Ru }
    fun localizedBonus4(lang: String): String = if (lang == "ru") bonus4Ru.ifBlank { bonus4En } else bonus4En.ifBlank { bonus4Ru }
}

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
data class KqmNamedItem(
    val title: String,
    val details: String = "",
    val tag: String = "",
    val rotation: String = "",
    val matchedId: String? = null,
)

@Serializable
data class KqmStatBuild(
    val label: String = "",
    val sands: String = "",
    val goblet: String = "",
    val circlet: String = "",
    val substats: String = "",
    val notes: String = "",
)

@Serializable
data class KqmArtifactSetItem(
    val title: String,
    val piecesLabel: String = "",
    val setIds: List<String> = emptyList(),
    val details: String = "",
)

@Serializable
data class KqmWeaponItem(
    val title: String,
    val weaponIds: List<String> = emptyList(),
    val details: String = "",
)

@Serializable
data class KqmTeamSlot(
    val label: String,
    val characterId: String? = null,
    val altCharacterIds: List<String> = emptyList(),
    val isFlex: Boolean = false,
    val flexElement: String = "",
    val note: String = "",
)

@Serializable
data class KqmRotation(
    val label: String = "",
    val steps: String = "",
    val footnotes: List<String> = emptyList(),
)

@Serializable
data class KqmTeamItem(
    val title: String,
    val archetype: String = "",
    val isTemplate: Boolean = false,
    val slots: List<KqmTeamSlot> = emptyList(),
    val rotations: List<KqmRotation> = emptyList(),
    val details: String = "",
)

@Serializable
data class KqmGraphic(
    val url: String,
    val caption: String = "",
    val kind: String = "infographic", // "infographic" | "chart"
)

@Serializable
data class KqmBuild(
    val name: String = "",
    val statBuilds: List<KqmStatBuild> = emptyList(),
    val erItems: List<KqmNamedItem> = emptyList(),
    val erNotes: String = "",
    val artifactSets: List<KqmArtifactSetItem> = emptyList(),
    val weapons: List<KqmWeaponItem> = emptyList(),
    val teams: List<KqmTeamItem> = emptyList(),
)

@Serializable
data class KqmGuideRecord(
    val characterId: String,
    val slug: String,
    val url: String,
    val title: String,
    val guideType: String = "quick",       // "quick" | "extended_only"
    val updatedVersion: String? = null,
    val fallbackTier: Int = 1,
    val infographicUrl: String? = null,
    val graphics: List<KqmGraphic> = emptyList(),
    val pros: List<String> = emptyList(),
    val cons: List<String> = emptyList(),
    val playstyles: List<KqmNamedItem> = emptyList(),
    val talentPriority: String = "",
    val combosList: List<KqmNamedItem> = emptyList(),
    val constellationsList: List<KqmNamedItem> = emptyList(),
    val erItems: List<KqmNamedItem> = emptyList(),
    val erNotes: String = "",
    // Multi-build structured v3 KQM content (single-build guides hold 1 build; multi-build guides hold 2–4)
    val builds: List<KqmBuild> = emptyList(),
    val extraSections: List<RawKqmSection> = emptyList(),
    // Flat matched IDs used by Planner KQM-first pickers
    val recommendedWeaponIds: List<String> = emptyList(),
    val recommendedArtifactSetIds: List<String> = emptyList(),
    // Backward-compatible legacy fields (kept optional with defaults so older caches decode cleanly)
    val erRequirements: String = "",
    val artifactStats: String = "",
    val artifactSets: List<String> = emptyList(),
    val weapons: List<String> = emptyList(),
    val teams: List<String> = emptyList(),
    val combos: String = "",
    val mainStatsSlots: Map<String, String> = emptyMap(),
    val substatsPriority: String = "",
    val artifactSetItems: List<KqmNamedItem> = emptyList(),
    val weaponItems: List<KqmNamedItem> = emptyList(),
    val teamItems: List<KqmNamedItem> = emptyList(),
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
    val immunities: List<String> = emptyList(),
    val mechanicsRu: String = "",
    val mechanicsEn: String = "",
    val tacticsRu: String = "",
    val tacticsEn: String = "",
    val wikiUrlEn: String = "",
    val wikiUrlRu: String = "",
    val dropMaterialIds: List<String> = emptyList(),
    val characterIds: List<String> = emptyList(),
) {
    fun localizedName(lang: String): String = if (lang == "ru") nameRu.ifBlank { nameEn } else nameEn.ifBlank { nameRu }
    fun localizedDesc(lang: String): String = if (lang == "ru") descriptionRu.ifBlank { descriptionEn } else descriptionEn.ifBlank { descriptionRu }
    fun localizedMechanics(lang: String): String = if (lang == "ru") mechanicsRu.ifBlank { mechanicsEn } else mechanicsEn.ifBlank { mechanicsRu }
    fun localizedTactics(lang: String): String = if (lang == "ru") tacticsRu.ifBlank { tacticsEn } else tacticsEn.ifBlank { tacticsRu }
    fun localizedWikiUrl(lang: String): String = if (lang == "ru") wikiUrlRu.ifBlank { wikiUrlEn } else wikiUrlEn.ifBlank { wikiUrlRu }

    fun localizedRegion(lang: String): String {
        val raw = region.trim()
        if (raw.isBlank()) return ""
        if (lang != "ru") return raw
        return when (raw.lowercase()) {
            "mondstadt" -> "Мондштадт"
            "liyue" -> "Ли Юэ"
            "inazuma" -> "Инадзума"
            "sumeru" -> "Сумеру"
            "fontaine" -> "Фонтейн"
            "natlan" -> "Натлан"
            "nod-krai" -> "Нод-Край"
            "temple of space" -> "Храм Пространства"
            "snezhnaya" -> "Снежная"
            "enkanomiya" -> "Энканомия"
            "the chasm" -> "Разлом"
            "sea of bygone eras" -> "Море древности"
            else -> raw
        }
    }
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
    val artifactSets: List<ArtifactSetRecord> = emptyList(),
    val materials: Map<String, MaterialRecord> = emptyMap(),
    val dungeons: DungeonsDataset = DungeonsDataset(),
    val kqmGuides: Map<String, KqmGuideRecord> = emptyMap(),
    val bosses: List<BossGuideRecord> = emptyList(),
    val promoCodes: List<PromoCodeRecord> = emptyList(),
) {
    fun characters(lang: String, showBeta: Boolean): List<CharacterRecord> {
        val primary = if (lang == "ru") charactersRu else charactersEn
        val fallback = if (lang == "ru") charactersEn else charactersRu
        val merged = if (fallback.size > primary.size) {
            val seen = primary.mapTo(HashSet()) { it.id }
            primary + fallback.filter { it.id !in seen }
        } else {
            primary
        }
        return if (showBeta) merged else merged.filter { !it.beta }
    }

    fun weapons(lang: String, showBeta: Boolean): List<WeaponRecord> {
        val primary = if (lang == "ru") weaponsRu else weaponsEn
        val fallback = if (lang == "ru") weaponsEn else weaponsRu
        val merged = if (fallback.size > primary.size) {
            val seen = primary.mapTo(HashSet()) { it.id }
            primary + fallback.filter { it.id !in seen }
        } else {
            primary
        }
        return if (showBeta) merged else merged.filter { !it.beta }
    }

    fun artifactSetById(id: String?): ArtifactSetRecord? =
        if (id.isNullOrBlank()) null else artifactSets.firstOrNull { it.id == id || it.goodKey.equals(id, true) }

    /**
     * Resolves the exact World or Weekly Boss in Archive that drops [materialId].
     * Strictly scoped to `boss` and `weekly` material categories so shared elemental gems don't mislink.
     */
    fun findBossByMaterialId(materialId: String): BossGuideRecord? {
        val mat = materials[materialId]
        val cat = mat?.category
        if (cat != null && cat !in setOf("boss", "weekly")) return null
        val preferredBossCat = when (cat) {
            "weekly" -> "weekly"
            "boss" -> "world"
            else -> null
        }
        return bosses.firstOrNull { b ->
            (preferredBossCat == null || b.category == preferredBossCat) && materialId in b.dropMaterialIds
        } ?: bosses.firstOrNull { b ->
            b.category in setOf("weekly", "world") && materialId in b.dropMaterialIds
        }
    }

    /** Stable global boss key for Weekly Boss lock table (falls back safely to "mat:<id>" if boss isn't in DB). */
    fun weeklyBossKeyForMaterial(materialId: String): String =
        findBossByMaterialId(materialId)?.id ?: "mat:$materialId"
}
