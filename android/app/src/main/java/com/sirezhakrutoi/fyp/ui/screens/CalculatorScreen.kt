package com.sirezhakrutoi.fyp.ui.screens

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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.style.TextAlign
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
import com.sirezhakrutoi.fyp.ui.components.MaterialSourceModal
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
    val traveler by vm.travelerProfile.collectAsState()
    val cfg by vm.calcConfig.collectAsState()
    val accChars by vm.accountCharacters.collectAsState()
    val accountStock by vm.materialInventory.collectAsState()
    val lang = settings.language
    val ru = lang == "ru"
    val serverDay = remember(settings.server) { TodayDungeonResolver.currentServerDayOfWeek(settings.server) }

    val chars = remember(ds, lang, settings.showBeta, traveler.twin) {
        filterSelectedTravelerTwin(ds.characters(lang, settings.showBeta), traveler)
    }
    val weapons = remember(ds, lang, settings.showBeta) { ds.weapons(lang, settings.showBeta).filter { it.rarity >= 3 } }

    val selectedChar = remember(chars, cfg.selectedCharacterId) {
        cfg.selectedCharacterId?.let { id -> chars.firstOrNull { it.id == id } }
    }
    val selectedWeapon = remember(weapons, cfg.selectedWeaponId) {
        cfg.selectedWeaponId?.let { id -> weapons.firstOrNull { it.id == id } }
    }
    val selectedCharName = selectedChar?.let { resolveArchiveCharName(it, traveler, ru) }
    val hasActiveSelection = if (cfg.mode == CalcMode.CHARACTER) selectedChar != null else selectedWeapon != null

    val calcResult = remember(cfg, selectedChar, selectedWeapon, ds.materials, lang, selectedCharName) {
        if (cfg.mode == CalcMode.CHARACTER && selectedChar != null) {
            ResourceCalculatorEngine.calculateCharacter(
                character = selectedChar,
                currentLevel = cfg.currentLevel,
                targetLevel = cfg.targetLevel,
                highCapTarget = cfg.highCapTarget,
                currentTalents = cfg.currentTalents,
                targetTalents = cfg.targetTalents,
                inventory = emptyMap(),
                materialsCatalog = ds.materials,
                useInventory = false,
                lang = lang,
                currentAscended = cfg.currentAscended,
                targetAscended = cfg.targetAscended,
                displayNameOverride = selectedCharName,
            )
        } else if (cfg.mode == CalcMode.WEAPON && selectedWeapon != null) {
            ResourceCalculatorEngine.calculateWeapon(
                weapon = selectedWeapon,
                currentLevel = cfg.currentLevel,
                targetLevel = cfg.targetLevel,
                inventory = emptyMap(),
                materialsCatalog = ds.materials,
                useInventory = false,
                lang = lang,
                currentAscended = cfg.currentAscended,
                targetAscended = cfg.targetAscended,
            )
        } else null
    }

    var showEntityPicker by remember { mutableStateOf(false) }
    var inspectedMaterial by remember { mutableStateOf<CalculatorMaterialNeed?>(null) }
    var levelEditorTarget by remember { mutableStateOf<Boolean?>(null) } // false = current, true = target
    val parsedOwnedMora: Long = remember(cfg.moraOwnedInput) {
        ResourceCalculatorEngine.parseShorthandLong(cfg.moraOwnedInput) ?: 0L
    }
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
                Text(if (ru) "Расчёт" else "Calculator", style = MaterialTheme.typography.titleLarge, color = FypColors.TextPrimary)
                Text(
                    text = if (ru) "Точные уровни, возвышения, книжки опыта и смола" else "Exact levels, ascensions, EXP books & resin",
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

        if (!hasActiveSelection) {
            // Clean, uncluttered empty state on fresh app launch until user picks a character or weapon
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    val isCharMode = cfg.mode == CalcMode.CHARACTER
                    FypCard(
                        padding = PaddingValues(horizontal = 18.dp, vertical = 24.dp),
                        borderColor = FypColors.BorderFrame,
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(FypColors.SurfaceRaised)
                                    .border(1.dp, FypColors.GoldMuted.copy(alpha = 0.7f), RoundedCornerShape(14.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (isCharMode) Icons.Rounded.Person else Icons.Rounded.AutoFixHigh,
                                    contentDescription = null,
                                    tint = FypColors.Gold,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                            Text(
                                text = if (isCharMode) {
                                    if (ru) "Выберите персонажа" else "Select a Character"
                                } else {
                                    if (ru) "Выберите оружие" else "Select a Weapon"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = FypColors.TextPrimary,
                            )
                            Text(
                                text = if (isCharMode) {
                                    if (ru) "Подсчёт уровней 1–90 с возвышениями, талантов, книжек опыта, Моры и смолы. Выбранный расчёт сохраняется, пока открыто приложение."
                                    else "Calculate 1–90 levels & ascensions, talents, EXP books, Mora, and resin. Your selection stays active while the app is open."
                                } else {
                                    if (ru) "Подсчёт материалов возвышения, волшебной руды усиления, Моры и смолы для любого оружия 3★–5★."
                                    else "Calculate ascension materials, Mystic Enhancement Ore, Mora, and resin for any 3★–5★ weapon."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = FypColors.TextSecondary,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(4.dp))
                            FypParchmentButton(
                                text = if (isCharMode) {
                                    if (ru) "Выбрать персонажа" else "Pick Character"
                                } else {
                                    if (ru) "Выбрать оружие" else "Pick Weapon"
                                },
                                icon = Icons.Rounded.Search,
                                onClick = { showEntityPicker = true },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        } else {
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
                                RarityPortrait(selectedChar.iconUrl, selectedChar.rarity, selectedCharName ?: selectedChar.name, element = selectedChar.element, size = 54.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(selectedCharName ?: selectedChar.name, style = MaterialTheme.typography.titleMedium, color = FypColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    val hasGood = accChars.any { it.characterId == selectedChar.id }
                                    Text(
                                        text = if (hasGood) (if (ru) "Уровни из GOOD · Нажмите для смены" else "Levels from GOOD · Tap to change")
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
                                    Text(selectedWeapon.name, style = MaterialTheme.typography.titleMedium, color = FypColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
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

                // Exact Levels 1..90 + Explicit Unascended / Ascended (+) Split Card
                item {
                    FypCard(padding = PaddingValues(12.dp)) {
                        Text(
                            text = if (ru) "Уровни и возвышения (нажмите на число для точного ввода)" else "Levels & Ascensions (tap number for exact level)",
                            style = MaterialTheme.typography.titleSmall,
                            color = FypColors.Gold,
                        )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ExactLevelControlBox(
                            label = if (ru) "Текущий" else "Current",
                            level = cfg.currentLevel,
                            ascended = cfg.currentAscended,
                            ru = ru,
                            onStep = { delta ->
                                vm.updateCalcConfig { cur ->
                                    val nl = (cur.currentLevel + delta).coerceIn(1, 90)
                                    val nCurAsc = if (nl in ResourceCalculatorEngine.ASCENSION_BOUNDARIES && nl == cur.currentLevel) cur.currentAscended else false
                                    val nTgt = maxOf(cur.targetLevel, nl)
                                    val nTgtAsc = if (nTgt == nl) (cur.targetAscended || nCurAsc) else cur.targetAscended
                                    cur.copy(currentLevel = nl, currentAscended = nCurAsc, targetLevel = nTgt, targetAscended = nTgtAsc)
                                }
                            },
                            onToggleAscended = {
                                vm.updateCalcConfig { cur ->
                                    val nextAsc = !cur.currentAscended
                                    val nTgtAsc = if (cur.targetLevel == cur.currentLevel && nextAsc) true else cur.targetAscended
                                    cur.copy(currentAscended = nextAsc, targetAscended = nTgtAsc)
                                }
                            },
                            onTapNumber = { levelEditorTarget = false },
                            modifier = Modifier.weight(1f),
                        )
                        ExactLevelControlBox(
                            label = if (ru) "Целевой" else "Target",
                            level = cfg.targetLevel,
                            ascended = cfg.targetAscended,
                            ru = ru,
                            onStep = { delta ->
                                vm.updateCalcConfig { cur ->
                                    val nl = (cur.targetLevel + delta).coerceIn(cur.currentLevel, 90)
                                    val nTgtAsc = if (nl == cur.currentLevel && cur.currentAscended) true
                                    else if (nl in ResourceCalculatorEngine.ASCENSION_BOUNDARIES && nl == cur.targetLevel) cur.targetAscended
                                    else false
                                    cur.copy(
                                        targetLevel = nl,
                                        targetAscended = nTgtAsc,
                                        highCapTarget = if (nl < 90) 90 else cur.highCapTarget,
                                    )
                                }
                            },
                            onToggleAscended = {
                                vm.updateCalcConfig { cur ->
                                    val minAsc = cur.targetLevel == cur.currentLevel && cur.currentAscended
                                    val nextAsc = if (minAsc) true else !cur.targetAscended
                                    cur.copy(targetAscended = nextAsc)
                                }
                            },
                            onTapNumber = { levelEditorTarget = true },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    // Quick exact ascension threshold presets for target (e.g. 70, 70+, 80, 80+, 85, 90)
                    Spacer(Modifier.height(8.dp))
                    val targetQuickPresets = listOf(
                        Triple("70", 70, false),
                        Triple("70+", 70, true),
                        Triple("80", 80, false),
                        Triple("80+", 80, true),
                        Triple("85", 85, false),
                        Triple("90", 90, false),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (ru) "Цель:" else "Target:",
                            style = MaterialTheme.typography.labelSmall,
                            color = FypColors.TextMuted,
                        )
                        targetQuickPresets.forEach { (lbl, lvl, asc) ->
                            val active = cfg.targetLevel == lvl && (lvl !in ResourceCalculatorEngine.ASCENSION_BOUNDARIES || cfg.targetAscended == asc)
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (active) FypColors.Parchment else FypColors.SurfaceRaised,
                                border = BorderStroke(1.dp, if (active) FypColors.Gold else FypColors.BorderSubtle),
                                modifier = Modifier.clickable {
                                    vm.updateCalcConfig { cur ->
                                        val clampedLvl = maxOf(lvl, cur.currentLevel)
                                        val effAsc = if (clampedLvl == cur.currentLevel && cur.currentAscended) true
                                        else asc && (clampedLvl in ResourceCalculatorEngine.ASCENSION_BOUNDARIES)
                                        cur.copy(
                                            targetLevel = clampedLvl,
                                            targetAscended = effAsc,
                                            highCapTarget = if (clampedLvl < 90) 90 else cur.highCapTarget,
                                        )
                                    }
                                },
                            ) {
                                Text(
                                    text = lbl,
                                    style = MaterialTheme.typography.labelSmall.tnum().copy(fontWeight = FontWeight.SemiBold),
                                    color = if (active) FypColors.ParchmentInk else FypColors.TextSecondary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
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
                                        targetAscended = if (cap > 90) false else it.targetAscended,
                                    )
                                }
                            },
                        )
                    }
                }
            }

            // Talents Card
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

            // Calculation output: Resin, Mora (with shorthand k/m stock input & Ley Line estimate), EXP books, Materials grid + Add Goal CTA
            if (calcResult != null) {
                item {
                    val missingMoraLive = (calcResult.totalMora.toLong() - parsedOwnedMora).coerceAtLeast(0L)
                    val fullMoraResin = if (calcResult.totalMora > 0) kotlin.math.ceil(calcResult.totalMora / 60_000.0).toInt() * 20 else 0
                    val missingMoraResin = if (missingMoraLive > 0L) kotlin.math.ceil(missingMoraLive / 60_000.0).toInt() * 20 else 0
                    val adjustedResin = (calcResult.estimatedResin - fullMoraResin + missingMoraResin).coerceAtLeast(0)
                    val adjustedDays = if (adjustedResin > 0) kotlin.math.ceil(adjustedResin / 180.0).toInt().coerceAtLeast(1) else 0
                    val moraMat = ds.materials[ResourceCalculatorEngine.MORA_ID]

                    FypCard(padding = PaddingValues(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(if (ru) "Оценка смолы" else "Est. Resin", style = MaterialTheme.typography.labelSmall, color = FypColors.TextMuted)
                                Text(
                                    text = "${numFmt.format(adjustedResin)} (~$adjustedDays ${if (ru) "дн." else "d"})",
                                    style = MaterialTheme.typography.titleMedium.tnum(),
                                    color = FypColors.Gold,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(if (ru) "Мора" else "Mora", style = MaterialTheme.typography.labelSmall, color = FypColors.TextMuted)
                                Text(
                                    text = if (parsedOwnedMora > 0L) {
                                        "${numFmt.format(missingMoraLive)} / ${numFmt.format(calcResult.totalMora)}"
                                    } else {
                                        numFmt.format(calcResult.totalMora)
                                    },
                                    style = MaterialTheme.typography.titleSmall.tnum(),
                                    color = if (missingMoraLive == 0L && calcResult.totalMora > 0) FypColors.SemOk else FypColors.TextPrimary,
                                )
                                if (missingMoraResin > 0) {
                                    Text(
                                        text = if (ru) "Артерии: ~$missingMoraResin смолы (${missingMoraResin / 20}×)"
                                        else "Ley Lines: ~$missingMoraResin resin (${missingMoraResin / 20}×)",
                                        style = MaterialTheme.typography.labelSmall.tnum(),
                                        color = FypColors.TextMuted,
                                    )
                                }
                            }
                        }

                        if (calcResult.totalMora > 0) {
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (moraMat != null && moraMat.iconUrl.isNotBlank()) {
                                    RarityPortrait(moraMat.iconUrl, moraMat.rarity, moraMat.localizedName(lang), size = 32.dp)
                                }
                                OutlinedTextField(
                                    value = cfg.moraOwnedInput,
                                    onValueChange = { raw -> vm.updateCalcConfig { it.copy(moraOwnedInput = raw.take(16)) } },
                                    label = { Text(if (ru) "Есть Моры (напр. 4.5m, 750k)" else "Owned Mora (e.g. 4.5m, 750k)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = FypColors.SurfaceRaised,
                                        unfocusedContainerColor = FypColors.SurfaceRaised,
                                        focusedBorderColor = FypColors.Gold,
                                        unfocusedBorderColor = FypColors.BorderFrame,
                                        focusedTextColor = FypColors.TextPrimary,
                                        unfocusedTextColor = FypColors.TextPrimary,
                                    ),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (cfg.moraOwnedInput.isNotBlank() && parsedOwnedMora > 0L) {
                                Text(
                                    text = "= ${numFmt.format(parsedOwnedMora)} ${if (ru) "Моры учтено" else "Mora applied"}",
                                    style = MaterialTheme.typography.labelSmall.tnum(),
                                    color = FypColors.Gold,
                                    modifier = Modifier.padding(top = 3.dp),
                                )
                            }
                        }

                        if (calcResult.heroWitCount > 0 || calcResult.adventurerExpCount > 0 || calcResult.mysticOreCount > 0 || calcResult.masterlessStellaFortuna > 0) {
                            Spacer(Modifier.height(8.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                if (calcResult.heroWitCount > 0 || calcResult.adventurerExpCount > 0) {
                                    val expParts = buildList {
                                        if (calcResult.heroWitCount > 0) {
                                            add("${if (ru) "Опыт героя" else "Hero's Wit"} ×${calcResult.heroWitCount}")
                                        }
                                        if (calcResult.adventurerExpCount > 0) {
                                            add("${if (ru) "Опыт искателя" else "Adventurer's Exp"} ×${calcResult.adventurerExpCount}")
                                        }
                                    }
                                    Text(
                                        text = expParts.joinToString("  +  "),
                                        style = MaterialTheme.typography.bodySmall.tnum().copy(fontWeight = FontWeight.Medium),
                                        color = FypColors.TextPrimary,
                                    )
                                }
                                if (calcResult.mysticOreCount > 0) {
                                    Text(
                                        text = "${if (ru) "Волшебная руда усиления" else "Mystic Enhancement Ore"}: ×${calcResult.mysticOreCount}",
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
                        }

                        Spacer(Modifier.height(12.dp))
                        FypParchmentButton(
                            text = if (ru) "Добавить цель в планировщик" else "Add Goal to Planner",
                            icon = Icons.Rounded.Add,
                            onClick = { vm.addCalculationToPlanner(initialOwnedMora = parsedOwnedMora.takeIf { it > 0L }) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                // 4-column Rarity Material Grid (includes Mora tile so it's visible at a glance!)
                val gridNeeds = buildList {
                    addAll(calcResult.materials)
                    if (calcResult.totalMora > 0) {
                        val m = ds.materials[ResourceCalculatorEngine.MORA_ID]
                        add(
                            CalculatorMaterialNeed(
                                materialId = ResourceCalculatorEngine.MORA_ID,
                                name = m?.localizedName(lang) ?: if (ru) "Мора" else "Mora",
                                rarity = m?.rarity ?: 3,
                                category = "currency",
                                iconUrl = m?.iconUrl ?: "https://gi.yatta.moe/assets/UI/UI_ItemIcon_202.png",
                                requiredTotal = calcResult.totalMora,
                                ownedDirect = parsedOwnedMora.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                                craftedFromLower = 0,
                                missingAfterAlchemy = (calcResult.totalMora.toLong() - parsedOwnedMora).coerceAtLeast(0L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                                days = emptyList(),
                                dungeonName = if (ru) "Артерии земли (цветы богатства)" else "Blossom of Wealth (Ley Line)",
                            ),
                        )
                    }
                }
                if (gridNeeds.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            gridNeeds.chunked(4).forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    rowItems.forEach { need ->
                                        val countLbl = if (need.materialId == ResourceCalculatorEngine.MORA_ID) {
                                            ResourceCalculatorEngine.formatCompactCount(need.requiredTotal, lang)
                                        } else {
                                            "×${need.requiredTotal}"
                                        }
                                        MaterialRarityTile(
                                            imageUrl = need.iconUrl,
                                            name = need.name,
                                            rarity = need.rarity,
                                            countLabel = countLbl,
                                            isSatisfied = false,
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
            }

                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }

    // Exact Level Manual Input Modal
    levelEditorTarget?.let { editingTarget ->
        val initialVal = if (editingTarget) cfg.targetLevel else cfg.currentLevel
        var levelInput by remember(editingTarget) { mutableStateOf(initialVal.toString()) }
        FypGameModal(
            title = if (editingTarget) {
                if (ru) "Целевой уровень (1–90)" else "Target Level (1–90)"
            } else {
                if (ru) "Текущий уровень (1–90)" else "Current Level (1–90)"
            },
            onDismiss = { levelEditorTarget = null },
        ) {
            OutlinedTextField(
                value = levelInput,
                onValueChange = { levelInput = it.filter { ch -> ch.isDigit() }.take(2) },
                label = { Text(if (ru) "Точный уровень (например, 85)" else "Exact level (e.g. 85)") },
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
                text = if (ru) "Применить" else "Apply",
                onClick = {
                    val parsed = (levelInput.toIntOrNull() ?: initialVal).coerceIn(1, 90)
                    vm.updateCalcConfig { cur ->
                        if (editingTarget) {
                            val nl = maxOf(parsed, cur.currentLevel)
                            val nTgtAsc = if (nl == cur.currentLevel && cur.currentAscended) true else false
                            cur.copy(targetLevel = nl, targetAscended = nTgtAsc, highCapTarget = if (nl < 90) 90 else cur.highCapTarget)
                        } else {
                            val nl = parsed
                            val nTgt = maxOf(cur.targetLevel, nl)
                            cur.copy(currentLevel = nl, currentAscended = false, targetLevel = nTgt)
                        }
                    }
                    levelEditorTarget = null
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    // Material Info Modal (uses shared MaterialSourceModal -> clickable Boss card jumping straight to Archive!)
    inspectedMaterial?.let { need ->
        val dbMat = ds.materials[need.materialId]
        val reqLabel = if (need.materialId == ResourceCalculatorEngine.MORA_ID) {
            if (ru) "Нужно по расчёту: ${numFmt.format(need.requiredTotal)}"
            else "Calculated need: ${numFmt.format(need.requiredTotal)}"
        } else {
            if (ru) "Нужно по расчёту: ×${need.requiredTotal}" else "Calculated need: ×${need.requiredTotal}"
        }
        if (dbMat != null) {
            MaterialSourceModal(
                material = dbMat,
                dataset = ds,
                accountOwned = accountStock[dbMat.id],
                serverDay = serverDay,
                lang = lang,
                onDismiss = { inspectedMaterial = null },
                onOpenBoss = { bossId -> vm.openBossInArchive(bossId) },
                requiredLabel = reqLabel,
            )
        } else {
            val daysStr = TodayDungeonResolver.formatDaysShort(need.days, lang)
            val cleanDungeon = TodayDungeonResolver.cleanDungeonName(need.dungeonName)
            FypGameModal(
                title = need.name,
                subtitle = when {
                    daysStr.isNotBlank() && cleanDungeon.isNotBlank() -> "$daysStr · $cleanDungeon"
                    daysStr.isNotBlank() -> daysStr
                    else -> null
                },
                onDismiss = { inspectedMaterial = null },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RarityPortrait(need.iconUrl, need.rarity, need.name, size = 52.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = reqLabel,
                        style = MaterialTheme.typography.titleSmall.tnum(),
                        color = FypColors.Gold,
                    )
                }
            }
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
                    val list = chars.filter {
                        val disp = resolveArchiveCharName(it, traveler, ru).lowercase()
                        ql.isEmpty() || disp.contains(ql) || it.name.lowercase().contains(ql) || it.goodKey.lowercase().contains(ql)
                    }
                    items(list, key = { it.id }) { c ->
                        val disp = resolveArchiveCharName(c, traveler, ru)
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
                            RarityPortrait(c.iconUrl, c.rarity, disp, element = c.element, size = 40.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(disp, style = MaterialTheme.typography.bodyMedium, color = FypColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                            Text(w.name, style = MaterialTheme.typography.bodyMedium, color = FypColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExactLevelControlBox(
    label: String,
    level: Int,
    ascended: Boolean,
    ru: Boolean,
    onStep: (Int) -> Unit,
    onToggleAscended: () -> Unit,
    onTapNumber: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val atBoundary = level in ResourceCalculatorEngine.ASCENSION_BOUNDARIES
    val formatted = ResourceCalculatorEngine.formatLevel(level, ascended)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(FypDimens.RadiusControl))
            .background(FypColors.SurfaceRaised)
            .border(1.dp, FypColors.BorderSubtle, RoundedCornerShape(FypDimens.RadiusControl))
            .padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = FypColors.TextMuted)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            IconButton(onClick = { onStep(-1) }, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Rounded.Remove, null, tint = FypColors.TextPrimary, modifier = Modifier.size(16.dp))
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(FypColors.Surface)
                    .border(1.dp, FypColors.BorderFrame, RoundedCornerShape(6.dp))
                    .clickable(onClick = onTapNumber)
                    .padding(horizontal = 10.dp, vertical = 3.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(formatted, style = MaterialTheme.typography.titleMedium.tnum(), color = FypColors.Gold)
            }
            IconButton(onClick = { onStep(1) }, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Rounded.Add, null, tint = FypColors.TextPrimary, modifier = Modifier.size(16.dp))
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PresetMiniBtn("−10") { onStep(-10) }
            PresetMiniBtn("+10") { onStep(10) }
        }
        if (atBoundary) {
            Spacer(Modifier.height(5.dp))
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (ascended) FypColors.Parchment else FypColors.Surface,
                border = BorderStroke(1.dp, if (ascended) FypColors.Gold else FypColors.BorderFrame),
                modifier = Modifier.clickable(onClick = onToggleAscended),
            ) {
                Text(
                    text = if (ascended) {
                        if (ru) "$level+ Возвышен" else "$level+ Ascended"
                    } else {
                        if (ru) "$level Не возвышен" else "$level Unascended"
                    },
                    style = MaterialTheme.typography.labelSmall.tnum(),
                    color = if (ascended) FypColors.ParchmentInk else FypColors.TextSecondary,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                )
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
