package com.sirezhakrutoi.fyp.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import java.util.Locale

private val Context.fypDataStore by preferencesDataStore(name = "fyp_settings")

@Serializable
data class AppSettings(
    val language: String = "ru",           // "ru" | "en" (auto-detected on first launch)
    val server: String = "EU",             // "EU" | "Asia" | "NA"
    val resinAmount: Int = 120,
    val resinUpdatedAtMs: Long = 0L,
    val resinNotifyEnabled: Boolean = true,
    val showBeta: Boolean = false,
    val linkBrowserMode: String = "custom_tabs", // "custom_tabs" | "external"
    val hideNoviceBanner: Boolean = false,
    val hideCompletedDungeons: Boolean = false,
    val datasetVersion: String = "",
    val lastSyncIso: String = "",
    val seedUnpacked: Boolean = false,
    val lastUpdateCheckMs: Long = 0L,
    val skippedUpdateVersion: String = "",
    val lastHoyolabCheckInDayKey: String = "",
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val SERVER = stringPreferencesKey("server")
        val RESIN_AMOUNT = intPreferencesKey("resin_amount")
        val RESIN_UPDATED_AT = longPreferencesKey("resin_updated_at")
        val RESIN_NOTIFY = booleanPreferencesKey("resin_notify")
        val SHOW_BETA = booleanPreferencesKey("show_beta")
        val LINK_BROWSER_MODE = stringPreferencesKey("link_browser_mode")
        val HIDE_NOVICE = booleanPreferencesKey("hide_novice_banner")
        val HIDE_COMPLETED_DUNGEONS = booleanPreferencesKey("hide_completed_dungeons")
        val DATASET_VERSION = stringPreferencesKey("dataset_version")
        val LAST_SYNC_ISO = stringPreferencesKey("last_sync_iso")
        val SEED_UNPACKED = booleanPreferencesKey("seed_unpacked")
        val LAST_UPDATE_CHECK_MS = longPreferencesKey("last_update_check_ms")
        val SKIPPED_UPDATE_VERSION = stringPreferencesKey("skipped_update_version")
        val LAST_HOYOLAB_CHECKIN_DAY = stringPreferencesKey("last_hoyolab_checkin_day")
    }

    private fun defaultSystemLanguage(): String {
        val lang = Locale.getDefault().language.lowercase(Locale.ROOT)
        return if (lang == "ru") "ru" else "en"
    }

    val settingsFlow: Flow<AppSettings> = context.fypDataStore.data.map { prefs ->
        AppSettings(
            language = prefs[Keys.LANGUAGE] ?: defaultSystemLanguage(),
            server = prefs[Keys.SERVER] ?: "EU",
            resinAmount = prefs[Keys.RESIN_AMOUNT] ?: 120,
            resinUpdatedAtMs = prefs[Keys.RESIN_UPDATED_AT] ?: System.currentTimeMillis(),
            resinNotifyEnabled = prefs[Keys.RESIN_NOTIFY] ?: true,
            showBeta = prefs[Keys.SHOW_BETA] ?: false,
            linkBrowserMode = prefs[Keys.LINK_BROWSER_MODE] ?: "custom_tabs",
            hideNoviceBanner = prefs[Keys.HIDE_NOVICE] ?: false,
            hideCompletedDungeons = prefs[Keys.HIDE_COMPLETED_DUNGEONS] ?: false,
            datasetVersion = prefs[Keys.DATASET_VERSION] ?: "",
            lastSyncIso = prefs[Keys.LAST_SYNC_ISO] ?: "",
            seedUnpacked = prefs[Keys.SEED_UNPACKED] ?: false,
            lastUpdateCheckMs = prefs[Keys.LAST_UPDATE_CHECK_MS] ?: 0L,
            skippedUpdateVersion = prefs[Keys.SKIPPED_UPDATE_VERSION] ?: "",
            lastHoyolabCheckInDayKey = prefs[Keys.LAST_HOYOLAB_CHECKIN_DAY] ?: "",
        )
    }

    suspend fun getSettings(): AppSettings = settingsFlow.first()

    suspend fun setLanguage(lang: String) {
        context.fypDataStore.edit { it[Keys.LANGUAGE] = if (lang == "en") "en" else "ru" }
    }

    suspend fun setServer(server: String) {
        context.fypDataStore.edit { it[Keys.SERVER] = server }
    }

    suspend fun setResin(amount: Int, updatedAtMs: Long) {
        context.fypDataStore.edit {
            it[Keys.RESIN_AMOUNT] = amount.coerceIn(0, 200)
            it[Keys.RESIN_UPDATED_AT] = updatedAtMs
        }
    }

    suspend fun setResinNotifyEnabled(enabled: Boolean) {
        context.fypDataStore.edit { it[Keys.RESIN_NOTIFY] = enabled }
    }

    suspend fun setShowBeta(show: Boolean) {
        context.fypDataStore.edit { it[Keys.SHOW_BETA] = show }
    }

    suspend fun setLinkBrowserMode(mode: String) {
        context.fypDataStore.edit { it[Keys.LINK_BROWSER_MODE] = mode }
    }

    suspend fun setHideNoviceBanner(hide: Boolean) {
        context.fypDataStore.edit { it[Keys.HIDE_NOVICE] = hide }
    }

    suspend fun setHideCompletedDungeons(hide: Boolean) {
        context.fypDataStore.edit { it[Keys.HIDE_COMPLETED_DUNGEONS] = hide }
    }

    suspend fun markSeedUnpacked(version: String, syncIso: String) {
        context.fypDataStore.edit {
            it[Keys.SEED_UNPACKED] = true
            it[Keys.DATASET_VERSION] = version
            it[Keys.LAST_SYNC_ISO] = syncIso
        }
    }

    suspend fun updateSyncMeta(version: String, syncIso: String) {
        context.fypDataStore.edit {
            it[Keys.DATASET_VERSION] = version
            it[Keys.LAST_SYNC_ISO] = syncIso
        }
    }

    suspend fun setLastUpdateCheckMs(timestampMs: Long) {
        context.fypDataStore.edit { it[Keys.LAST_UPDATE_CHECK_MS] = timestampMs }
    }

    suspend fun setSkippedUpdateVersion(version: String) {
        context.fypDataStore.edit { it[Keys.SKIPPED_UPDATE_VERSION] = version }
    }

    suspend fun setLastHoyolabCheckInDay(dayKey: String) {
        context.fypDataStore.edit { it[Keys.LAST_HOYOLAB_CHECKIN_DAY] = dayKey }
    }

    suspend fun restoreFromBackup(settings: AppSettings) {
        context.fypDataStore.edit {
            it[Keys.LANGUAGE] = settings.language
            it[Keys.SERVER] = settings.server
            it[Keys.RESIN_AMOUNT] = settings.resinAmount.coerceIn(0, 200)
            it[Keys.RESIN_UPDATED_AT] = settings.resinUpdatedAtMs
            it[Keys.RESIN_NOTIFY] = settings.resinNotifyEnabled
            it[Keys.SHOW_BETA] = settings.showBeta
            it[Keys.LINK_BROWSER_MODE] = settings.linkBrowserMode
            it[Keys.HIDE_NOVICE] = settings.hideNoviceBanner
            it[Keys.HIDE_COMPLETED_DUNGEONS] = settings.hideCompletedDungeons
            it[Keys.LAST_HOYOLAB_CHECKIN_DAY] = settings.lastHoyolabCheckInDayKey
        }
    }

    suspend fun resetAll(datasetVersion: String, lastSyncIso: String) {
        context.fypDataStore.edit {
            it.clear()
            it[Keys.SEED_UNPACKED] = true
            if (datasetVersion.isNotBlank()) it[Keys.DATASET_VERSION] = datasetVersion
            if (lastSyncIso.isNotBlank()) it[Keys.LAST_SYNC_ISO] = lastSyncIso
        }
    }
}
