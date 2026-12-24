package com.sirezhakrutoi.fyp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sirezhakrutoi.fyp.domain.CalculatorMaterialNeed
import com.sirezhakrutoi.fyp.domain.ResourceCalculatorEngine
import com.sirezhakrutoi.fyp.domain.TodayDungeonResolver
import com.sirezhakrutoi.fyp.ui.CalcMode
import com.sirezhakrutoi.fyp.ui.FypViewModel
import com.sirezhakrutoi.fyp.ui.components.FypCard
import com.sirezhakrutoi.fyp.ui.components.FypGameModal
import com.sirezhakrutoi.fyp.ui.components.FypOutlinedButton
import com.sirezhakrutoi.fyp.ui.components.FypParchmentButton
import com.sirezhakrutoi.fyp.ui.components.FypSegmentBar
import com.sirezhakrutoi.fyp.ui.components.MaterialRarityTile
import com.sirezhakrutoi.fyp.ui.components.RarityPortrait
import com.sirezhakrutoi.fyp.ui.theme.FypColors
import com.sirezhakrutoi.fyp.ui.theme.FypDimens
import com.sirezhakrutoi.fyp.ui.theme.tnum
import java.text.NumberFormat
import java.util.Locale

@Composable
fun CalculatorScreen(vm: FypViewModel) {
    val ds by vm.dataset.collectAsState()
    val settings by vm.settings.collectAsState()
    val cfg by vm.calcConfig.collectAsState()
    val inv by vm.inventoryMaterials.collectAsState()
    val accChars by vm.accountCharacters.collectAsState()
    val lang = settings.language
    val ru = lang == "ru"

    val chars = remember(ds, lang, settings.showBeta) { ds.characters(lang, settings.showBeta) }
    val weapons = remember(ds, lang, settings.showBeta) { ds.weapons(lang, settings.showBeta).filter { it.rarity >= 3 } }

    val selectedChar = remember(chars, cfg.selectedCharacterId) {
        chars.firstOrNull { it.id == cfg.selectedCharacterId } ?: chars.firstOrNull()
    }
    val selectedWeapon = remember(weapons, cfg.selectedWeaponId) {
        weapons.firstOrNull { it.id == cfg.selectedWeaponId } ?: weapons.firstOrNull()
    }

    val calcResult = remember(cfg, selectedChar, selectedWeapon, inv, ds.materials, lang) {
        if (cfg.mode == CalcMode.CHARACTER && selectedChar != null) {
            ResourceCalculatorEngine.calculateCharacter(
                character = selectedChar,
                currentLevel = cfg.currentLevel,
                targetLevel = cfg.targetLevel,
                highCapTarget = cfg.highCapTarget,
                currentTalents = cfg.currentTalents,
                targetTalents = cfg.targetTalents,
                inventory = inv,
                materialsCatalog = ds.materials,
                useInventory = cfg.useInventory,
                lang = lang,
            )
        } else if (cfg.mode == CalcMode.WEAPON && selectedWeapon != null) {
            ResourceCalculatorEngine.calculateWeapon(
                weapon = selectedWeapon,
                currentLevel = cfg.currentLevel,
                targetLevel = cfg.targetLevel,
                inventory = inv,
                materialsCatalog = ds.materials,
                useInventory = cfg.useInventory,
                lang = lang,
            )
        } else null
    }

    var showEntityPicker by remember { mutableStateOf(false) }
    var inspectedMaterial by remember { mutableStateOf<CalculatorMaterialNeed?>(null) }
    val numFmt = remember { NumberFormat.getIntegerInstance(Locale("ru", "RU")) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header + GOOD shortcut
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(if (ru) "Расчёт" else "Calculator", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = if (ru) "Ресурсы, алхимия 3:1 и смола" else "Materials, 3:1 alchemy & resin",
                    style = MaterialTheme.typography.bodySmall,
                    color = FypColors.TextSecondary,
                )
            }
            FypOutlinedButton(
                text = "GOOD",
                icon = Icons.Rounded.Inventory2,
                onClick = { vm.setGoodImportVisible(true) },
            )
        }

        // Explicit Персонаж / Оружие mode switcher
        Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)) {
            FypSegmentBar(
                items = if (ru) listOf("Персонаж", "Оружие") else listOf("Character", "Weapon"),
                selectedIndex = if (cfg.mode == CalcMode.CHARACTER) 0 else 1,
                onSelect = { idx ->
                    vm.updateCalcConfig { it.copy(mode = if (idx == 0) CalcMode.CHARACTER else CalcMode.WEAPON) }
                },
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Clickable Entity Picker Card
            item {
                FypCard(
                    padding = PaddingValues(12.dp),
                    onClick = { showEntityPicker = true },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (cfg.mode == CalcMode.CHARACTER && selectedChar != null) {
                            RarityPortrait(selectedChar.iconUrl, selectedChar.rarity, selectedChar.name, element = selectedChar.element, size = 54.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(selectedChar.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val hasGood = accChars.any { it.characterId == selectedChar.id }
                                Text(
                                    text = if (hasGood) (if (ru) "Синхронизирован с GOOD · Нажмите для смены" else "Synced with GOOD · Tap to change")
                                    else (if (ru) "Нажмите, чтобы выбрать другого персонажа" else "Tap to pick another character"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = FypColors.Gold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        } else if (selectedWeapon != null) {
                            RarityPortrait(selectedWeapon.iconUrl, selectedWeapon.rarity, selectedWeapon.name, size = 54.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(selectedWeapon.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = if (ru) "Нажмите, чтобы выбрать другое оружие" else "Tap to pick another weapon",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = FypColors.Gold,
                                )
                            }
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = FypColors.TextSecondary)
                    }
                }
            }

            // Levels Card (BOTH current & target editable + explicit 90 / 95 / 100 target for characters!)
            item {
                val breakpoints = listOf(1, 20, 40, 50, 60, 70, 80, 90)
                FypCard(padding = PaddingValues(12.dp)) {
                    Text(if (ru) "Уровни (текущий → целевой)" else "Levels (current → target)", style = MaterialTheme.typography.titleSmall, color = FypColors.Gold)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        LevelStepperBox(
                            label = if (ru) "Текущий" else "Current",
                            value = cfg.currentLevel,
                            onDec = {
                                val prev = breakpoints.lastOrNull { it < cfg.currentLevel } ?: 1
                                vm.updateCalcConfig { it.copy(currentLevel = prev) }
                            },
                            onInc = {
                                val next = breakpoints.firstOrNull { it > cfg.currentLevel } ?: 90
                                vm.updateCalcConfig {
                                    it.copy(currentLevel = next, targetLevel = maxOf(it.targetLevel, next))
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                        LevelStepperBox(
                            label = if (ru) "Целевой" else "Target",
                            value = cfg.targetLevel,
                            onDec = {
                                val prev = breakpoints.lastOrNull { it < cfg.targetLevel } ?: 1
                                val clamped = maxOf(prev, cfg.currentLevel)
                                vm.updateCalcConfig { it.copy(targetLevel = clamped, highCapTarget = if (clamped < 90) 90 else it.highCapTarget) }
                            },
                            onInc = {
                                val next = breakpoints.firstOrNull { it > cfg.targetLevel } ?: 90
                                vm.updateCalcConfig { it.copy(targetLevel = next) }
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    if (cfg.mode == CalcMode.CHARACTER) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = if (ru) "Предел уровня (Блуждающая Удача)" else "Level Cap (Masterless Stella Fortuna)",
                            style = MaterialTheme.typography.labelMedium,
                            color = FypColors.TextSecondary,
                        )
                        Spacer(Modifier.height(6.dp))
                        FypSegmentBar(
                            items = listOf(
                                "90",
                                if (ru) "95 (×1)" else "95 (1×)",
                                if (ru) "100 (×3)" else "100 (3×)",
                            ),
                            selectedIndex = when (cfg.highCapTarget) {
                                95 -> 1
                                100 -> 2
                                else -> 0
                            },
                            onSelect = { idx ->
                                val cap = when (idx) {
                                    1 -> 95
                                    2 -> 100
                                    else -> 90
                                }
                                vm.updateCalcConfig {
                                    it.copy(
                                        highCapTarget = cap,
                                        targetLevel = if (cap > 90) 90 else it.targetLevel,
                                    )
                                }
                            },
                        )
                    }
                }
            }

            // Talents Card (Presets 1/9/9, 1/10/10 PLUS individual current & target steppers for all 3 talents!)
            if (cfg.mode == CalcMode.CHARACTER) {
                item {
                    FypCard(padding = PaddingValues(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(if (ru) "Таланты" else "Talents", style = MaterialTheme.typography.titleSmall, color = FypColors.Gold)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                PresetMiniBtn("1/9/9") {
                                    vm.updateCalcConfig {
                                        it.copy(targetTalents = Triple(maxOf(it.currentTalents.first, 1), maxOf(it.currentTalents.second, 9), maxOf(it.currentTalents.third, 9)))
                                    }
                                }
                                PresetMiniBtn("1/10/10") {
                                    vm.updateCalcConfig {
                                        it.copy(targetTalents = Triple(maxOf(it.currentTalents.first, 1), 10, 10))
                                    }
                                }
                                PresetMiniBtn("10/10/10") {
                                    vm.updateCalcConfig { it.copy(targetTalents = Triple(10, 10, 10)) }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        TalentStepperRow(
                            label = if (ru) "Обычная атака" else "Normal Attack",
                            current = cfg.currentTalents.first,
                            target = cfg.targetTalents.first,
                            onCurrentChange = { v ->
                                vm.updateCalcConfig {
                                    it.copy(
                                        currentTalents = it.currentTalents.copy(first = v),
                                        targetTalents = it.targetTalents.copy(first = maxOf(it.targetTalents.first, v)),
                                    )
                                }
                            },
                            onTargetChange = { v ->
                                vm.updateCalcConfig {
                                    it.copy(targetTalents = it.targetTalents.copy(first = maxOf(v, it.currentTalents.first)))
                                }
                            },
                        )
                        Spacer(Modifier.height(6.dp))
                        TalentStepperRow(
                            label = if (ru) "Элем. навык" else "Elemental Skill",
                            current = cfg.currentTalents.second,
                            target = cfg.targetTalents.second,
                            onCurrentChange = { v ->
                                vm.updateCalcConfig {
                                    it.copy(
                                        currentTalents = it.currentTalents.copy(second = v),
                                        targetTalents = it.targetTalents.copy(second = maxOf(it.targetTalents.second, v)),
                                    )
                                }
                            },
                            onTargetChange = { v ->
                                vm.updateCalcConfig {
                                    it.copy(targetTalents = it.targetTalents.copy(second = maxOf(v, it.currentTalents.second)))
                                }
                            },
                        )
                        Spacer(Modifier.height(6.dp))
                        TalentStepperRow(
                            label = if (ru) "Взрыв стихии" else "Elemental Burst",
                            current = cfg.currentTalents.third,
                            target = cfg.targetTalents.third,
                            onCurrentChange = { v ->
                                vm.updateCalcConfig {
                                    it.copy(
                                        currentTalents = it.currentTalents.copy(third = v),
                                        targetTalents = it.targetTalents.copy(third = maxOf(it.targetTalents.third, v)),
                                    )
                                }
                            },
                            onTargetChange = { v ->
                                vm.updateCalcConfig {
                                    it.copy(targetTalents = it.targetTalents.copy(third = maxOf(v, it.currentTalents.third)))
                                }
                            },
                        )
                    }
                }
            }

            // GOOD inventory toggle
            item {
                FypCard(padding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (ru) "Учитывать инвентарь GOOD и алхимию 3:1" else "Subtract GOOD stock & 3:1 alchemy",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                text = if (ru) "Нажмите на любую плитку материала, чтобы увидеть полное название или поправить остаток"
                                else "Tap any material tile to view full name or edit stock",
                                style = MaterialTheme.typography.labelSmall,
                                color = FypColors.TextMuted,
                            )
                        }
                        Switch(
                            checked = cfg.useInventory,
                            onCheckedChange = { v -> vm.updateCalcConfig { it.copy(useInventory = v) } },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = FypColors.ParchmentInk,
                                checkedTrackColor = FypColors.Gold,
                                uncheckedThumbColor = FypColors.TextSecondary,
                                uncheckedTrackColor = FypColors.SurfaceRaised,
                            ),
                        )
                    }
                }
            }

            // Calculation output: Materials 4-col rarity grid + 3:1 Alchemy + Resin/Days + Add Goal CTA
            if (calcResult != null) {
                item {
                    FypCard(padding = PaddingValues(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(if (ru) "Оценка смолы" else "Est. Resin", style = MaterialTheme.typography.labelSmall, color = FypColors.TextMuted)
                                Text(
                                    text = "${numFmt.format(calcResult.estimatedResin)} (~${calcResult.estimatedDays} ${if (ru) "дн." else "d"})",
                                    style = MaterialTheme.typography.titleMedium.tnum(),
                                    color = FypColors.Gold,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(if (ru) "Мора (не хватает)" else "Mora (missing)", style = MaterialTheme.typography.labelSmall, color = FypColors.TextMuted)
                                Text(
                                    text = numFmt.format(calcResult.missingMora),
                                    style = MaterialTheme.typography.titleSmall.tnum(),
                                    color = FypColors.TextPrimary,
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            if (calcResult.heroWitCount > 0) {
                                Text(
                                    text = "${if (ru) "Опыт героя" else "Hero's Wit"}: ${calcResult.missingHeroWit} / ${calcResult.heroWitCount}",
                                    style = MaterialTheme.typography.bodySmall.tnum(),
                                    color = FypColors.TextSecondary,
                                )
                            }
                            if (calcResult.mysticOreCount > 0) {
                                Text(
                                    text = "${if (ru) "Руда усиления" else "Mystic Ore"}: ${calcResult.missingMysticOre} / ${calcResult.mysticOreCount}",
                                    style = MaterialTheme.typography.bodySmall.tnum(),
                                    color = FypColors.TextSecondary,
                                )
                            }
                            if (calcResult.masterlessStellaFortuna > 0) {
                                Text(
                                    text = "${if (ru) "Блуждающая Удача" else "Masterless Stella Fortuna"}: ×${calcResult.masterlessStellaFortuna}",
                                    style = MaterialTheme.typography.bodySmall.tnum(),
                                    color = FypColors.SemWarn,
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        FypParchmentButton(
                            text = if (ru) "Добавить цель в планировщик" else "Add Goal to Planner",
                            icon = Icons.Rounded.Add,
                            onClick = { vm.addCalculationToPlanner() },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                // 3:1 Alchemy card
                if (calcResult.alchemySteps.isNotEmpty()) {
                    item {
                        FypCard(
                            borderColor = FypColors.ElAnemo.copy(alpha = 0.5f),
                            padding = PaddingValues(12.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, tint = FypColors.ElAnemo, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (ru) "Алхимия 3:1 (можно скрафтить)" else "3:1 Alchemy Craft Plan",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = FypColors.ElAnemo,
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            calcResult.alchemySteps.forEach { step ->
                                Text(
                                    text = "${step.consumedLower}× ${step.fromName} → ${step.craftCount}× ${step.toName}",
                                    style = MaterialTheme.typography.bodySmall.tnum(),
                                    color = FypColors.TextSecondary,
                                )
                            }
                        }
                    }
                }

                // 4-column Rarity Material Grid
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        calcResult.materials.chunked(4).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                rowItems.forEach { need ->
                                    val satisfied = need.missingAfterAlchemy == 0
                                    val label = if (cfg.useInventory) {
                                        if (satisfied) "${need.requiredTotal}/${need.requiredTotal}"
                                        else "-${need.missingAfterAlchemy}"
                                    } else {
                                        "×${need.requiredTotal}"
                                    }
                                    MaterialRarityTile(
                                        imageUrl = need.iconUrl,
                                        name = need.name,
                                        rarity = need.rarity,
                                        countLabel = label,
                                        isSatisfied = satisfied && cfg.useInventory,
                                        onClick = { inspectedMaterial = need },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                repeat(4 - rowItems.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    // Material Tap Modal (shows full name, domain/days, 3:1 crafted count, and manual stock edit)
    inspectedMaterial?.let { need ->
        var stockText by remember(need.materialId) { mutableStateOf((inv[need.materialId] ?: 0).toString()) }
        FypGameModal(
            title = need.name,
            subtitle = need.dungeonName?.let { dn ->
                val d = TodayDungeonResolver.formatDaysShort(need.days, lang)
                if (d.isNotBlank()) "$dn · $d" else dn
            },
            onDismiss = { inspectedMaterial = null },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RarityPortrait(need.iconUrl, need.rarity, need.name, size = 52.dp)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = if (ru) "Нужно всего: ${need.requiredTotal}" else "Required total: ${need.requiredTotal}",
                        style = MaterialTheme.typography.bodyMedium.tnum(),
                    )
                    Text(
                        text = if (ru) "В наличии: ${need.ownedDirect}" + (if (need.craftedFromLower > 0) " (+${need.craftedFromLower} алхимией)" else "")
                        else "Owned: ${need.ownedDirect}" + (if (need.craftedFromLower > 0) " (+${need.craftedFromLower} crafted)" else ""),
                        style = MaterialTheme.typography.bodySmall.tnum(),
                        color = FypColors.TextSecondary,
                    )
                    Text(
                        text = if (ru) "Осталось дофармить: ${need.missingAfterAlchemy}" else "Missing: ${need.missingAfterAlchemy}",
                        style = MaterialTheme.typography.labelLarge.tnum(),
                        color = if (need.missingAfterAlchemy == 0) FypColors.SemOk else FypColors.Gold,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = stockText,
                onValueChange = { stockText = it.filter { ch -> ch.isDigit() } },
                label = { Text(if (ru) "Остаток в инвентаре" else "Inventory Stock") },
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
            Spacer(Modifier.height(10.dp))
            FypParchmentButton(
                text = if (ru) "Сохранить остаток" else "Update Stock",
                onClick = {
                    vm.updateMaterialStock(need.materialId, stockText.toIntOrNull() ?: 0)
                    inspectedMaterial = null
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    // Searchable Character / Weapon Picker Modal
    if (showEntityPicker) {
        var q by remember { mutableStateOf("") }
        FypGameModal(
            title = if (cfg.mode == CalcMode.CHARACTER) (if (ru) "Выбор персонажа" else "Pick Character")
            else (if (ru) "Выбор оружия" else "Pick Weapon"),
            onDismiss = { showEntityPicker = false },
            scrollable = false,
        ) {
            OutlinedTextField(
                value = q,
                onValueChange = { q = it },
                placeholder = { Text(if (ru) "Поиск..." else "Search...") },
                leadingIcon = { Icon(Icons.Rounded.Search, null, tint = FypColors.TextSecondary) },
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
            Spacer(Modifier.height(8.dp))
            val ql = q.trim().lowercase()
            LazyColumn(
                modifier = Modifier.heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (cfg.mode == CalcMode.CHARACTER) {
                    val list = chars.filter { ql.isEmpty() || it.name.lowercase().contains(ql) || it.goodKey.lowercase().contains(ql) }
                    items(list, key = { it.id }) { c ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(FypColors.Surface)
                                .clickable {
                                    vm.openCharacterInCalculator(c.id)
                                    showEntityPicker = false
                                }
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RarityPortrait(c.iconUrl, c.rarity, c.name, element = c.element, size = 40.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(c.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                } else {
                    val list = weapons.filter { ql.isEmpty() || it.name.lowercase().contains(ql) || it.goodKey.lowercase().contains(ql) }
                    items(list, key = { it.id }) { w ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(FypColors.Surface)
                                .clickable {
                                    vm.openWeaponInCalculator(w.id)
                                    showEntityPicker = false
                                }
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RarityPortrait(w.iconUrl, w.rarity, w.name, size = 40.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(w.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LevelStepperBox(
    label: String,
    value: Int,
    onDec: () -> Unit,
    onInc: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(FypDimens.RadiusControl))
            .background(FypColors.SurfaceRaised)
            .border(1.dp, FypColors.BorderSubtle, RoundedCornerShape(FypDimens.RadiusControl))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = FypColors.TextMuted)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onDec, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Rounded.Remove, null, tint = FypColors.TextPrimary, modifier = Modifier.size(16.dp))
            }
            Text("$value", style = MaterialTheme.typography.titleMedium.tnum(), color = FypColors.TextPrimary)
            IconButton(onClick = onInc, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Rounded.Add, null, tint = FypColors.TextPrimary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun PresetMiniBtn(text: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = FypColors.SurfaceRaised,
        border = BorderStroke(1.dp, FypColors.BorderFrame),
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.tnum(),
            color = FypColors.Gold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun TalentStepperRow(
    label: String,
    current: Int,
    target: Int,
    onCurrentChange: (Int) -> Unit,
    onTargetChange: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(FypColors.SurfaceRaised.copy(alpha = 0.65f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = FypColors.TextPrimary,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        MiniStepper(current, 1, 10, onCurrentChange)
        Text(" → ", style = MaterialTheme.typography.labelMedium, color = FypColors.TextMuted)
        MiniStepper(target, current, 10, onTargetChange)
    }
}

@Composable
private fun MiniStepper(value: Int, min: Int, max: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(FypColors.Surface)
                .clickable { if (value > min) onChange(value - 1) },
            contentAlignment = Alignment.Center,
        ) {
            Text("−", style = MaterialTheme.typography.labelLarge, color = if (value > min) FypColors.TextPrimary else FypColors.TextMuted)
        }
        Text(
            text = "$value",
            style = MaterialTheme.typography.labelLarge.tnum().copy(fontWeight = FontWeight.SemiBold),
            color = FypColors.Gold,
            modifier = Modifier.padding(horizontal = 7.dp),
        )
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(FypColors.Surface)
                .clickable { if (value < max) onChange(value + 1) },
            contentAlignment = Alignment.Center,
        ) {
            Text("+", style = MaterialTheme.typography.labelLarge, color = if (value < max) FypColors.TextPrimary else FypColors.TextMuted)
        }
    }
}
