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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.unit.sp
import com.sirezhakrutoi.fyp.domain.CapturingRadianceEngine
import com.sirezhakrutoi.fyp.domain.FiveStarOutcome
import com.sirezhakrutoi.fyp.ui.FypViewModel
import com.sirezhakrutoi.fyp.ui.components.FypCard
import com.sirezhakrutoi.fyp.ui.components.FypGameModal
import com.sirezhakrutoi.fyp.ui.components.FypOutlinedButton
import com.sirezhakrutoi.fyp.ui.components.FypParchmentButton
import com.sirezhakrutoi.fyp.ui.components.FypSegmentBar
import com.sirezhakrutoi.fyp.ui.theme.FypColors
import com.sirezhakrutoi.fyp.ui.theme.FypDimens
import com.sirezhakrutoi.fyp.ui.theme.tnum

@Composable
fun WishesScreen(vm: FypViewModel) {
    val settings by vm.settings.collectAsState()
    val pityStates by vm.bannerPityStates.collectAsState()
    val wishes by vm.wishes.collectAsState()
    val lang = settings.language
    val ru = lang == "ru"

    val banners = remember(settings.hideNoviceBanner, ru) {
        buildList {
            add(CapturingRadianceEngine.BANNER_EVENT to (if (ru) "Ивентовый" else "Event"))
            add(CapturingRadianceEngine.BANNER_WEAPON to (if (ru) "Оружейный" else "Weapon"))
            add(CapturingRadianceEngine.BANNER_STANDARD to (if (ru) "Стандарт" else "Standard"))
            add(CapturingRadianceEngine.BANNER_CHRONICLED to (if (ru) "Хроник" else "Chronicled"))
            if (!settings.hideNoviceBanner) {
                add(CapturingRadianceEngine.BANNER_NOVICE to (if (ru) "Новичка" else "Novice"))
            }
        }
    }

    var activeBanner by remember { mutableStateOf(CapturingRadianceEngine.BANNER_EVENT) }
    if (banners.none { it.first == activeBanner }) {
        activeBanner = CapturingRadianceEngine.BANNER_EVENT
    }

    var historyFilter by remember { mutableIntStateOf(0) } // 0=5★ only, 1=5★ & 4★, 2=All
    var showFiveStarModal by remember { mutableStateOf(false) }
    var showEditPityModal by remember { mutableStateOf(false) }
    var showRadianceEditModal by remember { mutableStateOf(false) }

    val state = pityStates[activeBanner] ?: CapturingRadianceEngine.defaultState(activeBanner)
    val hardCap = CapturingRadianceEngine.hardPityFor(activeBanner)
    val softCap = CapturingRadianceEngine.softPityFor(activeBanner)
    val choices = remember(state) { CapturingRadianceEngine.availableOutcomes(state) }
    val hasImportedHistoryForBanner = remember(wishes, activeBanner) {
        wishes.any { it.bannerType == activeBanner && !it.manual }
    }

    val bannerHistory = remember(wishes, activeBanner, historyFilter) {
        wishes.filter { w ->
            w.bannerType == activeBanner && when (historyFilter) {
                0 -> w.rarity == 5
                1 -> w.rarity >= 4
                else -> true
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header + Import/Export button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(if (ru) "Крутки" else "Wishes", style = MaterialTheme.typography.titleLarge, color = FypColors.TextPrimary)
                Text(
                    text = if (ru) "Локальный трекер · 5 баннеров" else "Local tracker · 5 banners",
                    style = MaterialTheme.typography.bodySmall,
                    color = FypColors.TextSecondary,
                )
            }
            FypOutlinedButton(
                text = if (ru) "Импорт" else "Import",
                icon = Icons.Rounded.FileUpload,
                onClick = { vm.setWishImportVisible(true) },
            )
        }

        // Banner switcher tabs (scrollable cleanly on 360dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            banners.forEach { (bt, label) ->
                val selected = bt == activeBanner
                Surface(
                    shape = RoundedCornerShape(FypDimens.RadiusControl),
                    color = if (selected) FypColors.Parchment else FypColors.Surface,
                    border = BorderStroke(1.dp, if (selected) FypColors.Gold else FypColors.BorderFrame),
                    modifier = Modifier.clickable { activeBanner = bt },
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = if (selected) FypColors.ParchmentInk else FypColors.TextSecondary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Main Pity + Static Status Indicator + Capturing Radiance Card
            item {
                FypCard(padding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        // Tappable Pity Number -> Manual Edit (pity + starting guarantee status)
                        Column(modifier = Modifier.clickable { showEditPityModal = true }) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(
                                    text = if (ru) "Текущий pity 5★" else "Current 5★ Pity",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = FypColors.TextMuted,
                                )
                                Icon(Icons.Rounded.Edit, contentDescription = null, tint = FypColors.TextMuted, modifier = Modifier.size(13.dp))
                            }
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = "${state.pity5}",
                                    style = MaterialTheme.typography.titleLarge.tnum().copy(fontSize = 34.sp, lineHeight = 38.sp),
                                    color = if (state.pity5 >= softCap) FypColors.SemWarn else FypColors.TextPrimary,
                                )
                                Text(
                                    text = " / $hardCap",
                                    style = MaterialTheme.typography.titleSmall.tnum(),
                                    color = FypColors.TextMuted,
                                    modifier = Modifier.padding(bottom = 5.dp),
                                )
                            }
                            Text(
                                text = if (hasImportedHistoryForBanner) {
                                    "4★ pity: ${state.pity4} / 10  ·  ${if (ru) "всего" else "total"}: ${state.totalPulls}"
                                } else {
                                    if (ru) "Всего круток: ${state.totalPulls}" else "Total pulls: ${state.totalPulls}"
                                },
                                style = MaterialTheme.typography.labelSmall.tnum(),
                                color = FypColors.TextSecondary,
                            )
                        }

                        // Right STATIC Status Indicator (manual editing lives inside Edit Pity pencil dialog!)
                        Column(horizontalAlignment = Alignment.End) {
                            when (activeBanner) {
                                CapturingRadianceEngine.BANNER_EVENT -> {
                                    val isRadLocked = choices.isRadianceLocked
                                    val statusLabel = when {
                                        state.guaranteed -> if (ru) "Гарант 100%" else "Guaranteed 100%"
                                        isRadLocked -> if (ru) "Сияние 100%" else "Radiance 100%"
                                        else -> "50 / 50"
                                    }
                                    val statusColor = when {
                                        state.guaranteed -> FypColors.SemOk
                                        isRadLocked -> FypColors.ElElectro
                                        else -> FypColors.Gold
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(FypDimens.RadiusControl),
                                        color = statusColor.copy(alpha = 0.16f),
                                        border = BorderStroke(1.dp, statusColor),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        ) {
                                            if (isRadLocked) {
                                                Icon(Icons.Rounded.Lock, null, tint = statusColor, modifier = Modifier.size(14.dp))
                                                Spacer(Modifier.width(4.dp))
                                            }
                                            Text(
                                                text = statusLabel,
                                                style = MaterialTheme.typography.labelLarge.tnum().copy(fontWeight = FontWeight.SemiBold),
                                                color = statusColor,
                                            )
                                        }
                                    }
                                }

                                CapturingRadianceEngine.BANNER_WEAPON,
                                CapturingRadianceEngine.BANNER_CHRONICLED -> {
                                    val guaranteed = state.fatePoints >= 1
                                    val color = if (guaranteed) FypColors.SemOk else FypColors.Gold
                                    Surface(
                                        shape = RoundedCornerShape(FypDimens.RadiusControl),
                                        color = color.copy(alpha = 0.16f),
                                        border = BorderStroke(1.dp, color),
                                    ) {
                                        Text(
                                            text = if (ru) "Очко судьбы ${state.fatePoints}/1" else "Fate Point ${state.fatePoints}/1",
                                            style = MaterialTheme.typography.labelLarge.tnum().copy(fontWeight = FontWeight.SemiBold),
                                            color = color,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        )
                                    }
                                }

                                CapturingRadianceEngine.BANNER_NOVICE -> {
                                    FypOutlinedButton(
                                        text = if (ru) "Скрыть" else "Hide",
                                        icon = Icons.Rounded.VisibilityOff,
                                        onClick = { vm.setHideNoviceBanner(true) },
                                    )
                                }

                                else -> {
                                    Text(
                                        text = if (ru) "Без 50/50" else "No 50/50",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = FypColors.TextMuted,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    // Pity progress bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(FypColors.SurfaceRaised),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth((state.pity5.toFloat() / hardCap.toFloat()).coerceIn(0f, 1f))
                                .height(5.dp)
                                .background(if (state.pity5 >= softCap) FypColors.SemWarn else FypColors.Gold),
                        )
                    }

                    // Capturing Radiance Indicator (Event Character banner ONLY!)
                    if (activeBanner == CapturingRadianceEngine.BANNER_EVENT) {
                        Spacer(Modifier.height(10.dp))
                        val rc = state.radianceCounter.coerceIn(0, 3)
                        val rcColor = if (rc >= 3) FypColors.ElElectro else FypColors.Gold
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(FypColors.SurfaceRaised.copy(alpha = 0.7f))
                                .border(1.dp, if (rc >= 3) FypColors.ElElectro.copy(alpha = 0.65f) else FypColors.BorderSubtle, RoundedCornerShape(8.dp))
                                .clickable { showRadianceEditModal = true }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = rcColor, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Column {
                                    Text(
                                        text = if (ru) "Пленительное сияние: $rc / 3" else "Capturing Radiance: $rc / 3",
                                        style = MaterialTheme.typography.labelLarge.tnum(),
                                        color = rcColor,
                                    )
                                    Text(
                                        text = when {
                                            rc >= 3 && !state.guaranteed -> if (ru) "Следующий 50/50 — гарантированное Сияние" else "Next 50/50 is 100% Capturing Radiance"
                                            rc >= 3 && state.guaranteed -> if (ru) "После 100% гаранта активируется гарантированное Сияние" else "After 100% guarantee, Radiance will trigger"
                                            rc == 2 -> if (ru) "Повышенный шанс Сияния на 50/50 · нажмите для правки" else "Elevated Radiance chance on 50/50 · tap to edit"
                                            else -> if (ru) "Скрытый счётчик с 5.0 (база 1) · нажмите для правки" else "Hidden 5.0+ counter (base 1) · tap to edit"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = FypColors.TextSecondary,
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                repeat(3) { idx ->
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(if (idx < rc) rcColor else FypColors.Canvas),
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // Explicit clear manual buttons: +1 | +10 | Выпала 5★
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FypOutlinedButton(
                            text = "+1",
                            onClick = { vm.addManualWishPulls(activeBanner, 1) },
                            modifier = Modifier.weight(0.8f),
                        )
                        FypOutlinedButton(
                            text = "+10",
                            onClick = { vm.addManualWishPulls(activeBanner, 10) },
                            modifier = Modifier.weight(0.9f),
                        )
                        FypParchmentButton(
                            text = if (ru) "Выпала 5★" else "Got 5★",
                            onClick = { showFiveStarModal = true },
                            modifier = Modifier.weight(1.3f),
                        )
                    }
                }
            }

            // Compact History Filter
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (ru) "История (${bannerHistory.size})" else "History (${bannerHistory.size})",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            0 to "5★",
                            1 to "5★ & 4★",
                            2 to (if (ru) "Все" else "All"),
                        ).forEach { (idx, label) ->
                            val sel = historyFilter == idx
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (sel) FypColors.SurfaceRaised else FypColors.Surface,
                                border = BorderStroke(1.dp, if (sel) FypColors.Gold else FypColors.BorderSubtle),
                                modifier = Modifier.clickable { historyFilter = idx },
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (sel) FypColors.Gold else FypColors.TextSecondary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
            }

            if (bannerHistory.isEmpty()) {
                item {
                    FypCard {
                        Text(
                            text = if (ru) "Записей пока нет" else "No records yet",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (ru) "Нажмите «Импорт» (ссылка getGachaLog / Paimon.moe / UIGF) или ведите счётчик вручную кнопками выше."
                            else "Tap Import (getGachaLog / Paimon.moe / UIGF) or track manually using the buttons above.",
                            style = MaterialTheme.typography.bodySmall,
                            color = FypColors.TextSecondary,
                        )
                    }
                }
            }

            items(bannerHistory.take(200), key = { it.id }) { rec ->
                val pityColor = when {
                    rec.rarity == 5 && rec.pity <= 50 -> FypColors.SemOk
                    rec.rarity == 5 && rec.pity >= softCap -> FypColors.SemDanger
                    rec.rarity == 5 -> FypColors.Gold
                    rec.rarity == 4 -> FypColors.ElElectro
                    else -> FypColors.TextMuted
                }
                val outcomeLabel = when (rec.outcome) {
                    FiveStarOutcome.WIN_50_50.code -> if (ru) "50/50 победа" else "50/50 Won"
                    FiveStarOutcome.LOSE_50_50.code -> if (ru) "50/50 проигрыш" else "50/50 Lost"
                    FiveStarOutcome.GUARANTEED_100.code -> if (ru) "Гарант 100%" else "Guaranteed"
                    FiveStarOutcome.CAPTURING_RADIANCE.code -> if (ru) "Пленительное сияние" else "Capturing Radiance"
                    FiveStarOutcome.FATE_POINT_WIN.code -> if (ru) "По курсу" else "Target"
                    FiveStarOutcome.FATE_POINT_LOSE.code -> if (ru) "Очко судьбы +1" else "Fate Point +1"
                    else -> ""
                }
                FypCard(padding = PaddingValues(horizontal = 12.dp, vertical = 9.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = rec.itemName,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (rec.rarity == 5) FypColors.Gold else if (rec.rarity == 4) FypColors.ElElectro else FypColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = listOf(rec.time.take(16), outcomeLabel).filter { it.isNotBlank() }.joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall.tnum(),
                                color = FypColors.TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = "${rec.pity}",
                            style = MaterialTheme.typography.titleMedium.tnum(),
                            color = pityColor,
                        )
                    }
                }
            }
        }
    }

    // "Выпала 5★" Outcome Dialog with Impossible-Outcome Guards!
    if (showFiveStarModal) {
        var itemName by remember { mutableStateOf("") }
        val nextPity = (state.pity5 + 1).coerceIn(1, hardCap)
        FypGameModal(
            title = if (ru) "Выпала 5★ (на $nextPity крутке)" else "Got 5★ (at $nextPity pity)",
            subtitle = when {
                choices.isGuaranteedLocked && activeBanner == CapturingRadianceEngine.BANNER_EVENT ->
                    if (ru) "Активен 100% гарант — проиграть 50/50 невозможно" else "100% guarantee active — cannot lose 50/50"
                choices.isRadianceLocked ->
                    if (ru) "Счётчик Сияния 3/3 — 100% Пленительное сияние" else "Radiance 3/3 — guaranteed Capturing Radiance"
                choices.isGuaranteedLocked ->
                    if (ru) "Очко судьбы 1/1 — цель гарантирована" else "Fate Point 1/1 — guaranteed target"
                else -> if (ru) "Выберите исход, pity сбросится в 0" else "Pick outcome; pity resets to 0"
            },
            onDismiss = { showFiveStarModal = false },
        ) {
            OutlinedTextField(
                value = itemName,
                onValueChange = { itemName = it },
                label = { Text(if (ru) "Имя персонажа / оружия (опционально)" else "Character / Weapon name (optional)") },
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
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                choices.allowed.forEach { outcome ->
                    val label = when (outcome) {
                        FiveStarOutcome.GUARANTEED_100 -> if (ru) "Гарант 100% (ивентовый 5★)" else "100% Guaranteed (Featured 5★)"
                        FiveStarOutcome.WIN_50_50 -> if (ru) "Выиграл 50/50 (Сияние −1)" else "Won 50/50 (Radiance −1)"
                        FiveStarOutcome.CAPTURING_RADIANCE -> if (ru) "Пленительное сияние (сброс в 1)" else "Capturing Radiance (resets to 1)"
                        FiveStarOutcome.LOSE_50_50 -> if (ru) "Проиграл 50/50 (Сияние +1, далее гарант)" else "Lost 50/50 (Radiance +1, next guaranteed)"
                        FiveStarOutcome.FATE_POINT_WIN -> if (ru) "Выпала цель по курсу (Очко 0/1)" else "Got Selected Target (Fate Point 0/1)"
                        FiveStarOutcome.FATE_POINT_LOSE -> if (ru) "Не по курсу (Очко судьбы 1/1)" else "Missed Target (Fate Point 1/1)"
                        FiveStarOutcome.STANDARD_OR_NOVICE -> if (ru) "Записать 5★ и сбросить pity" else "Log 5★ & reset pity"
                    }
                    val isPrimary = outcome in setOf(
                        FiveStarOutcome.GUARANTEED_100,
                        FiveStarOutcome.WIN_50_50,
                        FiveStarOutcome.FATE_POINT_WIN,
                        FiveStarOutcome.STANDARD_OR_NOVICE,
                    ) || (outcome == FiveStarOutcome.CAPTURING_RADIANCE && choices.isRadianceLocked)

                    if (isPrimary) {
                        FypParchmentButton(
                            text = label,
                            onClick = {
                                vm.recordManualFiveStar(activeBanner, outcome, itemName)
                                showFiveStarModal = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        FypOutlinedButton(
                            text = label,
                            accentColor = when (outcome) {
                                FiveStarOutcome.LOSE_50_50, FiveStarOutcome.FATE_POINT_LOSE -> FypColors.SemDanger
                                FiveStarOutcome.CAPTURING_RADIANCE -> FypColors.ElElectro
                                else -> FypColors.TextPrimary
                            },
                            borderColor = when (outcome) {
                                FiveStarOutcome.LOSE_50_50, FiveStarOutcome.FATE_POINT_LOSE -> FypColors.SemDanger.copy(alpha = 0.65f)
                                FiveStarOutcome.CAPTURING_RADIANCE -> FypColors.ElElectro.copy(alpha = 0.7f)
                                else -> FypColors.BorderFrame
                            },
                            onClick = {
                                vm.recordManualFiveStar(activeBanner, outcome, itemName)
                                showFiveStarModal = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }

    // Manual Edit Pity + Starting Guarantee / Fate Point Status Modal
    if (showEditPityModal) {
        var p5 by remember(activeBanner, state.pity5) { mutableStateOf(state.pity5.toString()) }
        var p4 by remember(activeBanner, state.pity4) { mutableStateOf(state.pity4.toString()) }
        var editGuaranteed by remember(activeBanner, state.guaranteed) { mutableStateOf(state.guaranteed) }
        var editFatePoints by remember(activeBanner, state.fatePoints) { mutableIntStateOf(state.fatePoints.coerceIn(0, 1)) }

        FypGameModal(
            title = if (ru) "Редактировать pity и статус" else "Edit Pity & Status",
            subtitle = if (hasImportedHistoryForBanner) "5★: 0–$hardCap · 4★: 0–10" else "5★: 0–$hardCap",
            onDismiss = { showEditPityModal = false },
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = p5,
                    onValueChange = { p5 = it.filter { ch -> ch.isDigit() } },
                    label = { Text("5★ pity") },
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
                if (hasImportedHistoryForBanner) {
                    OutlinedTextField(
                        value = p4,
                        onValueChange = { p4 = it.filter { ch -> ch.isDigit() } },
                        label = { Text("4★ pity") },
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
                }
            }

            // Starting guarantee / Fate Point status editor (moved here from static card indicator)
            when (activeBanner) {
                CapturingRadianceEngine.BANNER_EVENT -> {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = if (ru) "Стартовый статус гаранта" else "Starting Guarantee Status",
                        style = MaterialTheme.typography.labelMedium,
                        color = FypColors.TextSecondary,
                    )
                    Spacer(Modifier.height(6.dp))
                    if (choices.isRadianceLocked) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(FypColors.ElElectro.copy(alpha = 0.14f))
                                .border(1.dp, FypColors.ElElectro.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                .padding(10.dp),
                        ) {
                            Icon(Icons.Rounded.Lock, null, tint = FypColors.ElElectro, modifier = Modifier.size(16.dp))
                            Text(
                                text = if (ru) "Счётчик Сияния 3/3 — следующее 5★ гарантированно Пленительное сияние."
                                else "Radiance 3/3 — next 5★ is locked to guaranteed Capturing Radiance.",
                                style = MaterialTheme.typography.bodySmall,
                                color = FypColors.TextPrimary,
                            )
                        }
                    } else {
                        FypSegmentBar(
                            items = if (ru) listOf("50 / 50", "Гарант 100%") else listOf("50 / 50", "Guaranteed 100%"),
                            selectedIndex = if (editGuaranteed) 1 else 0,
                            onSelect = { editGuaranteed = (it == 1) },
                        )
                    }
                }

                CapturingRadianceEngine.BANNER_WEAPON,
                CapturingRadianceEngine.BANNER_CHRONICLED -> {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = if (ru) "Очко судьбы" else "Fate Point",
                        style = MaterialTheme.typography.labelMedium,
                        color = FypColors.TextSecondary,
                    )
                    Spacer(Modifier.height(6.dp))
                    FypSegmentBar(
                        items = listOf("0 / 1", "1 / 1"),
                        selectedIndex = editFatePoints.coerceIn(0, 1),
                        onSelect = { editFatePoints = it },
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            FypParchmentButton(
                text = if (ru) "Сохранить" else "Save",
                onClick = {
                    vm.updateManualBannerEdit(
                        bannerType = activeBanner,
                        newPity5 = p5.toIntOrNull() ?: state.pity5,
                        newPity4 = if (hasImportedHistoryForBanner) (p4.toIntOrNull() ?: state.pity4) else state.pity4,
                        newGuaranteed = if (activeBanner == CapturingRadianceEngine.BANNER_EVENT && !choices.isRadianceLocked) editGuaranteed else null,
                        newFatePoints = if (activeBanner == CapturingRadianceEngine.BANNER_WEAPON || activeBanner == CapturingRadianceEngine.BANNER_CHRONICLED) editFatePoints else null,
                    )
                    showEditPityModal = false
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    // Manual Adjustment of Capturing Radiance Counter (0..3)
    if (showRadianceEditModal) {
        var selectedVal by remember { mutableIntStateOf(state.radianceCounter.coerceIn(0, 3)) }
        FypGameModal(
            title = if (ru) "Пленительное сияние (0–3)" else "Capturing Radiance (0–3)",
            subtitle = if (ru) "Только для ивентового баннера персонажей" else "Event Character Banner only",
            onDismiss = { showRadianceEditModal = false },
        ) {
            Text(
                text = if (ru) "Базовое значение с патча 5.0 равно 1. Проигрыш 50/50 даёт +1 (до 3), обычный выигрыш 50/50 даёт −1 (до 0), срабатывание Сияния сбрасывает счётчик в 1. На 3 следующее 50/50 — 100% Сияние."
                else "Base since 5.0 is 1. Losing 50/50 adds +1 (max 3), winning 50/50 subtracts −1 (min 0), triggering Radiance resets to 1. At 3, next 50/50 is 100% guaranteed Radiance.",
                style = MaterialTheme.typography.bodySmall,
                color = FypColors.TextSecondary,
            )
            Spacer(Modifier.height(12.dp))
            FypSegmentBar(
                items = listOf("0", "1", "2", "3 (100%)"),
                selectedIndex = selectedVal,
                onSelect = { selectedVal = it },
            )
            Spacer(Modifier.height(14.dp))
            FypParchmentButton(
                text = if (ru) "Применить" else "Apply",
                onClick = {
                    vm.setManualRadianceCounter(selectedVal)
                    showRadianceEditModal = false
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
