package com.sirezhakrutoi.fyp.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.sirezhakrutoi.fyp.R
import com.sirezhakrutoi.fyp.data.local.AccountCharacterEntity
import com.sirezhakrutoi.fyp.data.local.ArtifactSlotPlan
import com.sirezhakrutoi.fyp.data.local.ArtifactStatCatalog
import com.sirezhakrutoi.fyp.data.local.GoalMeta
import com.sirezhakrutoi.fyp.data.local.PlannerSubtaskEntity
import com.sirezhakrutoi.fyp.data.local.PlannerTaskEntity
import com.sirezhakrutoi.fyp.data.local.PlannerTaskWithSubtasks
import com.sirezhakrutoi.fyp.data.local.TravelerProfileEntity
import com.sirezhakrutoi.fyp.data.model.LoadedDataset
import com.sirezhakrutoi.fyp.data.model.MaterialRecord
import com.sirezhakrutoi.fyp.domain.AccountWarehouseTotals
import com.sirezhakrutoi.fyp.domain.AlchemyStep
import com.sirezhakrutoi.fyp.domain.ExternalLinksHelper
import com.sirezhakrutoi.fyp.domain.FarmableCategory
import com.sirezhakrutoi.fyp.domain.FarmableNowItem
import com.sirezhakrutoi.fyp.domain.GoalResinSummary
import com.sirezhakrutoi.fyp.domain.GoalWaterfallSnapshot
import com.sirezhakrutoi.fyp.domain.ResinCalculator
import com.sirezhakrutoi.fyp.domain.ResourceCalculatorEngine
import com.sirezhakrutoi.fyp.domain.TodayDungeonResolver
import com.sirezhakrutoi.fyp.domain.WaterfallPlannerEngine
import com.sirezhakrutoi.fyp.domain.WaterfallSubtaskAllocation
import com.sirezhakrutoi.fyp.domain.WaterfallXpAllocation
import com.sirezhakrutoi.fyp.ui.FypViewModel
import com.sirezhakrutoi.fyp.ui.components.FypCard
import com.sirezhakrutoi.fyp.ui.components.FypGameModal
import com.sirezhakrutoi.fyp.ui.components.FypOutlinedButton
import com.sirezhakrutoi.fyp.ui.components.FypParchmentButton
import com.sirezhakrutoi.fyp.ui.components.FypSegmentBar
import com.sirezhakrutoi.fyp.ui.components.MaterialSourceModal
import com.sirezhakrutoi.fyp.ui.components.RarityPortrait
import com.sirezhakrutoi.fyp.ui.modals.PlanTaskEditorModal
import com.sirezhakrutoi.fyp.ui.theme.FypColors
import com.sirezhakrutoi.fyp.ui.theme.FypDimens
import com.sirezhakrutoi.fyp.ui.theme.tnum
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.ceil

private enum class SubtaskBlock { ASCENSION, TALENTS, WEAPON, OTHER }

private data class StockEditContext(
    val ownerTask: PlannerTaskWithSubtasks,
    val subtask: PlannerSubtaskEntity,
    val allocation: WaterfallSubtaskAllocation?,
)

private val LEGACY_RESIN_NOTE_RE = Regex(
    "^(?:Оценка смолы|Est\\.\\s*resin):\\s*~?\\d+\\s*(?:\\(~?\\d+\\s*(?:дн\\.|d)\\))?\\s*(?:[•·]\\s*)?",
    RegexOption.IGNORE_CASE,
)

private fun cleanLegacyResinNote(raw: String): String =
    raw.trim().replace(LEGACY_RESIN_NOTE_RE, "").trim()

private const val MORA_ICON_URL = "https://gi.yatta.moe/assets/UI/UI_ItemIcon_202.png"
private const val HERO_WIT_ICON_URL = "https://gi.yatta.moe/assets/UI/UI_ItemIcon_104003.png"
private const val ADV_EXP_ICON_URL = "https://gi.yatta.moe/assets/UI/UI_ItemIcon_104002.png"
private const val WANDERER_ICON_URL = "https://gi.yatta.moe/assets/UI/UI_ItemIcon_104001.png"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlanScreen(vm: FypViewModel) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsState()
    val tasks by vm.tasks.collectAsState()
    val dataset by vm.dataset.collectAsState()
    val accChars by vm.accountCharacters.collectAsState()
    val traveler by vm.travelerProfile.collectAsState()
    val accountStock by vm.materialInventory.collectAsState()
    val weeklyBossStatuses by vm.weeklyBossStatuses.collectAsState()
    val lang = settings.language
    val ru = lang == "ru"

    // Live resin ticker every 30s
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(30_000L)
        }
    }
    val resinSnap = remember(settings.resinAmount, settings.resinUpdatedAtMs, nowMs) {
        ResinCalculator.compute(settings.resinAmount, settings.resinUpdatedAtMs, nowMs)
    }

    // Screen-level UI state (survives LazyColumn scroll and live Room Flow updates!)
    var selectedCategory by remember { mutableStateOf("all") }
    var resinFilter by remember { mutableIntStateOf(0) } // 0 = All, 1 = Resin, 2 = Resinless
    var farmableExpanded by remember { mutableStateOf(true) }
    val expandedTaskIds = remember { mutableStateMapOf<String, Boolean>() }
    val expandedWeaponTaskIds = remember { mutableStateMapOf<String, Boolean>() }
    val expandedArtifactTaskIds = remember { mutableStateMapOf<String, Boolean>() }
    val activeBlockByTaskId = remember { mutableStateMapOf<String, SubtaskBlock?>() }
    val hideDoneByTaskId = remember { mutableStateMapOf<String, Boolean>() }

    // Modals & dialogs
    var showResinEdit by remember { mutableStateOf(false) }
    var showMoraModal by remember { mutableStateOf(false) }
    var moraModalContext by remember { mutableStateOf<WaterfallSubtaskAllocation?>(null) }
    var showExpBooksModal by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<PlannerTaskWithSubtasks?>(null) }
    var showCreateTask by remember { mutableStateOf(false) }
    var showPlanImportDialog by remember { mutableStateOf(false) }
    var pendingCompleteSubtask by remember { mutableStateOf<PlannerSubtaskEntity?>(null) }
    var editingStockContext by remember { mutableStateOf<StockEditContext?>(null) }
    var editingArtifactStatsTaskId by remember { mutableStateOf<String?>(null) }
    var inspectedMaterialInfo by remember { mutableStateOf<Pair<MaterialRecord, (() -> Unit)?>?>(null) }

    // File pickers for JSON import / export
    val importPlanFileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val raw = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.getOrNull()
            if (!raw.isNullOrBlank()) vm.importPlanJson(raw)
        }
    }
    val exportPlanFileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) {
            val json = vm.exportPlanJsonString()
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
            }.onSuccess {
                vm.showMessage(if (ru) "План сохранён в JSON" else "Plan exported to JSON")
            }
        }
    }

    val serverDay = remember(settings.server, nowMs) { TodayDungeonResolver.currentServerDayOfWeek(settings.server) }
    val currentServerWeekKey = remember(settings.server, nowMs) { TodayDungeonResolver.currentServerWeekKey(settings.server) }
    val localResetClock = remember(settings.server, nowMs) { TodayDungeonResolver.localResetClockText(settings.server) }

    // Unified Waterfall Priority Allocation (P1 -> P2 -> P3 -> P4 -> sortOrder)
    val waterfall = remember(tasks, accountStock, weeklyBossStatuses, dataset, settings.server, lang, traveler, nowMs) {
        WaterfallPlannerEngine.compute(
            tasks = tasks,
            accountStock = accountStock,
            weeklyBossStatuses = weeklyBossStatuses,
            dataset = dataset,
            server = settings.server,
            lang = lang,
            traveler = traveler,
        )
    }

    val orderedTasks = remember(tasks) {
        tasks.sortedWith(WaterfallPlannerEngine.WATERFALL_COMPARATOR)
    }

    val filteredTasks = remember(orderedTasks, selectedCategory, resinFilter, waterfall) {
        val byCat = when (selectedCategory) {
            "all" -> orderedTasks
            "personal" -> orderedTasks.filter { it.task.category == "personal" || it.task.category == "content" }
            else -> orderedTasks.filter { it.task.category == selectedCategory }
        }
        when (resinFilter) {
            1 -> byCat.filter { tws ->
                val summary = waterfall.byTaskId[tws.task.id]?.resinSummary
                !tws.task.completed && (summary?.hasPendingActionableResinItems == true)
            }
            2 -> byCat.filter { tws ->
                val summary = waterfall.byTaskId[tws.task.id]?.resinSummary
                !tws.task.completed && (
                    summary?.hasPendingResinlessItems == true ||
                        (summary?.hasPendingResinItems != true && tws.task.category in setOf("personal", "content"))
                    )
            }
            else -> byCat
        }
    }

    // Same-priority move bounds so ↑/↓ always reflects actual Waterfall reordering
    val moveBoundsById = remember(orderedTasks) {
        val map = HashMap<String, Pair<Boolean, Boolean>>()
        val grouped = orderedTasks.groupBy { it.task.completed to it.task.priority.uppercase() }
        grouped.values.forEach { bucket ->
            bucket.forEachIndexed { idx, tws ->
                map[tws.task.id] = (idx > 0) to (idx < bucket.lastIndex)
            }
        }
        map
    }

    val accCharsById = remember(accChars) { accChars.associateBy { it.characterId } }
    val firstTaskId = filteredTasks.firstOrNull()?.task?.id

    fun openMaterialStockEditor(ownerTask: PlannerTaskWithSubtasks, sub: PlannerSubtaskEntity, alloc: WaterfallSubtaskAllocation?) {
        val mid = sub.materialId
        when {
            mid == ResourceCalculatorEngine.MORA_ID -> {
                moraModalContext = alloc
                showMoraModal = true
            }
            mid in ResourceCalculatorEngine.EXP_BOOK_IDS -> {
                showExpBooksModal = true
            }
            else -> {
                editingStockContext = StockEditContext(ownerTask, sub, alloc)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // TopBar: FYP crown icon + План + Map + HoYoLAB + Menu + explicit "+" button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_fyp_logo),
                contentDescription = "FYP",
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(6.dp)),
            )
            Spacer(Modifier.width(9.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (ru) "План" else "Plan",
                    style = MaterialTheme.typography.titleLarge,
                    color = FypColors.TextPrimary,
                )
                Text(
                    text = "${if (ru) "ИНП" else "FYP"} · ${settings.server} · ${if (ru) "сброс" else "reset"} $localResetClock",
                    style = MaterialTheme.typography.bodySmall.tnum(),
                    color = FypColors.TextSecondary,
                )
            }
            IconButton(onClick = { vm.openMap(true) }) {
                Icon(Icons.Rounded.Map, contentDescription = if (ru) "Карта AppSample" else "AppSample Map", tint = FypColors.TextSecondary)
            }
            IconButton(
                onClick = {
                    ExternalLinksHelper.openUrl(context, ExternalLinksHelper.HOYOLAB_CHECKIN_URL, settings.linkBrowserMode)
                },
            ) {
                Icon(Icons.Rounded.EventAvailable, contentDescription = "HoYoLAB", tint = FypColors.TextSecondary)
            }
            IconButton(onClick = { vm.setFypMenuVisible(true) }) {
                Icon(Icons.Rounded.Menu, contentDescription = if (ru) "Меню FYP" else "FYP Menu", tint = FypColors.TextSecondary)
            }
            Spacer(Modifier.width(2.dp))
            Surface(
                shape = RoundedCornerShape(FypDimens.RadiusControl),
                color = FypColors.Parchment,
                modifier = Modifier
                    .size(36.dp)
                    .clickable { showCreateTask = true },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = if (ru) "Создать цель" else "New Goal",
                        tint = FypColors.ParchmentInk,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // 1. Resin Strip Card
            item(key = "resin_strip") {
                FypCard(padding = PaddingValues(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AsyncImage(
                            model = "https://gi.yatta.moe/assets/UI/UI_ItemIcon_106.png",
                            contentDescription = if (ru) "Первородная смола" else "Original Resin",
                            modifier = Modifier.size(28.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { showResinEdit = true },
                        ) {
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = "${resinSnap.current}",
                                    style = MaterialTheme.typography.titleMedium.tnum(),
                                    color = if (resinSnap.current >= 160) FypColors.SemWarn else FypColors.TextPrimary,
                                )
                                Text(
                                    text = " / 200",
                                    style = MaterialTheme.typography.bodySmall.tnum(),
                                    color = FypColors.TextMuted,
                                )
                            }
                            Text(
                                text = ResinCalculator.formatCapEta(resinSnap.minutesTo200, lang),
                                style = MaterialTheme.typography.labelSmall.tnum(),
                                color = FypColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            ResinDeltaChip("-20") { vm.adjustResin(-20) }
                            ResinDeltaChip("-40") { vm.adjustResin(-40) }
                            ResinDeltaChip("+60") { vm.adjustResin(+60) }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(FypColors.SurfaceRaised),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth((resinSnap.current / 200f).coerceIn(0f, 1f))
                                .height(4.dp)
                                .background(if (resinSnap.current >= 160) FypColors.SemWarn else FypColors.ElHydro),
                        )
                    }
                }
            }

            // 2. Unified Account Warehouse Bar: Mora (50%) + 3 EXP Books (50%)
            item(key = "warehouse_bar") {
                AccountMoraAndExpBar(
                    totals = waterfall.warehouseTotals,
                    lang = lang,
                    onMoraClick = {
                        moraModalContext = null
                        showMoraModal = true
                    },
                    onExpBooksClick = { showExpBooksModal = true },
                )
            }

            // 3. Collapsible "Можно пофармить" block (Today's Domains + Unlocked Weekly Bosses + Artifact Sets)
            item(key = "farmable_now") {
                FarmableNowCard(
                    items = waterfall.farmableNow,
                    serverDay = serverDay,
                    expanded = farmableExpanded,
                    lang = lang,
                    onToggleExpand = { farmableExpanded = !farmableExpanded },
                    onWeeklyBossToggle = { bossKey -> vm.toggleGlobalWeeklyBossCollected(bossKey) },
                    onItemClick = { item ->
                        when (item.category) {
                            FarmableCategory.WEEKLY_BOSS -> {
                                val bid = item.bossId
                                if (!bid.isNullOrBlank() && !bid.startsWith("mat:")) {
                                    vm.openBossInArchive(bid)
                                } else {
                                    val mat = item.materialId?.let { dataset.materials[it] }
                                    if (mat != null) {
                                        inspectedMaterialInfo = mat to null
                                    }
                                }
                            }
                            FarmableCategory.DOMAIN -> {
                                val mat = item.materialId?.let { dataset.materials[it] }
                                if (mat != null) {
                                    val ownerPair = orderedTasks.firstNotNullOfOrNull { tws ->
                                        tws.sortedSubtasks.firstOrNull { it.materialId == mat.id }?.let { sub ->
                                            Triple(tws, sub, waterfall.byTaskId[tws.task.id]?.bySubtaskId?.get(sub.id))
                                        }
                                    }
                                    val editAction: (() -> Unit)? = ownerPair?.let { (tws, sub, alloc) ->
                                        { openMaterialStockEditor(tws, sub, alloc) }
                                    }
                                    inspectedMaterialInfo = mat to editAction
                                }
                            }
                            FarmableCategory.ARTIFACT_SET -> {
                                // Expand the first matching artifact/character goal if helpful
                                val setId = item.artifactSetId
                                if (!setId.isNullOrBlank()) {
                                    val target = orderedTasks.firstOrNull { !it.task.completed && setId in it.task.artifactSetIds() }
                                    if (target != null) {
                                        expandedTaskIds[target.task.id] = true
                                        expandedArtifactTaskIds[target.task.id] = true
                                    }
                                }
                            }
                        }
                    },
                )
            }

            // 4. 5 Clean Category Filters: Все / Персонажи / Оружие / Артефакты / Заметки
            item(key = "cat_filters") {
                val categories = listOf(
                    "all" to (if (ru) "Все" else "All"),
                    "characters" to (if (ru) "Персонажи" else "Characters"),
                    "weapons" to (if (ru) "Оружие" else "Weapons"),
                    "artifacts" to (if (ru) "Артефакты" else "Artifacts"),
                    "personal" to (if (ru) "Заметки" else "Notes"),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    categories.forEach { (key, label) ->
                        val active = selectedCategory == key
                        Column(
                            modifier = Modifier
                                .clickable { selectedCategory = key }
                                .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                ),
                                color = if (active) FypColors.Gold else FypColors.TextSecondary,
                            )
                            Spacer(Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .width(24.dp)
                                    .height(2.dp)
                                    .background(if (active) FypColors.Gold else Color.Transparent),
                            )
                        }
                    }
                }
            }

            // 5. Quick Resin vs Resinless filter: Все / За смолу / Без смолы
            item(key = "resin_filter") {
                FypSegmentBar(
                    items = if (ru) listOf("Все", "За смолу", "Без смолы") else listOf("All", "Resin", "Resinless"),
                    selectedIndex = resinFilter,
                    onSelect = { resinFilter = it },
                )
            }

            item(key = "json_actions") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FypOutlinedButton(
                        text = if (ru) "Импорт JSON" else "Import JSON",
                        icon = Icons.Rounded.FileUpload,
                        onClick = { showPlanImportDialog = true },
                        modifier = Modifier.weight(1f),
                    )
                    FypOutlinedButton(
                        text = if (ru) "Экспорт JSON" else "Export JSON",
                        icon = Icons.Rounded.FileDownload,
                        onClick = { exportPlanFileLauncher.launch("fyp-plan.json") },
                        enabled = tasks.isNotEmpty(),
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Empty State
            if (filteredTasks.isEmpty()) {
                item(key = "empty_state") {
                    FypCard {
                        val isFilteredEmpty = tasks.isNotEmpty() && (selectedCategory != "all" || resinFilter != 0)
                        Text(
                            text = if (isFilteredEmpty) {
                                if (ru) "По выбранному фильтру целей нет" else "No goals match this filter"
                            } else {
                                if (ru) "Список целей пуст" else "No goals yet"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = FypColors.TextPrimary,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (isFilteredEmpty) {
                                when (resinFilter) {
                                    1 -> if (ru) "Нет активных задач, на которые сейчас можно потратить смолу (уже закрытые еженедельные боссы скрыты до понедельника)."
                                    else "No actionable resin goals right now (weekly bosses already collected this week are hidden until Monday)."
                                    2 -> if (ru) "Нет незавершённых задач без траты смолы."
                                    else "No pending resinless goals."
                                    else -> if (ru) "В этой категории пока нет целей." else "No goals in this category yet."
                                }
                            } else {
                                if (ru) "Нажмите «+» сверху, чтобы создать игровую цель или заметку, добавьте сборку из «Расчёта» или импортируйте JSON-план."
                                else "Tap '+' above to create a game goal or note, add a build from Calculator, or import a JSON plan."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = FypColors.TextSecondary,
                        )
                        Spacer(Modifier.height(10.dp))
                        if (isFilteredEmpty) {
                            FypOutlinedButton(
                                text = if (ru) "Сбросить фильтры" else "Reset Filters",
                                onClick = {
                                    selectedCategory = "all"
                                    resinFilter = 0
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            FypParchmentButton(
                                text = if (ru) "Создать цель" else "Create Goal",
                                icon = Icons.Rounded.Add,
                                onClick = { showCreateTask = true },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            // 6. Goal Cards (strict Waterfall priority order P1 -> P2 -> P3 -> P4 -> sortOrder)
            items(filteredTasks, key = { tws -> tws.task.id }) { tws ->
                val taskId = tws.task.id
                val isExpanded = expandedTaskIds[taskId] ?: (taskId == firstTaskId)
                val isWeaponExpanded = expandedWeaponTaskIds[taskId] ?: false
                val isArtifactExpanded = expandedArtifactTaskIds[taskId] ?: (tws.task.category == "artifacts")
                val activeBlock = activeBlockByTaskId[taskId]
                val hideDone = hideDoneByTaskId[taskId] ?: false
                val (canUp, canDown) = moveBoundsById[taskId] ?: (false to false)

                val isGameBuildCard = tws.task.characterId != null ||
                    tws.task.weaponId != null ||
                    tws.task.artifactSetIds().isNotEmpty() ||
                    tws.task.category in setOf("characters", "weapons", "artifacts") ||
                    tws.subtasks.any { it.materialId != null }

                val snap = waterfall.byTaskId[taskId] ?: GoalWaterfallSnapshot(
                    taskId = taskId,
                    bySubtaskId = emptyMap(),
                    xpAllocation = null,
                    characterAlchemySteps = emptyList(),
                    weaponAlchemySteps = emptyList(),
                    weaponSubtasksTotal = 0,
                    weaponSubtasksDone = 0,
                    weaponRemainingResin = 0,
                    totalProgressUnits = 0,
                    doneProgressUnits = 0,
                    progressFraction = if (tws.task.completed) 1f else 0f,
                    resinSummary = GoalResinSummary(0, 0, 0, 0, false, false, false, false),
                )

                if (isGameBuildCard) {
                    TrainingGuideGoalCard(
                        item = tws,
                        snapshot = snap,
                        resinFilter = resinFilter,
                        dataset = dataset,
                        traveler = traveler,
                        accCharsById = accCharsById,
                        serverDay = serverDay,
                        lang = lang,
                        expanded = isExpanded,
                        weaponExpanded = isWeaponExpanded,
                        artifactExpanded = isArtifactExpanded,
                        activeBlock = activeBlock,
                        hideDoneSubs = hideDone,
                        canMoveUp = canUp,
                        canMoveDown = canDown,
                        onToggleExpand = { expandedTaskIds[taskId] = !isExpanded },
                        onToggleWeaponExpand = { expandedWeaponTaskIds[taskId] = !isWeaponExpanded },
                        onToggleArtifactExpand = { expandedArtifactTaskIds[taskId] = !isArtifactExpanded },
                        onSelectBlock = { activeBlockByTaskId[taskId] = it },
                        onToggleHideDone = { hideDoneByTaskId[taskId] = !hideDone },
                        onEdit = { editingTask = tws },
                        onDelete = { vm.deleteTask(taskId) },
                        onToggleComplete = { vm.toggleTaskCompleted(tws.task) },
                        onMoveUp = { vm.moveTaskOrder(taskId, moveUp = true) },
                        onMoveDown = { vm.moveTaskOrder(taskId, moveUp = false) },
                        onManualSubtaskCheckboxClick = { sub ->
                            if (sub.done) {
                                vm.toggleSubtaskDone(sub, markDone = false)
                            } else if (sub.target > 1 && sub.current < sub.target) {
                                pendingCompleteSubtask = sub
                            } else {
                                vm.toggleSubtaskDone(sub, markDone = true)
                            }
                        },
                        onEditMaterialStock = { sub, alloc -> openMaterialStockEditor(tws, sub, alloc) },
                        onInspectMaterial = { mat, sub, alloc ->
                            inspectedMaterialInfo = mat to { openMaterialStockEditor(tws, sub, alloc) }
                        },
                        onEditExpBooks = { showExpBooksModal = true },
                        onInspectExpRow = {
                            val heroWit = dataset.materials[ResourceCalculatorEngine.HERO_WIT_ID]
                            if (heroWit != null) {
                                inspectedMaterialInfo = heroWit to { showExpBooksModal = true }
                            } else {
                                showExpBooksModal = true
                            }
                        },
                        onWeeklyToggleClick = { bossKey -> vm.toggleGlobalWeeklyBossCollected(bossKey) },
                        onUpdateGoalMeta = { newMeta -> vm.updateTaskGoalMeta(tws.task, newMeta) },
                        onEditArtifactStats = { editingArtifactStatsTaskId = taskId },
                    )
                } else {
                    CompactManualGoalCard(
                        item = tws,
                        expanded = isExpanded,
                        canMoveUp = canUp,
                        canMoveDown = canDown,
                        ru = ru,
                        onToggleExpand = { expandedTaskIds[taskId] = !isExpanded },
                        onEdit = { editingTask = tws },
                        onDelete = { vm.deleteTask(taskId) },
                        onToggleComplete = { vm.toggleTaskCompleted(tws.task) },
                        onMoveUp = { vm.moveTaskOrder(taskId, moveUp = true) },
                        onMoveDown = { vm.moveTaskOrder(taskId, moveUp = false) },
                        onSubtaskCheckboxClick = { sub ->
                            if (sub.done) {
                                vm.toggleSubtaskDone(sub, markDone = false)
                            } else if (sub.target > 1 && sub.current < sub.target) {
                                pendingCompleteSubtask = sub
                            } else {
                                vm.toggleSubtaskDone(sub, markDone = true)
                            }
                        },
                        onSubtaskCountClick = { sub ->
                            editingStockContext = StockEditContext(tws, sub, null)
                        },
                    )
                }
            }

            item(key = "bottom_spacer") { Spacer(Modifier.height(12.dp)) }
        }
    }

    // --- MODALS ---

    // Create / Edit Goal Modal
    if (showCreateTask || editingTask != null) {
        PlanTaskEditorModal(
            existing = editingTask,
            dataset = dataset,
            traveler = traveler,
            accountCharacters = accChars,
            showBeta = settings.showBeta,
            lang = lang,
            onDismiss = {
                showCreateTask = false
                editingTask = null
            },
            onSave = { draft ->
                vm.saveGoalDraft(draft)
                showCreateTask = false
                editingTask = null
            },
        )
    }

    // Material Info / Boss Archive Jump Modal
    inspectedMaterialInfo?.let { (mat, editStockAction) ->
        MaterialSourceModal(
            material = mat,
            dataset = dataset,
            accountOwned = accountStock[mat.id] ?: 0L,
            serverDay = serverDay,
            lang = lang,
            onDismiss = { inspectedMaterialInfo = null },
            onOpenBoss = { bossId -> vm.openBossInArchive(bossId) },
            onEditStock = editStockAction,
        )
    }

    // Unified Account Mora Input Modal (Long-safe, shorthand k/к/m/м, transparent Waterfall breakdown)
    if (showMoraModal) {
        val totals = waterfall.warehouseTotals
        val nf = remember(lang) { NumberFormat.getIntegerInstance(if (ru) Locale("ru") else Locale.US) }
        var moraInput by remember { mutableStateOf(totals.ownedMora.toString()) }
        val parsedMora = ResourceCalculatorEngine.parseShorthandLong(moraInput)
        val ctxAlloc = moraModalContext
        FypGameModal(
            title = if (ru) "Мора на аккаунте" else "Account Mora",
            subtitle = if (ru) {
                "Нужно на весь план: ${ResourceCalculatorEngine.formatCompactLong(totals.requiredPlanMora, lang)}"
            } else {
                "Needed for full plan: ${ResourceCalculatorEngine.formatCompactLong(totals.requiredPlanMora, lang)}"
            },
            onDismiss = {
                showMoraModal = false
                moraModalContext = null
            },
        ) {
            if (ctxAlloc != null) {
                WaterfallBreakdownBanner(
                    accountTotal = ResourceCalculatorEngine.formatCompactLong(ctxAlloc.accountTotal, lang),
                    takenByHigher = ResourceCalculatorEngine.formatCompactLong(ctxAlloc.takenByHigher, lang),
                    availableForGoal = ResourceCalculatorEngine.formatCompactLong(ctxAlloc.availableForGoal, lang),
                    requiredForGoal = ResourceCalculatorEngine.formatCompactLong(ctxAlloc.required, lang),
                    ru = ru,
                )
                Spacer(Modifier.height(10.dp))
            }
            OutlinedTextField(
                value = moraInput,
                onValueChange = { moraInput = it.take(18) },
                label = {
                    Text(
                        if (ru) "Мора (напр. 4.1м, 750к, 2500000)"
                        else "Mora (e.g. 4.1m, 750k, 2500000)",
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                singleLine = true,
                colors = fypModalFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(6.dp))
            val previewVal = parsedMora ?: 0L
            val enoughForPlan = totals.requiredPlanMora > 0L && previewVal >= totals.requiredPlanMora
            Text(
                text = buildString {
                    append("= ${nf.format(previewVal)}")
                    if (totals.requiredPlanMora > 0L) {
                        if (enoughForPlan) {
                            append(if (ru) " · хватает на весь план" else " · covers full plan")
                        } else {
                            val miss = (totals.requiredPlanMora - previewVal).coerceAtLeast(0L)
                            append(
                                if (ru) " · не хватает ${ResourceCalculatorEngine.formatCompactLong(miss, lang)}"
                                else " · missing ${ResourceCalculatorEngine.formatCompactLong(miss, lang)}",
                            )
                        }
                    }
                },
                style = MaterialTheme.typography.labelSmall.tnum(),
                color = if (enoughForPlan) FypColors.SemOk else FypColors.Gold,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                FypOutlinedButton(
                    text = if (ru) "+500к" else "+500k",
                    onClick = { moraInput = ((parsedMora ?: 0L) + 500_000L).toString() },
                    modifier = Modifier.weight(1f),
                )
                FypOutlinedButton(
                    text = if (ru) "+1м" else "+1m",
                    onClick = { moraInput = ((parsedMora ?: 0L) + 1_000_000L).toString() },
                    modifier = Modifier.weight(1f),
                )
                if (totals.requiredPlanMora > 0L) {
                    FypOutlinedButton(
                        text = if (ru) "= План" else "= Plan",
                        onClick = { moraInput = totals.requiredPlanMora.toString() },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            FypParchmentButton(
                text = if (ru) "Сохранить" else "Save",
                onClick = {
                    vm.setAccountMaterialCount(ResourceCalculatorEngine.MORA_ID, (parsedMora ?: 0L).coerceAtLeast(0L))
                    showMoraModal = false
                    moraModalContext = null
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    // Unified Account 3-Book Character EXP Modal
    if (showExpBooksModal) {
        val totals = waterfall.warehouseTotals
        val nf = remember(lang) { NumberFormat.getIntegerInstance(if (ru) Locale("ru") else Locale.US) }
        var heroWitStr by remember { mutableStateOf(totals.ownedHeroWit.toString()) }
        var advExpStr by remember { mutableStateOf(totals.ownedAdvExp.toString()) }
        var wandererStr by remember { mutableStateOf(totals.ownedWanderer.toString()) }

        val hw = heroWitStr.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
        val ae = advExpStr.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
        val wa = wandererStr.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
        val liveTotalXp = hw * ResourceCalculatorEngine.XP_HERO_WIT +
            ae * ResourceCalculatorEngine.XP_ADVENTURER +
            wa * ResourceCalculatorEngine.XP_WANDERER
        val liveWitEquiv = liveTotalXp / ResourceCalculatorEngine.XP_HERO_WIT
        val planCovered = totals.requiredPlanXp > 0L && liveTotalXp >= totals.requiredPlanXp
        val missingXp = (totals.requiredPlanXp - liveTotalXp).coerceAtLeast(0L)
        val missingWitEquiv = ceil(missingXp / ResourceCalculatorEngine.XP_HERO_WIT.toDouble()).toLong()

        FypGameModal(
            title = if (ru) "Книжки опыта персонажа" else "Character EXP Books",
            subtitle = if (ru) "Единый пул XP распределяется сверху вниз по приоритету" else "Unified XP pool cascades top-down by priority",
            onDismiss = { showExpBooksModal = false },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ExpBookInputRow(
                    iconUrl = HERO_WIT_ICON_URL,
                    rarity = 4,
                    title = if (ru) "Опыт героя" else "Hero's Wit",
                    xpPerBook = "20 000 XP",
                    value = heroWitStr,
                    onValueChange = { heroWitStr = it.filter { ch -> ch.isDigit() }.take(7) },
                )
                ExpBookInputRow(
                    iconUrl = ADV_EXP_ICON_URL,
                    rarity = 3,
                    title = if (ru) "Опыт искателя приключений" else "Adventurer's Experience",
                    xpPerBook = "5 000 XP",
                    value = advExpStr,
                    onValueChange = { advExpStr = it.filter { ch -> ch.isDigit() }.take(7) },
                )
                ExpBookInputRow(
                    iconUrl = WANDERER_ICON_URL,
                    rarity = 2,
                    title = if (ru) "Опыт странника" else "Wanderer's Advice",
                    xpPerBook = "1 000 XP",
                    value = wandererStr,
                    onValueChange = { wandererStr = it.filter { ch -> ch.isDigit() }.take(7) },
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (planCovered) FypColors.SemOk.copy(alpha = 0.14f) else FypColors.Surface)
                        .border(
                            1.dp,
                            if (planCovered) FypColors.SemOk.copy(alpha = 0.55f) else FypColors.BorderSubtle,
                            RoundedCornerShape(8.dp),
                        )
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = if (ru) {
                            "Всего на складе: ${nf.format(liveTotalXp)} XP (≈ $liveWitEquiv фиол.)"
                        } else {
                            "Total pool: ${nf.format(liveTotalXp)} XP (≈ $liveWitEquiv Hero's Wit)"
                        },
                        style = MaterialTheme.typography.labelMedium.tnum().copy(fontWeight = FontWeight.SemiBold),
                        color = FypColors.TextPrimary,
                    )
                    if (totals.requiredPlanXp > 0L) {
                        Text(
                            text = if (planCovered) {
                                if (ru) "Хватает на весь план (нужно ${ResourceCalculatorEngine.formatCompactLong(totals.requiredPlanXp, lang)} XP)"
                                else "Covers entire plan (need ${ResourceCalculatorEngine.formatCompactLong(totals.requiredPlanXp, lang)} XP)"
                            } else {
                                if (ru) "Не хватает на весь план: ${ResourceCalculatorEngine.formatCompactLong(missingXp, lang)} XP (≈ $missingWitEquiv фиол.)"
                                else "Missing for plan: ${ResourceCalculatorEngine.formatCompactLong(missingXp, lang)} XP (≈ $missingWitEquiv Hero's Wit)"
                            },
                            style = MaterialTheme.typography.labelSmall.tnum(),
                            color = if (planCovered) FypColors.SemOk else FypColors.Gold,
                        )
                    }
                }

                FypParchmentButton(
                    text = if (ru) "Сохранить книжки" else "Save EXP Books",
                    onClick = {
                        vm.setAccountMaterialsBatch(
                            mapOf(
                                ResourceCalculatorEngine.HERO_WIT_ID to hw,
                                ResourceCalculatorEngine.ADVENTURER_EXP_ID to ae,
                                ResourceCalculatorEngine.WANDERER_ADVICE_ID to wa,
                            ),
                        )
                        showExpBooksModal = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    // Confirm logical completion of incomplete manual non-material subtask (e.g. 18/26 -> 26/26)
    pendingCompleteSubtask?.let { sub ->
        FypGameModal(
            title = if (ru) "Засчитать выполненным?" else "Mark as Completed?",
            subtitle = sub.title,
            onDismiss = { pendingCompleteSubtask = null },
        ) {
            Text(
                text = if (ru) "Сейчас указано ${sub.current} / ${sub.target}. Выставить ${sub.target} / ${sub.target} и отметить выполненным? При снятии галочки прежнее значение (${sub.current}) восстановится."
                else "Currently ${sub.current} / ${sub.target}. Set to ${sub.target} / ${sub.target} and mark done? Unchecking will restore ${sub.current}.",
                style = MaterialTheme.typography.bodyMedium.tnum(),
                color = FypColors.TextSecondary,
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FypOutlinedButton(
                    text = if (ru) "Ввести число" else "Edit Count",
                    onClick = {
                        val ownerTask = tasks.firstOrNull { it.task.id == sub.taskId }
                        if (ownerTask != null) editingStockContext = StockEditContext(ownerTask, sub, null)
                        pendingCompleteSubtask = null
                    },
                    modifier = Modifier.weight(1f),
                )
                FypParchmentButton(
                    text = "${sub.target} / ${sub.target}",
                    icon = Icons.Rounded.Check,
                    onClick = {
                        vm.toggleSubtaskDone(sub, markDone = true)
                        pendingCompleteSubtask = null
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    // Unified Account Warehouse Stock + Waterfall Breakdown + 3:1 Auto-Alchemy Modal
    editingStockContext?.let { ctx ->
        val ownerTask = ctx.ownerTask
        val sub = ctx.subtask
        val alloc = ctx.allocation
        val matId = sub.materialId
        val isDbMaterial = matId != null && matId in dataset.materials
        val craftChain = remember(matId, dataset.materials) {
            matId?.let { ResourceCalculatorEngine.craftChainFor(it, dataset.materials) }.orEmpty()
        }

        if (isDbMaterial && craftChain.size >= 2) {
            val snapForGoal = waterfall.byTaskId[ownerTask.task.id]
            // Group requirements & higher-priority reservations per tier in this craft chain
            val reqByMat = remember(ownerTask.subtasks, sub.sourceGroup) {
                ownerTask.subtasks
                    .filter { it.sourceGroup == sub.sourceGroup && !it.materialId.isNullOrBlank() }
                    .groupBy { it.materialId!! }
                    .mapValues { (_, list) -> list.sumOf { it.target } }
            }
            val takenHigherByMat = remember(snapForGoal, craftChain, ownerTask.subtasks, sub.sourceGroup) {
                craftChain.associate { m ->
                    val matchingAlloc = ownerTask.subtasks
                        .firstOrNull { it.sourceGroup == sub.sourceGroup && it.materialId == m.id }
                        ?.let { snapForGoal?.bySubtaskId?.get(it.id) }
                    m.id to (matchingAlloc?.takenByHigher ?: 0L)
                }
            }
            val tierInputs = remember(sub.id, ownerTask.task.id) {
                mutableStateMapOf<String, String>().apply {
                    craftChain.forEach { m ->
                        put(m.id, (accountStock[m.id] ?: 0L).toString())
                    }
                }
            }
            val liveReq = remember(craftChain, reqByMat) {
                craftChain.associate { m -> m.id to (reqByMat[m.id] ?: 0) }.filterValues { it > 0 }
            }
            val liveAcctStockLong = craftChain.associate { m -> m.id to (tierInputs[m.id]?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L) }
            val liveAvailAfterHigherInt = craftChain.associate { m ->
                val avail = ((liveAcctStockLong[m.id] ?: 0L) - (takenHigherByMat[m.id] ?: 0L)).coerceAtLeast(0L)
                m.id to avail.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            }
            val (liveNeeds, liveSteps) = ResourceCalculatorEngine.resolveNeedsWithAlchemy(liveReq, liveAvailAfterHigherInt, dataset.materials, lang)
            val allCovered = liveNeeds.isNotEmpty() && liveNeeds.all { it.missingAfterAlchemy == 0 }

            FypGameModal(
                title = if (ru) "Склад и алхимия 3:1" else "Warehouse & 3:1 Alchemy",
                subtitle = if (ru) "Введите реальные остатки каждого грейда на аккаунте" else "Enter your real account stock per tier",
                onDismiss = { editingStockContext = null },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (alloc != null) {
                        WaterfallBreakdownBanner(
                            accountTotal = alloc.accountTotal.toString(),
                            takenByHigher = alloc.takenByHigher.toString(),
                            availableForGoal = alloc.availableForGoal.toString(),
                            requiredForGoal = alloc.required.toString(),
                            ru = ru,
                        )
                    }
                    craftChain.forEach { mat ->
                        val needEntry = liveNeeds.firstOrNull { it.materialId == mat.id }
                        val reqQty = reqByMat[mat.id] ?: 0
                        val takenAbove = takenHigherByMat[mat.id] ?: 0L
                        val valStr = tierInputs[mat.id] ?: "0"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(FypColors.Surface)
                                .border(1.dp, FypColors.BorderSubtle, RoundedCornerShape(8.dp))
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RarityPortrait(mat.iconUrl, mat.rarity, mat.localizedName(lang), size = 38.dp)
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = mat.localizedName(lang),
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = FypColors.TextPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val statusLine = buildString {
                                    if (reqQty > 0) {
                                        append(if (ru) "Цели нужно: $reqQty" else "Goal needs: $reqQty")
                                        if (needEntry != null && needEntry.craftedFromLower > 0) {
                                            append(if (ru) " (+${needEntry.craftedFromLower} алх.)" else " (+${needEntry.craftedFromLower} craft)")
                                        }
                                    } else {
                                        append(if (ru) "Для перекрафта 3:1" else "For 3:1 crafting")
                                    }
                                    if (takenAbove > 0L) {
                                        append(if (ru) " · выше забрали $takenAbove" else " · above took $takenAbove")
                                    }
                                }
                                Text(
                                    text = statusLine,
                                    style = MaterialTheme.typography.labelSmall.tnum(),
                                    color = if (needEntry != null && needEntry.missingAfterAlchemy == 0) FypColors.SemOk else FypColors.Gold,
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            OutlinedTextField(
                                value = valStr,
                                onValueChange = { v -> tierInputs[mat.id] = v.filter { ch -> ch.isDigit() }.take(6) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                colors = fypModalFieldColors(),
                                modifier = Modifier.width(80.dp),
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (allCovered) FypColors.SemOk.copy(alpha = 0.14f) else FypColors.SurfaceRaised)
                            .border(1.dp, if (allCovered) FypColors.SemOk.copy(alpha = 0.6f) else FypColors.BorderSubtle, RoundedCornerShape(8.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = if (allCovered) {
                                if (ru) "Хватает этой цели с учётом алхимии 3:1" else "Enough for this goal after 3:1 alchemy"
                            } else {
                                val missingDesc = liveNeeds.filter { it.missingAfterAlchemy > 0 }
                                    .joinToString(", ") { "${it.name}: −${it.missingAfterAlchemy}" }
                                if (ru) "Осталось дофармить: $missingDesc" else "Still missing: $missingDesc"
                            },
                            style = MaterialTheme.typography.labelMedium.tnum().copy(fontWeight = FontWeight.SemiBold),
                            color = if (allCovered) FypColors.SemOk else FypColors.Gold,
                        )
                        liveSteps.forEach { st ->
                            Text(
                                text = "${st.consumedLower}× ${st.fromName} → ${st.craftCount}× ${st.toName}",
                                style = MaterialTheme.typography.labelSmall.tnum(),
                                color = FypColors.ElAnemo,
                            )
                        }
                    }

                    FypParchmentButton(
                        text = if (ru) "Сохранить на склад" else "Save to Warehouse",
                        onClick = {
                            vm.setAccountMaterialsBatch(liveAcctStockLong)
                            editingStockContext = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        } else {
            val nf = remember(lang) { NumberFormat.getIntegerInstance(if (ru) Locale("ru") else Locale.US) }
            val initialCount = if (isDbMaterial) (accountStock[matId] ?: 0L) else sub.current.toLong()
            var valueStr by remember(sub.id, ownerTask.task.id) { mutableStateOf(initialCount.toString()) }
            val parsedLong = valueStr.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
            val matName = matId?.let { dataset.materials[it]?.localizedName(lang) } ?: sub.title
            val takenHigher = alloc?.takenByHigher ?: 0L
            val liveAvail = (parsedLong - takenHigher).coerceAtLeast(0L)

            FypGameModal(
                title = matName,
                subtitle = if (ru) "Нужно этой цели: ${nf.format(sub.target)}" else "Needed here: ${nf.format(sub.target)}",
                onDismiss = { editingStockContext = null },
            ) {
                if (isDbMaterial) {
                    WaterfallBreakdownBanner(
                        accountTotal = nf.format(parsedLong),
                        takenByHigher = nf.format(takenHigher),
                        availableForGoal = nf.format(liveAvail),
                        requiredForGoal = nf.format(sub.target),
                        ru = ru,
                    )
                    Spacer(Modifier.height(10.dp))
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    FypOutlinedButton("-1", onClick = {
                        valueStr = (parsedLong - 1L).coerceAtLeast(0L).toString()
                    })
                    OutlinedTextField(
                        value = valueStr,
                        onValueChange = { valueStr = it.filter { ch -> ch.isDigit() }.take(9) },
                        label = {
                            Text(
                                if (isDbMaterial) (if (ru) "Всего на аккаунте" else "Account total")
                                else (if (ru) "Текущее значение" else "Current"),
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = fypModalFieldColors(),
                        modifier = Modifier.weight(1f),
                    )
                    FypOutlinedButton("+1", onClick = {
                        valueStr = (parsedLong + 1L).toString()
                    })
                }
                if (isDbMaterial) {
                    Spacer(Modifier.height(8.dp))
                    val targetToCoverGoal = takenHigher + sub.target.toLong()
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        FypOutlinedButton(
                            text = if (ru) "+10" else "+10",
                            onClick = { valueStr = (parsedLong + 10L).toString() },
                            modifier = Modifier.weight(1f),
                        )
                        FypOutlinedButton(
                            text = if (ru) "= Закрыть цель ($targetToCoverGoal)" else "= Cover goal ($targetToCoverGoal)",
                            onClick = { valueStr = targetToCoverGoal.toString() },
                            modifier = Modifier.weight(2f),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                FypParchmentButton(
                    text = if (ru) "Сохранить" else "Save",
                    onClick = {
                        if (isDbMaterial) {
                            vm.setAccountMaterialCount(matId!!, parsedLong)
                        } else {
                            vm.updateSubtaskCount(sub, parsedLong.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
                        }
                        editingStockContext = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    // Structured Artifact Mainstats (Dropdowns) & Substats (Multi-select Chips) Modal
    editingArtifactStatsTaskId?.let { targetTaskId ->
        val task = tasks.firstOrNull { it.task.id == targetTaskId }?.task
        if (task == null) {
            editingArtifactStatsTaskId = null
        } else {
            val meta = remember(task.id) { task.parsedMeta() }
            val initSlots = remember(task.id) { meta.normalizedArtifactSlots() }
            var sandsStat by remember(task.id) {
                mutableStateOf(initSlots.firstOrNull { it.slot == "sands" }?.effectiveMainStatCode().orEmpty())
            }
            var gobletStat by remember(task.id) {
                mutableStateOf(initSlots.firstOrNull { it.slot == "goblet" }?.effectiveMainStatCode().orEmpty())
            }
            var circletStat by remember(task.id) {
                mutableStateOf(initSlots.firstOrNull { it.slot == "circlet" }?.effectiveMainStatCode().orEmpty())
            }
            val selectedSubStats = remember(task.id) {
                mutableStateListOf<String>().apply {
                    meta.artifactSubStats
                        .mapNotNull { ArtifactStatCatalog.normalizeStatCode(it).ifBlank { null } }
                        .distinct()
                        .forEach { add(it) }
                }
            }
            var noteInput by remember(task.id) { mutableStateOf(meta.artifactNote) }

            FypGameModal(
                title = if (ru) "Статы артефактов" else "Artifact Stats",
                subtitle = task.title,
                onDismiss = { editingArtifactStatsTaskId = null },
            ) {
                // Fixed slots (Flower = HP, Plume = ATK)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FixedArtifactSlotBadge(
                        slotLabel = if (ru) "Цветок" else "Flower",
                        statLabel = "HP",
                        modifier = Modifier.weight(1f),
                    )
                    FixedArtifactSlotBadge(
                        slotLabel = if (ru) "Перо" else "Plume",
                        statLabel = if (ru) "АТК" else "ATK",
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (ru) "Мейнстаты (выбор из списка)" else "Mainstats (dropdowns)",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = FypColors.Gold,
                )
                Spacer(Modifier.height(6.dp))

                ArtifactStatDropdownRow(
                    slotLabel = if (ru) "Часы" else "Sands",
                    selectedCode = sandsStat,
                    options = ArtifactStatCatalog.SANDS_MAIN_STATS,
                    ru = ru,
                    onSelect = { sandsStat = it },
                )
                Spacer(Modifier.height(6.dp))
                ArtifactStatDropdownRow(
                    slotLabel = if (ru) "Кубок" else "Goblet",
                    selectedCode = gobletStat,
                    options = ArtifactStatCatalog.GOBLET_MAIN_STATS,
                    ru = ru,
                    onSelect = { gobletStat = it },
                )
                Spacer(Modifier.height(6.dp))
                ArtifactStatDropdownRow(
                    slotLabel = if (ru) "Корона" else "Circlet",
                    selectedCode = circletStat,
                    options = ArtifactStatCatalog.CIRCLET_MAIN_STATS,
                    ru = ru,
                    onSelect = { circletStat = it },
                )

                Spacer(Modifier.height(12.dp))
                Text(
                    text = if (ru) "Приоритет сабстатов" else "Substat Priority",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = FypColors.Gold,
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ArtifactStatCatalog.ALL_SUB_STATS.forEach { code ->
                        val active = code in selectedSubStats
                        Surface(
                            shape = RoundedCornerShape(7.dp),
                            color = if (active) FypColors.Parchment else FypColors.Surface,
                            border = BorderStroke(1.dp, if (active) FypColors.Gold else FypColors.BorderFrame),
                            modifier = Modifier
                                .heightIn(min = 34.dp)
                                .clickable {
                                    if (active) selectedSubStats.remove(code) else selectedSubStats.add(code)
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                if (active) {
                                    Icon(Icons.Rounded.Check, null, tint = FypColors.ParchmentInk, modifier = Modifier.size(14.dp))
                                }
                                Text(
                                    text = ArtifactStatCatalog.localizeStat(code, ru, compact = false),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                    ),
                                    color = if (active) FypColors.ParchmentInk else FypColors.TextPrimary,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it.take(120) },
                    label = { Text(if (ru) "Короткая заметка (опционально)" else "Short note (optional)") },
                    singleLine = true,
                    colors = fypModalFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(12.dp))
                FypParchmentButton(
                    text = if (ru) "Сохранить статы" else "Save Stats",
                    onClick = {
                        // Read fresh slots from current task so we never overwrite slot checkmarks!
                        val latestMeta = (tasks.firstOrNull { it.task.id == targetTaskId }?.task ?: task).parsedMeta()
                        val latestSlots = latestMeta.normalizedArtifactSlots()
                        val updatedSlots = latestSlots.map { sl ->
                            when (sl.slot) {
                                "flower" -> sl.copy(mainStat = "HP", desiredStat = "")
                                "plume" -> sl.copy(mainStat = "ATK", desiredStat = "")
                                "sands" -> sl.copy(mainStat = sandsStat, desiredStat = "")
                                "goblet" -> sl.copy(mainStat = gobletStat, desiredStat = "")
                                "circlet" -> sl.copy(mainStat = circletStat, desiredStat = "")
                                else -> sl
                            }
                        }
                        vm.updateTaskGoalMeta(
                            task,
                            latestMeta.copy(
                                artifactSlots = updatedSlots,
                                artifactSubStats = selectedSubStats.toList(),
                                artifactNote = noteInput.trim(),
                            ),
                        )
                        editingArtifactStatsTaskId = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    // Manual exact Resin input modal
    if (showResinEdit) {
        var resinInput by remember { mutableStateOf(resinSnap.current.toString()) }
        FypGameModal(
            title = if (ru) "Текущая смола" else "Current Resin",
            subtitle = "0 – 200",
            onDismiss = { showResinEdit = false },
        ) {
            OutlinedTextField(
                value = resinInput,
                onValueChange = { resinInput = it.filter { ch -> ch.isDigit() } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                colors = fypModalFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            FypParchmentButton(
                text = if (ru) "Установить" else "Apply",
                onClick = {
                    vm.setResinExact(resinInput.toIntOrNull() ?: resinSnap.current)
                    showResinEdit = false
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    // Import Plan JSON Modal (File Picker or Clipboard Paste)
    if (showPlanImportDialog) {
        var pasteJson by remember { mutableStateOf("") }
        FypGameModal(
            title = if (ru) "Импорт плана JSON" else "Import Plan JSON",
            subtitle = "fyp-plan-v1",
            onDismiss = { showPlanImportDialog = false },
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FypParchmentButton(
                    text = if (ru) "Выбрать .json" else "Pick .json",
                    icon = Icons.Rounded.FileUpload,
                    onClick = {
                        showPlanImportDialog = false
                        importPlanFileLauncher.launch(arrayOf("application/json", "text/*"))
                    },
                    modifier = Modifier.weight(1f),
                )
                FypOutlinedButton(
                    text = if (ru) "Из буфера" else "Paste",
                    icon = Icons.Rounded.ContentCopy,
                    onClick = { pasteJson = ExternalLinksHelper.readClipboardText(context).orEmpty() },
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = pasteJson,
                onValueChange = { pasteJson = it },
                placeholder = { Text(if (ru) "Или вставьте JSON из ответа нейросети..." else "Or paste JSON from AI...") },
                minLines = 4,
                maxLines = 7,
                colors = fypModalFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            FypParchmentButton(
                text = if (ru) "Импортировать" else "Import",
                enabled = pasteJson.isNotBlank(),
                onClick = {
                    vm.importPlanJson(pasteJson)
                    showPlanImportDialog = false
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun fypModalFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = FypColors.Surface,
    unfocusedContainerColor = FypColors.Surface,
    focusedBorderColor = FypColors.Gold,
    unfocusedBorderColor = FypColors.BorderFrame,
    focusedTextColor = FypColors.TextPrimary,
    unfocusedTextColor = FypColors.TextPrimary,
)

@Composable
private fun WaterfallBreakdownBanner(
    accountTotal: String,
    takenByHigher: String,
    availableForGoal: String,
    requiredForGoal: String,
    ru: Boolean,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = FypColors.Surface,
        border = BorderStroke(1.dp, FypColors.BorderFrame),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = if (ru) {
                "На аккаунте всего: $accountTotal · Забрали цели выше: $takenByHigher · Доступно этой цели: $availableForGoal из $requiredForGoal"
            } else {
                "Account total: $accountTotal · Reserved above: $takenByHigher · Available here: $availableForGoal of $requiredForGoal"
            },
            style = MaterialTheme.typography.labelSmall.tnum(),
            color = FypColors.TextSecondary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
        )
    }
}

/**
 * Compact 50%/50% interactive top bar placed between Resin strip and "Можно пофармить":
 *  - Left 50%: Account Mora total + plan coverage indicator
 *  - Right 50%: 3 equal columns for purple/blue/green Character EXP books + total XP status
 */
@Composable
private fun AccountMoraAndExpBar(
    totals: AccountWarehouseTotals,
    lang: String,
    onMoraClick: () -> Unit,
    onExpBooksClick: () -> Unit,
) {
    val ru = lang == "ru"
    val moraText = ResourceCalculatorEngine.formatCompactLong(totals.ownedMora, lang)
    val moraStatusText = when {
        totals.requiredPlanMora <= 0L -> if (ru) "На весь план: 0" else "Plan need: 0"
        totals.missingMora == 0L -> if (ru) "Хватает на план" else "Covers plan"
        else -> if (ru) "−${ResourceCalculatorEngine.formatCompactLong(totals.missingMora, lang)} до плана"
        else "−${ResourceCalculatorEngine.formatCompactLong(totals.missingMora, lang)} left"
    }
    val moraStatusColor = when {
        totals.requiredPlanMora <= 0L -> FypColors.TextMuted
        totals.missingMora == 0L -> FypColors.SemOk
        else -> FypColors.Gold
    }

    val missingWit = ceil(totals.missingXp / ResourceCalculatorEngine.XP_HERO_WIT.toDouble()).toLong()
    val xpStatusText = when {
        totals.requiredPlanXp <= 0L -> "${ResourceCalculatorEngine.formatCompactLong(totals.ownedTotalXp, lang)} XP"
        totals.missingXp == 0L -> if (ru) "XP хватает на план" else "XP covers plan"
        else -> if (ru) "−$missingWit фиол. до плана" else "−$missingWit Wit left"
    }
    val xpStatusColor = when {
        totals.requiredPlanXp <= 0L -> FypColors.TextMuted
        totals.missingXp == 0L -> FypColors.SemOk
        else -> FypColors.Gold
    }

    FypCard(padding = PaddingValues(0.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Left 50%: Mora
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onMoraClick)
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    RarityPortrait(
                        imageUrl = MORA_ICON_URL,
                        rarity = 3,
                        contentDescription = if (ru) "Мора" else "Mora",
                        size = 30.dp,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (ru) "Мора" else "Mora",
                            style = MaterialTheme.typography.labelSmall,
                            color = FypColors.TextSecondary,
                            maxLines = 1,
                        )
                        Text(
                            text = moraText,
                            style = MaterialTheme.typography.titleSmall.tnum().copy(fontWeight = FontWeight.SemiBold),
                            color = FypColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Text(
                    text = moraStatusText,
                    style = MaterialTheme.typography.labelSmall.tnum().copy(fontSize = 10.5.sp),
                    color = moraStatusColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(FypColors.BorderSubtle),
            )

            // Right 50%: 3 equal EXP Book columns
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onExpBooksClick)
                    .padding(horizontal = 8.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ExpMiniColumn(HERO_WIT_ICON_URL, 4, totals.ownedHeroWit, lang, Modifier.weight(1f))
                    ExpMiniColumn(ADV_EXP_ICON_URL, 3, totals.ownedAdvExp, lang, Modifier.weight(1f))
                    ExpMiniColumn(WANDERER_ICON_URL, 2, totals.ownedWanderer, lang, Modifier.weight(1f))
                }
                Text(
                    text = xpStatusText,
                    style = MaterialTheme.typography.labelSmall.tnum().copy(fontSize = 10.5.sp),
                    color = xpStatusColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun ExpMiniColumn(
    iconUrl: String,
    rarity: Int,
    count: Long,
    lang: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        RarityPortrait(
            imageUrl = iconUrl,
            rarity = rarity,
            contentDescription = "EXP",
            size = 24.dp,
        )
        Text(
            text = ResourceCalculatorEngine.formatCompactLong(count, lang),
            style = MaterialTheme.typography.labelSmall.tnum().copy(fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold),
            color = FypColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ExpBookInputRow(
    iconUrl: String,
    rarity: Int,
    title: String,
    xpPerBook: String,
    value: String,
    onValueChange: (String) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(FypColors.Surface)
            .border(1.dp, FypColors.BorderSubtle, RoundedCornerShape(8.dp))
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RarityPortrait(iconUrl, rarity, title, size = 38.dp)
        Spacer(Modifier.width(9.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = FypColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = xpPerBook,
                style = MaterialTheme.typography.labelSmall.tnum(),
                color = FypColors.TextSecondary,
            )
        }
        Spacer(Modifier.width(6.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            colors = fypModalFieldColors(),
            modifier = Modifier.width(88.dp),
        )
    }
}

/**
 * Collapsible "Можно пофармить" card replacing "Сегодня в данжах":
 *  - Groups today's domain materials, globally unlocked Weekly Bosses, and needed Artifact Sets
 *  - Shows shared beneficiary counts (`×3 перс. · Часка, Иансан, Мидзуки`) and `<Weapon> для <Char>`
 *  - Weekly Bosses have large touch-friendly "Собран" chip syncing globally across ALL cards
 */
@Composable
private fun FarmableNowCard(
    items: List<FarmableNowItem>,
    serverDay: Int,
    expanded: Boolean,
    lang: String,
    onToggleExpand: () -> Unit,
    onWeeklyBossToggle: (String) -> Unit,
    onItemClick: (FarmableNowItem) -> Unit,
) {
    val ru = lang == "ru"
    val domainCount = items.count { it.category == FarmableCategory.DOMAIN }
    val weeklyCount = items.count { it.category == FarmableCategory.WEEKLY_BOSS }
    val artCount = items.count { it.category == FarmableCategory.ARTIFACT_SET }
    val summaryParts = buildList {
        add(TodayDungeonResolver.dayName(serverDay, lang))
        if (domainCount > 0) add(if (ru) "данжи: $domainCount" else "domains: $domainCount")
        if (weeklyCount > 0) add(if (ru) "боссы: $weeklyCount" else "weekly: $weeklyCount")
        if (artCount > 0) add(if (ru) "сеты: $artCount" else "sets: $artCount")
    }

    FypCard(padding = PaddingValues(12.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpand),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (ru) "Можно пофармить" else "Farmable Now",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = FypColors.Gold,
                )
                Text(
                    text = summaryParts.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall.tnum(),
                    color = FypColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = FypColors.TextSecondary,
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (items.isEmpty()) {
                    Text(
                        text = if (ru) "На сегодня нет доступных данжей, еженедельных боссов или незакрытых сетов артефактов."
                        else "No pending domains, weekly bosses, or open artifact sets right now.",
                        style = MaterialTheme.typography.bodySmall,
                        color = FypColors.TextMuted,
                    )
                } else {
                    items.forEach { item ->
                        FarmableNowRow(
                            item = item,
                            lang = lang,
                            onRowClick = { onItemClick(item) },
                            onWeeklyBossToggle = { item.bossId?.let(onWeeklyBossToggle) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FarmableNowRow(
    item: FarmableNowItem,
    lang: String,
    onRowClick: () -> Unit,
    onWeeklyBossToggle: () -> Unit,
) {
    val ru = lang == "ru"
    val multiCount = item.beneficiaries.size
    val beneficiaryLine = buildString {
        if (multiCount > 1) {
            append(if (ru) "×$multiCount перс. · " else "×$multiCount · ")
        }
        append(item.beneficiaries.joinToString(", "))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(FypColors.SurfaceRaised.copy(alpha = 0.78f))
            .border(
                1.dp,
                when (item.category) {
                    FarmableCategory.WEEKLY_BOSS -> FypColors.Gold.copy(alpha = 0.42f)
                    FarmableCategory.DOMAIN -> FypColors.SemOk.copy(alpha = 0.35f)
                    FarmableCategory.ARTIFACT_SET -> FypColors.BorderSubtle
                },
                RoundedCornerShape(8.dp),
            )
            .clickable(onClick = onRowClick)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RarityPortrait(item.iconUrl, item.rarity, item.title, size = 38.dp)
        Spacer(Modifier.width(9.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = FypColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (multiCount > 1) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(FypColors.Gold.copy(alpha = 0.22f))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = "×$multiCount",
                            style = MaterialTheme.typography.labelSmall.tnum().copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                            color = FypColors.Gold,
                        )
                    }
                }
            }
            Text(
                text = beneficiaryLine,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (multiCount > 1) FontWeight.Medium else FontWeight.Normal,
                ),
                color = if (multiCount > 1) FypColors.Parchment else FypColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.labelSmall.tnum().copy(fontSize = 10.5.sp),
                color = FypColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(6.dp))
        when (item.category) {
            FarmableCategory.WEEKLY_BOSS -> {
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = FypColors.Surface,
                    border = BorderStroke(1.dp, FypColors.BorderFrame),
                    modifier = Modifier
                        .heightIn(min = 36.dp)
                        .clickable(onClick = onWeeklyBossToggle),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Rounded.Check, null, tint = FypColors.Gold, modifier = Modifier.size(14.dp))
                        Text(
                            text = if (ru) "Собран" else "Done",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = FypColors.TextPrimary,
                        )
                    }
                }
            }
            FarmableCategory.DOMAIN -> {
                Text(
                    text = "−${item.missingCount}",
                    style = MaterialTheme.typography.labelMedium.tnum().copy(fontWeight = FontWeight.SemiBold),
                    color = FypColors.Gold,
                )
            }
            FarmableCategory.ARTIFACT_SET -> {
                Text(
                    text = if (ru) "${item.missingCount} сл." else "${item.missingCount} sl.",
                    style = MaterialTheme.typography.labelSmall.tnum().copy(fontWeight = FontWeight.SemiBold),
                    color = FypColors.TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun FixedArtifactSlotBadge(
    slotLabel: String,
    statLabel: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(7.dp))
            .background(FypColors.Surface)
            .border(1.dp, FypColors.BorderSubtle, RoundedCornerShape(7.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(slotLabel, style = MaterialTheme.typography.labelMedium, color = FypColors.TextSecondary)
        Text(statLabel, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = FypColors.TextPrimary)
    }
}

@Composable
private fun ArtifactStatDropdownRow(
    slotLabel: String,
    selectedCode: String,
    options: List<String>,
    ru: Boolean,
    onSelect: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val displayValue = if (selectedCode.isBlank()) {
        if (ru) "Не выбрано" else "Not set"
    } else {
        ArtifactStatCatalog.localizeStat(selectedCode, ru, compact = false)
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 42.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(FypColors.Surface)
                .border(1.dp, if (selectedCode.isNotBlank()) FypColors.Gold.copy(alpha = 0.6f) else FypColors.BorderFrame, RoundedCornerShape(8.dp))
                .clickable { expanded = true }
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = slotLabel,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = FypColors.TextSecondary,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = displayValue,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (selectedCode.isNotBlank()) FypColors.Gold else FypColors.TextMuted,
                )
                Icon(Icons.Rounded.ArrowDropDown, null, tint = FypColors.TextSecondary, modifier = Modifier.size(20.dp))
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = FypColors.ModalSurface,
        ) {
            DropdownMenuItem(
                text = { Text(if (ru) "Не выбрано" else "Not set", color = FypColors.TextMuted) },
                onClick = {
                    onSelect("")
                    expanded = false
                },
            )
            options.forEach { code ->
                val isSelected = code == selectedCode
                DropdownMenuItem(
                    text = {
                        Text(
                            text = ArtifactStatCatalog.localizeStat(code, ru, compact = false),
                            color = if (isSelected) FypColors.Gold else FypColors.TextPrimary,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    },
                    trailingIcon = if (isSelected) {
                        { Icon(Icons.Rounded.Check, null, tint = FypColors.Gold, modifier = Modifier.size(16.dp)) }
                    } else null,
                    onClick = {
                        onSelect(code)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun ResinDeltaChip(label: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = FypColors.SurfaceRaised,
        border = BorderStroke(1.dp, FypColors.BorderFrame),
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.tnum().copy(fontWeight = FontWeight.Medium),
            color = FypColors.TextPrimary,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
        )
    }
}

private fun classifySubtaskBlock(sub: PlannerSubtaskEntity, mat: MaterialRecord?, taskCategory: String): SubtaskBlock {
    if (sub.sourceGroup == "weapon" && taskCategory == "weapons") return SubtaskBlock.WEAPON
    if (sub.materialId == null) return SubtaskBlock.OTHER
    if (sub.materialId == ResourceCalculatorEngine.MASTERLESS_FORTUNA_ID) return SubtaskBlock.ASCENSION
    return when (mat?.category) {
        "boss", "gem", "local", "exp", "currency" -> SubtaskBlock.ASCENSION
        "book", "weekly", "crown" -> SubtaskBlock.TALENTS
        "weapon", "weapon_exp" -> SubtaskBlock.WEAPON
        "common" -> if (taskCategory == "weapons") SubtaskBlock.WEAPON else SubtaskBlock.ASCENSION
        else -> SubtaskBlock.OTHER
    }
}

private fun artifactSlotLabel(slot: String, ru: Boolean): String = when (slot.lowercase()) {
    "flower" -> if (ru) "Цветок" else "Flower"
    "plume" -> if (ru) "Перо" else "Plume"
    "sands" -> if (ru) "Часы" else "Sands"
    "goblet" -> if (ru) "Кубок" else "Goblet"
    else -> if (ru) "Корона" else "Circlet"
}

/**
 * Unified dark-theme Training Guide card powered by WaterfallPlannerEngine (v1.0.4):
 *  - Attached weapon materials are strictly separated into their own collapsible panel toggled from the Weapon pill
 *  - Character EXP books collapse into ONE unified "Опыт персонажа" row
 *  - DB material rows use "+" -> green "✓" action button (always opening stock modal) + row tap opens Boss/Source modal
 *  - Weekly Boss "Собран на этой неделе" chip is touch-friendly (36dp+) and synced globally by bossId
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TrainingGuideGoalCard(
    item: PlannerTaskWithSubtasks,
    snapshot: GoalWaterfallSnapshot,
    resinFilter: Int,
    dataset: LoadedDataset,
    traveler: TravelerProfileEntity,
    accCharsById: Map<String, AccountCharacterEntity>,
    serverDay: Int,
    lang: String,
    expanded: Boolean,
    weaponExpanded: Boolean,
    artifactExpanded: Boolean,
    activeBlock: SubtaskBlock?,
    hideDoneSubs: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onToggleExpand: () -> Unit,
    onToggleWeaponExpand: () -> Unit,
    onToggleArtifactExpand: () -> Unit,
    onSelectBlock: (SubtaskBlock?) -> Unit,
    onToggleHideDone: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onToggleComplete: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onManualSubtaskCheckboxClick: (PlannerSubtaskEntity) -> Unit,
    onEditMaterialStock: (PlannerSubtaskEntity, WaterfallSubtaskAllocation?) -> Unit,
    onInspectMaterial: (MaterialRecord, PlannerSubtaskEntity, WaterfallSubtaskAllocation?) -> Unit,
    onEditExpBooks: () -> Unit,
    onInspectExpRow: () -> Unit,
    onWeeklyToggleClick: (String) -> Unit,
    onUpdateGoalMeta: (GoalMeta) -> Unit,
    onEditArtifactStats: () -> Unit,
) {
    val ru = lang == "ru"
    val task = item.task
    val subs = item.sortedSubtasks
    val meta = remember(task.goalMetaJson) { task.parsedMeta() }
    val pColor = FypColors.priorityColor(task.priority)
    var menuExpanded by remember { mutableStateOf(false) }

    val linkedChar = remember(task.characterId, dataset, lang) {
        task.characterId?.let { id ->
            (if (ru) dataset.charactersRu else dataset.charactersEn).firstOrNull { it.id == id }
                ?: dataset.charactersRu.firstOrNull { it.id == id }
        }
    }
    val linkedWeapon = remember(task.weaponId, dataset, lang) {
        task.weaponId?.let { id ->
            (if (ru) dataset.weaponsRu else dataset.weaponsEn).firstOrNull { it.id == id }
                ?: dataset.weaponsRu.firstOrNull { it.id == id }
        }
    }
    val linkedArtifactSets = remember(task.artifactSetId, task.artifactSetIdsCsv, dataset.artifactSets) {
        task.artifactSetIds().mapNotNull { dataset.artifactSetById(it) }
    }

    // Separate attached weapon materials out of Character card's main list so they NEVER mix!
    val attachedWeaponSubs = remember(subs, task.category) {
        if (task.category == "characters") subs.filter { it.sourceGroup == "weapon" } else emptyList()
    }
    val mainSubs = remember(subs, task.category) {
        val base = if (task.category == "characters") subs.filter { it.sourceGroup != "weapon" } else subs
        // Collapse individual EXP book rows into the single unified Character EXP row when xpAllocation is present
        if (snapshot.xpAllocation != null) base.filter { it.materialId !in ResourceCalculatorEngine.EXP_BOOK_IDS } else base
    }

    val hasWeaponUpgradeSubs = attachedWeaponSubs.isNotEmpty()
    val weaponIsReadyAttached = task.category == "characters" && linkedWeapon != null && meta.weaponBuild?.needsUpgrade != true && !hasWeaponUpgradeSubs
    val weaponIsUpgradingAttached = task.category == "characters" && linkedWeapon != null && !weaponIsReadyAttached
    val showArtifactChecklist = task.category == "artifacts" || linkedArtifactSets.isNotEmpty()
    val artifactSlots = remember(meta.artifactSlots) { meta.normalizedArtifactSlots() }
    val goodArtifactSlots = artifactSlots.count { it.state == 2 }

    fun isSubCovered(s: PlannerSubtaskEntity): Boolean {
        val alloc = snapshot.bySubtaskId[s.id]
        return if (alloc != null) alloc.isCovered else (s.done || s.current >= s.target)
    }

    val xpAlloc = snapshot.xpAllocation
    val mainTotalCount = mainSubs.size + (if (xpAlloc != null) 1 else 0)
    val mainDoneCount = mainSubs.count { isSubCovered(it) } + (if (xpAlloc?.isCovered == true) 1 else 0)

    val resinSummary = snapshot.resinSummary
    val totalProgressUnits = snapshot.totalProgressUnits
    val doneProgressUnits = snapshot.doneProgressUnits
    val progressFrac = if (task.completed) 1f else snapshot.progressFraction
    val progressPct = (progressFrac * 100f).toInt()

    val groupedBlocks = remember(mainSubs, dataset.materials, task.category) {
        val map = linkedMapOf<SubtaskBlock, MutableList<PlannerSubtaskEntity>>()
        mainSubs.forEach { s ->
            val b = classifySubtaskBlock(s, s.materialId?.let { dataset.materials[it] }, task.category)
            map.getOrPut(b) { mutableListOf() }.add(s)
        }
        map
    }

    // NEVER hijack attached weapon icon when a character goal couldn't match its character!
    val isUnmatchedChar = task.category == "characters" && linkedChar == null
    val portraitUrl = if (isUnmatchedChar) {
        ""
    } else {
        linkedChar?.iconUrl
            ?: linkedWeapon?.iconUrl
            ?: linkedArtifactSets.firstOrNull()?.iconUrl
            ?: subs.firstNotNullOfOrNull { it.materialId?.let { mid -> dataset.materials[mid]?.iconUrl } }.orEmpty()
    }
    val portraitRarity = when {
        isUnmatchedChar -> 5
        linkedChar != null -> linkedChar.rarity
        linkedWeapon != null -> linkedWeapon.rarity
        linkedArtifactSets.isNotEmpty() -> linkedArtifactSets.first().maxRarity
        else -> 5
    }
    val portraitElement = linkedChar?.element
    val accLevel = linkedChar?.id?.let { accCharsById[it]?.level }
    val levelBadgeText = when {
        isUnmatchedChar -> task.priority
        accLevel != null -> if (ru) "Ур. $accLevel" else "Lv.$accLevel"
        linkedChar != null -> "${linkedChar.rarity}★"
        linkedWeapon != null -> "${linkedWeapon.rarity}★"
        linkedArtifactSets.isNotEmpty() -> if (ru) "Сет" else "Set"
        else -> task.priority
    }
    val displayPortraitDesc = linkedChar?.let { resolveArchiveCharName(it, traveler, ru) }
        ?: if (isUnmatchedChar) task.title else linkedWeapon?.name
        ?: linkedArtifactSets.firstOrNull()?.localizedName(lang)
        ?: task.title
    val cleanedNotes = remember(task.notes) { cleanLegacyResinNote(task.notes) }

    val mainAlchemySteps = if (task.category == "weapons") {
        snapshot.characterAlchemySteps + snapshot.weaponAlchemySteps
    } else {
        snapshot.characterAlchemySteps
    }

    val shape = RoundedCornerShape(FypDimens.RadiusCard)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (task.completed) 0.65f else 1f),
        shape = shape,
        color = FypColors.Surface,
        border = BorderStroke(1.dp, FypColors.BorderFrame),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header row — tap to expand/collapse, LONG-PRESS to edit quickly!
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        onClick = onToggleExpand,
                        onLongClick = onEdit,
                    )
                    .padding(start = 12.dp, end = 6.dp, top = 12.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.size(58.dp)) {
                    if (isUnmatchedChar) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(8.dp))
                                .background(FypColors.SurfaceRaised)
                                .border(1.dp, FypColors.BorderFrame, RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = displayPortraitDesc,
                                tint = FypColors.TextSecondary,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                    } else {
                        RarityPortrait(
                            imageUrl = portraitUrl,
                            rarity = portraitRarity,
                            contentDescription = displayPortraitDesc,
                            element = portraitElement,
                            size = 58.dp,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp))
                            .background(Color.Black.copy(alpha = 0.68f))
                            .padding(vertical = 1.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = levelBadgeText,
                            style = MaterialTheme.typography.labelSmall.tnum().copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                            color = FypColors.TextPrimary,
                            maxLines = 1,
                        )
                    }
                }

                Spacer(Modifier.width(11.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(pColor.copy(alpha = 0.2f))
                                .border(1.dp, pColor.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        ) {
                            Text(
                                text = task.priority,
                                style = MaterialTheme.typography.labelSmall.tnum().copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                                color = pColor,
                            )
                        }
                        Text(
                            text = task.title,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
                            ),
                            color = FypColors.TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Spacer(Modifier.height(4.dp))

                    val metaParts = buildList {
                        when {
                            task.completed || (progressPct >= 100 && totalProgressUnits > 0) -> {
                                add(if (ru) "Собрано" else "Complete")
                            }
                            resinSummary.actionableNowResin > 0 -> {
                                add(
                                    if (ru) "~${resinSummary.actionableNowResin} смолы (~${resinSummary.actionableDays} дн.)"
                                    else "~${resinSummary.actionableNowResin} resin (~${resinSummary.actionableDays}d)",
                                )
                            }
                            resinSummary.onlyWeeklyLockedRemains -> {
                                add(if (ru) "Еженедельник собран · сброс в Пн" else "Weekly done · resets Mon")
                            }
                            resinSummary.hasPendingResinlessItems && !resinSummary.hasPendingResinItems -> {
                                add(if (ru) "Без смолы" else "Resinless")
                            }
                        }
                        if (totalProgressUnits > 0) {
                            if (task.category == "artifacts" && subs.isEmpty()) {
                                add(if (ru) "Слоты $goodArtifactSlots из 5" else "Slots $goodArtifactSlots / 5")
                            } else {
                                add(if (ru) "Готово $doneProgressUnits из $totalProgressUnits" else "Done $doneProgressUnits / $totalProgressUnits")
                            }
                        }
                    }
                    if (metaParts.isNotEmpty()) {
                        Text(
                            text = metaParts.joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall.tnum(),
                            color = when {
                                progressPct >= 100 && totalProgressUnits > 0 -> FypColors.SemOk
                                resinSummary.onlyWeeklyLockedRemains -> FypColors.ElAnemo
                                else -> FypColors.TextSecondary
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(Modifier.height(6.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(FypColors.Canvas),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progressFrac.coerceAtLeast(0.02f))
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(if (progressPct >= 100 && totalProgressUnits > 0) FypColors.SemOk else FypColors.Gold),
                            )
                        }
                        Text(
                            text = "$progressPct%",
                            style = MaterialTheme.typography.labelSmall.tnum().copy(fontWeight = FontWeight.SemiBold),
                            color = if (progressPct >= 100 && totalProgressUnits > 0) FypColors.SemOk else FypColors.Gold,
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box {
                        IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = null, tint = FypColors.TextSecondary, modifier = Modifier.size(18.dp))
                        }
                        GoalActionMenu(
                            expanded = menuExpanded,
                            taskCompleted = task.completed,
                            canMoveUp = canMoveUp,
                            canMoveDown = canMoveDown,
                            ru = ru,
                            onDismiss = { menuExpanded = false },
                            onEdit = onEdit,
                            onToggleComplete = onToggleComplete,
                            onMoveUp = onMoveUp,
                            onMoveDown = onMoveDown,
                            onDelete = onDelete,
                        )
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = FypColors.TextMuted,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            // Expanded Breakdown
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(FypColors.Canvas.copy(alpha = 0.35f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Attached Weapon (ready green pill OR collapsible upgrade pill!) & Interactive Artifact Set(s) pills
                    if ((task.category == "characters" && linkedWeapon != null) || linkedArtifactSets.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (task.category == "characters" && linkedWeapon != null) {
                                val weaponAllDone = weaponIsReadyAttached ||
                                    (snapshot.weaponSubtasksTotal > 0 && snapshot.weaponSubtasksDone >= snapshot.weaponSubtasksTotal)
                                val wBadge = when {
                                    weaponIsReadyAttached -> if (ru) "Готово" else "Ready"
                                    snapshot.weaponSubtasksTotal > 0 -> {
                                        val wb = meta.weaponBuild
                                        val lvlStr = if (wb != null) "${wb.currentLevel}→${wb.targetLevel} · " else ""
                                        "$lvlStr${snapshot.weaponSubtasksDone}/${snapshot.weaponSubtasksTotal}"
                                    }
                                    else -> {
                                        val wb = meta.weaponBuild
                                        if (wb != null) "${wb.currentLevel}→${wb.targetLevel}" else (if (ru) "Качать" else "Upgrade")
                                    }
                                }
                                AttachedGearMiniPill(
                                    iconUrl = linkedWeapon.iconUrl,
                                    rarity = linkedWeapon.rarity,
                                    label = linkedWeapon.name,
                                    badgeText = wBadge,
                                    isDone = weaponAllDone,
                                    highlighted = weaponIsUpgradingAttached && weaponExpanded,
                                    trailingChevron = weaponIsUpgradingAttached,
                                    chevronExpanded = weaponExpanded,
                                    onClick = if (weaponIsUpgradingAttached) onToggleWeaponExpand else null,
                                )
                            }
                            linkedArtifactSets.forEachIndexed { idx, set ->
                                AttachedGearMiniPill(
                                    iconUrl = set.iconUrl,
                                    rarity = set.maxRarity,
                                    label = set.localizedName(lang),
                                    badgeText = if (idx == 0) "$goodArtifactSlots/5" else null,
                                    isDone = goodArtifactSlots == 5,
                                    highlighted = artifactExpanded && task.category != "artifacts",
                                    trailingChevron = task.category != "artifacts",
                                    chevronExpanded = artifactExpanded,
                                    onClick = onToggleArtifactExpand,
                                )
                            }
                        }
                    }

                    // Dedicated Collapsible Attached Weapon Materials Panel (strictly separated from Character's main list!)
                    AnimatedVisibility(visible = weaponIsUpgradingAttached && weaponExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(9.dp))
                                .background(FypColors.Surface)
                                .border(1.dp, FypColors.Gold.copy(alpha = 0.45f), RoundedCornerShape(9.dp))
                                .padding(9.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = linkedWeapon?.name ?: (if (ru) "Оружие" else "Weapon"),
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = FypColors.Gold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val wMetaText = buildString {
                                        append(
                                            if (ru) "Готово ${snapshot.weaponSubtasksDone}/${snapshot.weaponSubtasksTotal}"
                                            else "Done ${snapshot.weaponSubtasksDone}/${snapshot.weaponSubtasksTotal}",
                                        )
                                        if (snapshot.weaponRemainingResin > 0) {
                                            append(if (ru) " · ~${snapshot.weaponRemainingResin} смолы" else " · ~${snapshot.weaponRemainingResin} resin")
                                        }
                                    }
                                    Text(
                                        text = wMetaText,
                                        style = MaterialTheme.typography.labelSmall.tnum(),
                                        color = if (snapshot.weaponSubtasksDone >= snapshot.weaponSubtasksTotal && snapshot.weaponSubtasksTotal > 0) FypColors.SemOk else FypColors.TextSecondary,
                                    )
                                }
                            }
                            if (snapshot.weaponAlchemySteps.isNotEmpty()) {
                                AlchemyStepsBanner(steps = snapshot.weaponAlchemySteps, ru = ru)
                            }
                            val visibleWeaponSubs = attachedWeaponSubs.filter { s ->
                                val mat = s.materialId?.let { dataset.materials[it] }
                                val alloc = snapshot.bySubtaskId[s.id]
                                val matchesResin = matchesResinFilterForAlloc(s, mat, alloc, resinFilter, "weapons")
                                matchesResin && (!hideDoneSubs || !isSubCovered(s))
                            }
                            if (visibleWeaponSubs.isEmpty()) {
                                Text(
                                    text = if (attachedWeaponSubs.all { isSubCovered(it) }) {
                                        if (ru) "Все материалы для оружия собраны." else "All weapon materials complete."
                                    } else {
                                        if (ru) "Нет материалов оружия по активному фильтру." else "No weapon materials match active filter."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (attachedWeaponSubs.all { isSubCovered(it) }) FypColors.SemOk else FypColors.TextMuted,
                                )
                            } else {
                                visibleWeaponSubs.forEach { sub ->
                                    val mat = sub.materialId?.let { dataset.materials[it] }
                                    val alloc = snapshot.bySubtaskId[sub.id]
                                    MaterialSubtaskRow(
                                        sub = sub,
                                        material = mat,
                                        allocation = alloc,
                                        dungeonDaysFallback = sub.materialId?.let { dataset.dungeons.materialDays[it] }.orEmpty(),
                                        serverDay = serverDay,
                                        lang = lang,
                                        onManualCheckboxClick = { onManualSubtaskCheckboxClick(sub) },
                                        onStockButtonClick = { onEditMaterialStock(sub, alloc) },
                                        onRowClick = {
                                            if (mat != null) onInspectMaterial(mat, sub, alloc)
                                            else onEditMaterialStock(sub, alloc)
                                        },
                                        onWeeklyToggleClick = { alloc?.weeklyBossKey?.let(onWeeklyToggleClick) },
                                    )
                                }
                            }
                        }
                    }

                    // Interactive 5-Slot Artifact Checklist (always open for standalone Artifacts; toggled on tap inside Character goals)
                    AnimatedVisibility(visible = showArtifactChecklist && artifactExpanded) {
                        ArtifactFiveSlotChecklist(
                            slots = artifactSlots,
                            subStats = meta.artifactSubStats,
                            artifactNote = meta.artifactNote,
                            ru = ru,
                            onSlotCycle = { slotKey ->
                                val updated = artifactSlots.map { sl ->
                                    if (sl.slot == slotKey) sl.copy(state = (sl.state + 1) % 3) else sl
                                }
                                onUpdateGoalMeta(meta.copy(artifactSlots = updated))
                            },
                            onEditStats = onEditArtifactStats,
                        )
                    }

                    if (cleanedNotes.isNotBlank()) {
                        Text(
                            text = cleanedNotes,
                            style = MaterialTheme.typography.bodySmall,
                            color = FypColors.TextSecondary,
                        )
                    }

                    // Live Waterfall 3:1 Auto-Alchemy summary strip for Character / standalone Weapon
                    if (mainAlchemySteps.isNotEmpty()) {
                        AlchemyStepsBanner(steps = mainAlchemySteps, ru = ru)
                    }

                    // Block filter strip (only Character blocks — attached weapon is in its own panel!)
                    if (groupedBlocks.size > 1 || mainDoneCount > 0) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BlockFilterChip(
                                label = if (ru) "Все ($mainTotalCount)" else "All ($mainTotalCount)",
                                selected = activeBlock == null,
                                allDone = mainTotalCount > 0 && mainDoneCount == mainTotalCount,
                                onClick = { onSelectBlock(null) },
                            )
                            groupedBlocks.forEach { (block, list) ->
                                val bLabel = when (block) {
                                    SubtaskBlock.ASCENSION -> if (ru) "Возвышение" else "Ascension"
                                    SubtaskBlock.TALENTS -> if (ru) "Таланты" else "Talents"
                                    SubtaskBlock.WEAPON -> if (ru) "Оружие" else "Weapon"
                                    SubtaskBlock.OTHER -> if (ru) "Шаги / Прочее" else "Steps / Other"
                                }
                                val includeXpHere = block == SubtaskBlock.ASCENSION && xpAlloc != null
                                val blockAllDone = list.all { isSubCovered(it) } && (!includeXpHere || xpAlloc?.isCovered == true)
                                BlockFilterChip(
                                    label = bLabel,
                                    selected = activeBlock == block,
                                    allDone = (list.isNotEmpty() || includeXpHere) && blockAllDone,
                                    onClick = { onSelectBlock(if (activeBlock == block) null else block) },
                                )
                            }
                            if (mainDoneCount > 0) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (hideDoneSubs) FypColors.SurfaceRaised else Color.Transparent,
                                    border = BorderStroke(1.dp, FypColors.BorderSubtle),
                                    modifier = Modifier.clickable(onClick = onToggleHideDone),
                                ) {
                                    Text(
                                        text = if (hideDoneSubs) (if (ru) "Показать готовые" else "Show done")
                                        else (if (ru) "Свернуть готовые" else "Hide done"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = FypColors.GoldMuted,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    )
                                }
                            }
                        }
                    }

                    val showUnifiedXpRow = xpAlloc != null &&
                        (activeBlock == null || activeBlock == SubtaskBlock.ASCENSION) &&
                        (resinFilter != 2) &&
                        (!hideDoneSubs || !xpAlloc.isCovered)

                    val baseSubs = remember(mainSubs, groupedBlocks, activeBlock) {
                        if (activeBlock == null) mainSubs else groupedBlocks[activeBlock].orEmpty()
                    }
                    val displayedSubs = remember(baseSubs, hideDoneSubs, snapshot, resinFilter, dataset.materials, task.category) {
                        baseSubs.filter { s ->
                            val mat = s.materialId?.let { dataset.materials[it] }
                            val alloc = snapshot.bySubtaskId[s.id]
                            val matchesResin = matchesResinFilterForAlloc(s, mat, alloc, resinFilter, task.category)
                            matchesResin && (!hideDoneSubs || !isSubCovered(s))
                        }
                    }

                    if (showUnifiedXpRow) {
                        CharacterXpWaterfallRow(
                            xpAlloc = xpAlloc!!,
                            lang = lang,
                            onRowClick = onInspectExpRow,
                            onActionClick = onEditExpBooks,
                        )
                    }

                    if (displayedSubs.isEmpty() && !showUnifiedXpRow) {
                        if (!(mainSubs.isEmpty() && xpAlloc == null && task.category == "artifacts")) {
                            val trulyAllDone = (baseSubs.isNotEmpty() || (xpAlloc != null && (activeBlock == null || activeBlock == SubtaskBlock.ASCENSION))) &&
                                baseSubs.all { isSubCovered(it) } &&
                                (xpAlloc == null || xpAlloc.isCovered || (activeBlock != null && activeBlock != SubtaskBlock.ASCENSION))
                            val msg = when {
                                trulyAllDone -> if (ru) "Все материалы в этом блоке собраны." else "All materials in this section are complete."
                                resinFilter != 0 && (baseSubs.isNotEmpty() || xpAlloc != null) -> {
                                    if (ru) "В этом блоке нет пунктов по выбранному фильтру."
                                    else "No items in this section match the active filter."
                                }
                                else -> if (ru) "Материалы или шаги ещё не добавлены." else "No materials or steps added yet."
                            }
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (trulyAllDone) FypColors.SemOk else FypColors.TextMuted,
                            )
                        }
                    } else {
                        displayedSubs.forEach { sub ->
                            val mat = sub.materialId?.let { dataset.materials[it] }
                            val alloc = snapshot.bySubtaskId[sub.id]
                            MaterialSubtaskRow(
                                sub = sub,
                                material = mat,
                                allocation = alloc,
                                dungeonDaysFallback = sub.materialId?.let { dataset.dungeons.materialDays[it] }.orEmpty(),
                                serverDay = serverDay,
                                lang = lang,
                                onManualCheckboxClick = { onManualSubtaskCheckboxClick(sub) },
                                onStockButtonClick = { onEditMaterialStock(sub, alloc) },
                                onRowClick = {
                                    if (mat != null) onInspectMaterial(mat, sub, alloc)
                                    else if (sub.target > 1) onEditMaterialStock(sub, alloc)
                                    else onManualSubtaskCheckboxClick(sub)
                                },
                                onWeeklyToggleClick = { alloc?.weeklyBossKey?.let(onWeeklyToggleClick) },
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun matchesResinFilterForAlloc(
    sub: PlannerSubtaskEntity,
    mat: MaterialRecord?,
    alloc: WaterfallSubtaskAllocation?,
    resinFilter: Int,
    taskCategory: String,
): Boolean = when (resinFilter) {
    1 -> {
        if (mat != null) {
            val isResinCat = ResourceCalculatorEngine.isResinMaterialCategory(mat.category)
            isResinCat && (alloc?.isWeeklyLocked != true)
        } else {
            taskCategory == "artifacts"
        }
    }
    2 -> {
        if (mat != null) !ResourceCalculatorEngine.isResinMaterialCategory(mat.category)
        else taskCategory != "artifacts"
    }
    else -> true
}

@Composable
private fun AlchemyStepsBanner(steps: List<AlchemyStep>, ru: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(FypColors.ElAnemo.copy(alpha = 0.12f))
            .border(1.dp, FypColors.ElAnemo.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(Icons.Rounded.AutoFixHigh, null, tint = FypColors.ElAnemo, modifier = Modifier.size(14.dp))
            Text(
                text = if (ru) "Алхимия 3:1 (можно перекрафтить)" else "3:1 Alchemy (craftable now)",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = FypColors.ElAnemo,
            )
        }
        steps.take(3).forEach { st ->
            Text(
                text = "${st.consumedLower}× ${st.fromName} → ${st.craftCount}× ${st.toName}",
                style = MaterialTheme.typography.labelSmall.tnum(),
                color = FypColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Single unified "Опыт персонажа" row combining all 3 EXP book tiers via the Waterfall XP pool. */
@Composable
private fun CharacterXpWaterfallRow(
    xpAlloc: WaterfallXpAllocation,
    lang: String,
    onRowClick: () -> Unit,
    onActionClick: () -> Unit,
) {
    val ru = lang == "ru"
    val covered = xpAlloc.isCovered
    val tileFooter = "${xpAlloc.coveredHeroWitEquiv}/${xpAlloc.requiredHeroWitEquiv}"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(if (covered) FypColors.SemOk.copy(alpha = 0.08f) else FypColors.Surface)
            .border(
                width = 1.dp,
                color = if (covered) FypColors.SemOk.copy(alpha = 0.48f) else FypColors.BorderSubtle,
                shape = RoundedCornerShape(9.dp),
            )
            .clickable(onClick = onRowClick)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(FypColors.rarityBrush(4))
                .border(1.dp, FypColors.BorderSubtle, RoundedCornerShape(8.dp)),
        ) {
            AsyncImage(
                model = HERO_WIT_ICON_URL,
                contentDescription = if (ru) "Опыт персонажа" else "Character EXP",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 3.dp, end = 3.dp, top = 2.dp, bottom = 12.dp),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.76f))
                    .padding(vertical = 1.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = tileFooter,
                    style = MaterialTheme.typography.labelSmall.tnum().copy(fontSize = 9.sp, fontWeight = FontWeight.SemiBold),
                    color = if (covered) FypColors.SemOk else FypColors.Parchment,
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = if (ru) "Опыт персонажа" else "Character EXP",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = FypColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (covered) {
                    if (ru) {
                        "${ResourceCalculatorEngine.formatCompactLong(xpAlloc.requiredXp, lang)} XP · хватает из общего пула"
                    } else {
                        "${ResourceCalculatorEngine.formatCompactLong(xpAlloc.requiredXp, lang)} XP · covered by XP pool"
                    }
                } else {
                    val covStr = ResourceCalculatorEngine.formatCompactLong(xpAlloc.coveredXp, lang)
                    val reqStr = ResourceCalculatorEngine.formatCompactLong(xpAlloc.requiredXp, lang)
                    if (ru) "$covStr / $reqStr XP · −${xpAlloc.missingHeroWitEquiv} фиол. (~${xpAlloc.missingResin} смолы)"
                    else "$covStr / $reqStr XP · −${xpAlloc.missingHeroWitEquiv} Wit (~${xpAlloc.missingResin} resin)"
                },
                style = MaterialTheme.typography.labelSmall.tnum(),
                color = if (covered) FypColors.SemOk else FypColors.Gold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (xpAlloc.takenByHigherXp > 0L) {
                Text(
                    text = if (ru) "Цели выше забрали ${ResourceCalculatorEngine.formatCompactLong(xpAlloc.takenByHigherXp, lang)} XP"
                    else "Higher goals reserved ${ResourceCalculatorEngine.formatCompactLong(xpAlloc.takenByHigherXp, lang)} XP",
                    style = MaterialTheme.typography.labelSmall.tnum().copy(fontSize = 10.sp),
                    color = FypColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        MaterialStockActionButton(isCovered = covered, onClick = onActionClick)
    }
}

/** Right-side "+" / green "✓" button on DB material rows — ALWAYS clickable to edit/reduce stock! */
@Composable
private fun MaterialStockActionButton(
    isCovered: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (isCovered) FypColors.SemOk.copy(alpha = 0.2f) else FypColors.SurfaceRaised,
        border = BorderStroke(
            width = 1.dp,
            color = if (isCovered) FypColors.SemOk.copy(alpha = 0.72f) else FypColors.Gold.copy(alpha = 0.65f),
        ),
        modifier = Modifier
            .size(36.dp)
            .clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (isCovered) Icons.Rounded.Check else Icons.Rounded.Add,
                contentDescription = null,
                tint = if (isCovered) FypColors.SemOk else FypColors.Gold,
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

@Composable
private fun ArtifactFiveSlotChecklist(
    slots: List<ArtifactSlotPlan>,
    subStats: List<String>,
    artifactNote: String,
    ru: Boolean,
    onSlotCycle: (String) -> Unit,
    onEditStats: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(FypColors.Surface)
            .border(1.dp, FypColors.BorderFrame, RoundedCornerShape(9.dp))
            .padding(9.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = if (ru) "Артефакты (нажмите на слот)" else "Artifacts (tap a slot)",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = FypColors.Gold,
            )
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = FypColors.SurfaceRaised,
                border = BorderStroke(1.dp, FypColors.BorderSubtle),
                modifier = Modifier
                    .heightIn(min = 30.dp)
                    .clickable(onClick = onEditStats),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Rounded.Edit, null, tint = FypColors.Gold, modifier = Modifier.size(13.dp))
                    Text(
                        text = if (ru) "Статы" else "Stats",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = FypColors.TextPrimary,
                    )
                }
            }
        }

        if (subStats.isNotEmpty()) {
            val subText = subStats.joinToString(" · ") { ArtifactStatCatalog.localizeStat(it, ru, compact = true) }
            Text(
                text = if (ru) "Сабстаты: $subText" else "Substats: $subText",
                style = MaterialTheme.typography.labelSmall,
                color = FypColors.GoldMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (artifactNote.isNotBlank()) {
            Text(
                text = artifactNote,
                style = MaterialTheme.typography.labelSmall,
                color = FypColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            slots.forEach { slot ->
                val borderCol = when (slot.state) {
                    2 -> FypColors.SemOk.copy(alpha = 0.7f)
                    1 -> FypColors.SemWarn.copy(alpha = 0.7f)
                    else -> FypColors.BorderSubtle
                }
                val bgCol = when (slot.state) {
                    2 -> FypColors.SemOk.copy(alpha = 0.12f)
                    1 -> FypColors.SemWarn.copy(alpha = 0.12f)
                    else -> FypColors.SurfaceRaised.copy(alpha = 0.65f)
                }
                val statLabel = slot.displayStatLabel(ru)
                val isFixedSlot = ArtifactStatCatalog.fixedMainStatForSlot(slot.slot) != null

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(7.dp))
                        .background(bgCol)
                        .border(1.dp, borderCol, RoundedCornerShape(7.dp))
                        .clickable { onSlotCycle(slot.slot) }
                        .padding(horizontal = 3.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = artifactSlotLabel(slot.slot, ru),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium),
                        color = FypColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    when (slot.state) {
                        2 -> Icon(Icons.Rounded.CheckCircle, null, tint = FypColors.SemOk, modifier = Modifier.size(18.dp))
                        1 -> Icon(Icons.AutoMirrored.Rounded.HelpOutline, null, tint = FypColors.SemWarn, modifier = Modifier.size(18.dp))
                        else -> Icon(Icons.Rounded.RadioButtonUnchecked, null, tint = FypColors.TextMuted, modifier = Modifier.size(18.dp))
                    }
                    if (statLabel.isNotBlank()) {
                        Text(
                            text = statLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                fontWeight = if (isFixedSlot) FontWeight.Normal else FontWeight.SemiBold,
                            ),
                            color = if (isFixedSlot) FypColors.TextMuted else FypColors.Gold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AttachedGearMiniPill(
    iconUrl: String,
    rarity: Int,
    label: String,
    badgeText: String? = null,
    isDone: Boolean = false,
    highlighted: Boolean = false,
    trailingChevron: Boolean = false,
    chevronExpanded: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val borderColor = when {
        highlighted -> FypColors.Gold
        isDone -> FypColors.SemOk.copy(alpha = 0.55f)
        else -> FypColors.BorderSubtle
    }
    Row(
        modifier = Modifier
            .heightIn(min = 34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (highlighted) FypColors.SurfaceRaised else FypColors.Surface)
            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 7.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RarityPortrait(iconUrl, rarity, label, size = 24.dp)
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = FypColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!badgeText.isNullOrBlank()) {
            Spacer(Modifier.width(5.dp))
            if (isDone) {
                Icon(Icons.Rounded.CheckCircle, null, tint = FypColors.SemOk, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(2.dp))
            }
            Text(
                text = badgeText,
                style = MaterialTheme.typography.labelSmall.tnum().copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                color = if (isDone) FypColors.SemOk else FypColors.Gold,
                maxLines = 1,
            )
        }
        if (trailingChevron) {
            Spacer(Modifier.width(2.dp))
            Icon(
                imageVector = if (chevronExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = FypColors.TextSecondary,
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

@Composable
private fun BlockFilterChip(
    label: String,
    selected: Boolean,
    allDone: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(FypDimens.RadiusControl),
        color = if (selected) FypColors.Parchment else FypColors.SurfaceRaised,
        border = BorderStroke(1.dp, if (selected) FypColors.Gold else FypColors.BorderSubtle),
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = if (allDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = null,
                tint = when {
                    allDone && selected -> FypColors.ParchmentInk
                    allDone -> FypColors.SemOk
                    selected -> FypColors.ParchmentInk
                    else -> FypColors.TextMuted
                },
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium),
                color = if (selected) FypColors.ParchmentInk else FypColors.TextPrimary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun MaterialSubtaskRow(
    sub: PlannerSubtaskEntity,
    material: MaterialRecord?,
    allocation: WaterfallSubtaskAllocation?,
    dungeonDaysFallback: List<Int>,
    serverDay: Int,
    lang: String,
    onManualCheckboxClick: () -> Unit,
    onStockButtonClick: () -> Unit,
    onRowClick: () -> Unit,
    onWeeklyToggleClick: () -> Unit,
) {
    val ru = lang == "ru"
    val days = when {
        dungeonDaysFallback.isNotEmpty() -> dungeonDaysFallback
        material?.days?.isNotEmpty() == true -> material.days
        else -> sub.dungeonDays()
    }
    val farmableToday = days.isNotEmpty() && (serverDay == 7 || serverDay in days)
    val daysStr = TodayDungeonResolver.formatDaysShort(days, lang)
    val cleanDungeon = TodayDungeonResolver.cleanDungeonName(material?.localizedDungeon(lang))

    val isDbMaterial = material != null
    val isCovered = if (allocation != null) allocation.isCovered else (sub.done || sub.current >= sub.target)
    val isWeekly = material?.category == "weekly"
    val weeklyCollected = isWeekly && !isCovered && (allocation?.isWeeklyLocked == true)

    val effVal = allocation?.effectiveCovered ?: sub.current.toLong()
    val reqVal = allocation?.required ?: sub.target.toLong()
    val tileCountText = if (reqVal >= 10_000L || effVal >= 10_000L) {
        "${ResourceCalculatorEngine.formatCompactLong(effVal, lang)}/${ResourceCalculatorEngine.formatCompactLong(reqVal, lang)}"
    } else {
        "$effVal/$reqVal"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(if (isCovered && isDbMaterial) FypColors.SemOk.copy(alpha = 0.08f) else FypColors.Surface)
            .border(
                width = 1.dp,
                color = when {
                    isCovered -> FypColors.SemOk.copy(alpha = 0.45f)
                    weeklyCollected -> FypColors.BorderSubtle
                    farmableToday -> FypColors.Gold.copy(alpha = 0.55f)
                    else -> FypColors.BorderSubtle
                },
                shape = RoundedCornerShape(9.dp),
            )
            .alpha(
                when {
                    weeklyCollected -> 0.62f
                    !isDbMaterial && isCovered -> 0.72f
                    else -> 1f
                },
            )
            .clickable(onClick = onRowClick)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (material != null && material.iconUrl.isNotBlank()) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(FypColors.rarityBrush(material.rarity))
                    .border(1.dp, FypColors.BorderSubtle, RoundedCornerShape(8.dp)),
            ) {
                AsyncImage(
                    model = material.iconUrl,
                    contentDescription = material.localizedName(lang),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 3.dp, end = 3.dp, top = 2.dp, bottom = 12.dp),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.76f))
                        .padding(vertical = 1.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = tileCountText,
                        style = MaterialTheme.typography.labelSmall.tnum().copy(fontSize = 9.sp, fontWeight = FontWeight.SemiBold),
                        color = if (isCovered) FypColors.SemOk else FypColors.Parchment,
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = material?.localizedName(lang) ?: sub.title,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = FontWeight.Medium,
                        textDecoration = if (!isDbMaterial && sub.done) TextDecoration.LineThrough else TextDecoration.None,
                    ),
                    color = FypColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (material?.category == "boss" || material?.category == "weekly") {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = FypColors.GoldMuted,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }

            // Craft badge if lower-tier surplus crafts into this material!
            if (allocation != null && allocation.craftedFromLower > 0L) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (allocation.isCovered) {
                        if (ru) "+${allocation.craftedFromLower} алхимией · хватает" else "+${allocation.craftedFromLower} crafted · covered"
                    } else {
                        if (ru) "+${allocation.craftedFromLower} алхимией · осталось ${allocation.missing}"
                        else "+${allocation.craftedFromLower} crafted · ${allocation.missing} left"
                    },
                    style = MaterialTheme.typography.labelSmall.tnum().copy(fontWeight = FontWeight.Medium),
                    color = if (allocation.isCovered) FypColors.SemOk else FypColors.ElAnemo,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Waterfall transparency hint when higher-priority goals consumed part of the account pool
            if (allocation != null && allocation.takenByHigher > 0L && !allocation.isCovered) {
                Spacer(Modifier.height(1.dp))
                Text(
                    text = if (ru) {
                        "Выше забрали ${ResourceCalculatorEngine.formatCompactLong(allocation.takenByHigher, lang)} · на складе ${ResourceCalculatorEngine.formatCompactLong(allocation.accountTotal, lang)}"
                    } else {
                        "Above reserved ${ResourceCalculatorEngine.formatCompactLong(allocation.takenByHigher, lang)} · stock ${ResourceCalculatorEngine.formatCompactLong(allocation.accountTotal, lang)}"
                    },
                    style = MaterialTheme.typography.labelSmall.tnum().copy(fontSize = 10.sp),
                    color = FypColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Large, touch-friendly Weekly Boss global toggle chip (~36dp height!)
            if (isWeekly && !isCovered) {
                Spacer(Modifier.height(5.dp))
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = if (weeklyCollected) FypColors.ElAnemo.copy(alpha = 0.18f) else FypColors.SurfaceRaised,
                    border = BorderStroke(
                        1.dp,
                        if (weeklyCollected) FypColors.ElAnemo.copy(alpha = 0.65f) else FypColors.BorderFrame,
                    ),
                    modifier = Modifier
                        .heightIn(min = 36.dp)
                        .clickable(onClick = onWeeklyToggleClick),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = if (weeklyCollected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (weeklyCollected) FypColors.ElAnemo else FypColors.TextSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (weeklyCollected) {
                                if (ru) "Собран на этой неделе · сброс в Пн" else "Collected this week · resets Mon"
                            } else {
                                if (ru) "Собран на этой неделе" else "Collected this week"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                            color = if (weeklyCollected) FypColors.ElAnemo else FypColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Availability days FIRST (accent on days; cleaned short domain name only as secondary!)
            if (daysStr.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = if (farmableToday) FypColors.SemOk else FypColors.GoldMuted,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = daysStr,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (farmableToday) FypColors.Gold else FypColors.TextPrimary,
                        maxLines = 1,
                    )
                    if (farmableToday && !isCovered) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(FypColors.SemOk.copy(alpha = 0.2f))
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        ) {
                            Text(
                                text = if (ru) "Сегодня" else "Today",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                                color = FypColors.SemOk,
                            )
                        }
                    } else if (cleanDungeon.isNotBlank()) {
                        Text(
                            text = "· $cleanDungeon",
                            style = MaterialTheme.typography.labelSmall,
                            color = FypColors.TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                }
            } else if (!isCovered && !isWeekly && material != null) {
                Spacer(Modifier.height(2.dp))
                val needsResin = ResourceCalculatorEngine.isResinMaterialCategory(material.category)
                Text(
                    text = if (needsResin) (if (ru) "За смолу" else "Resin") else (if (ru) "Без смолы" else "Resinless"),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = if (needsResin) FypColors.ElHydro.copy(alpha = 0.85f) else FypColors.TextMuted,
                )
            } else if (sub.target > 1 && material == null) {
                Text(
                    text = "${sub.current} / ${sub.target}",
                    style = MaterialTheme.typography.labelSmall.tnum(),
                    color = if (sub.done) FypColors.SemOk else FypColors.Gold,
                )
            }
        }

        Spacer(Modifier.width(6.dp))

        if (isDbMaterial) {
            MaterialStockActionButton(isCovered = isCovered, onClick = onStockButtonClick)
        } else {
            Checkbox(
                checked = sub.done,
                onCheckedChange = { onManualCheckboxClick() },
                colors = CheckboxDefaults.colors(
                    checkedColor = FypColors.Gold,
                    checkmarkColor = FypColors.ParchmentInk,
                    uncheckedColor = FypColors.TextMuted,
                ),
                modifier = Modifier.size(34.dp),
            )
        }
    }
}

/** Clean, compact card for free-form manual Notes (supports long-press edit!). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CompactManualGoalCard(
    item: PlannerTaskWithSubtasks,
    expanded: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    ru: Boolean,
    onToggleExpand: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onToggleComplete: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onSubtaskCheckboxClick: (PlannerSubtaskEntity) -> Unit,
    onSubtaskCountClick: (PlannerSubtaskEntity) -> Unit,
) {
    val task = item.task
    val subs = item.sortedSubtasks
    val doneCount = subs.count { it.done }
    val pColor = FypColors.priorityColor(task.priority)
    var menuExpanded by remember { mutableStateOf(false) }

    val shape = RoundedCornerShape(FypDimens.RadiusCard)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (task.completed) 0.62f else 1f),
        shape = shape,
        color = FypColors.Surface,
        border = BorderStroke(1.dp, FypColors.BorderFrame),
    ) {
        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(pColor),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 10.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onClick = onToggleExpand,
                            onLongClick = onEdit,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = task.priority,
                                style = MaterialTheme.typography.labelSmall.tnum().copy(fontWeight = FontWeight.SemiBold),
                                color = pColor,
                            )
                            Text(
                                text = task.title,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
                                ),
                                color = FypColors.TextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (subs.isNotEmpty()) {
                            Text(
                                text = if (ru) "Шаги: $doneCount / ${subs.size}" else "Steps: $doneCount / ${subs.size}",
                                style = MaterialTheme.typography.labelSmall.tnum(),
                                color = FypColors.TextSecondary,
                            )
                        } else if (task.notes.isNotBlank()) {
                            Text(
                                text = task.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = FypColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Box {
                        IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = null, tint = FypColors.TextSecondary, modifier = Modifier.size(19.dp))
                        }
                        GoalActionMenu(
                            expanded = menuExpanded,
                            taskCompleted = task.completed,
                            canMoveUp = canMoveUp,
                            canMoveDown = canMoveDown,
                            ru = ru,
                            onDismiss = { menuExpanded = false },
                            onEdit = onEdit,
                            onToggleComplete = onToggleComplete,
                            onMoveUp = onMoveUp,
                            onMoveDown = onMoveDown,
                            onDelete = onDelete,
                        )
                    }
                }

                AnimatedVisibility(visible = expanded) {
                    Column(modifier = Modifier.padding(top = 8.dp, end = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (task.notes.isNotBlank()) {
                            Text(
                                text = task.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = FypColors.TextSecondary,
                                modifier = Modifier.padding(bottom = 4.dp),
                            )
                        }
                        subs.forEach { sub ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(FypColors.SurfaceRaised.copy(alpha = 0.55f))
                                    .clickable {
                                        if (sub.target > 1) onSubtaskCountClick(sub) else onSubtaskCheckboxClick(sub)
                                    }
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = sub.done,
                                    onCheckedChange = { onSubtaskCheckboxClick(sub) },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = FypColors.Gold,
                                        checkmarkColor = FypColors.ParchmentInk,
                                        uncheckedColor = FypColors.TextMuted,
                                    ),
                                    modifier = Modifier.size(32.dp),
                                )
                                Text(
                                    text = sub.title,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        textDecoration = if (sub.done) TextDecoration.LineThrough else TextDecoration.None,
                                    ),
                                    color = if (sub.done) FypColors.TextMuted else FypColors.TextPrimary,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (sub.target > 1) {
                                    Text(
                                        text = "${sub.current} / ${sub.target}",
                                        style = MaterialTheme.typography.labelMedium.tnum(),
                                        color = if (sub.done) FypColors.SemOk else FypColors.Gold,
                                        modifier = Modifier.padding(horizontal = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GoalActionMenu(
    expanded: Boolean,
    taskCompleted: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    ru: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onToggleComplete: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = FypColors.ModalSurface,
    ) {
        DropdownMenuItem(
            text = { Text(if (ru) "Редактировать" else "Edit", color = FypColors.TextPrimary) },
            leadingIcon = { Icon(Icons.Rounded.Edit, null, tint = FypColors.Gold) },
            onClick = { onDismiss(); onEdit() },
        )
        DropdownMenuItem(
            text = {
                Text(
                    if (taskCompleted) (if (ru) "Вернуть в работу" else "Reopen") else (if (ru) "Отметить выполненной" else "Mark done"),
                    color = FypColors.TextPrimary,
                )
            },
            leadingIcon = { Icon(Icons.Rounded.CheckCircleOutline, null, tint = FypColors.SemOk) },
            onClick = { onDismiss(); onToggleComplete() },
        )
        if (canMoveUp) {
            DropdownMenuItem(
                text = { Text(if (ru) "Переместить выше" else "Move Up", color = FypColors.TextPrimary) },
                leadingIcon = { Icon(Icons.Rounded.ArrowUpward, null, tint = FypColors.TextSecondary) },
                onClick = { onDismiss(); onMoveUp() },
            )
        }
        if (canMoveDown) {
            DropdownMenuItem(
                text = { Text(if (ru) "Переместить ниже" else "Move Down", color = FypColors.TextPrimary) },
                leadingIcon = { Icon(Icons.Rounded.ArrowDownward, null, tint = FypColors.TextSecondary) },
                onClick = { onDismiss(); onMoveDown() },
            )
        }
        DropdownMenuItem(
            text = { Text(if (ru) "Удалить" else "Delete", color = FypColors.SemDanger) },
            leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = FypColors.SemDanger) },
            onClick = { onDismiss(); onDelete() },
        )
    }
}
