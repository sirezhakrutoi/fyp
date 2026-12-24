package com.sirezhakrutoi.fyp.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CheckCircleOutline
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
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.sirezhakrutoi.fyp.data.local.AccountCharacterEntity
import com.sirezhakrutoi.fyp.data.local.PlannerSubtaskEntity
import com.sirezhakrutoi.fyp.data.local.PlannerTaskWithSubtasks
import com.sirezhakrutoi.fyp.data.model.LoadedDataset
import com.sirezhakrutoi.fyp.data.model.MaterialRecord
import com.sirezhakrutoi.fyp.domain.ExternalLinksHelper
import com.sirezhakrutoi.fyp.domain.ResinCalculator
import com.sirezhakrutoi.fyp.domain.ResourceCalculatorEngine
import com.sirezhakrutoi.fyp.domain.TodayDungeonResolver
import com.sirezhakrutoi.fyp.ui.FypViewModel
import com.sirezhakrutoi.fyp.ui.components.FypCard
import com.sirezhakrutoi.fyp.ui.components.FypGameModal
import com.sirezhakrutoi.fyp.ui.components.FypOutlinedButton
import com.sirezhakrutoi.fyp.ui.components.FypParchmentButton
import com.sirezhakrutoi.fyp.ui.components.RarityPortrait
import com.sirezhakrutoi.fyp.ui.modals.PlanTaskEditorModal
import com.sirezhakrutoi.fyp.ui.theme.FypColors
import com.sirezhakrutoi.fyp.ui.theme.FypDimens
import com.sirezhakrutoi.fyp.ui.theme.tnum
import kotlinx.coroutines.delay
import kotlin.math.ceil

private enum class SubtaskBlock { ASCENSION, TALENTS, WEAPON, OTHER }

@Composable
fun PlanScreen(vm: FypViewModel) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsState()
    val tasks by vm.tasks.collectAsState()
    val dataset by vm.dataset.collectAsState()
    val accChars by vm.accountCharacters.collectAsState()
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

    // All 6 category filters (Все / Персонажи / Оружие / Артефакты / Контент / Личное)
    var selectedCategory by remember { mutableStateOf("all") }
    var dungeonsExpanded by remember { mutableStateOf(true) }
    val expandedTaskIds = remember { mutableStateMapOf<String, Boolean>() }

    // Modals & dialogs
    var showResinEdit by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<PlannerTaskWithSubtasks?>(null) }
    var showCreateTask by remember { mutableStateOf(false) }
    var showPlanImportDialog by remember { mutableStateOf(false) }
    var pendingCompleteSubtask by remember { mutableStateOf<PlannerSubtaskEntity?>(null) }
    var editingCountSubtask by remember { mutableStateOf<PlannerSubtaskEntity?>(null) }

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

    val todayDungeons = remember(tasks, dataset.dungeons, dataset.materials, settings.server, lang) {
        TodayDungeonResolver.resolveTodayItems(tasks, dataset.dungeons, dataset.materials, settings.server, lang)
    }
    val serverDay = remember(settings.server) { TodayDungeonResolver.currentServerDayOfWeek(settings.server) }

    val filteredTasks = remember(tasks, selectedCategory) {
        if (selectedCategory == "all") tasks else tasks.filter { it.task.category == selectedCategory }
    }

    val accCharsById = remember(accChars) { accChars.associateBy { it.characterId } }

    Column(modifier = Modifier.fillMaxSize()) {
        // TopBar: План (ИНП · EU) + Map + HoYoLAB + Menu + explicit "+" manual creation
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (ru) "План" else "Plan",
                    style = MaterialTheme.typography.titleLarge,
                    color = FypColors.TextPrimary,
                )
                Text(
                    text = "${if (ru) "ИНП" else "FYP"} · ${settings.server}",
                    style = MaterialTheme.typography.bodySmall,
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
            // Resin Strip Card
            item {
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

            // Collapsible "Сегодня в данжах" block
            item {
                val visibleItems = if (settings.hideCompletedDungeons) todayDungeons.filter { !it.completed } else todayDungeons
                val remainingCount = todayDungeons.count { !it.completed }
                FypCard(padding = PaddingValues(12.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { dungeonsExpanded = !dungeonsExpanded },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (ru) "Сегодня в данжах" else "Today in Domains",
                                style = MaterialTheme.typography.titleSmall,
                                color = FypColors.Gold,
                            )
                            Text(
                                text = "${TodayDungeonResolver.dayName(serverDay, lang)} · ${
                                    if (ru) "актуально: $remainingCount" else "remaining: $remainingCount"
                                }",
                                style = MaterialTheme.typography.labelSmall.tnum(),
                                color = FypColors.TextSecondary,
                            )
                        }
                        if (todayDungeons.any { it.completed }) {
                            Text(
                                text = if (settings.hideCompletedDungeons) (if (ru) "Показать готовые" else "Show done")
                                else (if (ru) "Скрыть готовые" else "Hide done"),
                                style = MaterialTheme.typography.labelSmall,
                                color = FypColors.GoldMuted,
                                modifier = Modifier
                                    .clickable { vm.setHideCompletedDungeons(!settings.hideCompletedDungeons) }
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                            )
                        }
                        Icon(
                            imageVector = if (dungeonsExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = FypColors.TextSecondary,
                        )
                    }

                    AnimatedVisibility(visible = dungeonsExpanded) {
                        Column(modifier = Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (visibleItems.isEmpty()) {
                                Text(
                                    text = if (ru) "На сегодня нет незавершённых материалов данжей в активных целях."
                                    else "No pending domain materials for today in active goals.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = FypColors.TextMuted,
                                )
                            } else {
                                visibleItems.forEach { item ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(FypColors.SurfaceRaised.copy(alpha = if (item.completed) 0.35f else 0.75f))
                                            .alpha(if (item.completed) 0.55f else 1f)
                                            .padding(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        RarityPortrait(item.iconUrl, item.rarity, item.materialName, size = 34.dp)
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.materialName,
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontWeight = FontWeight.Medium,
                                                    textDecoration = if (item.completed) TextDecoration.LineThrough else TextDecoration.None,
                                                ),
                                                color = FypColors.TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = item.taskTitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = FypColors.TextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        if (item.completed) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = FypColors.SemOk,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(Modifier.width(4.dp))
                                        }
                                        Text(
                                            text = "${item.current} / ${item.target}",
                                            style = MaterialTheme.typography.labelMedium.tnum(),
                                            color = if (item.completed) FypColors.SemOk else FypColors.Gold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 6 Category Filters + JSON Import/Export row
            item {
                val categories = listOf(
                    "all" to (if (ru) "Все" else "All"),
                    "characters" to (if (ru) "Персонажи" else "Characters"),
                    "weapons" to (if (ru) "Оружие" else "Weapons"),
                    "artifacts" to (if (ru) "Артефакты" else "Artifacts"),
                    "content" to (if (ru) "Контент" else "Content"),
                    "personal" to (if (ru) "Личное" else "Personal"),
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

            item {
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
                item {
                    FypCard {
                        Text(
                            text = if (ru) "Список целей пуст" else "No goals yet",
                            style = MaterialTheme.typography.titleSmall,
                            color = FypColors.TextPrimary,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (ru) "Нажмите «+» сверху, добавьте сборку из вкладки «Расчёт» или импортируйте JSON-план от нейросети."
                            else "Tap '+' above, add a build from Calculator, or import an AI-generated JSON plan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = FypColors.TextSecondary,
                        )
                        Spacer(Modifier.height(10.dp))
                        FypParchmentButton(
                            text = if (ru) "Создать цель вручную" else "Create Goal",
                            icon = Icons.Rounded.Add,
                            onClick = { showCreateTask = true },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // Goal cards: Rich dark Training-Guide card for Character/Weapon builds, clean compact card for Personal/Content tasks
            itemsIndexed(filteredTasks, key = { _, tws -> tws.task.id }) { index, tws ->
                val isExpanded = expandedTaskIds[tws.task.id] ?: (index == 0)
                val isGameBuildCard = tws.task.characterId != null ||
                    tws.task.weaponId != null ||
                    tws.subtasks.any { it.materialId != null }

                if (isGameBuildCard) {
                    TrainingGuideGoalCard(
                        item = tws,
                        dataset = dataset,
                        accCharsById = accCharsById,
                        serverDay = serverDay,
                        lang = lang,
                        expanded = isExpanded,
                        canMoveUp = index > 0,
                        canMoveDown = index < filteredTasks.lastIndex,
                        onToggleExpand = { expandedTaskIds[tws.task.id] = !isExpanded },
                        onEdit = { editingTask = tws },
                        onDelete = { vm.deleteTask(tws.task.id) },
                        onToggleComplete = { vm.toggleTaskCompleted(tws.task) },
                        onMoveUp = { vm.moveTaskOrder(tws.task.id, moveUp = true) },
                        onMoveDown = { vm.moveTaskOrder(tws.task.id, moveUp = false) },
                        onSubtaskCheckboxClick = { sub ->
                            if (sub.done) {
                                vm.toggleSubtaskDone(sub, markDone = false)
                            } else if (sub.target > 1 && sub.current < sub.target) {
                                pendingCompleteSubtask = sub
                            } else {
                                vm.toggleSubtaskDone(sub, markDone = true)
                            }
                        },
                        onSubtaskCountClick = { sub -> editingCountSubtask = sub },
                    )
                } else {
                    CompactManualGoalCard(
                        item = tws,
                        expanded = isExpanded,
                        canMoveUp = index > 0,
                        canMoveDown = index < filteredTasks.lastIndex,
                        ru = ru,
                        onToggleExpand = { expandedTaskIds[tws.task.id] = !isExpanded },
                        onEdit = { editingTask = tws },
                        onDelete = { vm.deleteTask(tws.task.id) },
                        onToggleComplete = { vm.toggleTaskCompleted(tws.task) },
                        onMoveUp = { vm.moveTaskOrder(tws.task.id, moveUp = true) },
                        onMoveDown = { vm.moveTaskOrder(tws.task.id, moveUp = false) },
                        onSubtaskCheckboxClick = { sub ->
                            if (sub.done) {
                                vm.toggleSubtaskDone(sub, markDone = false)
                            } else if (sub.target > 1 && sub.current < sub.target) {
                                pendingCompleteSubtask = sub
                            } else {
                                vm.toggleSubtaskDone(sub, markDone = true)
                            }
                        },
                        onSubtaskCountClick = { sub -> editingCountSubtask = sub },
                    )
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }

    // Create / Edit Goal Modal
    if (showCreateTask || editingTask != null) {
        PlanTaskEditorModal(
            existing = editingTask,
            lang = lang,
            onDismiss = {
                showCreateTask = false
                editingTask = null
            },
            onSave = { title, notes, prio, cat, subs ->
                vm.saveTask(editingTask?.task?.id, title, notes, prio, cat, subs)
                showCreateTask = false
                editingTask = null
            },
        )
    }

    // Confirm logical completion of incomplete quantitative subtask (e.g. 18/26 -> 26/26)
    pendingCompleteSubtask?.let { sub ->
        FypGameModal(
            title = if (ru) "Засчитать собранным?" else "Mark as Completed?",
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
                        editingCountSubtask = sub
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

    // Quick numeric progress editor on subtask tap
    editingCountSubtask?.let { sub ->
        var valueStr by remember(sub.id) { mutableStateOf(sub.current.toString()) }
        FypGameModal(
            title = sub.title,
            subtitle = if (ru) "Цель: ${sub.target}" else "Target: ${sub.target}",
            onDismiss = { editingCountSubtask = null },
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                FypOutlinedButton("-1", onClick = {
                    val v = ((valueStr.toIntOrNull() ?: 0) - 1).coerceAtLeast(0)
                    valueStr = v.toString()
                })
                OutlinedTextField(
                    value = valueStr,
                    onValueChange = { valueStr = it.filter { ch -> ch.isDigit() } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = FypColors.Surface,
                        unfocusedContainerColor = FypColors.Surface,
                        focusedBorderColor = FypColors.Gold,
                        unfocusedBorderColor = FypColors.BorderFrame,
                        focusedTextColor = FypColors.TextPrimary,
                        unfocusedTextColor = FypColors.TextPrimary,
                    ),
                    modifier = Modifier.weight(1f),
                )
                FypOutlinedButton("+1", onClick = {
                    val v = ((valueStr.toIntOrNull() ?: 0) + 1).coerceAtMost(sub.target)
                    valueStr = v.toString()
                })
            }
            Spacer(Modifier.height(12.dp))
            FypParchmentButton(
                text = if (ru) "Сохранить" else "Save",
                onClick = {
                    vm.updateSubtaskCount(sub, valueStr.toIntOrNull() ?: 0)
                    editingCountSubtask = null
                },
                modifier = Modifier.fillMaxWidth(),
            )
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
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = FypColors.Surface,
                    unfocusedContainerColor = FypColors.Surface,
                    focusedBorderColor = FypColors.Gold,
                    unfocusedBorderColor = FypColors.BorderFrame,
                    focusedTextColor = FypColors.TextPrimary,
                    unfocusedTextColor = FypColors.TextPrimary,
                ),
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
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = FypColors.Surface,
                    unfocusedContainerColor = FypColors.Surface,
                    focusedBorderColor = FypColors.Gold,
                    unfocusedBorderColor = FypColors.BorderFrame,
                    focusedTextColor = FypColors.TextPrimary,
                    unfocusedTextColor = FypColors.TextPrimary,
                ),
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
    if (sub.materialId == ResourceCalculatorEngine.MASTERLESS_FORTUNA_ID) return SubtaskBlock.ASCENSION
    return when (mat?.category) {
        "boss", "gem", "local", "exp", "currency" -> SubtaskBlock.ASCENSION
        "book", "weekly", "crown" -> SubtaskBlock.TALENTS
        "weapon", "weapon_exp" -> SubtaskBlock.WEAPON
        "common" -> if (taskCategory == "weapons") SubtaskBlock.WEAPON else SubtaskBlock.ASCENSION
        else -> SubtaskBlock.OTHER
    }
}

/**
 * Dark-theme Training Guide card for Character & Weapon build goals:
 *  - Portrait with element badge & level tag, target levels/talents, resin estimate, and visual green progress bar
 *  - Structured collapsible blocks (Уровень/Возвышение, Таланты, Оружие, Прочее) with done-status indicators
 *  - Rich material tiles showing real Yatta icon, `have/need` overlay, domain name & farm days with "Сегодня" badge
 */
@Composable
private fun TrainingGuideGoalCard(
    item: PlannerTaskWithSubtasks,
    dataset: LoadedDataset,
    accCharsById: Map<String, AccountCharacterEntity>,
    serverDay: Int,
    lang: String,
    expanded: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onToggleExpand: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onToggleComplete: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onSubtaskCheckboxClick: (PlannerSubtaskEntity) -> Unit,
    onSubtaskCountClick: (PlannerSubtaskEntity) -> Unit,
) {
    val ru = lang == "ru"
    val task = item.task
    val subs = item.sortedSubtasks
    val pColor = FypColors.priorityColor(task.priority)
    var menuExpanded by remember { mutableStateOf(false) }
    var activeBlock by remember(task.id) { mutableStateOf<SubtaskBlock?>(null) }
    var hideDoneSubs by remember(task.id) { mutableStateOf(false) }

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

    // Weighted progress across all subtasks (gives smooth progress bar reflecting 18/26, not just binary done!)
    val progressFrac = remember(subs, task.completed) {
        if (task.completed) 1f
        else if (subs.isEmpty()) 0f
        else {
            val totalRatio = subs.sumOf { s ->
                val tgt = s.target.coerceAtLeast(1)
                (if (s.done) 1.0 else (s.current.coerceIn(0, tgt).toDouble() / tgt.toDouble()))
            }
            (totalRatio / subs.size.toDouble()).toFloat().coerceIn(0f, 1f)
        }
    }
    val progressPct = (progressFrac * 100f).toInt()
    val doneCount = subs.count { it.done }

    // Group subtasks into Training Guide blocks
    val groupedBlocks = remember(subs, dataset.materials, task.category) {
        val map = linkedMapOf<SubtaskBlock, MutableList<PlannerSubtaskEntity>>()
        subs.forEach { s ->
            val b = classifySubtaskBlock(s, s.materialId?.let { dataset.materials[it] }, task.category)
            map.getOrPut(b) { mutableListOf() }.add(s)
        }
        map
    }

    val portraitUrl = linkedChar?.iconUrl ?: linkedWeapon?.iconUrl ?: subs.firstNotNullOfOrNull { it.materialId?.let { mid -> dataset.materials[mid]?.iconUrl } }.orEmpty()
    val portraitRarity = linkedChar?.rarity ?: linkedWeapon?.rarity ?: 5
    val portraitElement = linkedChar?.element
    val accLevel = linkedChar?.id?.let { accCharsById[it]?.level }
    val levelBadgeText = when {
        accLevel != null -> if (ru) "Ур. $accLevel" else "Lv.$accLevel"
        linkedChar != null -> "${linkedChar.rarity}★"
        linkedWeapon != null -> "${linkedWeapon.rarity}★"
        else -> task.priority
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
            // Training-Guide style header row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(start = 12.dp, end = 6.dp, top = 12.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Avatar / Weapon portrait with bottom level strip
                Box(modifier = Modifier.size(58.dp)) {
                    RarityPortrait(
                        imageUrl = portraitUrl,
                        rarity = portraitRarity,
                        contentDescription = linkedChar?.name ?: linkedWeapon?.name ?: task.title,
                        element = portraitElement,
                        size = 58.dp,
                    )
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

                    // Resin & days metadata line
                    val metaParts = buildList {
                        if (task.estimatedResin > 0) {
                            val days = ceil(task.estimatedResin / 180.0).toInt().coerceAtLeast(1)
                            add(if (ru) "~${task.estimatedResin} смолы (~${days} дн.)" else "~${task.estimatedResin} resin (~${days}d)")
                        }
                        if (subs.isNotEmpty()) {
                            add(if (ru) "Готово $doneCount из ${subs.size}" else "Done $doneCount / ${subs.size}")
                        }
                    }
                    if (metaParts.isNotEmpty()) {
                        Text(
                            text = metaParts.joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall.tnum(),
                            color = if (progressPct == 100) FypColors.SemOk else FypColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(Modifier.height(6.dp))

                    // Training-Guide Progress Bar (dark track + #6DB98E green fill + subtle target notch + %)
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
                                    .background(if (progressPct >= 100) FypColors.SemOk else FypColors.Gold),
                            )
                            // Crisp target tick mark near 85% (Training Guide visual cue)
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .padding(end = 10.dp)
                                    .width(2.dp)
                                    .fillMaxHeight()
                                    .background(FypColors.Parchment.copy(alpha = 0.7f)),
                            )
                        }
                        Text(
                            text = "$progressPct%",
                            style = MaterialTheme.typography.labelSmall.tnum().copy(fontWeight = FontWeight.SemiBold),
                            color = if (progressPct >= 100) FypColors.SemOk else FypColors.Gold,
                        )
                    }
                }

                // Menu & expand icon
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box {
                        IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(30.dp)) {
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

            // Expanded Training Guide Breakdown
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(FypColors.Canvas.copy(alpha = 0.35f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (task.notes.isNotBlank()) {
                        Text(
                            text = task.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = FypColors.TextSecondary,
                        )
                    }

                    // Block selector strip (Возвышение · Таланты · Оружие · Шаги) with green done checkmarks
                    if (groupedBlocks.size > 1 || doneCount > 0) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BlockFilterChip(
                                label = if (ru) "Все (${subs.size})" else "All (${subs.size})",
                                selected = activeBlock == null,
                                allDone = subs.isNotEmpty() && doneCount == subs.size,
                                onClick = { activeBlock = null },
                            )
                            groupedBlocks.forEach { (block, list) ->
                                val bLabel = when (block) {
                                    SubtaskBlock.ASCENSION -> if (ru) "Возвышение" else "Ascension"
                                    SubtaskBlock.TALENTS -> if (ru) "Таланты" else "Talents"
                                    SubtaskBlock.WEAPON -> if (ru) "Оружие" else "Weapon"
                                    SubtaskBlock.OTHER -> if (ru) "Шаги" else "Steps"
                                }
                                BlockFilterChip(
                                    label = bLabel,
                                    selected = activeBlock == block,
                                    allDone = list.all { it.done },
                                    onClick = { activeBlock = if (activeBlock == block) null else block },
                                )
                            }
                            if (doneCount > 0) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (hideDoneSubs) FypColors.SurfaceRaised else Color.Transparent,
                                    border = BorderStroke(1.dp, FypColors.BorderSubtle),
                                    modifier = Modifier.clickable { hideDoneSubs = !hideDoneSubs },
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

                    val displayedSubs = remember(subs, groupedBlocks, activeBlock, hideDoneSubs) {
                        val base = if (activeBlock == null) subs else groupedBlocks[activeBlock].orEmpty()
                        if (hideDoneSubs) base.filter { !it.done } else base
                    }

                    if (displayedSubs.isEmpty()) {
                        Text(
                            text = if (ru) "Все материалы в этом блоке собраны." else "All materials in this section are complete.",
                            style = MaterialTheme.typography.bodySmall,
                            color = FypColors.SemOk,
                        )
                    } else {
                        displayedSubs.forEach { sub ->
                            MaterialSubtaskRow(
                                sub = sub,
                                material = sub.materialId?.let { dataset.materials[it] },
                                dungeonDaysFallback = sub.materialId?.let { dataset.dungeons.materialDays[it] }.orEmpty(),
                                serverDay = serverDay,
                                lang = lang,
                                onCheckboxClick = { onSubtaskCheckboxClick(sub) },
                                onRowClick = {
                                    if (sub.target > 1) onSubtaskCountClick(sub) else onSubtaskCheckboxClick(sub)
                                },
                            )
                        }
                    }
                }
            }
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
    dungeonDaysFallback: List<Int>,
    serverDay: Int,
    lang: String,
    onCheckboxClick: () -> Unit,
    onRowClick: () -> Unit,
) {
    val ru = lang == "ru"
    val days = when {
        dungeonDaysFallback.isNotEmpty() -> dungeonDaysFallback
        material?.days?.isNotEmpty() == true -> material.days
        else -> sub.dungeonDays()
    }
    val farmableToday = days.isNotEmpty() && (serverDay == 7 || serverDay in days)
    val daysStr = TodayDungeonResolver.formatDaysShort(days, lang)
    val dungeonName = material?.localizedDungeon(lang)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(FypColors.Surface)
            .border(
                width = 1.dp,
                color = when {
                    sub.done -> FypColors.SemOk.copy(alpha = 0.25f)
                    farmableToday -> FypColors.Gold.copy(alpha = 0.55f)
                    else -> FypColors.BorderSubtle
                },
                shape = RoundedCornerShape(9.dp),
            )
            .alpha(if (sub.done) 0.62f else 1f)
            .clickable(onClick = onRowClick)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Material rarity icon tile with `current/target` bottom overlay (like Training Guide!)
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
                        text = "${sub.current}/${sub.target}",
                        style = MaterialTheme.typography.labelSmall.tnum().copy(fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold),
                        color = if (sub.done) FypColors.SemOk else FypColors.Parchment,
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = material?.localizedName(lang) ?: sub.title,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = FontWeight.Medium,
                    textDecoration = if (sub.done) TextDecoration.LineThrough else TextDecoration.None,
                ),
                color = FypColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!dungeonName.isNullOrBlank() || daysStr.isNotBlank()) {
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
                        text = listOfNotNull(dungeonName, daysStr.ifBlank { null }).joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (farmableToday) FypColors.Gold else FypColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (farmableToday && !sub.done) {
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
                    }
                }
            } else if (sub.target > 1 && material == null) {
                Text(
                    text = "${sub.current} / ${sub.target}",
                    style = MaterialTheme.typography.labelSmall.tnum(),
                    color = if (sub.done) FypColors.SemOk else FypColors.Gold,
                )
            }
        }

        Checkbox(
            checked = sub.done,
            onCheckedChange = { onCheckboxClick() },
            colors = CheckboxDefaults.colors(
                checkedColor = FypColors.Gold,
                checkmarkColor = FypColors.ParchmentInk,
                uncheckedColor = FypColors.TextMuted,
            ),
            modifier = Modifier.size(34.dp),
        )
    }
}

/** Clean, compact card for simple manual / Personal / Content goals without game-build chrome. */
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
                        .clickable(onClick = onToggleExpand),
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
                text = { Text(if (ru) "Выше в списке" else "Move Up", color = FypColors.TextPrimary) },
                leadingIcon = { Icon(Icons.Rounded.ArrowUpward, null, tint = FypColors.TextSecondary) },
                onClick = { onDismiss(); onMoveUp() },
            )
        }
        if (canMoveDown) {
            DropdownMenuItem(
                text = { Text(if (ru) "Ниже в списке" else "Move Down", color = FypColors.TextPrimary) },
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
