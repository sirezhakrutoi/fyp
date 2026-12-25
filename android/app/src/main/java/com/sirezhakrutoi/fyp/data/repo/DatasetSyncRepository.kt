package com.sirezhakrutoi.fyp.data.repo

import android.content.Context
import com.sirezhakrutoi.fyp.BuildConfig
import com.sirezhakrutoi.fyp.data.model.AppConfigRecord
import com.sirezhakrutoi.fyp.data.model.ArtifactSetRecord
import com.sirezhakrutoi.fyp.data.model.BossGuideRecord
import com.sirezhakrutoi.fyp.data.model.CharacterRecord
import com.sirezhakrutoi.fyp.data.model.DungeonsDataset
import com.sirezhakrutoi.fyp.data.model.KqmGuideRecord
import com.sirezhakrutoi.fyp.data.model.LoadedDataset
import com.sirezhakrutoi.fyp.data.model.ManifestRecord
import com.sirezhakrutoi.fyp.data.model.MaterialRecord
import com.sirezhakrutoi.fyp.data.model.PromoCodeRecord
import com.sirezhakrutoi.fyp.data.model.WeaponRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Loads FYP datasets from on-device cache (seeded from assets/seed/ on first launch or whenever
 * a newer app release bundles a fresher seed schema/timestamp) and syncs strictly from the
 * dedicated `data` branch on GitHub:
 *   https://raw.githubusercontent.com/sirezhakrutoi/fyp/data/generated/
 * plus direct live refresh of promo codes from hoyo-codes.seria.moe.
 */
class DatasetSyncRepository(private val context: Context) {

    companion object {
        const val REMOTE_DATA_BASE = "https://raw.githubusercontent.com/sirezhakrutoi/fyp/data/generated"
        const val PROMO_LIVE_URL = "https://hoyo-codes.seria.moe/codes?game=genshin"
        private val DATASET_FILES = listOf(
            "manifest.json",
            "config.json",
            "characters_ru.json",
            "characters_en.json",
            "weapons_ru.json",
            "weapons_en.json",
            "artifacts.json",
            "materials.json",
            "dungeons.json",
            "kqm_guides.json",
            "bosses.json",
            "promo_codes.json",
        )
    }

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private val cacheDir: File
        get() = File(context.filesDir, "dataset_cache").apply { if (!exists()) mkdirs() }

    /**
     * Returns true on first launch OR after upgrading to a newer FYP APK whose bundled seed
     * has a newer schema/timestamp or additional files (e.g. artifacts.json).
     */
    fun needsInitialSeedUnpack(): Boolean {
        if (DATASET_FILES.any { !File(cacheDir, it).exists() }) return true
        val cachedManifest = runCatching {
            json.decodeFromString<ManifestRecord>(File(cacheDir, "manifest.json").readText(Charsets.UTF_8))
        }.getOrNull() ?: return true
        val seedManifest = runCatching {
            val raw = context.assets.open("seed/manifest.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            json.decodeFromString<ManifestRecord>(raw)
        }.getOrNull() ?: return false
        return seedManifest.schemaVersion > cachedManifest.schemaVersion ||
            seedManifest.generatedAt > cachedManifest.generatedAt
    }

    suspend fun unpackSeedIfNeeded(onProgress: (Float, String) -> Unit = { _, _ -> }): Boolean = withContext(Dispatchers.IO) {
        if (!needsInitialSeedUnpack()) return@withContext false
        val total = DATASET_FILES.size.toFloat()
        DATASET_FILES.forEachIndexed { idx, fileName ->
            onProgress((idx + 0.3f) / total, fileName)
            runCatching {
                context.assets.open("seed/$fileName").use { input ->
                    File(cacheDir, fileName).outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
            }
            onProgress((idx + 1f) / total, fileName)
        }
        true
    }

    private fun readAssetSeedText(name: String): String =
        runCatching {
            context.assets.open("seed/$name").bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrDefault("")

    private inline fun <reified T> decodeOrSeedFallback(
        name: String,
        defaultValue: T,
        isEmptyCheck: (T) -> Boolean = { false },
    ): T {
        val cachedFile = File(cacheDir, name)
        if (cachedFile.exists()) {
            val fromCache = runCatching {
                json.decodeFromString<T>(cachedFile.readText(Charsets.UTF_8))
            }.getOrNull()
            if (fromCache != null && !isEmptyCheck(fromCache)) return fromCache
        }
        // Cache missing, corrupted, or unexpectedly empty -> recover transparently from bundled APK seed!
        val seedRaw = readAssetSeedText(name)
        if (seedRaw.isNotBlank()) {
            val fromSeed = runCatching { json.decodeFromString<T>(seedRaw) }.getOrNull()
            if (fromSeed != null) {
                runCatching { cachedFile.writeText(seedRaw, Charsets.UTF_8) }
                return fromSeed
            }
        }
        return defaultValue
    }

    suspend fun loadCachedDataset(onProgress: (Float, String) -> Unit = { _, _ -> }): LoadedDataset = withContext(Dispatchers.IO) {
        if (needsInitialSeedUnpack()) {
            unpackSeedIfNeeded(onProgress)
        }

        onProgress(0.15f, "manifest.json")
        val manifest = decodeOrSeedFallback("manifest.json", ManifestRecord())
        val config = decodeOrSeedFallback("config.json", AppConfigRecord())

        onProgress(0.35f, "characters")
        val charsRu = decodeOrSeedFallback("characters_ru.json", emptyList<CharacterRecord>()) { it.isEmpty() }
        val charsEn = decodeOrSeedFallback("characters_en.json", emptyList<CharacterRecord>()) { it.isEmpty() }

        onProgress(0.55f, "weapons & artifacts")
        val weaponsRu = decodeOrSeedFallback("weapons_ru.json", emptyList<WeaponRecord>()) { it.isEmpty() }
        val weaponsEn = decodeOrSeedFallback("weapons_en.json", emptyList<WeaponRecord>()) { it.isEmpty() }
        val artifacts = decodeOrSeedFallback("artifacts.json", emptyList<ArtifactSetRecord>()) { it.isEmpty() }

        onProgress(0.75f, "materials & dungeons")
        val materials = decodeOrSeedFallback("materials.json", emptyMap<String, MaterialRecord>()) { it.isEmpty() }
        val dungeons = decodeOrSeedFallback("dungeons.json", DungeonsDataset())

        onProgress(0.90f, "kqm & bosses")
        val kqm = decodeOrSeedFallback("kqm_guides.json", emptyMap<String, KqmGuideRecord>())
        val bosses = decodeOrSeedFallback("bosses.json", emptyList<BossGuideRecord>()) { it.isEmpty() }
        val promos = decodeOrSeedFallback("promo_codes.json", emptyList<PromoCodeRecord>())

        onProgress(1f, "done")
        LoadedDataset(
            manifest = manifest,
            config = config,
            charactersRu = charsRu,
            charactersEn = charsEn,
            weaponsRu = weaponsRu,
            weaponsEn = weaponsEn,
            artifactSets = artifacts,
            materials = materials,
            dungeons = dungeons,
            kqmGuides = kqm,
            bosses = bosses,
            promoCodes = promos,
        )
    }

    /**
     * Pulls latest dataset directly from `sirezhakrutoi/fyp` orphan branch `data/generated/`.
     * Downloads & validates JSON into a staging directory first and swaps atomically so a mid-sync
     * or truncated network error never corrupts local cached data.
     */
    suspend fun syncFromRemote(onProgress: (Float, String) -> Unit): Result<LoadedDataset> = withContext(Dispatchers.IO) {
        runCatching {
            val stagingDir = File(context.filesDir, "dataset_staging").apply {
                deleteRecursively()
                mkdirs()
            }
            val total = DATASET_FILES.size.toFloat()
            DATASET_FILES.forEachIndexed { idx, fileName ->
                onProgress(idx / total, fileName)
                val req = Request.Builder()
                    .url("$REMOTE_DATA_BASE/$fileName")
                    .header("User-Agent", "FYP-Android/${BuildConfig.VERSION_NAME}")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        error("HTTP ${resp.code} при загрузке $fileName")
                    }
                    val body = resp.body?.string() ?: error("Пустой ответ для $fileName")
                    // Validate JSON syntax before accepting into staging!
                    runCatching { json.parseToJsonElement(body) }
                        .getOrElse { error("Повреждённый JSON в $fileName") }
                    File(stagingDir, fileName).writeText(body, Charsets.UTF_8)
                }
                onProgress((idx + 0.85f) / total, fileName)
            }
            DATASET_FILES.forEach { fileName ->
                File(stagingDir, fileName).copyTo(File(cacheDir, fileName), overwrite = true)
            }
            stagingDir.deleteRecursively()
            loadCachedDataset(onProgress)
        }
    }

    @Serializable
    private data class HoyoCodesEnvelope(
        val codes: List<HoyoCodeItem> = emptyList(),
    )

    @Serializable
    private data class HoyoCodeItem(
        val code: String = "",
        val rewards: List<String> = emptyList(),
    )

    suspend fun refreshPromoCodesLive(): Result<List<PromoCodeRecord>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(PROMO_LIVE_URL)
                .header("User-Agent", "FYP-Android/${BuildConfig.VERSION_NAME}")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val raw = resp.body?.string().orEmpty()
                val parsed = json.decodeFromString<HoyoCodesEnvelope>(raw)
                val list = parsed.codes
                    .filter { it.code.isNotBlank() }
                    .map { PromoCodeRecord(code = it.code.trim().uppercase(), rewards = it.rewards, status = "active") }
                if (list.isNotEmpty()) {
                    File(cacheDir, "promo_codes.json").writeText(
                        json.encodeToString(kotlinx.serialization.builtins.ListSerializer(PromoCodeRecord.serializer()), list),
                        Charsets.UTF_8,
                    )
                }
                list
            }
        }
    }

    fun readBundledSkillFile(fileName: String): String {
        return runCatching {
            context.assets.open("skill/$fileName").bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrDefault("")
    }
}
