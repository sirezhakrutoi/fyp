package com.sirezhakrutoi.fyp.ui.modals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sirezhakrutoi.fyp.data.local.PlannerSubtaskEntity
import com.sirezhakrutoi.fyp.data.local.PlannerTaskWithSubtasks
import com.sirezhakrutoi.fyp.ui.components.FypGameModal
import com.sirezhakrutoi.fyp.ui.components.FypOutlinedButton
import com.sirezhakrutoi.fyp.ui.components.FypParchmentButton
import com.sirezhakrutoi.fyp.ui.theme.FypColors
import com.sirezhakrutoi.fyp.ui.theme.FypDimens
import java.util.UUID

private data class DraftSubtask(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val current: String = "0",
    val target: String = "1",
    val materialId: String? = null,
    val dungeonDaysCsv: String = "",
)

@Composable
fun PlanTaskEditorModal(
    existing: PlannerTaskWithSubtasks?,
    lang: String,
    onDismiss: () -> Unit,
    onSave: (title: String, notes: String, priority: String, category: String, subtasks: List<PlannerSubtaskEntity>) -> Unit,
) {
    val ru = lang == "ru"
    var title by remember { mutableStateOf(existing?.task?.title ?: "") }
    var notes by remember { mutableStateOf(existing?.task?.notes ?: "") }
    var priority by remember { mutableStateOf(existing?.task?.priority ?: "P2") }
    var category by remember { mutableStateOf(existing?.task?.category ?: "characters") }

    val draftSubs = remember {
        mutableStateListOf<DraftSubtask>().apply {
            if (existing != null) {
                existing.sortedSubtasks.forEach { s ->
                    add(
                        DraftSubtask(
                            id = s.id,
                            title = s.title,
                            current = s.current.toString(),
                            target = s.target.toString(),
                            materialId = s.materialId,
                            dungeonDaysCsv = s.dungeonDaysCsv,
                        ),
                    )
                }
            }
        }
    }

    val categories = listOf(
        "characters" to (if (ru) "Персонажи" else "Characters"),
        "weapons" to (if (ru) "Оружие" else "Weapons"),
        "artifacts" to (if (ru) "Артефакты" else "Artifacts"),
        "content" to (if (ru) "Контент" else "Content"),
        "personal" to (if (ru) "Личное" else "Personal"),
    )

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = FypColors.Surface,
        unfocusedContainerColor = FypColors.Surface,
        focusedBorderColor = FypColors.Gold,
        unfocusedBorderColor = FypColors.BorderFrame,
        focusedTextColor = FypColors.TextPrimary,
        unfocusedTextColor = FypColors.TextPrimary,
    )

    FypGameModal(
        title = if (existing == null) (if (ru) "Новая цель" else "New Goal") else (if (ru) "Редактировать цель" else "Edit Goal"),
        onDismiss = onDismiss,
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text(if (ru) "Название цели" else "Goal title") },
            singleLine = true,
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(10.dp))
        Text(if (ru) "Приоритет" else "Priority", style = MaterialTheme.typography.labelMedium, color = FypColors.TextSecondary)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            listOf("P1", "P2", "P3", "P4").forEach { p ->
                val sel = priority == p
                val pColor = FypColors.priorityColor(p)
                Surface(
                    shape = RoundedCornerShape(FypDimens.RadiusControl),
                    color = if (sel) pColor.copy(alpha = 0.22f) else FypColors.Surface,
                    border = BorderStroke(1.dp, if (sel) pColor else FypColors.BorderSubtle),
                    modifier = Modifier.weight(1f).clickable { priority = p },
                ) {
                    Box(Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = p,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = if (sel) pColor else FypColors.TextSecondary,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Text(if (ru) "Категория" else "Category", style = MaterialTheme.typography.labelMedium, color = FypColors.TextSecondary)
        Spacer(Modifier.height(6.dp))
        categories.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                row.forEach { (key, label) ->
                    val sel = category == key
                    Surface(
                        shape = RoundedCornerShape(FypDimens.RadiusControl),
                        color = if (sel) FypColors.Parchment else FypColors.Surface,
                        border = BorderStroke(1.dp, if (sel) FypColors.Gold else FypColors.BorderSubtle),
                        modifier = Modifier.weight(1f).clickable { category = key },
                    ) {
                        Box(Modifier.padding(vertical = 7.dp, horizontal = 4.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal),
                                color = if (sel) FypColors.ParchmentInk else FypColors.TextSecondary,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text(if (ru) "Заметки (опционально)" else "Notes (optional)") },
            minLines = 2,
            maxLines = 4,
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(if (ru) "Подзадачи" else "Subtasks", style = MaterialTheme.typography.titleSmall)
            FypOutlinedButton(
                text = if (ru) "Добавить шаг" else "Add Step",
                icon = Icons.Rounded.Add,
                onClick = { draftSubs.add(DraftSubtask()) },
            )
        }
        Spacer(Modifier.height(6.dp))

        draftSubs.forEachIndexed { idx, sub ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(FypColors.Surface)
                    .border(1.dp, FypColors.BorderSubtle, RoundedCornerShape(8.dp))
                    .padding(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = sub.title,
                        onValueChange = { draftSubs[idx] = sub.copy(title = it) },
                        placeholder = { Text(if (ru) "Название шага или материала" else "Step or material name") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { draftSubs.removeAt(idx) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = FypColors.SemDanger, modifier = Modifier.size(20.dp))
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = sub.current,
                        onValueChange = { v -> draftSubs[idx] = sub.copy(current = v.filter { it.isDigit() }) },
                        label = { Text(if (ru) "Есть" else "Now") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = sub.target,
                        onValueChange = { v -> draftSubs[idx] = sub.copy(target = v.filter { it.isDigit() }) },
                        label = { Text(if (ru) "Цель" else "Goal") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        FypParchmentButton(
            text = if (ru) "Сохранить цель" else "Save Goal",
            enabled = title.isNotBlank(),
            onClick = {
                val builtSubs = draftSubs
                    .filter { it.title.isNotBlank() }
                    .mapIndexed { idx, d ->
                        val tgt = (d.target.toIntOrNull() ?: 1).coerceAtLeast(1)
                        val cur = (d.current.toIntOrNull() ?: 0).coerceIn(0, tgt)
                        PlannerSubtaskEntity(
                            id = d.id,
                            taskId = existing?.task?.id ?: "",
                            title = d.title.trim(),
                            current = cur,
                            target = tgt,
                            done = cur >= tgt,
                            materialId = d.materialId,
                            dungeonDaysCsv = d.dungeonDaysCsv,
                            sortOrder = idx,
                        )
                    }
                onSave(title.trim(), notes.trim(), priority, category, builtSubs)
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
