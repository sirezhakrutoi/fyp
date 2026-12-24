package com.sirezhakrutoi.fyp.domain

import com.sirezhakrutoi.fyp.data.local.AccountArtifactEntity
import com.sirezhakrutoi.fyp.data.local.AccountCharacterEntity
import com.sirezhakrutoi.fyp.data.local.AccountWeaponEntity
import com.sirezhakrutoi.fyp.data.local.InventoryMaterialEntity
import com.sirezhakrutoi.fyp.data.model.CharacterRecord
import com.sirezhakrutoi.fyp.data.model.MaterialRecord
import com.sirezhakrutoi.fyp.data.model.WeaponRecord
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.UUID

data class GoodImportReport(
    val formatVersion: Int,
    val source: String,
    val materialsImported: Int,
    val charactersImported: Int,
    val weaponsImported: Int,
    val artifactsImported: Int,
    val unmappedMaterials: List<String>,
    val unmappedCharacters: List<String>,
    val unmappedWeapons: List<String>,
    val travelerMissing: Boolean,
) {
    val totalUnmapped: Int get() = unmappedMaterials.size + unmappedCharacters.size + unmappedWeapons.size
}

data class GoodImportOutcome(
    val materials: List<InventoryMaterialEntity>,
    val characters: List<AccountCharacterEntity>,
    val weapons: List<AccountWeaponEntity>,
    val artifacts: List<AccountArtifactEntity>,
    val report: GoodImportReport,
)

/**
 * Parses GOOD (Genshin Open Object Description) v1/v2/v3 JSON exports:
 *  - materials, characters, weapons, AND artifacts (AccountArtifactEntity).
 *  - Never silently drops unknown keys: lists all unrecognized keys in GoodImportReport.
 *  - Detects whether Traveler is missing (e.g. Inventory Kamera Cyrillic name bug) so
 *    FYP can automatically prompt the Traveler Setup Wizard.
 */
object GoodImportEngine {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private fun normKey(raw: String): String =
        raw.replace(Regex("[^A-Za-z0-9]"), "").lowercase()

    fun parse(
        rawJson: String,
        charactersCatalog: List<CharacterRecord>,
        weaponsCatalog: List<WeaponRecord>,
        materialsCatalog: Map<String, MaterialRecord>,
    ): Result<GoodImportOutcome> = runCatching {
        val root = json.parseToJsonElement(rawJson).jsonObject
        val format = root["format"]?.jsonPrimitive?.content.orEmpty()
        require(format.equals("GOOD", ignoreCase = true) || root.containsKey("materials") || root.containsKey("characters") || root.containsKey("artifacts")) {
            "Файл не соответствует формату GOOD"
        }
        val version = root["version"]?.jsonPrimitive?.intOrNull ?: 2
        val source = root["source"]?.jsonPrimitive?.content.orEmpty()

        // Build lookup indices (goodKey normalized + English name normalized)
        val matLookup = HashMap<String, MaterialRecord>()
        for (m in materialsCatalog.values) {
            if (m.goodKey.isNotBlank()) matLookup[normKey(m.goodKey)] = m
            if (m.nameEn.isNotBlank()) matLookup[normKey(m.nameEn)] = m
            matLookup[m.id] = m
        }

        val charLookup = HashMap<String, CharacterRecord>()
        for (c in charactersCatalog) {
            if (c.goodKey.isNotBlank()) charLookup[normKey(c.goodKey)] = c
            if (c.name.isNotBlank()) charLookup[normKey(c.name)] = c
            charLookup[c.id.lowercase()] = c
        }
        // Common GOOD aliases
        val charAliases = mapOf(
            "traveler" to "10000005-anemo",
            "traveleranemo" to "10000005-anemo",
            "travelergeo" to "10000005-geo",
            "travelerelectro" to "10000005-electro",
            "travelerdendro" to "10000005-dendro",
            "travelerhydro" to "10000005-hydro",
            "travelerpyro" to "10000005-pyro",
            "travelercryo" to "10000005-cryo",
            "childe" to "10000033",
            "raiden" to "10000052",
            "raidenshogun" to "10000052",
            "kazuha" to "10000047",
            "ayaka" to "10000002",
            "ayato" to "10000066",
            "kokomi" to "10000054",
            "itto" to "10000057",
            "sara" to "10000056",
            "heizou" to "10000059",
            "shinobu" to "10000065",
            "hutao" to "10000046",
            "mizuki" to "10000109",
        )

        val weaponLookup = HashMap<String, WeaponRecord>()
        for (w in weaponsCatalog) {
            if (w.goodKey.isNotBlank()) weaponLookup[normKey(w.goodKey)] = w
            if (w.name.isNotBlank()) weaponLookup[normKey(w.name)] = w
            weaponLookup[w.id] = w
        }

        // 1. Materials
        val importedMaterials = mutableListOf<InventoryMaterialEntity>()
        val unmappedMaterials = mutableListOf<String>()
        val rawMats = root["materials"] as? JsonObject
        if (rawMats != null) {
            for ((k, v) in rawMats) {
                val count = (v as? JsonPrimitive)?.intOrNull ?: continue
                val matched = matLookup[normKey(k)] ?: matLookup[k]
                if (matched != null) {
                    importedMaterials.add(InventoryMaterialEntity(matched.id, k, count.coerceAtLeast(0)))
                } else {
                    unmappedMaterials.add(k)
                }
            }
        }

        // 2. Characters
        val importedChars = mutableListOf<AccountCharacterEntity>()
        val unmappedChars = mutableListOf<String>()
        var foundTraveler = false
        val rawChars = root["characters"] as? JsonArray
        if (rawChars != null) {
            for (elem in rawChars) {
                val obj = elem as? JsonObject ?: continue
                val key = obj["key"]?.jsonPrimitive?.content.orEmpty()
                if (key.isBlank()) continue
                val nk = normKey(key)
                if (nk.startsWith("traveler")) foundTraveler = true
                val aliasId = charAliases[nk]
                val matchedId = charLookup[nk]?.id ?: aliasId
                if (matchedId != null) {
                    val talentObj = obj["talent"] as? JsonObject
                    importedChars.add(
                        AccountCharacterEntity(
                            characterId = matchedId,
                            goodKey = key,
                            level = obj["level"]?.jsonPrimitive?.intOrNull ?: 1,
                            ascension = obj["ascension"]?.jsonPrimitive?.intOrNull ?: 0,
                            constellation = obj["constellation"]?.jsonPrimitive?.intOrNull ?: 0,
                            talentAuto = talentObj?.get("auto")?.jsonPrimitive?.intOrNull ?: 1,
                            talentSkill = talentObj?.get("skill")?.jsonPrimitive?.intOrNull ?: 1,
                            talentBurst = talentObj?.get("burst")?.jsonPrimitive?.intOrNull ?: 1,
                        ),
                    )
                } else {
                    unmappedChars.add(key)
                }
            }
        }

        // 3. Weapons
        val importedWeapons = mutableListOf<AccountWeaponEntity>()
        val unmappedWeapons = mutableListOf<String>()
        val rawWeapons = root["weapons"] as? JsonArray
        if (rawWeapons != null) {
            rawWeapons.forEachIndexed { index, elem ->
                val obj = elem as? JsonObject ?: return@forEachIndexed
                val key = obj["key"]?.jsonPrimitive?.content.orEmpty()
                if (key.isBlank()) return@forEachIndexed
                val matched = weaponLookup[normKey(key)] ?: weaponLookup[key]
                if (matched != null) {
                    val loc = obj["location"]?.jsonPrimitive?.content.orEmpty()
                    val id = obj["id"]?.jsonPrimitive?.content?.ifBlank { null } ?: "good_w_${index}_${matched.id}"
                    importedWeapons.add(
                        AccountWeaponEntity(
                            id = id,
                            weaponId = matched.id,
                            goodKey = key,
                            level = obj["level"]?.jsonPrimitive?.intOrNull ?: 1,
                            ascension = obj["ascension"]?.jsonPrimitive?.intOrNull ?: 0,
                            refinement = obj["refinement"]?.jsonPrimitive?.intOrNull ?: 1,
                            location = loc,
                            locked = obj["lock"]?.jsonPrimitive?.booleanOrNull ?: false,
                        ),
                    )
                } else {
                    unmappedWeapons.add(key)
                }
            }
        }

        // 4. Artifacts (ALWAYS parsed and stored for Traveler Wizard & future Optimizer!)
        val importedArtifacts = mutableListOf<AccountArtifactEntity>()
        val rawArtifacts = root["artifacts"] as? JsonArray
        if (rawArtifacts != null) {
            rawArtifacts.forEachIndexed { index, elem ->
                val obj = elem as? JsonObject ?: return@forEachIndexed
                val setKey = obj["setKey"]?.jsonPrimitive?.content.orEmpty()
                val slotKey = obj["slotKey"]?.jsonPrimitive?.content.orEmpty().lowercase()
                if (setKey.isBlank() || slotKey.isBlank()) return@forEachIndexed
                val id = obj["id"]?.jsonPrimitive?.content?.ifBlank { null } ?: "good_art_${index}_${UUID.randomUUID().toString().take(8)}"
                val substatsStr = obj["substats"]?.toString() ?: "[]"
                importedArtifacts.add(
                    AccountArtifactEntity(
                        id = id,
                        setKey = setKey,
                        slotKey = slotKey,
                        level = obj["level"]?.jsonPrimitive?.intOrNull ?: 0,
                        rarity = obj["rarity"]?.jsonPrimitive?.intOrNull ?: 5,
                        mainStatKey = obj["mainStatKey"]?.jsonPrimitive?.content.orEmpty(),
                        location = obj["location"]?.jsonPrimitive?.content.orEmpty(),
                        locked = obj["lock"]?.jsonPrimitive?.booleanOrNull ?: false,
                        substatsJson = substatsStr,
                    ),
                )
            }
        }

        val report = GoodImportReport(
            formatVersion = version,
            source = source,
            materialsImported = importedMaterials.size,
            charactersImported = importedChars.size,
            weaponsImported = importedWeapons.size,
            artifactsImported = importedArtifacts.size,
            unmappedMaterials = unmappedMaterials.distinct(),
            unmappedCharacters = unmappedChars.distinct(),
            unmappedWeapons = unmappedWeapons.distinct(),
            travelerMissing = !foundTraveler && (rawChars != null && rawChars.isNotEmpty()),
        )

        GoodImportOutcome(
            materials = importedMaterials,
            characters = importedChars,
            weapons = importedWeapons,
            artifacts = importedArtifacts,
            report = report,
        )
    }
}
