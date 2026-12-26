package com.sirezhakrutoi.fyp.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class AppUpdateEngineTest {

    @Test
    fun normalizeAndCompareVersions_handlesPrefixesSuffixesAndMultiDigitSegments() {
        assertEquals("1.0.5", AppUpdateEngine.normalizeVersion("v1.0.5"))
        assertEquals("1.0.5", AppUpdateEngine.normalizeVersion(" V1.0.5-debug "))
        assertEquals("1.0.10", AppUpdateEngine.normalizeVersion("1.0.10+build42"))

        assertTrue(AppUpdateEngine.isNewerVersion("v1.0.5", "1.0.4"))
        assertTrue(AppUpdateEngine.isNewerVersion("v1.0.10", "v1.0.9"))
        assertTrue(AppUpdateEngine.isNewerVersion("1.1", "1.0.99"))
        assertTrue(AppUpdateEngine.isNewerVersion("2.0.0", "1.9.9"))

        assertFalse(AppUpdateEngine.isNewerVersion("v1.0.5", "1.0.5"))
        assertFalse(AppUpdateEngine.isNewerVersion("v1.0.5", "1.0.5-debug"))
        assertFalse(AppUpdateEngine.isNewerVersion("v1.0.4", "1.0.5"))

        // Malformed tags fail safe (never trigger false update prompt)
        assertEquals(0, AppUpdateEngine.compareVersions("nightly", "1.0.5"))
        assertFalse(AppUpdateEngine.isNewerVersion("nightly", "1.0.5"))
        assertFalse(AppUpdateEngine.isNewerVersion("", "1.0.5"))
    }

    @Test
    fun shouldRunAutoCheck_respectsCooldownAndClockEdgeCases() {
        val cooldown = AppUpdateEngine.AUTO_CHECK_COOLDOWN_MS
        val t0 = 1_700_000_000_000L

        assertTrue(AppUpdateEngine.shouldRunAutoCheck(lastCheckMs = 0L, nowMs = t0))
        assertFalse(AppUpdateEngine.shouldRunAutoCheck(lastCheckMs = t0, nowMs = t0 + 60_000L))
        assertFalse(AppUpdateEngine.shouldRunAutoCheck(lastCheckMs = t0, nowMs = t0 + cooldown - 1L))
        assertTrue(AppUpdateEngine.shouldRunAutoCheck(lastCheckMs = t0, nowMs = t0 + cooldown))
        // If system clock jumped backwards, recover cleanly instead of locking out forever
        assertTrue(AppUpdateEngine.shouldRunAutoCheck(lastCheckMs = t0 + 50_000L, nowMs = t0))
    }

    @Test
    fun shouldPromptForUpdate_respectsSkipOnAutoCheckAndAlwaysShowsOnManual() {
        // Auto check suppresses the exact skipped version
        assertFalse(
            AppUpdateEngine.shouldPromptForUpdate(
                remoteVersion = "v1.0.5",
                currentVersion = "1.0.4",
                skippedVersion = "1.0.5",
                manual = false,
            ),
        )
        // Auto check prompts again once a newer version (1.0.6) ships
        assertTrue(
            AppUpdateEngine.shouldPromptForUpdate(
                remoteVersion = "v1.0.6",
                currentVersion = "1.0.4",
                skippedVersion = "1.0.5",
                manual = false,
            ),
        )
        // Manual check ignores skippedVersion so user can revisit a skipped release
        assertTrue(
            AppUpdateEngine.shouldPromptForUpdate(
                remoteVersion = "v1.0.5",
                currentVersion = "1.0.4",
                skippedVersion = "1.0.5",
                manual = true,
            ),
        )
        // Same or older version never prompts even on manual check
        assertFalse(
            AppUpdateEngine.shouldPromptForUpdate(
                remoteVersion = "v1.0.5",
                currentVersion = "1.0.5-debug",
                skippedVersion = "",
                manual = true,
            ),
        )
    }

    @Test
    fun parseLatestReleaseJson_extractsApkAssetAndCleansChangelog() {
        val raw = """
            {
              "tag_name": "v1.0.5",
              "name": "FYP (ИНП) v1.0.5",
              "draft": false,
              "prerelease": false,
              "html_url": "https://github.com/sirezhakrutoi/fyp/releases/tag/v1.0.5",
              "body": "### Что нового в v1.0.5\r\n- **Встроенные обновления:** проверка и установка [APK](https://example.com) прямо в приложении.\r\n- Чистка кэша `updates/`.\r\n\r\n\r\nГотово.",
              "assets": [
                {
                  "name": "checksums.txt",
                  "browser_download_url": "https://github.com/sirezhakrutoi/fyp/releases/download/v1.0.5/checksums.txt",
                  "size": 128
                },
                {
                  "name": "FYP-v1.0.5.apk",
                  "browser_download_url": "https://github.com/sirezhakrutoi/fyp/releases/download/v1.0.5/FYP-v1.0.5.apk",
                  "size": 12582912
                }
              ]
            }
        """.trimIndent()

        val release = AppUpdateEngine.parseLatestReleaseJson(raw).getOrThrow()
        assertNotNull(release)
        release!!
        assertEquals("v1.0.5", release.tagName)
        assertEquals("1.0.5", release.normalizedVersion)
        assertEquals("FYP-v1.0.5.apk", release.apkFileName)
        assertEquals(12582912L, release.apkSizeBytes)
        assertEquals("https://github.com/sirezhakrutoi/fyp/releases/download/v1.0.5/FYP-v1.0.5.apk", release.apkDownloadUrl)
        assertFalse(release.changelog.contains("###"))
        assertFalse(release.changelog.contains("**"))
        assertFalse(release.changelog.contains("`"))
        assertTrue(release.changelog.contains("Встроенные обновления: проверка и установка APK прямо в приложении."))
    }

    @Test
    fun parseLatestReleaseJson_ignoresPrereleaseDraftAndMissingApk() {
        val prereleaseJson = """
            {
              "tag_name": "v1.0.6-rc1",
              "prerelease": true,
              "draft": false,
              "assets": [
                { "name": "FYP-v1.0.6-rc1.apk", "browser_download_url": "https://github.com/sirezhakrutoi/fyp/releases/download/v1.0.6-rc1/FYP-v1.0.6-rc1.apk", "size": 1000 }
              ]
            }
        """.trimIndent()
        assertNull(AppUpdateEngine.parseLatestReleaseJson(prereleaseJson).getOrThrow())

        val draftJson = """
            {
              "tag_name": "v1.0.6",
              "prerelease": false,
              "draft": true,
              "assets": [
                { "name": "FYP-v1.0.6.apk", "browser_download_url": "https://github.com/sirezhakrutoi/fyp/releases/download/v1.0.6/FYP-v1.0.6.apk", "size": 1000 }
              ]
            }
        """.trimIndent()
        assertNull(AppUpdateEngine.parseLatestReleaseJson(draftJson).getOrThrow())

        val noApkJson = """
            {
              "tag_name": "v1.0.6",
              "prerelease": false,
              "draft": false,
              "assets": [
                { "name": "notes.txt", "browser_download_url": "https://github.com/sirezhakrutoi/fyp/releases/download/v1.0.6/notes.txt", "size": 50 }
              ]
            }
        """.trimIndent()
        assertNull(AppUpdateEngine.parseLatestReleaseJson(noApkJson).getOrThrow())
    }

    @Test
    fun sanitizeApkFileName_preventsPathTraversal() {
        assertEquals("FYP-v1.0.5.apk", AppUpdateEngine.sanitizeApkFileName("../../FYP-v1.0.5.apk", "1.0.5"))
        assertEquals("FYP-v1.0.5.apk", AppUpdateEngine.sanitizeApkFileName("bad/name.txt", "1.0.5"))
    }

    @Test
    fun cleanupCachedApks_deletesOldApksAndPartFilesAndKeepsTarget() {
        val tempRoot = Files.createTempDirectory("fyp_update_cache_test").toFile()
        try {
            val updatesDir = AppUpdateEngine.updatesDir(tempRoot).apply { mkdirs() }
            val oldApk = File(updatesDir, "FYP-v1.0.4.apk").apply { writeText("old") }
            val stalePart = File(updatesDir, "FYP-v1.0.5.apk.part").apply { writeText("partial") }
            val keepApk = File(updatesDir, "FYP-v1.0.5.apk").apply { writeText("current") }

            AppUpdateEngine.cleanupCachedApks(tempRoot, keepFileName = "FYP-v1.0.5.apk")

            assertFalse(oldApk.exists())
            assertFalse(stalePart.exists())
            assertTrue(keepApk.exists())

            AppUpdateEngine.cleanupCachedApks(tempRoot, keepFileName = null)
            assertFalse(keepApk.exists())
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun parseLatestRedirectLocation_handlesGitHubRateLimitFallback() {
        val info = AppUpdateEngine.parseLatestRedirectLocation(
            "https://github.com/sirezhakrutoi/fyp/releases/tag/v1.0.5",
        )
        assertNotNull(info)
        info!!
        assertEquals("v1.0.5", info.tagName)
        assertEquals("1.0.5", info.normalizedVersion)
        assertEquals("FYP-v1.0.5.apk", info.apkFileName)
        assertEquals(
            "https://github.com/sirezhakrutoi/fyp/releases/download/v1.0.5/FYP-v1.0.5.apk",
            info.apkDownloadUrl,
        )
        assertNull(AppUpdateEngine.parseLatestRedirectLocation("https://github.com/sirezhakrutoi/fyp/releases"))
        assertNull(AppUpdateEngine.parseLatestRedirectLocation(null))
    }

    private val testJson = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }

    @Test
    fun legacyAppSettingsBackupJson_deserializesWithDefaultUpdatePrefs() {
        val legacyJson = """{"language":"ru","server":"EU","resinAmount":145,"resinUpdatedAtMs":1700000000000,"resinNotifyEnabled":true,"showBeta":false,"linkBrowserMode":"custom_tabs","hideNoviceBanner":false,"hideCompletedDungeons":true}"""
        val decoded = testJson
            .decodeFromString(com.sirezhakrutoi.fyp.data.local.AppSettings.serializer(), legacyJson)
        assertEquals("ru", decoded.language)
        assertEquals(145, decoded.resinAmount)
        assertEquals(0L, decoded.lastUpdateCheckMs)
        assertEquals("", decoded.skippedUpdateVersion)
    }
}
