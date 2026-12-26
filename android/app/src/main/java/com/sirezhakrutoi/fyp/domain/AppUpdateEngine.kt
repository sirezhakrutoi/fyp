package com.sirezhakrutoi.fyp.domain

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit

data class AppReleaseInfo(
    val tagName: String,
    val normalizedVersion: String,
    val releaseName: String,
    val changelog: String,
    val htmlUrl: String,
    val apkDownloadUrl: String,
    val apkFileName: String,
    val apkSizeBytes: Long,
)

@Serializable
internal data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<GitHubReleaseAssetDto> = emptyList(),
)

@Serializable
internal data class GitHubReleaseAssetDto(
    val name: String = "",
    @SerialName("browser_download_url") val browserDownloadUrl: String = "",
    val size: Long = 0L,
)

/**
 * Self-contained GitHub Releases update checker & APK downloader for `sirezhakrutoi/fyp`.
 * Pure version/cooldown/JSON functions are separated from network/Android I/O for straightforward unit testing.
 */
object AppUpdateEngine {

    const val LATEST_RELEASE_API_URL = "https://api.github.com/repos/sirezhakrutoi/fyp/releases/latest"
    const val RELEASES_PAGE_URL = "https://github.com/sirezhakrutoi/fyp/releases/latest"
    const val AUTO_CHECK_COOLDOWN_MS = 6L * 60L * 60L * 1000L // 6 hours
    const val UPDATES_CACHE_DIR_NAME = "updates"

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val apiClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val noRedirectClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    private val downloadClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val headingRegex = Regex("^#{1,6}\\s+", RegexOption.MULTILINE)
    private val markdownLinkRegex = Regex("\\[([^\\]]+)]\\(([^)]+)\\)")
    private val extraBlankLinesRegex = Regex("\n{3,}")
    private val safeFileNameCharsRegex = Regex("[^A-Za-z0-9._-]")

    /** Strips leading `v`/`V`, whitespace, and `-debug`/`-beta` suffixes (e.g. `"v1.0.5-debug"` -> `"1.0.5"`). */
    fun normalizeVersion(raw: String): String {
        val trimmed = raw.trim()
        val noPrefix = if (trimmed.startsWith("v", ignoreCase = true)) trimmed.drop(1) else trimmed
        return noPrefix.substringBefore('-').substringBefore('+').trim()
    }

    internal fun parseVersionSegments(raw: String): List<Int> {
        val normalized = normalizeVersion(raw)
        if (normalized.isBlank()) return emptyList()
        val parts = normalized.split('.')
        val parsed = ArrayList<Int>(parts.size)
        for (part in parts) {
            val digits = part.trim().takeWhile { it.isDigit() }
            val num = digits.toIntOrNull() ?: return emptyList()
            parsed.add(num)
        }
        return parsed
    }

    /**
     * Semantic numeric version comparator:
     * returns > 0 if `a > b`, < 0 if `a < b`, 0 if equal or malformed.
     */
    fun compareVersions(a: String, b: String): Int {
        val pa = parseVersionSegments(a)
        val pb = parseVersionSegments(b)
        if (pa.isEmpty() || pb.isEmpty()) return 0
        val maxLen = maxOf(pa.size, pb.size)
        for (i in 0 until maxLen) {
            val va = pa.getOrElse(i) { 0 }
            val vb = pb.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }

    fun isNewerVersion(remote: String, current: String): Boolean =
        compareVersions(remote, current) > 0

    fun shouldRunAutoCheck(
        lastCheckMs: Long,
        nowMs: Long,
        cooldownMs: Long = AUTO_CHECK_COOLDOWN_MS,
    ): Boolean {
        if (lastCheckMs <= 0L) return true
        if (nowMs < lastCheckMs) return true
        return (nowMs - lastCheckMs) >= cooldownMs
    }

    /**
     * Manual checks always display any newer release (even if previously skipped).
     * Background checks suppress a release only if the user explicitly tapped "Skip" on that exact version.
     */
    fun shouldPromptForUpdate(
        remoteVersion: String,
        currentVersion: String,
        skippedVersion: String,
        manual: Boolean,
    ): Boolean {
        if (!isNewerVersion(remoteVersion, currentVersion)) return false
        if (manual) return true
        if (skippedVersion.isNotBlank() && compareVersions(remoteVersion, skippedVersion) == 0) {
            return false
        }
        return true
    }

    fun formatChangelogForDisplay(rawBody: String): String {
        if (rawBody.isBlank()) return ""
        val normalized = rawBody.replace("\r\n", "\n").replace('\r', '\n')
        val cleaned = normalized
            .replace(markdownLinkRegex, "$1")
            .replace(headingRegex, "")
            .replace("**", "")
            .replace("__", "")
            .replace("`", "")
            .lines()
            .joinToString("\n") { it.trimEnd() }
            .replace(extraBlankLinesRegex, "\n\n")
            .trim()
        return cleaned
    }

    fun sanitizeApkFileName(rawName: String, normalizedVersion: String): String {
        val baseName = rawName.substringAfterLast('/').substringAfterLast('\\').trim()
        val cleaned = baseName.replace(safeFileNameCharsRegex, "_")
        return if (cleaned.endsWith(".apk", ignoreCase = true) && cleaned.length > 4) {
            cleaned
        } else {
            val safeVer = normalizedVersion.ifBlank { "latest" }.replace(safeFileNameCharsRegex, "_")
            "FYP-v$safeVer.apk"
        }
    }

    /**
     * Parses a GitHub `/releases/latest` JSON payload.
     * Returns `Result.success(null)` if the release is a draft/prerelease, has an invalid version,
     * or does not yet have an HTTPS `.apk` asset attached.
     */
    fun parseLatestReleaseJson(rawJson: String): Result<AppReleaseInfo?> = runCatching {
        val dto = json.decodeFromString(GitHubReleaseDto.serializer(), rawJson)
        if (dto.draft || dto.prerelease) return@runCatching null

        val normalizedVersion = normalizeVersion(dto.tagName)
        if (parseVersionSegments(normalizedVersion).isEmpty()) return@runCatching null

        val apkAssets = dto.assets.filter { asset ->
            asset.name.endsWith(".apk", ignoreCase = true) &&
                asset.browserDownloadUrl.startsWith("https://", ignoreCase = true)
        }
        val selectedApk = apkAssets.firstOrNull { it.name.startsWith("FYP-", ignoreCase = true) }
            ?: apkAssets.firstOrNull()
            ?: return@runCatching null

        val tagName = dto.tagName.trim().ifBlank { "v$normalizedVersion" }
        val htmlUrl = dto.htmlUrl.trim().takeIf { it.startsWith("https://", ignoreCase = true) }
            ?: RELEASES_PAGE_URL

        AppReleaseInfo(
            tagName = tagName,
            normalizedVersion = normalizedVersion,
            releaseName = dto.name.trim().ifBlank { "FYP $tagName" },
            changelog = formatChangelogForDisplay(dto.body),
            htmlUrl = htmlUrl,
            apkDownloadUrl = selectedApk.browserDownloadUrl.trim(),
            apkFileName = sanitizeApkFileName(selectedApk.name, normalizedVersion),
            apkSizeBytes = selectedApk.size.coerceAtLeast(0L),
        )
    }

    /**
     * Parses a rate-limit-free `Location` header from `https://github.com/sirezhakrutoi/fyp/releases/latest`
     * (e.g. `https://github.com/sirezhakrutoi/fyp/releases/tag/v1.0.5`) when the REST API hits 403/429.
     */
    fun parseLatestRedirectLocation(location: String?): AppReleaseInfo? {
        if (location.isNullOrBlank()) return null
        val marker = "/releases/tag/"
        val idx = location.indexOf(marker)
        if (idx < 0) return null
        val tagName = location.substring(idx + marker.length).substringBefore('?').substringBefore('#').trim()
        val normalized = normalizeVersion(tagName)
        if (parseVersionSegments(normalized).isEmpty()) return null
        val fileName = sanitizeApkFileName("FYP-$tagName.apk", normalized)
        val htmlUrl = if (location.startsWith("https://", ignoreCase = true)) {
            location
        } else {
            "https://github.com/sirezhakrutoi/fyp/releases/tag/$tagName"
        }
        return AppReleaseInfo(
            tagName = tagName,
            normalizedVersion = normalized,
            releaseName = "FYP $tagName",
            changelog = "",
            htmlUrl = htmlUrl,
            apkDownloadUrl = "https://github.com/sirezhakrutoi/fyp/releases/download/$tagName/$fileName",
            apkFileName = fileName,
            apkSizeBytes = 0L,
        )
    }

    suspend fun fetchLatestRelease(currentVersion: String): Result<AppReleaseInfo?> = withContext(Dispatchers.IO) {
        runCatching {
            val userAgent = "FYP-Android/${normalizeVersion(currentVersion).ifBlank { "1.0" }}"
            val request = Request.Builder()
                .url(LATEST_RELEASE_API_URL)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", userAgent)
                .get()
                .build()
            apiClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string()
                        ?: throw IOException("Empty response body")
                    return@runCatching parseLatestReleaseJson(body).getOrThrow()
                }
                // Fallback to rate-limit-free GitHub web redirect on API rate limit (403/429)
                if (response.code == 403 || response.code == 429) {
                    return@runCatching fetchLatestViaRedirectFallback(userAgent)
                }
                throw IOException("GitHub API HTTP ${response.code}")
            }
        }
    }

    private fun fetchLatestViaRedirectFallback(userAgent: String): AppReleaseInfo? {
        val req = Request.Builder()
            .url(RELEASES_PAGE_URL)
            .header("User-Agent", userAgent)
            .head()
            .build()
        noRedirectClient.newCall(req).execute().use { resp ->
            val location = resp.header("Location")
            return parseLatestRedirectLocation(location)
                ?: throw IOException("GitHub redirect HTTP ${resp.code}")
        }
    }

    fun updatesDir(cacheDir: File): File = File(cacheDir, UPDATES_CACHE_DIR_NAME)

    /** Removes stale `.apk` and `.part` files from `cacheDir/updates/`, optionally keeping one target APK. */
    fun cleanupCachedApks(cacheDir: File, keepFileName: String? = null) {
        val dir = updatesDir(cacheDir)
        if (!dir.exists() || !dir.isDirectory) return
        dir.listFiles()?.forEach { file ->
            if (!file.isFile) return@forEach
            val isUpdateArtifact = file.name.endsWith(".apk", ignoreCase = true) ||
                file.name.endsWith(".part", ignoreCase = true)
            if (isUpdateArtifact && file.name != keepFileName) {
                runCatching { file.delete() }
            }
        }
    }

    /**
     * Downloads the release APK into `cacheDir/updates/<apkFileName>` with streaming progress and cancellation support.
     * Reuses an already-downloaded complete APK of matching size if present; otherwise cleans stale files first.
     */
    suspend fun downloadApk(
        release: AppReleaseInfo,
        cacheDir: File,
        currentVersion: String,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
        registerCall: (Call?) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        val dir = updatesDir(cacheDir).apply { if (!exists()) mkdirs() }
        val safeName = sanitizeApkFileName(release.apkFileName, release.normalizedVersion)
        val targetFile = File(dir, safeName)
        val partFile = File(dir, "$safeName.part")

        // Reuse complete cached APK if size matches expected release asset size
        if (targetFile.isFile && release.apkSizeBytes > 0L && targetFile.length() == release.apkSizeBytes) {
            cleanupCachedApks(cacheDir, keepFileName = safeName)
            onProgress(release.apkSizeBytes, release.apkSizeBytes)
            return@withContext Result.success(targetFile)
        }

        cleanupCachedApks(cacheDir, keepFileName = null)
        runCatching { if (partFile.exists()) partFile.delete() }

        val request = Request.Builder()
            .url(release.apkDownloadUrl)
            .header("Accept", "application/octet-stream")
            .header("User-Agent", "FYP-Android/${normalizeVersion(currentVersion).ifBlank { "1.0" }}")
            .get()
            .build()

        val call = downloadClient.newCall(request)
        registerCall(call)
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("APK download HTTP ${response.code}")
                }
                val body = response.body ?: throw IOException("Empty APK response body")
                val totalBytes = body.contentLength().takeIf { it > 0L } ?: release.apkSizeBytes
                var downloadedBytes = 0L
                var lastReportMs = 0L
                val buffer = ByteArray(8192)

                body.byteStream().use { input ->
                    partFile.outputStream().use { output ->
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloadedBytes += read
                            val now = System.currentTimeMillis()
                            if (now - lastReportMs >= 80L || (totalBytes > 0L && downloadedBytes >= totalBytes)) {
                                lastReportMs = now
                                onProgress(downloadedBytes, totalBytes)
                            }
                        }
                        output.flush()
                    }
                }

                if (downloadedBytes <= 0L) {
                    throw IOException("Downloaded APK is empty")
                }

                if (targetFile.exists()) targetFile.delete()
                if (!partFile.renameTo(targetFile)) {
                    partFile.copyTo(targetFile, overwrite = true)
                    partFile.delete()
                }
                onProgress(downloadedBytes, if (totalBytes > 0L) totalBytes else downloadedBytes)
                Result.success(targetFile)
            }
        } catch (ce: CancellationException) {
            runCatching { partFile.delete() }
            throw ce
        } catch (t: Throwable) {
            runCatching { partFile.delete() }
            if (call.isCanceled() || !currentCoroutineContext().isActive) {
                throw CancellationException("APK download canceled", t)
            }
            Result.failure(t)
        } finally {
            registerCall(null)
        }
    }

    fun canInstallPackages(context: Context): Boolean =
        context.packageManager.canRequestPackageInstalls()

    fun createUnknownSourcesSettingsIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun createInstallIntent(context: Context, apkFile: File): Intent {
        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile,
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun formatBytesMegabytes(bytes: Long, ru: Boolean): String {
        val mb = bytes.coerceAtLeast(0L).toDouble() / (1024.0 * 1024.0)
        val unit = if (ru) "МБ" else "MB"
        return String.format(Locale.US, "%.1f %s", mb, unit)
    }
}
