package com.sirezhakrutoi.fyp.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sirezhakrutoi.fyp.data.local.ArtifactStatCatalog
import com.sirezhakrutoi.fyp.ui.theme.FypColors

/**
 * Shared structured Artifact Mainstats (Dropdowns) + Substat Priority (Multi-select Chips) + Optional Short Note modal.
 * Used identically from both the Planner card ("✎ Статы") and the Create/Edit Goal editor so there is
 * a single source of truth with zero duplicate text fields.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArtifactStatsEditorModal(
    subtitle: String,
    initialSands: String,
    initialGoblet: String,
    initialCirclet: String,
    initialSubStats: List<String>,
    initialNote: String,
    ru: Boolean,
    onDismiss: () -> Unit,
    onSave: (sands: String, goblet: String, circlet: String, subStats: List<String>, note: String) -> Unit,
) {
    var sandsStat by remember(initialSands) { mutableStateOf(initialSands) }
    var gobletStat by remember(initialGoblet) { mutableStateOf(initialGoblet) }
    var circletStat by remember(initialCirclet) { mutableStateOf(initialCirclet) }
    val selectedSubStats = remember(initialSubStats) {
        mutableStateListOf<String>().apply {
            initialSubStats
                .mapNotNull { ArtifactStatCatalog.normalizeStatCode(it).ifBlank { null } }
                .distinct()
                .forEach { add(it) }
        }
    }
    var noteInput by remember(initialNote) { mutableStateOf(initialNote) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = FypColors.Surface,
        unfocusedContainerColor = FypColors.Surface,
        focusedBorderColor = FypColors.Gold,
        unfocusedBorderColor = FypColors.BorderFrame,
        focusedTextColor = FypColors.TextPrimary,
        unfocusedTextColor = FypColors.TextPrimary,
    )

    FypGameModal(
        title = if (ru) "Статы артефактов" else "Artifact Stats",
        subtitle = subtitle.ifBlank { null },
        onDismiss = onDismiss,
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
                        .heightIn(min = 36.dp)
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
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(12.dp))
        FypParchmentButton(
            text = if (ru) "Сохранить статы" else "Save Stats",
            onClick = {
                onSave(
                    sandsStat,
                    gobletStat,
                    circletStat,
                    selectedSubStats.toList(),
                    noteInput.trim(),
                )
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * Compact interactive block shown inside Create/Edit Goal modal replacing the legacy free-text field:
 * renders the same "✎ Статы" action button plus a crisp live preview of selected mainstats, substats & note.
 */
@Composable
fun ArtifactStatsSummaryTrigger(
    sands: String,
    goblet: String,
    circlet: String,
    subStats: List<String>,
    note: String,
    ru: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val mainParts = buildList {
        if (sands.isNotBlank()) {
            add("${if (ru) "Часы" else "Sands"}: ${ArtifactStatCatalog.localizeStat(sands, ru, compact = true)}")
        }
        if (goblet.isNotBlank()) {
            add("${if (ru) "Кубок" else "Goblet"}: ${ArtifactStatCatalog.localizeStat(goblet, ru, compact = true)}")
        }
        if (circlet.isNotBlank()) {
            add("${if (ru) "Корона" else "Circlet"}: ${ArtifactStatCatalog.localizeStat(circlet, ru, compact = true)}")
        }
    }
    val hasAny = mainParts.isNotEmpty() || subStats.isNotEmpty() || note.isNotBlank()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(FypColors.Surface)
            .border(1.dp, if (hasAny) FypColors.GoldMuted.copy(alpha = 0.7f) else FypColors.BorderFrame, RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = if (ru) "Статы артефактов" else "Artifact Stats",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (hasAny) FypColors.Gold else FypColors.TextSecondary,
            )
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = FypColors.SurfaceRaised,
                border = BorderStroke(1.dp, FypColors.BorderSubtle),
                modifier = Modifier.heightIn(min = 32.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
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
        if (!hasAny) {
            Text(
                text = if (ru) "Выбрать мейнстаты (Часы / Кубок / Корона), сабстаты и заметку"
                else "Pick mainstats (Sands / Goblet / Circlet), substats & note",
                style = MaterialTheme.typography.labelSmall,
                color = FypColors.TextMuted,
            )
        } else {
            if (mainParts.isNotEmpty()) {
                Text(
                    text = mainParts.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = FypColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (subStats.isNotEmpty()) {
                val subLine = subStats.joinToString(" · ") { ArtifactStatCatalog.localizeStat(it, ru, compact = true) }
                Text(
                    text = if (ru) "Сабстаты: $subLine" else "Substats: $subLine",
                    style = MaterialTheme.typography.labelSmall,
                    color = FypColors.GoldMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (note.isNotBlank()) {
                Text(
                    text = note,
                    style = MaterialTheme.typography.labelSmall,
                    color = FypColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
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
                .border(
                    1.dp,
                    if (selectedCode.isNotBlank()) FypColors.Gold.copy(alpha = 0.6f) else FypColors.BorderFrame,
                    RoundedCornerShape(8.dp),
                )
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
