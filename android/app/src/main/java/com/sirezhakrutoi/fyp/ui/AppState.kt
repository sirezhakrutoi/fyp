package com.sirezhakrutoi.fyp.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.sirezhakrutoi.fyp.data.local.AccountArtifactEntity
import com.sirezhakrutoi.fyp.data.local.AccountCharacterEntity
import com.sirezhakrutoi.fyp.data.local.AccountWeaponEntity
import com.sirezhakrutoi.fyp.data.local.AppSettings
import com.sirezhakrutoi.fyp.data.local.BannerPityStateEntity
import com.sirezhakrutoi.fyp.data.local.FypDatabase
import com.sirezhakrutoi.fyp.data.local.GoalMeta
import com.sirezhakrutoi.fyp.data.local.InventoryMaterialEntity
import com.sirezhakrutoi.fyp.data.local.MaterialInventoryEntity
import com.sirezhakrutoi.fyp.data.local.PlannerSubtaskEntity
import com.sirezhakrutoi.fyp.data.local.PlannerTaskEntity
import com.sirezhakrutoi.fyp.data.local.PlannerTaskWithSubtasks
import com.sirezhakrutoi.fyp.data.local.PreferencesRepository
import com.sirezhakrutoi.fyp.data.local.RedeemedCodeEntity
import com.sirezhakrutoi.fyp.data.local.TravelerElementBuild
import com.sirezhakrutoi.fyp.data.local.TravelerProfileEntity
import com.sirezhakrutoi.fyp.data.local.WeeklyBossStatusEntity
import com.sirezhakrutoi.fyp.data.local.WishRecordEntity
import com.sirezhakrutoi.fyp.BuildConfig
import com.sirezhakrutoi.fyp.data.model.LoadedDataset
import com.sirezhakrutoi.fyp.data.repo.DatasetSyncRepository
import com.sirezhakrutoi.fyp.domain.AppReleaseInfo
import com.sirezhakrutoi.fyp.domain.AppUpdateEngine
import com.sirezhakrutoi.fyp.domain.CapturingRadianceEngine
import com.sirezhakrutoi.fyp.domain.ExternalLinksHelper
import com.sirezhakrutoi.fyp.domain.FiveStarOutcome
import com.sirezhakrutoi.fyp.domain.FullBackupCodec
import com.sirezhakrutoi.fyp.domain.FullBackupPayload
import com.sirezhakrutoi.fyp.domain.GoodImportEngine
import com.sirezhakrutoi.fyp.domain.GoodImportReport
import com.sirezhakrutoi.fyp.domain.PlanJsonCodec
import com.sirezhakrutoi.fyp.domain.ResinCalculator
import com.sirezhakrutoi.fyp.domain.ResinNotificationScheduler
import com.sirezhakrutoi.fyp.domain.ResourceCalculatorEngine
import com.sirezhakrutoi.fyp.domain.TodayDungeonResolver
import com.sirezhakrutoi.fyp.domain.WaterfallPlannerEngine
import com.sirezhakrutoi.fyp.domain.WishImportEngine
import com.sirezhakrutoi.fyp.ui.modals.PlannerGoalDraft
import com.sirezhakrutoi.fyp.ui.screens.resolveArchiveCharName
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import okhttp3.Call
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.UUID

enum class MainTab { PLAN, CALC, ARCHIVE, WISHES, MORE }

enum class CalcMode { CHARACTER, WEAPON }

enum class UpdateCheckStatus { IDLE, CHECKING, UP_TO_DATE, UPDATE_AVAILABLE, ERROR }

data class AppUpdateUiState(
    val dialogVisible: Boolean = false,
    val release: AppReleaseInfo? = null,
    val checking: Boolean = false,
    val status: UpdateCheckStatus = UpdateCheckStatus.IDLE,
    val downloading: Boolean = false,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val downloadedApkPath: String? = null,
    val downloadedApkVersion: String = "",
    val awaitingInstallPermission: Boolean = false,
    val pendingAutoInstallTrigger: Int = 0,
    val errorMessage: String? = null,
)

data class LoadingOverlayState(
    val visible: Boolean = false,
    val progress: Float = 0f,
    val status: String = "",
    val tip: String = "",
)

data class CalcConfigState(
    val mode: CalcMode = CalcMode.CHARACTER,
    val selectedCharacterId: String? = null,      // Clean empty start on fresh app launch
    val selectedWeaponId: String? = null,         // Clean empty start on fresh app launch
    val currentLevel: Int = 1,
    val currentAscended: Boolean = false,
    val targetLevel: Int = 90,
    val targetAscended: Boolean = false,
    val highCapTarget: Int = 90,                  // 90, 95, or 100
    val currentTalents: Triple<Int, Int, Int> = Triple(1, 1, 1),
    val targetTalents: Triple<Int, Int, Int> = Triple(1, 10, 10),
    val moraOwnedInput: String = "",
)

class FypViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    val db = FypDatabase.getInstance(appContext)
    val prefs = PreferencesRepository(appContext)
    val syncRepo = DatasetSyncRepository(appContext)

    private val json = Json { ignoreUnknownKeys = true; isLenient = true; encodeDefaults = true }

    private val _activeTab = MutableStateFlow(MainTab.PLAN)
    val activeTab: StateFlow<MainTab> = _activeTab.asStateFlow()

    private val _tabBackStack = MutableStateFlow<List<MainTab>>(emptyList())

    private val _pendingArchiveBossId = MutableStateFlow<String?>(null)
    val pendingArchiveBossId: StateFlow<String?> = _pendingArchiveBossId.asStateFlow()

    private val _showMapOverlay = MutableStateFlow(false)
    val showMapOverlay: StateFlow<Boolean> = _showMapOverlay.asStateFlow()

    private val _showFypMenu = MutableStateFlow(false)
    val showFypMenu: StateFlow<Boolean> = _showFypMenu.asStateFlow()

    private val _showTravelerWizard = MutableStateFlow(false)
    val showTravelerWizard: StateFlow<Boolean> = _showTravelerWizard.asStateFlow()

    private val _showSettingsModal = MutableStateFlow(false)
    val showSettingsModal: StateFlow<Boolean> = _showSettingsModal.asStateFlow()

    private val _showAiSkillModal = MutableStateFlow(false)
    val showAiSkillModal: StateFlow<Boolean> = _showAiSkillModal.asStateFlow()

    private val _showGoodImportModal = MutableStateFlow(false)
    val showGoodImportModal: StateFlow<Boolean> = _showGoodImportModal.asStateFlow()

    private val _showWishImportModal = MutableStateFlow(false)
    val showWishImportModal: StateFlow<Boolean> = _showWishImportModal.asStateFlow()

    private val _pendingAuthkeyUrl = MutableStateFlow<String?>(null)
    val pendingAuthkeyUrl: StateFlow<String?> = _pendingAuthkeyUrl.asStateFlow()

    private val _lastGoodReport = MutableStateFlow<GoodImportReport?>(null)
    val lastGoodReport: StateFlow<GoodImportReport?> = _lastGoodReport.asStateFlow()

    private val _loadingOverlay = MutableStateFlow(LoadingOverlayState())
    val loadingOverlay: StateFlow<LoadingOverlayState> = _loadingOverlay.asStateFlow()

    private val _dataset = MutableStateFlow(LoadedDataset())
    val dataset: StateFlow<LoadedDataset> = _dataset.asStateFlow()
    private val datasetReady = CompletableDeferred<LoadedDataset>()

    private suspend fun awaitLoadedDataset(): LoadedDataset {
        val cur = _dataset.value
        return if (cur.charactersRu.isNotEmpty() || cur.charactersEn.isNotEmpty()) cur else datasetReady.await()
    }

    private val _calcConfig = MutableStateFlow(CalcConfigState())
    val calcConfig: StateFlow<CalcConfigState> = _calcConfig.asStateFlow()

    private val _snackbar = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbar = _snackbar.asSharedFlow()

    private val _wishSyncProgress = MutableStateFlow<String?>(null)
    val wishSyncProgress: StateFlow<String?> = _wishSyncProgress.asStateFlow()

    private val _appUpdateState = MutableStateFlow(AppUpdateUiState())
    val appUpdateState: StateFlow<AppUpdateUiState> = _appUpdateState.asStateFlow()

    private var updateDownloadJob: Job? = null
    @Volatile
    private var activeUpdateCall: Call? = null

    val settings: StateFlow<AppSettings> = prefs.settingsFlow.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        AppSettings(),
    )

    val tasks: StateFlow<List<PlannerTaskWithSubtasks>> = db.plannerDao().observeTasksWithSubtasks().stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        emptyList(),
    )

    /** Unified account-wide material warehouse (`material_inventory`: materialId -> Long). */
    val materialInventory: StateFlow<Map<String, Long>> = db.inventoryDao().observeMaterialInventory()
        .map { list -> list.associate { it.materialId to it.ownedCount } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    /** Global Weekly Boss "collected this week" statuses keyed by bossId. */
    val weeklyBossStatuses: StateFlow<Map<String, WeeklyBossStatusEntity>> = db.plannerDao().observeWeeklyBossStatuses()
        .map { list -> list.associateBy { it.bossId } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val inventoryMaterials: StateFlow<Map<String, Int>> = db.inventoryDao().observeMaterials()
        .map { list -> list.associate { it.materialId to it.count } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val accountCharacters: StateFlow<List<AccountCharacterEntity>> = db.inventoryDao().observeCharacters()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val accountWeapons: StateFlow<List<AccountWeaponEntity>> = db.inventoryDao().observeWeapons()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val accountArtifacts: StateFlow<List<AccountArtifactEntity>> = db.inventoryDao().observeArtifacts()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val travelerProfile: StateFlow<TravelerProfileEntity> = db.inventoryDao().observeTraveler()
        .map { profile -> profile ?: defaultTravelerProfile() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, defaultTravelerProfile())

    val wishes: StateFlow<List<WishRecordEntity>> = db.wishDao().observeWishes()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val bannerPityStates: StateFlow<Map<String, BannerPityStateEntity>> = db.wishDao().observePityStates()
        .map { list ->
            val map = list.associateBy { it.bannerType }.toMutableMap()
            listOf(
                CapturingRadianceEngine.BANNER_EVENT,
                CapturingRadianceEngine.BANNER_WEAPON,
                CapturingRadianceEngine.BANNER_STANDARD,
                CapturingRadianceEngine.BANNER_CHRONICLED,
                CapturingRadianceEngine.BANNER_NOVICE,
            ).forEach { bt ->
                map.putIfAbsent(bt, CapturingRadianceEngine.defaultState(bt))
            }
            map
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val redeemedCodes: StateFlow<Set<String>> = db.promoDao().observeRedeemed()
        .map { list -> list.map { it.code.uppercase() }.toSet() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    init {
        initializeDataset()
    }

    private fun initializeDataset() {
        viewModelScope.launch {
            val curSettings = prefs.getSettings()
            val needsUnpack = syncRepo.needsInitialSeedUnpack()
            if (needsUnpack) {
                // Show 7-element loading screen ONLY on genuine initial seed unpack!
                _loadingOverlay.value = LoadingOverlayState(
                    visible = true,
                    progress = 0.05f,
                    status = if (curSettings.language == "ru") "Подготовка локальной базы..." else "Unpacking local dataset...",
                    tip = "",
                )
            }
            val loaded = syncRepo.loadCachedDataset { prog, stage ->
                if (needsUnpack) {
                    _loadingOverlay.value = _loadingOverlay.value.copy(
                        progress = prog,
                        status = if (curSettings.language == "ru") "Распаковка: $stage" else "Unpacking: $stage",
                    )
                }
            }
            _dataset.value = loaded
            if (!datasetReady.isCompleted) datasetReady.complete(loaded)
            if (needsUnpack || curSettings.datasetVersion.isBlank()) {
                prefs.markSeedUnpacked(loaded.manifest.dataVersion, loaded.manifest.generatedAt)
            }
            if (needsUnpack) {
                _loadingOverlay.value = LoadingOverlayState(visible = false)
            }
            // Keep Calculator clean (unselected) on fresh launch; only clear a stale non-null ID if removed
            val curCharId = _calcConfig.value.selectedCharacterId
            val chars = loaded.characters(curSettings.language, curSettings.showBeta)
            if (curCharId != null && chars.none { it.id == curCharId }) {
                _calcConfig.value = _calcConfig.value.copy(selectedCharacterId = null)
            }
            // Schedule resin alerts cleanly on startup if enabled
            ResinNotificationScheduler.reschedule(
                appContext,
                curSettings.resinNotifyEnabled,
                curSettings.resinAmount,
                curSettings.resinUpdatedAtMs,
                curSettings.language,
            )
            // Clean stale cached APKs and run silent cooldown-gated GitHub Releases check
            viewModelScope.launch(Dispatchers.IO) {
                AppUpdateEngine.cleanupCachedApks(appContext.cacheDir)
            }
            checkForAppUpdates(manual = false)
        }
    }

    fun selectTab(tab: MainTab) {
        val current = _activeTab.value
        if (current == tab) return
        if (tab == MainTab.PLAN) {
            _tabBackStack.value = emptyList()
        } else {
            _tabBackStack.value = (_tabBackStack.value.filter { it != current } + current).takeLast(6)
        }
        _activeTab.value = tab
    }

    /** Pops previous tab or returns to PLAN; returns true if handled (so app does NOT exit). */
    fun navigateBackTab(): Boolean {
        val stack = _tabBackStack.value
        if (stack.isNotEmpty()) {
            val prev = stack.last()
            _tabBackStack.value = stack.dropLast(1)
            _activeTab.value = prev
            return true
        }
        if (_activeTab.value != MainTab.PLAN) {
            _activeTab.value = MainTab.PLAN
            return true
        }
        return false
    }

    /** Deep-links directly to a Boss detail page inside Archive -> Bosses & Local Legends. */
    fun openBossInArchive(bossId: String) {
        if (bossId.isBlank()) return
        _pendingArchiveBossId.value = bossId
        selectTab(MainTab.ARCHIVE)
    }

    fun consumePendingArchiveBossId() {
        _pendingArchiveBossId.value = null
    }

    fun openMap(open: Boolean) {
        _showMapOverlay.value = open
    }

    fun setFypMenuVisible(visible: Boolean) {
        _showFypMenu.value = visible
    }

    fun setTravelerWizardVisible(visible: Boolean) {
        _showTravelerWizard.value = visible
    }

    fun setSettingsVisible(visible: Boolean) {
        _showSettingsModal.value = visible
    }

    fun setAiSkillVisible(visible: Boolean) {
        _showAiSkillModal.value = visible
    }

    fun setGoodImportVisible(visible: Boolean) {
        _showGoodImportModal.value = visible
    }

    fun setWishImportVisible(visible: Boolean) {
        _showWishImportModal.value = visible
    }

    fun showMessage(msg: String) {
        _snackbar.tryEmit(msg)
    }

    // --- Dataset Sync (shows real 7-element loading screen!) ---

    fun syncDatasetFromRemote() {
        viewModelScope.launch {
            val s = settings.value
            val tip = TodayDungeonResolver.dynamicDungeonLoadingTip(_dataset.value.dungeons, s.server, s.language)
            _loadingOverlay.value = LoadingOverlayState(
                visible = true,
                progress = 0.05f,
                status = if (s.language == "ru") "Загрузка базы с GitHub..." else "Syncing dataset from GitHub...",
                tip = tip,
            )
            val result = syncRepo.syncFromRemote { prog, file ->
                _loadingOverlay.value = _loadingOverlay.value.copy(
                    progress = prog,
                    status = if (s.language == "ru") "Обновление: $file" else "Updating: $file",
                )
            }
            _loadingOverlay.value = LoadingOverlayState(visible = false)
            result.onSuccess { updated ->
                _dataset.value = updated
                prefs.updateSyncMeta(updated.manifest.dataVersion, updated.manifest.generatedAt)
                showMessage(
                    if (s.language == "ru") "База обновлена (${updated.manifest.dataVersion})"
                    else "Dataset updated (${updated.manifest.dataVersion})",
                )
            }.onFailure { err ->
                showMessage(
                    if (s.language == "ru") "Не удалось обновить базу: ${err.message}"
                    else "Sync failed: ${err.message}",
                )
            }
        }
    }

    fun refreshPromoCodesLive() {
        viewModelScope.launch {
            val lang = settings.value.language
            syncRepo.refreshPromoCodesLive().onSuccess { codes ->
                _dataset.value = _dataset.value.copy(promoCodes = codes)
                showMessage(if (lang == "ru") "Промокоды обновлены: ${codes.size}" else "Promo codes refreshed: ${codes.size}")
            }.onFailure {
                showMessage(if (lang == "ru") "Не удалось загрузить промокоды" else "Failed to refresh promo codes")
            }
        }
    }

    // --- Settings & Resin ---

    fun setLanguage(lang: String) = viewModelScope.launch { prefs.setLanguage(lang) }
    fun setServer(server: String) = viewModelScope.launch { prefs.setServer(server) }
    fun setShowBeta(show: Boolean) = viewModelScope.launch { prefs.setShowBeta(show) }
    fun setLinkBrowserMode(mode: String) = viewModelScope.launch { prefs.setLinkBrowserMode(mode) }
    fun setHideNoviceBanner(hide: Boolean) = viewModelScope.launch { prefs.setHideNoviceBanner(hide) }
    fun setHideCompletedDungeons(hide: Boolean) = viewModelScope.launch { prefs.setHideCompletedDungeons(hide) }

    fun setResinNotifyEnabled(enabled: Boolean) = viewModelScope.launch {
        prefs.setResinNotifyEnabled(enabled)
        val s = prefs.getSettings()
        ResinNotificationScheduler.reschedule(appContext, enabled, s.resinAmount, s.resinUpdatedAtMs, s.language)
    }

    fun adjustResin(delta: Int) = viewModelScope.launch {
        val s = settings.value
        val now = System.currentTimeMillis()
        val (updated, ts) = ResinCalculator.applyDelta(s.resinAmount, s.resinUpdatedAtMs, delta, now)
        prefs.setResin(updated, ts)
        ResinNotificationScheduler.reschedule(appContext, s.resinNotifyEnabled, updated, ts, s.language)
    }

    fun setResinExact(value: Int) = viewModelScope.launch {
        val s = settings.value
        val now = System.currentTimeMillis()
        val clamped = value.coerceIn(0, ResinCalculator.MAX_RESIN)
        prefs.setResin(clamped, now)
        ResinNotificationScheduler.reschedule(appContext, s.resinNotifyEnabled, clamped, now, s.language)
    }

    // --- Planner CRUD, Reordering, Logical Subtask Completion, Weekly Bosses, 3:1 Alchemy & JSON Import/Export ---

    fun saveGoalDraft(draft: PlannerGoalDraft) = viewModelScope.launch {
        val id = draft.existingTaskId ?: UUID.randomUUID().toString()
        val existing = tasks.value.firstOrNull { it.task.id == id }
        val sortOrder = existing?.task?.sortOrder ?: ((tasks.value.maxOfOrNull { it.task.sortOrder } ?: -1) + 1)
        val cleanArtIds = draft.artifactSetIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        val metaJson = draft.goalMetaJson.ifBlank { existing?.task?.goalMetaJson.orEmpty() }
        val taskEntity = PlannerTaskEntity(
            id = id,
            title = draft.title.trim(),
            notes = draft.notes.trim(),
            priority = draft.priority,
            category = draft.category,
            sortOrder = sortOrder,
            completed = existing?.task?.completed ?: false,
            characterId = draft.characterId,
            weaponId = draft.weaponId,
            artifactSetId = cleanArtIds.firstOrNull(),
            artifactSetIdsCsv = cleanArtIds.joinToString(","),
            goalMetaJson = metaJson,
            estimatedResin = draft.estimatedResin.coerceAtLeast(0),
            createdAt = existing?.task?.createdAt ?: System.currentTimeMillis(),
        )
        val fixedSubs = draft.subtasks.mapIndexed { idx, s ->
            val tgt = s.target.coerceAtLeast(1)
            val cur = s.current.coerceAtLeast(0)
            s.copy(
                id = s.id.ifBlank { UUID.randomUUID().toString() },
                taskId = id,
                target = tgt,
                current = cur,
                done = s.done || cur >= tgt,
                sortOrder = idx,
            )
        }
        withContext(Dispatchers.IO) {
            db.withTransaction {
                db.plannerDao().upsertTask(taskEntity)
                db.plannerDao().deleteSubtasksForTask(id)
                if (fixedSubs.isNotEmpty()) db.plannerDao().upsertSubtasks(fixedSubs)
            }
        }
    }

    /**
     * Updates GoalMeta directly via SQL UPDATE (`updateTaskGoalMeta`) — NEVER triggers SQLite REPLACE/CASCADE!
     */
    fun updateTaskGoalMeta(task: PlannerTaskEntity, newMeta: GoalMeta) = viewModelScope.launch {
        withContext(Dispatchers.IO) {
            db.plannerDao().updateTaskGoalMeta(task.id, newMeta.toJson())
        }
    }

    fun saveTask(
        existingTaskId: String?,
        title: String,
        notes: String,
        priority: String,
        category: String,
        subtasksDraft: List<PlannerSubtaskEntity>,
    ) = viewModelScope.launch {
        val existing = existingTaskId?.let { eid -> tasks.value.firstOrNull { it.task.id == eid } }
        saveGoalDraft(
            PlannerGoalDraft(
                existingTaskId = existingTaskId,
                title = title,
                notes = notes,
                priority = priority,
                category = category,
                characterId = existing?.task?.characterId,
                weaponId = existing?.task?.weaponId,
                artifactSetIds = existing?.task?.artifactSetIds().orEmpty(),
                goalMetaJson = existing?.task?.goalMetaJson.orEmpty(),
                estimatedResin = existing?.task?.estimatedResin ?: 0,
                subtasks = subtasksDraft,
            ),
        )
    }

    fun deleteTask(taskId: String) = viewModelScope.launch {
        withContext(Dispatchers.IO) {
            db.plannerDao().deleteTask(taskId)
        }
    }

    fun toggleTaskCompleted(task: PlannerTaskEntity) = viewModelScope.launch {
        withContext(Dispatchers.IO) {
            db.plannerDao().updateTaskCompleted(task.id, !task.completed)
        }
    }

    /**
     * Reorders goals strictly within their same (completed, priority) Waterfall group using direct
     * SQL UPDATE (`updateTaskSortOrder`) inside a transaction so subtasks are NEVER touched!
     */
    fun moveTaskOrder(taskId: String, moveUp: Boolean) = viewModelScope.launch {
        val allOrdered = tasks.value.sortedWith(WaterfallPlannerEngine.WATERFALL_COMPARATOR)
        val target = allOrdered.firstOrNull { it.task.id == taskId }?.task ?: return@launch
        val sameBucket = allOrdered
            .filter { it.task.completed == target.completed && it.task.priority.equals(target.priority, ignoreCase = true) }
            .map { it.task }
            .toMutableList()
        val idx = sameBucket.indexOfFirst { it.id == taskId }
        if (idx == -1) return@launch
        val swapIdx = if (moveUp) idx - 1 else idx + 1
        if (swapIdx !in sameBucket.indices) return@launch
        val item = sameBucket.removeAt(idx)
        sameBucket.add(swapIdx, item)
        withContext(Dispatchers.IO) {
            db.withTransaction {
                sameBucket.forEachIndexed { newIdx, t ->
                    db.plannerDao().updateTaskSortOrder(t.id, newIdx)
                }
            }
        }
    }

    /**
     * Logical check-off for manual non-material subtasks:
     * - Checking a quantitative subtask confirms completing current -> target (remembering previousCurrent for undo!).
     * - Unchecking restores previousCurrent if available (or target - 1 / 0 for binary tasks).
     */
    fun toggleSubtaskDone(subtask: PlannerSubtaskEntity, markDone: Boolean) = viewModelScope.launch {
        val updated = if (markDone) {
            subtask.copy(
                previousCurrent = if (subtask.current < subtask.target) subtask.current else subtask.previousCurrent,
                current = maxOf(subtask.current, subtask.target),
                done = true,
            )
        } else {
            val restored = when {
                subtask.previousCurrent != null -> subtask.previousCurrent.coerceIn(0, subtask.target - 1)
                subtask.target > 1 -> (subtask.target - 1).coerceAtLeast(0)
                else -> 0
            }
            subtask.copy(
                current = restored,
                previousCurrent = null,
                done = false,
            )
        }
        withContext(Dispatchers.IO) {
            db.plannerDao().upsertSubtask(updated)
        }
    }

    /** Global Weekly Boss lock toggle by bossId (syncs immediately across ALL goals & "Можно пофармить"). */
    fun toggleGlobalWeeklyBossCollected(bossKey: String) = viewModelScope.launch {
        if (bossKey.isBlank()) return@launch
        val weekKey = TodayDungeonResolver.currentServerWeekKey(settings.value.server)
        val existing = weeklyBossStatuses.value[bossKey]
        val currentlyLocked = if (existing != null) {
            existing.isCollectedThisWeek(weekKey)
        } else {
            val ds = _dataset.value
            tasks.value.any { tws ->
                tws.subtasks.any { sub ->
                    val mid = sub.materialId
                    mid != null &&
                        ds.materials[mid]?.category == "weekly" &&
                        ds.weeklyBossKeyForMaterial(mid) == bossKey &&
                        sub.isCollectedThisWeek(weekKey)
                }
            }
        }
        val nextKey = if (currentlyLocked) "" else weekKey
        withContext(Dispatchers.IO) {
            db.plannerDao().upsertWeeklyBossStatus(WeeklyBossStatusEntity(bossId = bossKey, collectedWeekKey = nextKey))
        }
    }

    /** Legacy subtask entrypoint — routes to global weekly boss status by bossId. */
    fun toggleSubtaskWeeklyCollected(subtask: PlannerSubtaskEntity) {
        val mid = subtask.materialId ?: return
        val bossKey = _dataset.value.weeklyBossKeyForMaterial(mid)
        toggleGlobalWeeklyBossCollected(bossKey)
    }

    /** Updates unified account-wide material stock (`material_inventory`, Long-safe). */
    fun setAccountMaterialCount(materialId: String, newCount: Long) = viewModelScope.launch {
        val clean = newCount.coerceIn(0L, 9_999_999_999L)
        withContext(Dispatchers.IO) {
            db.inventoryDao().upsertMaterialInventory(MaterialInventoryEntity(materialId = materialId, ownedCount = clean))
        }
    }

    /** Atomically updates multiple account warehouse material stocks (e.g., 3-book EXP modal or 3:1 craft chain modal). */
    fun setAccountMaterialsBatch(updates: Map<String, Long>) = viewModelScope.launch {
        if (updates.isEmpty()) return@launch
        val entities = updates.map { (mid, qty) ->
            MaterialInventoryEntity(materialId = mid, ownedCount = qty.coerceIn(0L, 9_999_999_999L))
        }
        withContext(Dispatchers.IO) {
            db.withTransaction {
                db.inventoryDao().upsertMaterialInventoryAll(entities)
            }
        }
    }

    /** Updates manual non-material subtask count OR routes DB materials into unified account warehouse. */
    fun updateSubtaskCount(subtask: PlannerSubtaskEntity, newCurrent: Int) = viewModelScope.launch {
        val clean = newCurrent.coerceAtLeast(0)
        val mid = subtask.materialId
        if (mid != null && mid in _dataset.value.materials) {
            setAccountMaterialCount(mid, clean.toLong())
            return@launch
        }
        withContext(Dispatchers.IO) {
            db.plannerDao().upsertSubtask(
                subtask.copy(
                    current = clean,
                    previousCurrent = null,
                    done = clean >= subtask.target,
                ),
            )
        }
    }

    /** Updates all tiers of a craftable chain directly inside unified `material_inventory` for live Waterfall 3:1 alchemy. */
    fun updatePlannerChainStock(
        @Suppress("UNUSED_PARAMETER") ownerTask: PlannerTaskWithSubtasks,
        stockByMatId: Map<String, Long>,
    ) {
        setAccountMaterialsBatch(stockByMatId)
    }

    fun importPlanJson(rawJson: String) = viewModelScope.launch {
        val lang = settings.value.language
        val twin = travelerProfile.value.twin
        val ds = awaitLoadedDataset()
        val startOrder = (tasks.value.maxOfOrNull { it.task.sortOrder } ?: -1) + 1
        val weekKey = TodayDungeonResolver.currentServerWeekKey(settings.value.server)
        val result = withContext(Dispatchers.Default) {
            PlanJsonCodec.importDetailedFromJson(
                rawInput = rawJson,
                startingSortOrder = startOrder,
                dataset = ds,
                lang = lang,
                travelerTwin = twin,
            )
        }
        result.onSuccess { outcome ->
            withContext(Dispatchers.IO) {
                db.withTransaction {
                    for ((task, subs) in outcome.tasks) {
                        db.plannerDao().upsertTask(task)
                        db.plannerDao().deleteSubtasksForTask(task.id)
                        if (subs.isNotEmpty()) db.plannerDao().upsertSubtasks(subs)
                    }
                    if (outcome.accountWarehouseUpdates.isNotEmpty()) {
                        val invItems = outcome.accountWarehouseUpdates.map { (mid, qty) ->
                            MaterialInventoryEntity(materialId = mid, ownedCount = qty.coerceIn(0L, 9_999_999_999L))
                        }
                        db.inventoryDao().upsertMaterialInventoryAll(invItems)
                    }
                    if (outcome.weeklyBossCollectedKeys.isNotEmpty()) {
                        val wbItems = outcome.weeklyBossCollectedKeys.map { bossKey ->
                            WeeklyBossStatusEntity(bossId = bossKey, collectedWeekKey = weekKey)
                        }
                        db.plannerDao().upsertWeeklyBossStatuses(wbItems)
                    }
                }
            }
            val baseMsg = if (lang == "ru") {
                "Импортировано целей: ${outcome.tasks.size}"
            } else {
                "Imported ${outcome.tasks.size} goals"
            }
            val extraMsg = when {
                outcome.skippedTaskErrors.isNotEmpty() -> if (lang == "ru") " · пропущено: ${outcome.skippedTaskErrors.size}" else " · skipped: ${outcome.skippedTaskErrors.size}"
                outcome.warnings.isNotEmpty() -> " · ${outcome.warnings.first()}"
                else -> ""
            }
            showMessage(baseMsg + extraMsg)
        }.onFailure { err ->
            showMessage(err.message ?: if (lang == "ru") "Ошибка импорта JSON плана" else "Plan JSON import failed")
        }
    }

    fun exportPlanJsonString(): String {
        val s = settings.value
        return PlanJsonCodec.exportToJson(
            tasksWithSubtasks = tasks.value,
            dataset = _dataset.value,
            accountStock = materialInventory.value,
            weeklyBossStatuses = weeklyBossStatuses.value,
            currentWeekKey = TodayDungeonResolver.currentServerWeekKey(s.server),
            server = s.server,
            lang = s.language,
        )
    }

    // --- Calculator ---

    fun updateCalcConfig(transform: (CalcConfigState) -> CalcConfigState) {
        _calcConfig.value = transform(_calcConfig.value)
    }

    fun openCharacterInCalculator(charId: String) {
        val acc = accountCharacters.value.firstOrNull { it.characterId == charId }
        val curLvl = acc?.level?.coerceIn(1, 90) ?: 1
        val curAscended = acc?.let { ResourceCalculatorEngine.isAscendedAtBoundary(curLvl, it.ascension) } ?: false
        _calcConfig.value = _calcConfig.value.copy(
            mode = CalcMode.CHARACTER,
            selectedCharacterId = charId,
            currentLevel = curLvl,
            currentAscended = curAscended,
            targetLevel = 90,
            targetAscended = false,
            highCapTarget = 90,
            currentTalents = if (acc != null) {
                Triple(acc.talentAuto.coerceIn(1, 10), acc.talentSkill.coerceIn(1, 10), acc.talentBurst.coerceIn(1, 10))
            } else {
                Triple(1, 1, 1)
            },
            targetTalents = Triple(
                maxOf(acc?.talentAuto ?: 1, 1),
                maxOf(acc?.talentSkill ?: 1, 9),
                maxOf(acc?.talentBurst ?: 1, 9),
            ),
        )
        selectTab(MainTab.CALC)
    }

    fun openWeaponInCalculator(weaponId: String) {
        val acc = accountWeapons.value.firstOrNull { it.weaponId == weaponId }
        val curLvl = acc?.level?.coerceIn(1, 90) ?: 1
        val curAscended = acc?.let { ResourceCalculatorEngine.isAscendedAtBoundary(curLvl, it.ascension) } ?: false
        _calcConfig.value = _calcConfig.value.copy(
            mode = CalcMode.WEAPON,
            selectedWeaponId = weaponId,
            currentLevel = curLvl,
            currentAscended = curAscended,
            targetLevel = 90,
            targetAscended = false,
        )
        selectTab(MainTab.CALC)
    }

    fun updateMaterialStock(materialId: String, newCount: Int) {
        setAccountMaterialCount(materialId, newCount.coerceAtLeast(0).toLong())
    }

    fun addCalculationToPlanner(initialOwnedMora: Long? = null) = viewModelScope.launch {
        val cfg = _calcConfig.value
        val s = settings.value
        val ds = _dataset.value
        val sortOrder = (tasks.value.maxOfOrNull { it.task.sortOrder } ?: -1) + 1

        val pair = if (cfg.mode == CalcMode.CHARACTER) {
            val ch = ds.characters(s.language, s.showBeta).firstOrNull { it.id == cfg.selectedCharacterId } ?: return@launch
            val displayName = resolveArchiveCharName(ch, travelerProfile.value, s.language == "ru")
            val res = ResourceCalculatorEngine.calculateCharacter(
                character = ch,
                currentLevel = cfg.currentLevel,
                targetLevel = cfg.targetLevel,
                highCapTarget = cfg.highCapTarget,
                currentTalents = cfg.currentTalents,
                targetTalents = cfg.targetTalents,
                inventory = emptyMap(),
                materialsCatalog = ds.materials,
                useInventory = false,
                lang = s.language,
                currentAscended = cfg.currentAscended,
                targetAscended = cfg.targetAscended,
                displayNameOverride = displayName,
            )
            val meta = GoalMeta(
                currentLevel = cfg.currentLevel,
                currentAscended = cfg.currentAscended,
                targetLevel = cfg.targetLevel,
                targetAscended = cfg.targetAscended,
                highCapTarget = cfg.highCapTarget,
                currentTalents = listOf(cfg.currentTalents.first, cfg.currentTalents.second, cfg.currentTalents.third),
                targetTalents = listOf(cfg.targetTalents.first, cfg.targetTalents.second, cfg.targetTalents.third),
            )
            ResourceCalculatorEngine.toPlannerGoal(
                result = res,
                category = "characters",
                characterId = ch.id,
                weaponId = null,
                sortOrder = sortOrder,
                lang = s.language,
                goalMetaJson = meta.toJson(),
                sourceGroup = "character",
            )
        } else {
            val w = ds.weapons(s.language, s.showBeta).firstOrNull { it.id == cfg.selectedWeaponId } ?: return@launch
            val res = ResourceCalculatorEngine.calculateWeapon(
                weapon = w,
                currentLevel = cfg.currentLevel,
                targetLevel = cfg.targetLevel,
                inventory = emptyMap(),
                materialsCatalog = ds.materials,
                useInventory = false,
                lang = s.language,
                currentAscended = cfg.currentAscended,
                targetAscended = cfg.targetAscended,
            )
            val meta = GoalMeta(
                currentLevel = cfg.currentLevel,
                currentAscended = cfg.currentAscended,
                targetLevel = cfg.targetLevel,
                targetAscended = cfg.targetAscended,
            )
            ResourceCalculatorEngine.toPlannerGoal(
                result = res,
                category = "weapons",
                characterId = null,
                weaponId = w.id,
                sortOrder = sortOrder,
                lang = s.language,
                goalMetaJson = meta.toJson(),
                sourceGroup = "weapon",
            )
        }

        withContext(Dispatchers.IO) {
            db.withTransaction {
                db.plannerDao().upsertTask(pair.first)
                if (pair.second.isNotEmpty()) db.plannerDao().upsertSubtasks(pair.second)
                if (initialOwnedMora != null && initialOwnedMora > 0L) {
                    db.inventoryDao().upsertMaterialInventory(
                        MaterialInventoryEntity(
                            materialId = ResourceCalculatorEngine.MORA_ID,
                            ownedCount = initialOwnedMora.coerceIn(0L, 9_999_999_999L),
                        ),
                    )
                }
            }
        }
        showMessage(
            if (s.language == "ru") "Цель добавлена в планировщик"
            else "Goal added to Planner",
        )
        selectTab(MainTab.PLAN)
    }

    // --- GOOD Import (Characters, Weapons, Artifacts — NO Materials) & Traveler Setup Wizard ---

    fun importGoodJson(rawJson: String) = viewModelScope.launch {
        val ds = awaitLoadedDataset()
        val lang = settings.value.language
        val res = withContext(Dispatchers.Default) {
            GoodImportEngine.parse(
                rawJson = rawJson,
                charactersCatalog = ds.charactersEn.ifEmpty { ds.charactersRu },
                weaponsCatalog = ds.weaponsEn.ifEmpty { ds.weaponsRu },
            )
        }
        res.onSuccess { outcome ->
            withContext(Dispatchers.IO) {
                db.withTransaction {
                    if (outcome.characters.isNotEmpty()) {
                        db.inventoryDao().clearCharacters()
                        db.inventoryDao().upsertCharacters(outcome.characters)
                    }
                    if (outcome.weapons.isNotEmpty()) {
                        db.inventoryDao().clearWeapons()
                        db.inventoryDao().upsertWeapons(outcome.weapons)
                    }
                    if (outcome.artifacts.isNotEmpty()) {
                        db.inventoryDao().clearArtifacts()
                        db.inventoryDao().upsertArtifacts(outcome.artifacts)
                    }
                }
            }
            _lastGoodReport.value = outcome.report
            showMessage(
                if (lang == "ru") {
                    "GOOD импортирован: ${outcome.report.charactersImported} перс., ${outcome.report.weaponsImported} оруж., ${outcome.report.artifactsImported} арт."
                } else {
                    "GOOD imported: ${outcome.report.charactersImported} chars, ${outcome.report.weaponsImported} weapons, ${outcome.report.artifactsImported} artifacts"
                },
            )
            if (outcome.report.travelerMissing) {
                // Auto-prompt Traveler Wizard when Traveler missing (e.g. Inventory Kamera Cyrillic name bug)
                _showGoodImportModal.value = false
                _showTravelerWizard.value = true
            }
        }.onFailure { err ->
            showMessage(err.message ?: "Ошибка импорта GOOD")
        }
    }

    fun saveTravelerProfile(profile: TravelerProfileEntity) = viewModelScope.launch {
        // Also mirror Traveler element builds into account_characters so Calculator auto-fills them!
        val builds = decodeTravelerBuilds(profile.elementBuildsJson)
        val prefix = if (profile.twin == "lumine") "10000007" else "10000005"
        val entries = builds.map { b ->
            AccountCharacterEntity(
                characterId = "$prefix-${b.element}",
                goodKey = "Traveler${b.element.replaceFirstChar { it.uppercase() }}",
                level = profile.level.coerceIn(1, 90),
                ascension = profile.ascension.coerceIn(0, 6),
                constellation = b.constellation.coerceIn(0, 6),
                talentAuto = b.talentAuto.coerceIn(1, 10),
                talentSkill = b.talentSkill.coerceIn(1, 10),
                talentBurst = b.talentBurst.coerceIn(1, 10),
            )
        }
        withContext(Dispatchers.IO) {
            db.withTransaction {
                db.inventoryDao().upsertTraveler(profile)
                db.inventoryDao().upsertCharacters(entries)
            }
        }
        _showTravelerWizard.value = false
        showMessage(if (settings.value.language == "ru") "Профиль Путешественника сохранён" else "Traveler profile saved")
    }

    fun decodeTravelerBuilds(rawJson: String): List<TravelerElementBuild> {
        val parsed = runCatching {
            json.decodeFromString(ListSerializer(TravelerElementBuild.serializer()), rawJson)
        }.getOrDefault(emptyList())
        val byEl = parsed.associateBy { it.element }
        val allElements = listOf("anemo", "geo", "electro", "dendro", "hydro", "pyro", "cryo")
        return allElements.map { el ->
            byEl[el] ?: TravelerElementBuild(element = el, constellation = 6, talentAuto = 1, talentSkill = 6, talentBurst = 6)
        }
    }

    fun encodeTravelerBuilds(builds: List<TravelerElementBuild>): String =
        json.encodeToString(ListSerializer(TravelerElementBuild.serializer()), builds)

    private fun defaultTravelerProfile(): TravelerProfileEntity {
        val defaultBuilds = listOf("anemo", "geo", "electro", "dendro", "hydro", "pyro", "cryo").map { el ->
            TravelerElementBuild(element = el, constellation = 6, talentAuto = 1, talentSkill = 6, talentBurst = 6)
        }
        return TravelerProfileEntity(
            id = 1,
            twin = "aether",
            customName = "Путешественник",
            level = 90,
            ascension = 6,
            weaponId = "11521", // Exaiphanes Blade ("Клинок озарения") default!
            weaponLevel = 90,
            weaponRefinement = 5,
            elementBuildsJson = encodeTravelerBuilds(defaultBuilds),
        )
    }

    // --- Wishes & Capturing Radiance ---

    private fun standard5StarNamesLower(): Set<String> {
        val ds = _dataset.value
        val stdIds = ds.config.standard5StarIds.toSet()
        val names = mutableSetOf(
            "jean", "diluc", "qiqi", "mona", "keqing", "tighnari", "dehya", "yumemizuki mizuki", "mizuki",
            "джинн", "дилюк", "ци ци", "мона", "кэ цин", "тигнари", "дэхья", "мидзуки", "юмэмидзуки мидзуки",
        )
        ds.charactersRu.filter { it.id in stdIds || it.isStandard }.forEach { names.add(it.name.lowercase()) }
        ds.charactersEn.filter { it.id in stdIds || it.isStandard }.forEach { names.add(it.name.lowercase()) }
        return names
    }

    fun addManualWishPulls(bannerType: String, count: Int) = viewModelScope.launch {
        val current = bannerPityStates.value[bannerType] ?: CapturingRadianceEngine.defaultState(bannerType)
        db.wishDao().upsertPityState(CapturingRadianceEngine.addManualPulls(current, count))
    }

    fun setManualPity(bannerType: String, newPity5: Int, newPity4: Int) = viewModelScope.launch {
        val current = bannerPityStates.value[bannerType] ?: CapturingRadianceEngine.defaultState(bannerType)
        val cap = CapturingRadianceEngine.hardPityFor(bannerType)
        db.wishDao().upsertPityState(
            current.copy(
                pity5 = newPity5.coerceIn(0, cap),
                pity4 = newPity4.coerceIn(0, 10),
            ),
        )
    }

    /** Atomically updates pity counters and starting guarantee / Fate Point status from the Edit Pity dialog. */
    fun updateManualBannerEdit(
        bannerType: String,
        newPity5: Int,
        newPity4: Int,
        newGuaranteed: Boolean? = null,
        newFatePoints: Int? = null,
    ) = viewModelScope.launch {
        val current = bannerPityStates.value[bannerType] ?: CapturingRadianceEngine.defaultState(bannerType)
        val cap = CapturingRadianceEngine.hardPityFor(bannerType)
        val choices = CapturingRadianceEngine.availableOutcomes(current)
        val updated = when (bannerType) {
            CapturingRadianceEngine.BANNER_EVENT -> {
                val g = if (newGuaranteed != null && choices.canToggleStatusManually) newGuaranteed else current.guaranteed
                current.copy(
                    pity5 = newPity5.coerceIn(0, cap),
                    pity4 = newPity4.coerceIn(0, 10),
                    guaranteed = g,
                )
            }
            CapturingRadianceEngine.BANNER_WEAPON, CapturingRadianceEngine.BANNER_CHRONICLED -> {
                val fp = newFatePoints?.coerceIn(0, 1) ?: current.fatePoints
                current.copy(
                    pity5 = newPity5.coerceIn(0, cap),
                    pity4 = newPity4.coerceIn(0, 10),
                    fatePoints = fp,
                )
            }
            else -> current.copy(
                pity5 = newPity5.coerceIn(0, cap),
                pity4 = newPity4.coerceIn(0, 10),
            )
        }
        db.wishDao().upsertPityState(updated)
    }

    fun toggleBannerStatus(bannerType: String) = viewModelScope.launch {
        val current = bannerPityStates.value[bannerType] ?: CapturingRadianceEngine.defaultState(bannerType)
        val next = CapturingRadianceEngine.toggleStatus(current)
        if (next == current && bannerType == CapturingRadianceEngine.BANNER_EVENT && current.radianceCounter >= 3 && !current.guaranteed) {
            showMessage(
                if (settings.value.language == "ru") "Счётчик Сияния 3/3 — следующее 5★ гарантированно Пленительное сияние"
                else "Radiance 3/3 — next 5★ is guaranteed Capturing Radiance",
            )
            return@launch
        }
        db.wishDao().upsertPityState(next)
    }

    fun setManualRadianceCounter(newVal: Int) = viewModelScope.launch {
        val current = bannerPityStates.value[CapturingRadianceEngine.BANNER_EVENT]
            ?: CapturingRadianceEngine.defaultState(CapturingRadianceEngine.BANNER_EVENT)
        db.wishDao().upsertPityState(CapturingRadianceEngine.setManualRadianceCounter(current, newVal))
    }

    fun recordManualFiveStar(
        bannerType: String,
        outcome: FiveStarOutcome,
        itemName: String,
    ) = viewModelScope.launch {
        val current = bannerPityStates.value[bannerType] ?: CapturingRadianceEngine.defaultState(bannerType)
        val pityAtDrop = (current.pity5 + 1).coerceIn(1, CapturingRadianceEngine.hardPityFor(bannerType))
        val updatedState = runCatching {
            CapturingRadianceEngine.applyFiveStarOutcome(current, outcome)
        }.getOrElse { err ->
            showMessage(err.message ?: "Недопустимый исход")
            return@launch
        }
        val nowStr = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(ZoneOffset.UTC)
            .format(Instant.now())
        val fallbackName = when (outcome) {
            FiveStarOutcome.CAPTURING_RADIANCE -> if (settings.value.language == "ru") "Ивентовый 5★ (Сияние)" else "Featured 5★ (Radiance)"
            FiveStarOutcome.LOSE_50_50 -> if (settings.value.language == "ru") "Стандартный 5★" else "Standard 5★"
            FiveStarOutcome.FATE_POINT_LOSE -> if (settings.value.language == "ru") "Другой 5★" else "Off-path 5★"
            else -> if (settings.value.language == "ru") "Целевой 5★" else "Featured 5★"
        }
        val record = WishRecordEntity(
            id = "manual_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}",
            bannerType = bannerType,
            gachaType = bannerType,
            itemName = itemName.trim().ifBlank { fallbackName },
            itemType = if (bannerType == CapturingRadianceEngine.BANNER_WEAPON) "Weapon" else "Character",
            rarity = 5,
            time = nowStr,
            pity = pityAtDrop,
            outcome = outcome.code,
            manual = true,
        )
        withContext(Dispatchers.IO) {
            db.withTransaction {
                db.wishDao().upsertWish(record)
                db.wishDao().upsertPityState(updatedState)
            }
        }
    }

    fun importWishesFromAuthkey(authkeyUrl: String) = viewModelScope.launch {
        val lang = settings.value.language
        _wishSyncProgress.value = if (lang == "ru") "Подключение к истории молитв..." else "Connecting..."
        val existing = db.wishDao().getAllWishesChronological()
        val result = WishImportEngine.fetchFromAuthkeyUrl(
            rawUrl = authkeyUrl,
            existingRecords = existing,
            standard5StarNamesLower = standard5StarNamesLower(),
            onProgress = { msg -> _wishSyncProgress.value = msg },
        )
        _wishSyncProgress.value = null
        _pendingAuthkeyUrl.value = null // Immediately drop temporary authkey from RAM!
        result.onSuccess { res ->
            withContext(Dispatchers.IO) {
                db.withTransaction {
                    db.wishDao().upsertWishes(res.mergedRecords)
                    db.wishDao().upsertPityStates(res.updatedStates)
                }
            }
            _showWishImportModal.value = false
            showMessage(
                if (lang == "ru") "Загружено новых круток: ${res.newAddedCount}"
                else "Imported ${res.newAddedCount} new pulls",
            )
        }.onFailure { err ->
            showMessage(err.message ?: "Ошибка загрузки круток")
        }
    }

    fun importWishesFromJson(rawJson: String) = viewModelScope.launch {
        awaitLoadedDataset()
        val lang = settings.value.language
        val existing = db.wishDao().getAllWishesChronological()
        val result = withContext(Dispatchers.Default) {
            WishImportEngine.importFromJson(rawJson, existing, standard5StarNamesLower())
        }
        result.onSuccess { res ->
            withContext(Dispatchers.IO) {
                db.withTransaction {
                    db.wishDao().upsertWishes(res.mergedRecords)
                    db.wishDao().upsertPityStates(res.updatedStates)
                }
            }
            _showWishImportModal.value = false
            showMessage(
                if (lang == "ru") "Импорт ${res.sourceLabel}: +${res.newAddedCount} круток"
                else "${res.sourceLabel} imported: +${res.newAddedCount} pulls",
            )
        }.onFailure { err ->
            showMessage(err.message ?: "Ошибка импорта истории молитв")
        }
    }

    fun importWishesFromXlsx(xlsxBytes: ByteArray) = viewModelScope.launch {
        awaitLoadedDataset()
        val lang = settings.value.language
        val existing = db.wishDao().getAllWishesChronological()
        val result = withContext(Dispatchers.Default) {
            WishImportEngine.importFromXlsx(xlsxBytes, existing, standard5StarNamesLower())
        }
        result.onSuccess { res ->
            withContext(Dispatchers.IO) {
                db.withTransaction {
                    db.wishDao().upsertWishes(res.mergedRecords)
                    db.wishDao().upsertPityStates(res.updatedStates)
                }
            }
            _showWishImportModal.value = false
            showMessage(
                if (lang == "ru") "Импорт ${res.sourceLabel}: +${res.newAddedCount} круток"
                else "${res.sourceLabel} imported: +${res.newAddedCount} pulls",
            )
        }.onFailure { err ->
            showMessage(
                err.message ?: if (lang == "ru") "Ошибка импорта .xlsx Paimon.moe" else "Failed to import Paimon.moe .xlsx",
            )
        }
    }

    fun exportWishesUigf(): String = WishImportEngine.exportUigfV4(wishes.value, lang = settings.value.language)
    fun exportWishesPaimonMoe(): String = WishImportEngine.exportPaimonMoeJson(wishes.value, bannerPityStates.value)

    // --- HoYoLAB Daily Check-In ---

    fun markHoyolabCheckedInToday() = viewModelScope.launch {
        val dayKey = TodayDungeonResolver.currentServerDayKey(settings.value.server)
        prefs.setLastHoyolabCheckInDay(dayKey)
    }

    // --- Promo Codes ---

    fun togglePromoRedeemed(code: String) = viewModelScope.launch {
        val upper = code.trim().uppercase()
        if (upper in redeemedCodes.value) {
            db.promoDao().unmarkRedeemed(upper)
        } else {
            db.promoDao().markRedeemed(RedeemedCodeEntity(upper))
        }
    }

    fun markPromoRedeemed(code: String) = viewModelScope.launch {
        db.promoDao().markRedeemed(RedeemedCodeEntity(code.trim().uppercase()))
    }

    // --- Full Unified Local Backup (single .json, strictly NO authkey / cookies!) ---

    suspend fun buildFullBackupJson(): String = withContext(Dispatchers.IO) {
        val allTasks = db.plannerDao().getAllTasksWithSubtasks()
        val payload = FullBackupPayload(
            settings = prefs.getSettings(),
            tasks = allTasks.map { it.task },
            subtasks = allTasks.flatMap { it.subtasks },
            materialInventory = db.inventoryDao().getAllMaterialInventory(),
            weeklyBossStatuses = db.plannerDao().getAllWeeklyBossStatuses(),
            inventoryMaterials = db.inventoryDao().getAllMaterials(),
            accountCharacters = db.inventoryDao().getAllCharacters(),
            accountWeapons = db.inventoryDao().getAllWeapons(),
            accountArtifacts = db.inventoryDao().getAllArtifacts(),
            travelerProfile = db.inventoryDao().getTraveler(),
            wishes = db.wishDao().getAllWishesChronological(),
            bannerPityStates = db.wishDao().getAllPityStates(),
            redeemedCodes = db.promoDao().getAllRedeemed(),
        )
        FullBackupCodec.encode(payload)
    }

    fun restoreFullBackupJson(rawJson: String) = viewModelScope.launch {
        val lang = settings.value.language
        FullBackupCodec.decode(rawJson).onSuccess { payload ->
            val validTaskIds = payload.tasks.map { it.id }.toSet()
            val safeSubtasks = payload.subtasks.filter { it.taskId in validTaskIds }

            // Lossless migration when restoring a v1.0.3 (or older) backup that lacks materialInventory
            val restoredMaterialInventory = if (payload.materialInventory.isNotEmpty()) {
                payload.materialInventory
            } else {
                val merged = linkedMapOf<String, Long>()
                payload.inventoryMaterials.forEach { m ->
                    if (m.materialId.isNotBlank() && m.count > 0) {
                        merged[m.materialId] = maxOf(merged[m.materialId] ?: 0L, m.count.toLong())
                    }
                }
                safeSubtasks.forEach { s ->
                    val mid = s.materialId
                    if (!mid.isNullOrBlank() && s.current > 0) {
                        merged[mid] = maxOf(merged[mid] ?: 0L, s.current.toLong())
                    }
                }
                merged.map { (mid, qty) -> MaterialInventoryEntity(materialId = mid, ownedCount = qty) }
            }

            withContext(Dispatchers.IO) {
                db.withTransaction {
                    db.plannerDao().clearSubtasks()
                    db.plannerDao().clearTasks()
                    db.plannerDao().clearWeeklyBossStatuses()
                    if (payload.tasks.isNotEmpty()) db.plannerDao().upsertTasks(payload.tasks)
                    if (safeSubtasks.isNotEmpty()) db.plannerDao().upsertSubtasks(safeSubtasks)
                    if (payload.weeklyBossStatuses.isNotEmpty()) db.plannerDao().upsertWeeklyBossStatuses(payload.weeklyBossStatuses)

                    db.inventoryDao().clearMaterialInventory()
                    if (restoredMaterialInventory.isNotEmpty()) db.inventoryDao().upsertMaterialInventoryAll(restoredMaterialInventory)
                    db.inventoryDao().clearMaterials()
                    if (payload.inventoryMaterials.isNotEmpty()) db.inventoryDao().upsertMaterials(payload.inventoryMaterials)
                    db.inventoryDao().clearCharacters()
                    if (payload.accountCharacters.isNotEmpty()) db.inventoryDao().upsertCharacters(payload.accountCharacters)
                    db.inventoryDao().clearWeapons()
                    if (payload.accountWeapons.isNotEmpty()) db.inventoryDao().upsertWeapons(payload.accountWeapons)
                    db.inventoryDao().clearArtifacts()
                    if (payload.accountArtifacts.isNotEmpty()) db.inventoryDao().upsertArtifacts(payload.accountArtifacts)
                    db.inventoryDao().clearTraveler()
                    payload.travelerProfile?.let { db.inventoryDao().upsertTraveler(it) }

                    db.wishDao().clearWishes()
                    if (payload.wishes.isNotEmpty()) db.wishDao().upsertWishes(payload.wishes)
                    db.wishDao().clearPityStates()
                    if (payload.bannerPityStates.isNotEmpty()) db.wishDao().upsertPityStates(payload.bannerPityStates)

                    db.promoDao().clearRedeemed()
                    payload.redeemedCodes.forEach { db.promoDao().markRedeemed(it) }
                }
                prefs.restoreFromBackup(payload.settings)
            }
            ResinNotificationScheduler.reschedule(
                appContext,
                payload.settings.resinNotifyEnabled,
                payload.settings.resinAmount,
                payload.settings.resinUpdatedAtMs,
                payload.settings.language,
            )
            showMessage(
                if (lang == "ru") "Бэкап восстановлен (${payload.tasks.size} целей, ${payload.wishes.size} круток)"
                else "Backup restored (${payload.tasks.size} goals, ${payload.wishes.size} pulls)",
            )
        }.onFailure { err ->
            showMessage(err.message ?: "Не удалось прочитать бэкап")
        }
    }

    /** Completely clears all user data (Room tables + DataStore user settings) while keeping the offline dataset. */
    fun resetAllUserData() = viewModelScope.launch {
        val currentLang = settings.value.language
        val dsMeta = _dataset.value.manifest
        withContext(Dispatchers.IO) {
            db.withTransaction {
                db.plannerDao().clearSubtasks()
                db.plannerDao().clearTasks()
                db.plannerDao().clearWeeklyBossStatuses()
                db.inventoryDao().clearMaterialInventory()
                db.inventoryDao().clearMaterials()
                db.inventoryDao().clearCharacters()
                db.inventoryDao().clearWeapons()
                db.inventoryDao().clearArtifacts()
                db.inventoryDao().clearTraveler()
                db.wishDao().clearWishes()
                db.wishDao().clearPityStates()
                db.promoDao().clearRedeemed()
            }
            prefs.resetAll(dsMeta.dataVersion, dsMeta.generatedAt)
        }
        ResinNotificationScheduler.cancelAll(appContext)
        _lastGoodReport.value = null
        _pendingAuthkeyUrl.value = null
        _calcConfig.value = CalcConfigState()
        _tabBackStack.value = emptyList()
        _activeTab.value = MainTab.PLAN
        _showSettingsModal.value = false
        _showFypMenu.value = false
        cancelUpdateDownload()
        _appUpdateState.value = AppUpdateUiState()
        showMessage(
            if (currentLang == "ru") "Все данные и настройки сброшены"
            else "All data and settings have been reset",
        )
    }

    // --- In-App Updates (GitHub Releases) ---

    fun checkForAppUpdates(manual: Boolean) = viewModelScope.launch {
        val current = _appUpdateState.value
        if (current.checking || current.downloading) return@launch

        val curSettings = prefs.getSettings()
        val ru = curSettings.language == "ru"
        val nowMs = System.currentTimeMillis()
        if (!manual && !AppUpdateEngine.shouldRunAutoCheck(curSettings.lastUpdateCheckMs, nowMs)) {
            return@launch
        }

        _appUpdateState.value = current.copy(
            checking = true,
            status = if (manual) UpdateCheckStatus.CHECKING else current.status,
            errorMessage = if (manual) null else current.errorMessage,
        )

        val currentVersion = BuildConfig.VERSION_NAME
        val result = AppUpdateEngine.fetchLatestRelease(currentVersion)
        result.onSuccess { release ->
            prefs.setLastUpdateCheckMs(System.currentTimeMillis())
            val stateAfterFetch = _appUpdateState.value
            if (release != null && AppUpdateEngine.isNewerVersion(release.normalizedVersion, currentVersion)) {
                val shouldShow = AppUpdateEngine.shouldPromptForUpdate(
                    remoteVersion = release.normalizedVersion,
                    currentVersion = currentVersion,
                    skippedVersion = curSettings.skippedUpdateVersion,
                    manual = manual,
                )
                val keepCachedApk = stateAfterFetch.downloadedApkVersion == release.normalizedVersion
                _appUpdateState.value = stateAfterFetch.copy(
                    checking = false,
                    release = release,
                    status = UpdateCheckStatus.UPDATE_AVAILABLE,
                    dialogVisible = shouldShow || stateAfterFetch.dialogVisible,
                    downloadedApkPath = if (keepCachedApk) stateAfterFetch.downloadedApkPath else null,
                    downloadedApkVersion = if (keepCachedApk) stateAfterFetch.downloadedApkVersion else "",
                    awaitingInstallPermission = false,
                    errorMessage = null,
                )
            } else {
                val cleanCurrent = AppUpdateEngine.normalizeVersion(currentVersion).ifBlank { currentVersion }
                _appUpdateState.value = stateAfterFetch.copy(
                    checking = false,
                    status = UpdateCheckStatus.UP_TO_DATE,
                    errorMessage = null,
                )
                if (manual) {
                    showMessage(
                        if (ru) "Установлена последняя версия (v$cleanCurrent)"
                        else "You are on the latest version (v$cleanCurrent)",
                    )
                }
            }
        }.onFailure {
            val stateAfterFetch = _appUpdateState.value
            _appUpdateState.value = stateAfterFetch.copy(
                checking = false,
                status = if (manual) UpdateCheckStatus.ERROR else stateAfterFetch.status,
                errorMessage = if (manual) {
                    if (ru) "Ошибка сети при проверке обновлений"
                    else "Network error checking for updates"
                } else {
                    stateAfterFetch.errorMessage
                },
            )
            if (manual) {
                showMessage(
                    if (ru) "Не удалось проверить обновления. Проверьте подключение."
                    else "Could not check for updates. Check your connection.",
                )
            }
        }
    }

    fun openAvailableUpdateDialog() {
        val current = _appUpdateState.value
        if (current.release != null) {
            _appUpdateState.value = current.copy(dialogVisible = true, errorMessage = null)
        } else {
            checkForAppUpdates(manual = true)
        }
    }

    fun startUpdateDownload() {
        val current = _appUpdateState.value
        val release = current.release ?: return
        if (current.downloading) return

        val ru = settings.value.language == "ru"
        updateDownloadJob?.cancel()
        _appUpdateState.value = current.copy(
            downloading = true,
            downloadedBytes = 0L,
            totalBytes = release.apkSizeBytes,
            awaitingInstallPermission = false,
            errorMessage = null,
        )

        updateDownloadJob = viewModelScope.launch {
            try {
                val result = AppUpdateEngine.downloadApk(
                    release = release,
                    cacheDir = appContext.cacheDir,
                    currentVersion = BuildConfig.VERSION_NAME,
                    onProgress = { dl, total ->
                        _appUpdateState.value = _appUpdateState.value.copy(
                            downloadedBytes = dl,
                            totalBytes = total,
                        )
                    },
                    registerCall = { call -> activeUpdateCall = call },
                )
                result.onSuccess { apkFile ->
                    val latest = _appUpdateState.value
                    _appUpdateState.value = latest.copy(
                        downloading = false,
                        downloadedBytes = apkFile.length(),
                        totalBytes = apkFile.length(),
                        downloadedApkPath = apkFile.absolutePath,
                        downloadedApkVersion = release.normalizedVersion,
                        pendingAutoInstallTrigger = latest.pendingAutoInstallTrigger + 1,
                        errorMessage = null,
                    )
                }.onFailure {
                    _appUpdateState.value = _appUpdateState.value.copy(
                        downloading = false,
                        errorMessage = if (ru) "Не удалось скачать APK. Попробуйте ещё раз или откройте GitHub."
                        else "Failed to download APK. Try again or open GitHub.",
                    )
                }
            } catch (_: CancellationException) {
                _appUpdateState.value = _appUpdateState.value.copy(
                    downloading = false,
                    downloadedBytes = 0L,
                    errorMessage = null,
                )
            } finally {
                activeUpdateCall = null
            }
        }
    }

    fun cancelUpdateDownload() {
        updateDownloadJob?.cancel()
        updateDownloadJob = null
        activeUpdateCall?.cancel()
        activeUpdateCall = null
        _appUpdateState.value = _appUpdateState.value.copy(
            downloading = false,
            downloadedBytes = 0L,
            errorMessage = null,
        )
    }

    fun dismissUpdateDialog() {
        if (_appUpdateState.value.downloading) {
            cancelUpdateDownload()
        }
        _appUpdateState.value = _appUpdateState.value.copy(
            dialogVisible = false,
            awaitingInstallPermission = false,
            errorMessage = null,
        )
    }

    fun skipCurrentUpdate() {
        val version = _appUpdateState.value.release?.normalizedVersion.orEmpty()
        if (_appUpdateState.value.downloading) {
            cancelUpdateDownload()
        }
        _appUpdateState.value = _appUpdateState.value.copy(
            dialogVisible = false,
            awaitingInstallPermission = false,
            errorMessage = null,
        )
        if (version.isNotBlank()) {
            viewModelScope.launch {
                prefs.setSkippedUpdateVersion(version)
            }
        }
    }

    fun setUpdateAwaitingPermission(awaiting: Boolean) {
        _appUpdateState.value = _appUpdateState.value.copy(awaitingInstallPermission = awaiting)
    }

    fun setUpdateError(message: String?) {
        _appUpdateState.value = _appUpdateState.value.copy(errorMessage = message)
    }

    override fun onCleared() {
        activeUpdateCall?.cancel()
        activeUpdateCall = null
        super.onCleared()
    }

    // --- Android Share Intent / File & Notification Routing ---

    fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val notifTab = intent.getStringExtra(ResinNotificationScheduler.EXTRA_NOTIFICATION_TAB)
        if (!notifTab.isNullOrBlank()) {
            intent.removeExtra(ResinNotificationScheduler.EXTRA_NOTIFICATION_TAB)
            when (notifTab.lowercase()) {
                "plan" -> selectTab(MainTab.PLAN)
                "calc" -> selectTab(MainTab.CALC)
                "archive" -> selectTab(MainTab.ARCHIVE)
                "wishes" -> selectTab(MainTab.WISHES)
                "more" -> selectTab(MainTab.MORE)
            }
            return
        }
        val action = intent.action
        if (action == Intent.ACTION_SEND) {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
            if (!sharedText.isNullOrBlank()) {
                routeSharedText(sharedText)
                return
            }
            @Suppress("DEPRECATION")
            val streamUri = intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
            if (streamUri != null) {
                readUriAndRouteFile(streamUri)
            }
        } else if (action == Intent.ACTION_VIEW) {
            intent.data?.let { readUriAndRouteFile(it) }
        }
    }

    fun checkClipboardForAuthkey(): String? {
        val text = ExternalLinksHelper.readClipboardText(appContext)
        return WishImportEngine.extractAuthkeyUrl(text)
    }

    private fun routeSharedText(text: String) {
        val authUrl = WishImportEngine.extractAuthkeyUrl(text)
        if (authUrl != null) {
            _pendingAuthkeyUrl.value = authUrl
            _activeTab.value = MainTab.WISHES
            _showWishImportModal.value = true
            return
        }
        routeRawJson(text)
    }

    private fun readUriAndRouteFile(uri: Uri) = viewModelScope.launch {
        val bytes = withContext(Dispatchers.IO) {
            runCatching {
                appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()
        }
        if (bytes == null || bytes.isEmpty()) return@launch
        if (WishImportEngine.isZipOrXlsxBytes(bytes)) {
            selectTab(MainTab.WISHES)
            importWishesFromXlsx(bytes)
            return@launch
        }
        val raw = bytes.toString(Charsets.UTF_8)
        if (raw.isNotBlank()) {
            routeRawJson(raw)
        }
    }

    private fun routeRawJson(raw: String) {
        when {
            raw.contains("\"fyp-backup-v1\"") -> restoreFullBackupJson(raw)
            raw.contains("\"fyp-plan-v1\"") -> {
                _activeTab.value = MainTab.PLAN
                importPlanJson(raw)
            }
            raw.contains("\"GOOD\"") || (raw.contains("\"dbVersion\"") && raw.contains("\"characters\"")) -> {
                _activeTab.value = MainTab.CALC
                importGoodJson(raw)
            }
            raw.contains("\"hk4e\"") || raw.contains("\"wish-counter-") || raw.contains("\"uigf_gacha_type\"") || raw.contains("\"uigf_version\"") || raw.contains("\"character-event\"") -> {
                selectTab(MainTab.WISHES)
                importWishesFromJson(raw)
            }
            else -> showMessage(
                if (settings.value.language == "ru") "Не удалось определить тип файла (поддерживаются JSON и Paimon.moe .xlsx)"
                else "Unable to detect file type (JSON and Paimon.moe .xlsx supported)",
            )
        }
    }
}
