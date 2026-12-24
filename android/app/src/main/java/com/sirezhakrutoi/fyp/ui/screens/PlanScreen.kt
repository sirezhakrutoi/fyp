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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.sirezhakrutoi.fyp.data.local.PlannerSubtaskEntity
import com.sirezhakrutoi.fyp.data.local.PlannerTaskWithSubtasks
import com.sirezhakrutoi.fyp.domain.ExternalLinksHelper
import com.sirezhakrutoi.fyp.domain.ResinCalculator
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

@Composable
fun PlanScreen(vm: FypViewModel) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsState()
    val tasks by vm.tasks.collectAsState()
    val dataset by vm.dataset.collectAsState()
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

    Column(modifier = Modifier.fillMaxSize()) {
        // TopBar: План (ИНП · EU) + Map + HoYoLAB + Menu + explicit "+" manual creation!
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

            // Collapsible "Сегодня в данжах" block (real TodayDungeonResolver!)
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
                                    .background(if (active) FypColors.Gold else FypColors.Canvas),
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

            // Goal cards with priority strip, reordering, menu, and logical subtask check-off
            itemsIndexed(filteredTasks, key = { _, tws -> tws.task.id }) { index, tws ->
                val isExpanded = expandedTaskIds[tws.task.id] ?: (index == 0)
                PlanGoalCard(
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
                            // Logical check-off: ask before completing an incomplete quantitative subtask (e.g. 18 / 26 -> 26 / 26)
                            pendingCompleteSubtask = sub
                        } else {
                            vm.toggleSubtaskDone(sub, markDone = true)
                        }
                    },
                    onSubtaskCountClick = { sub -> editingCountSubtask = sub },
                )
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

@Composable
private fun PlanGoalCard(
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
        Row(modifier = Modifier.fillMaxWidth()) {
            // Left priority indicator strip
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(if (expanded && subs.isNotEmpty()) 96.dp else 64.dp)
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
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            containerColor = FypColors.ModalSurface,
                        ) {
                            DropdownMenuItem(
                                text = { Text(if (ru) "Редактировать" else "Edit", color = FypColors.TextPrimary) },
                                leadingIcon = { Icon(Icons.Rounded.Edit, null, tint = FypColors.Gold) },
                                onClick = { menuExpanded = false; onEdit() },
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (task.completed) (if (ru) "Вернуть в работу" else "Reopen") else (if (ru) "Отметить выполненной" else "Mark done"),
                                        color = FypColors.TextPrimary,
                                    )
                                },
                                leadingIcon = { Icon(Icons.Rounded.CheckCircleOutline, null, tint = FypColors.SemOk) },
                                onClick = { menuExpanded = false; onToggleComplete() },
                            )
                            if (canMoveUp) {
                                DropdownMenuItem(
                                    text = { Text(if (ru) "Выше в списке" else "Move Up", color = FypColors.TextPrimary) },
                                    leadingIcon = { Icon(Icons.Rounded.ArrowUpward, null, tint = FypColors.TextSecondary) },
                                    onClick = { menuExpanded = false; onMoveUp() },
                                )
                            }
                            if (canMoveDown) {
                                DropdownMenuItem(
                                    text = { Text(if (ru) "Ниже в списке" else "Move Down", color = FypColors.TextPrimary) },
                                    leadingIcon = { Icon(Icons.Rounded.ArrowDownward, null, tint = FypColors.TextSecondary) },
                                    onClick = { menuExpanded = false; onMoveDown() },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(if (ru) "Удалить" else "Delete", color = FypColors.SemDanger) },
                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = FypColors.SemDanger) },
                                onClick = { menuExpanded = false; onDelete() },
                            )
                        }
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
