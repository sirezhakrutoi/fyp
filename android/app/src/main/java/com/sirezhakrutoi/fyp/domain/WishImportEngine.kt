package com.sirezhakrutoi.fyp.domain

import com.sirezhakrutoi.fyp.data.local.BannerPityStateEntity
import com.sirezhakrutoi.fyp.data.local.WishRecordEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.time.Instant
import java.util.concurrent.TimeUnit

data class WishImportResult(
    val mergedRecords: List<WishRecordEntity>,
    val updatedStates: List<BannerPityStateEntity>,
    val newAddedCount: Int,
    val sourceLabel: String,
)

/**
 * Wish Tracker import/export engine:
 *  - Extracts temporary `getGachaLog` URL (lives in RAM ONLY, never persisted or included in backups).
 *  - Fetches paginated history across all 5 banners (301, 302, 200, 500, 100).
 *  - Imports AND exports Paimon.moe JSON and UIGF v3 / v4 JSON.
 *  - Deduplicates by wish ID and recalculates pity + Capturing Radiance via CapturingRadianceEngine.
 */
object WishImportEngine {

    const val POWERSHELL_PC_COMMAND =
        "Set-ExecutionPolicy Bypass -Scope Process -Force; [System.Net.ServicePointManager]::SecurityProtocol = [System.Net.ServicePointManager]::SecurityProtocol -bor 3072; iex \"&{\$((New-Object System.Net.WebClient).DownloadString('https://gist.githubusercontent.com/MadeBaruna/1d75c1d37d19eca71591ec8a31178235/raw/getlink.ps1'))}\""

    private val json = Json { ignoreUnknownKeys = true; isLenient = true; prettyPrint = true }

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    /** Auto-detects a valid HoYo getGachaLog URL containing authkey from clipboard or shared text. */
    fun extractAuthkeyUrl(text: String?): String? {
        if (text.isNullOrBlank()) return null
        val regex = Regex("""https?://[^\s"'<>]+getGachaLog\?[^\s"'<>]+authkey=[^\s"'<>]+""", RegexOption.IGNORE_CASE)
        val match = regex.find(text)?.value ?: return null
        val parsed = match.toHttpUrlOrNull() ?: return null
        return if (!parsed.queryParameter("authkey").isNullOrBlank()) match else null
    }

    fun normalizeBannerType(rawGachaType: String): String = when (rawGachaType.trim()) {
        "400", "301", "character-event", "character" -> CapturingRadianceEngine.BANNER_EVENT
        "302", "weapon-event", "weapon" -> CapturingRadianceEngine.BANNER_WEAPON
        "200", "standard" -> CapturingRadianceEngine.BANNER_STANDARD
        "500", "chronicled" -> CapturingRadianceEngine.BANNER_CHRONICLED
        "100", "beginners", "novice" -> CapturingRadianceEngine.BANNER_NOVICE
        else -> CapturingRadianceEngine.BANNER_EVENT
    }

    @Serializable
    private data class GachaApiResponse(
        val retcode: Int = 0,
        val message: String = "",
        val data: GachaApiData? = null,
    )

    @Serializable
    private data class GachaApiData(
        val list: List<GachaApiEntry> = emptyList(),
    )

    @Serializable
    private data class GachaApiEntry(
        val id: String = "",
        val gacha_type: String = "301",
        val name: String = "",
        val item_type: String = "",
        val rank_type: String = "3",
        val time: String = "",
    )

    /**
     * Live fetch using temporary authkey URL (kept purely in local variable RAM, never logged or saved).
     */
    suspend fun fetchFromAuthkeyUrl(
        rawUrl: String,
        existingRecords: List<WishRecordEntity>,
        standard5StarNamesLower: Set<String>,
        onProgress: (String) -> Unit = {},
    ): Result<WishImportResult> = withContext(Dispatchers.IO) {
        runCatching {
            val baseHttpUrl = rawUrl.toHttpUrlOrNull() ?: error("Некорректная ссылка getGachaLog")
            require(!baseHttpUrl.queryParameter("authkey").isNullOrBlank()) { "В ссылке отсутствует параметр authkey" }

            val banners = listOf(
                CapturingRadianceEngine.BANNER_EVENT to "Ивентовый",
                CapturingRadianceEngine.BANNER_WEAPON to "Оружейный",
                CapturingRadianceEngine.BANNER_STANDARD to "Стандарт",
                CapturingRadianceEngine.BANNER_CHRONICLED to "Хроник",
                CapturingRadianceEngine.BANNER_NOVICE to "Новичка",
            )
            val fetched = mutableListOf<WishRecordEntity>()

            for ((bannerType, label) in banners) {
                var endId = "0"
                var page = 1
                while (page <= 150) {
                    onProgress("$label — стр. $page")
                    val reqUrl = baseHttpUrl.newBuilder()
                        .setQueryParameter("gacha_type", bannerType)
                        .setQueryParameter("page", page.toString())
                        .setQueryParameter("size", "20")
                        .setQueryParameter("end_id", endId)
                        .build()

                    val req = Request.Builder().url(reqUrl).get().build()
                    val respText = client.newCall(req).execute().use { r ->
                        if (!r.isSuccessful) error("HTTP ${r.code}")
                        r.body?.string().orEmpty()
                    }
                    val parsed = json.decodeFromString<GachaApiResponse>(respText)
                    if (parsed.retcode == -101) error("Срок действия временной ссылки истёк (~24 ч). Получите свежую ссылку в игре.")
                    if (parsed.retcode == -110) {
                        delay(1200)
                        continue
                    }
                    if (parsed.retcode != 0) error("Ошибка HoYoverse (${parsed.retcode}): ${parsed.message}")

                    val entries = parsed.data?.list.orEmpty()
                    if (entries.isEmpty()) break

                    for (e in entries) {
                        if (e.id.isBlank()) continue
                        fetched.add(
                            WishRecordEntity(
                                id = e.id,
                                bannerType = normalizeBannerType(e.gacha_type),
                                gachaType = e.gacha_type,
                                itemName = e.name,
                                itemType = e.item_type,
                                rarity = e.rank_type.toIntOrNull() ?: 3,
                                time = e.time,
                                manual = false,
                            ),
                        )
                    }
                    endId = entries.last().id
                    if (entries.size < 20) break
                    page++
                    delay(350)
                }
            }
            mergeAndRecalculate(existingRecords, fetched, standard5StarNamesLower, "HoYo getGachaLog")
        }
    }

    /**
     * Parses BOTH Paimon.moe JSON backups and UIGF v2 / v3 / v4 JSON files.
     */
    fun importFromJson(
        rawJson: String,
        existingRecords: List<WishRecordEntity>,
        standard5StarNamesLower: Set<String>,
    ): Result<WishImportResult> = runCatching {
        val root = json.parseToJsonElement(rawJson).jsonObject
        val imported = mutableListOf<WishRecordEntity>()
        var sourceLabel = "JSON"

        // Case 1: UIGF v4 (`hk4e` array with nested `list`)
        val hk4e = root["hk4e"] as? JsonArray
        if (hk4e != null) {
            sourceLabel = "UIGF v4"
            for (acc in hk4e) {
                val list = (acc as? JsonObject)?.get("list") as? JsonArray ?: continue
                parseUigfList(list, imported)
            }
        }

        // Case 2: UIGF v2/v3 (`info` + top-level `list`)
        val topList = root["list"] as? JsonArray
        if (imported.isEmpty() && topList != null) {
            sourceLabel = "UIGF v3"
            parseUigfList(topList, imported)
        }

        // Case 3: Paimon.moe backup JSON (keys like `wish-counter-character-event`, `wish-counter-weapon-event`, etc.)
        if (imported.isEmpty()) {
            val paimonMap = mapOf(
                "wish-counter-character-event" to CapturingRadianceEngine.BANNER_EVENT,
                "wish-counter-weapon-event" to CapturingRadianceEngine.BANNER_WEAPON,
                "wish-counter-standard" to CapturingRadianceEngine.BANNER_STANDARD,
                "wish-counter-chronicled" to CapturingRadianceEngine.BANNER_CHRONICLED,
                "wish-counter-beginners" to CapturingRadianceEngine.BANNER_NOVICE,
            )
            var foundPaimon = false
            for ((key, bannerType) in paimonMap) {
                val block = root[key] as? JsonObject ?: continue
                val pulls = block["pulls"] as? JsonArray ?: continue
                foundPaimon = true
                pulls.forEachIndexed { idx, el ->
                    val obj = el as? JsonObject ?: return@forEachIndexed
                    val rawId = obj["id"]?.jsonPrimitive?.content?.trim().orEmpty()
                    val name = obj["name"]?.jsonPrimitive?.content
                        ?: rawId.ifBlank { "Unknown" }
                    val time = obj["time"]?.jsonPrimitive?.content.orEmpty()
                    // Paimon.moe often stores item slug (e.g. "cool_steel") in "id" instead of a unique gacha ID;
                    // only trust rawId as unique if it looks like a numeric HoYo log ID (15+ digits).
                    val id = if (rawId.length >= 15 && rawId.all { it.isDigit() }) {
                        rawId
                    } else {
                        "pm_${bannerType}_${time}_${rawId.ifBlank { name }}_$idx"
                    }
                    val type = obj["type"]?.jsonPrimitive?.content.orEmpty()
                    val rarity = obj["rarity"]?.jsonPrimitive?.intOrNull
                        ?: (if (type.equals("character", true) && obj["pity"]?.jsonPrimitive?.intOrNull ?: 0 > 10) 5 else 3)
                    imported.add(
                        WishRecordEntity(
                            id = id,
                            bannerType = bannerType,
                            gachaType = bannerType,
                            itemName = name,
                            itemType = if (type.equals("weapon", true)) "Weapon" else "Character",
                            rarity = rarity.coerceIn(3, 5),
                            time = time,
                            manual = false,
                        ),
                    )
                }
            }
            if (foundPaimon) sourceLabel = "Paimon.moe"
        }

        require(imported.isNotEmpty()) { "Не найдены записи молитв (поддерживаются Paimon.moe .xlsx / JSON и UIGF v3/v4)" }
        mergeAndRecalculate(existingRecords, imported, standard5StarNamesLower, sourceLabel)
    }

    /** Returns true when raw bytes start with a ZIP/OOXML (.xlsx) signature. */
    fun isZipOrXlsxBytes(bytes: ByteArray): Boolean = PaimonXlsxParser.isZipBytes(bytes)

    /**
     * Imports wish history directly from a Paimon.moe Excel export (.xlsx) across all 5 banner sheets
     * and recalculates pity + Capturing Radiance identically to JSON/UIGF imports.
     */
    fun importFromXlsx(
        xlsxBytes: ByteArray,
        existingRecords: List<WishRecordEntity>,
        standard5StarNamesLower: Set<String>,
    ): Result<WishImportResult> = runCatching {
        val imported = PaimonXlsxParser.parse(xlsxBytes)
        mergeAndRecalculate(existingRecords, imported, standard5StarNamesLower, "Paimon.moe Excel (.xlsx)")
    }

    private fun parseUigfList(list: JsonArray, out: MutableList<WishRecordEntity>) {
        list.forEachIndexed { idx, el ->
            val obj = el as? JsonObject ?: return@forEachIndexed
            val rawType = obj["uigf_gacha_type"]?.jsonPrimitive?.content
                ?: obj["gacha_type"]?.jsonPrimitive?.content
                ?: "301"
            val id = obj["id"]?.jsonPrimitive?.content?.ifBlank { null } ?: "uigf_${rawType}_$idx"
            val name = obj["name"]?.jsonPrimitive?.content ?: obj["item_id"]?.jsonPrimitive?.content ?: "Unknown"
            val itemType = obj["item_type"]?.jsonPrimitive?.content ?: "Character"
            val rank = obj["rank_type"]?.jsonPrimitive?.content?.toIntOrNull()
                ?: obj["rank_type"]?.jsonPrimitive?.intOrNull
                ?: 3
            val time = obj["time"]?.jsonPrimitive?.content.orEmpty()
            out.add(
                WishRecordEntity(
                    id = id,
                    bannerType = normalizeBannerType(rawType),
                    gachaType = obj["gacha_type"]?.jsonPrimitive?.content ?: rawType,
                    itemName = name,
                    itemType = itemType,
                    rarity = rank.coerceIn(3, 5),
                    time = time,
                    manual = false,
                ),
            )
        }
    }

    fun mergeAndRecalculate(
        existing: List<WishRecordEntity>,
        incoming: List<WishRecordEntity>,
        standard5StarNamesLower: Set<String>,
        sourceLabel: String,
    ): WishImportResult {
        val byId = LinkedHashMap<String, WishRecordEntity>()
        for (rec in existing) byId[rec.id] = rec
        var added = 0
        for (rec in incoming) {
            if (!byId.containsKey(rec.id)) {
                added++
                byId[rec.id] = rec
            }
        }

        val allBanners = listOf(
            CapturingRadianceEngine.BANNER_EVENT,
            CapturingRadianceEngine.BANNER_WEAPON,
            CapturingRadianceEngine.BANNER_STANDARD,
            CapturingRadianceEngine.BANNER_CHRONICLED,
            CapturingRadianceEngine.BANNER_NOVICE,
        )
        val mergedAnnotated = mutableListOf<WishRecordEntity>()
        val states = mutableListOf<BannerPityStateEntity>()

        for (bt in allBanners) {
            val bannerList = byId.values
                .filter { it.bannerType == bt }
                .sortedWith(compareBy<WishRecordEntity> { it.time }.thenBy { it.id })
            val (state, annotated) = CapturingRadianceEngine.recalculateFromHistory(bt, bannerList, standard5StarNamesLower)
            states.add(state)
            mergedAnnotated.addAll(annotated)
        }

        return WishImportResult(
            mergedRecords = mergedAnnotated,
            updatedStates = states,
            newAddedCount = added,
            sourceLabel = sourceLabel,
        )
    }

    /** Exports wish history in UIGF v4.0 compatible JSON format. */
    fun exportUigfV4(records: List<WishRecordEntity>, uid: String = "000000000", lang: String = "ru"): String {
        val sorted = records.sortedWith(compareBy<WishRecordEntity> { it.time }.thenBy { it.id })
        val obj = buildJsonObject {
            put(
                "info",
                buildJsonObject {
                    put("export_timestamp", Instant.now().epochSecond)
                    put("export_app", "FYP")
                    put("export_app_version", "1.0.3")
                    put("version", "v4.0")
                },
            )
            put(
                "hk4e",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("uid", uid)
                            put("timezone", 0)
                            put("lang", if (lang == "ru") "ru-ru" else "en-us")
                            put(
                                "list",
                                buildJsonArray {
                                    for (r in sorted) {
                                        add(
                                            buildJsonObject {
                                                put("id", r.id)
                                                put("gacha_type", r.gachaType.ifBlank { r.bannerType })
                                                put("uigf_gacha_type", r.bannerType)
                                                put("name", r.itemName)
                                                put("item_type", r.itemType)
                                                put("rank_type", r.rarity.toString())
                                                put("time", r.time)
                                            },
                                        )
                                    }
                                },
                            )
                        },
                    )
                },
            )
        }
        return json.encodeToString(JsonObject.serializer(), obj)
    }

    /** Exports wish history in Paimon.moe compatible JSON format. */
    fun exportPaimonMoeJson(
        records: List<WishRecordEntity>,
        states: Map<String, BannerPityStateEntity>,
    ): String {
        val mapping = listOf(
            CapturingRadianceEngine.BANNER_EVENT to "wish-counter-character-event",
            CapturingRadianceEngine.BANNER_WEAPON to "wish-counter-weapon-event",
            CapturingRadianceEngine.BANNER_STANDARD to "wish-counter-standard",
            CapturingRadianceEngine.BANNER_CHRONICLED to "wish-counter-chronicled",
            CapturingRadianceEngine.BANNER_NOVICE to "wish-counter-beginners",
        )
        val root = buildJsonObject {
            for ((bt, key) in mapping) {
                val pulls = records.filter { it.bannerType == bt }.sortedWith(compareBy<WishRecordEntity> { it.time }.thenBy { it.id })
                val st = states[bt] ?: CapturingRadianceEngine.defaultState(bt)
                put(
                    key,
                    buildJsonObject {
                        put("total", pulls.size)
                        put("legendary", st.pity5)
                        put("rare", st.pity4)
                        put("guaranteed", st.guaranteed)
                        if (bt == CapturingRadianceEngine.BANNER_EVENT) {
                            put("radianceCounter", st.radianceCounter)
                        }
                        if (bt == CapturingRadianceEngine.BANNER_WEAPON || bt == CapturingRadianceEngine.BANNER_CHRONICLED) {
                            put("fatePoints", st.fatePoints)
                        }
                        put(
                            "pulls",
                            buildJsonArray {
                                for (p in pulls) {
                                    add(
                                        buildJsonObject {
                                            put("id", p.id)
                                            put("name", p.itemName)
                                            put("type", p.itemType.lowercase())
                                            put("rarity", p.rarity)
                                            put("time", p.time)
                                            put("pity", p.pity)
                                        },
                                    )
                                }
                            },
                        )
                    },
                )
            }
        }
        return json.encodeToString(JsonObject.serializer(), root)
    }
}
