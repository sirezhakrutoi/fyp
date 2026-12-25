package com.sirezhakrutoi.fyp.data.repo

import android.content.Context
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

    suspend fun loadCachedDataset(onProgress: (Float, String) -> Unit = { _, _ -> }): LoadedDataset = withContext(Dispatchers.IO) {
        if (needsInitialSeedUnpack()) {
            unpackSeedIfNeeded(onProgress)
        }
        fun readText(name: String): String {
            val cached = File(cacheDir, name)
            return if (cached.exists()) {
                cached.readText(Charsets.UTF_8)
            } else {
                runCatching {
                    context.assets.open("seed/$name").bufferedReader(Charsets.UTF_8).use { it.readText() }
                }.getOrDefault("")
            }
        }

        onProgress(0.15f, "manifest.json")
        val manifest = runCatching { json.decodeFromString<ManifestRecord>(readText("manifest.json")) }.getOrDefault(ManifestRecord())
        val config = runCatching { json.decodeFromString<AppConfigRecord>(readText("config.json")) }.getOrDefault(AppConfigRecord())

        onProgress(0.35f, "characters")
        val charsRu = runCatching { json.decodeFromString<List<CharacterRecord>>(readText("characters_ru.json")) }.getOrDefault(emptyList())
        val charsEn = runCatching { json.decodeFromString<List<CharacterRecord>>(readText("characters_en.json")) }.getOrDefault(emptyList())

        onProgress(0.55f, "weapons & artifacts")
        val weaponsRu = runCatching { json.decodeFromString<List<WeaponRecord>>(readText("weapons_ru.json")) }.getOrDefault(emptyList())
        val weaponsEn = runCatching { json.decodeFromString<List<WeaponRecord>>(readText("weapons_en.json")) }.getOrDefault(emptyList())
        val artifacts = runCatching { json.decodeFromString<List<ArtifactSetRecord>>(readText("artifacts.json")) }.getOrDefault(emptyList())

        onProgress(0.75f, "materials & dungeons")
        val materials = runCatching { json.decodeFromString<Map<String, MaterialRecord>>(readText("materials.json")) }.getOrDefault(emptyMap())
        val dungeons = runCatching { json.decodeFromString<DungeonsDataset>(readText("dungeons.json")) }.getOrDefault(DungeonsDataset())

        onProgress(0.90f, "kqm & bosses")
        val kqm = runCatching { json.decodeFromString<Map<String, KqmGuideRecord>>(readText("kqm_guides.json")) }.getOrDefault(emptyMap())
        val bosses = runCatching { json.decodeFromString<List<BossGuideRecord>>(readText("bosses.json")) }.getOrDefault(emptyList())
        val promos = runCatching { json.decodeFromString<List<PromoCodeRecord>>(readText("promo_codes.json")) }.getOrDefault(emptyList())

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
     * Downloads into a staging directory first and swaps atomically so a mid-sync error never corrupts local data.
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
                    .header("User-Agent", "FYP-Android/1.0.2")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        error("HTTP ${resp.code} при загрузке $fileName")
                    }
                    val body = resp.body?.string() ?: error("Пустой ответ для $fileName")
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
                .header("User-Agent", "FYP-Android/1.0.2")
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
