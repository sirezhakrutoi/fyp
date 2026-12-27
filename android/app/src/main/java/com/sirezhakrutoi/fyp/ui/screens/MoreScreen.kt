package com.sirezhakrutoi.fyp.ui.screens

import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sirezhakrutoi.fyp.BuildConfig
import com.sirezhakrutoi.fyp.domain.ExternalLinksHelper
import com.sirezhakrutoi.fyp.domain.TodayDungeonResolver
import com.sirezhakrutoi.fyp.ui.FypViewModel
import com.sirezhakrutoi.fyp.ui.UpdateCheckStatus
import com.sirezhakrutoi.fyp.ui.components.FypCard
import com.sirezhakrutoi.fyp.ui.components.FypGameModal
import com.sirezhakrutoi.fyp.ui.components.FypOutlinedButton
import com.sirezhakrutoi.fyp.ui.components.FypParchmentButton
import com.sirezhakrutoi.fyp.ui.components.FypSegmentBar
import com.sirezhakrutoi.fyp.ui.theme.FypColors
import com.sirezhakrutoi.fyp.ui.theme.FypDimens
import com.sirezhakrutoi.fyp.ui.theme.tnum
import kotlinx.coroutines.launch

@Composable
fun MoreScreen(vm: FypViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by vm.settings.collectAsState()
    val dataset by vm.dataset.collectAsState()
    val redeemed by vm.redeemedCodes.collectAsState()
    val updateState by vm.appUpdateState.collectAsState()
    val lang = settings.language
    val ru = lang == "ru"

    var onlyUnredeemed by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        vm.setResinNotifyEnabled(granted)
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val json = vm.buildFullBackupJson()
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                }.onSuccess {
                    vm.showMessage(if (ru) "Полный бэкап сохранён в один .json-файл" else "Full backup saved to .json file")
                }
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val raw = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.getOrNull()
            if (!raw.isNullOrBlank()) vm.restoreFullBackupJson(raw)
        }
    }

    val promoCodes = remember(dataset.promoCodes, redeemed, onlyUnredeemed) {
        val list = dataset.promoCodes
        if (onlyUnredeemed) list.filter { it.code.uppercase() !in redeemed } else list
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column {
                Text(if (ru) "Ещё" else "More", style = MaterialTheme.typography.titleLarge, color = FypColors.TextPrimary)
                Text(
                    text = if (ru) "Карта, отметка, промокоды и параметры" else "Map, check-in, promo codes & settings",
                    style = MaterialTheme.typography.bodySmall,
                    color = FypColors.TextSecondary,
                )
            }
        }

        // Paimon-menu style warm parchment tiles (6 tools in clean 2-column grid)
        item {
            val hoyolabPending = remember(settings.lastHoyolabCheckInDayKey, settings.server) {
                TodayDungeonResolver.isHoyolabCheckInPending(settings.lastHoyolabCheckInDayKey, settings.server)
            }
            val tiles = listOf(
                MoreTileSpec(if (ru) "Карта AppSample" else "AppSample Map", Icons.Rounded.Map, false) { vm.openMap(true) },
                MoreTileSpec(if (ru) "HoYoLAB отметка" else "HoYoLAB Check-In", Icons.Rounded.EventAvailable, hoyolabPending) {
                    vm.markHoyolabCheckedInToday()
                    ExternalLinksHelper.openUrl(context, ExternalLinksHelper.HOYOLAB_CHECKIN_URL, settings.linkBrowserMode)
                },
                MoreTileSpec(if (ru) "Мастер ГГ" else "Traveler Wizard", Icons.Rounded.Person, false) { vm.setTravelerWizardVisible(true) },
                MoreTileSpec(if (ru) "Инвентарь GOOD" else "GOOD Inventory", Icons.Rounded.Inventory2, false) { vm.setGoodImportVisible(true) },
                MoreTileSpec(if (ru) "Полный бэкап" else "Full Backup", Icons.Rounded.Save, false) { exportBackupLauncher.launch("fyp-full-backup.json") },
                MoreTileSpec(if (ru) "Баг или идея" else "Bug or Idea", Icons.Rounded.BugReport, false) {
                    ExternalLinksHelper.openUrl(context, ExternalLinksHelper.feedbackBugUrl(), settings.linkBrowserMode)
                },
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                tiles.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        pair.forEach { tile ->
                            ParchmentMenuTile(
                                label = tile.label,
                                icon = tile.icon,
                                highlightIndicator = tile.highlightIndicator,
                                onClick = tile.onClick,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        // Promo Codes Card (Redeem opens ?code=... directly without touching clipboard; explicit tap/icon copies code!)
        item {
            FypCard(padding = PaddingValues(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(if (ru) "Промокоды" else "Promo Codes", style = MaterialTheme.typography.titleMedium, color = FypColors.TextPrimary)
                        Text(
                            text = if (ru) "Активных: ${dataset.promoCodes.size} · Активировано: ${dataset.promoCodes.count { it.code.uppercase() in redeemed }}"
                            else "Active: ${dataset.promoCodes.size} · Redeemed: ${dataset.promoCodes.count { it.code.uppercase() in redeemed }}",
                            style = MaterialTheme.typography.labelSmall.tnum(),
                            color = FypColors.TextSecondary,
                        )
                    }
                    IconButton(onClick = { vm.refreshPromoCodesLive() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, tint = FypColors.Gold, modifier = Modifier.size(20.dp))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (ru) "Только неактивированные" else "Unredeemed only",
                        style = MaterialTheme.typography.bodySmall,
                        color = FypColors.TextSecondary,
                    )
                    Switch(
                        checked = onlyUnredeemed,
                        onCheckedChange = { onlyUnredeemed = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = FypColors.ParchmentInk,
                            checkedTrackColor = FypColors.Gold,
                            uncheckedThumbColor = FypColors.TextSecondary,
                            uncheckedTrackColor = FypColors.SurfaceRaised,
                        ),
                    )
                }

                Spacer(Modifier.height(4.dp))
                if (promoCodes.isEmpty()) {
                    Text(
                        text = if (ru) "Нет неактивированных промокодов." else "No unredeemed promo codes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = FypColors.TextMuted,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        promoCodes.forEach { promo ->
                            val isRedeemed = promo.code.uppercase() in redeemed
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(FypColors.SurfaceRaised.copy(alpha = if (isRedeemed) 0.4f else 0.85f))
                                    .alpha(if (isRedeemed) 0.65f else 1f)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconButton(
                                    onClick = { vm.togglePromoRedeemed(promo.code) },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(
                                        imageVector = if (isRedeemed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                        contentDescription = if (ru) "Активирован" else "Activated",
                                        tint = if (isRedeemed) FypColors.SemOk else FypColors.TextMuted,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Spacer(Modifier.width(4.dp))
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable {
                                            ExternalLinksHelper.copyToClipboard(context, "Promo Code", promo.code)
                                            vm.showMessage(if (ru) "Код ${promo.code} скопирован" else "Copied ${promo.code}")
                                        },
                                ) {
                                    Text(
                                        text = promo.code,
                                        style = MaterialTheme.typography.titleSmall.tnum(),
                                        color = FypColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = promo.rewards.joinToString(", ").ifBlank { if (ru) "Награды в игре" else "In-game rewards" },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = FypColors.TextSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        ExternalLinksHelper.copyToClipboard(context, "Promo Code", promo.code)
                                        vm.showMessage(if (ru) "Код ${promo.code} скопирован" else "Copied ${promo.code}")
                                    },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = if (ru) "Копировать" else "Copy",
                                        tint = FypColors.TextSecondary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                Spacer(Modifier.width(4.dp))
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = FypColors.Parchment,
                                    modifier = Modifier.clickable {
                                        vm.markPromoRedeemed(promo.code)
                                        ExternalLinksHelper.openUrl(
                                            context,
                                            ExternalLinksHelper.promoRedeemUrl(promo.code, lang),
                                            settings.linkBrowserMode,
                                        )
                                    },
                                ) {
                                    Text(
                                        text = if (ru) "Ввести" else "Redeem",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = FypColors.ParchmentInk,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Complete Settings / Параметры Card
        item {
            val localResetClock = remember(settings.server) {
                TodayDungeonResolver.localResetClockText(settings.server)
            }
            val resetCountdown = remember(settings.server, lang) {
                TodayDungeonResolver.nextResetCountdown(settings.server, lang)
            }

            FypCard(padding = PaddingValues(14.dp)) {
                Text(if (ru) "Параметры" else "Settings", style = MaterialTheme.typography.titleMedium, color = FypColors.TextPrimary)
                Spacer(Modifier.height(10.dp))

                // Language RU / EN
                Text(if (ru) "Язык интерфейса и копирования" else "App & Copy Language", style = MaterialTheme.typography.labelMedium, color = FypColors.TextSecondary)
                Spacer(Modifier.height(6.dp))
                FypSegmentBar(
                    items = listOf("Русский (RU)", "English (EN)"),
                    selectedIndex = if (ru) 0 else 1,
                    onSelect = { vm.setLanguage(if (it == 0) "ru" else "en") },
                )

                Spacer(Modifier.height(12.dp))

                // Server EU / Asia / NA (04:00 server reset converted accurately to device local timezone!)
                Text(
                    text = if (ru) "Сервер сброса (04:00 сервера)" else "Daily Reset Server (04:00 server)",
                    style = MaterialTheme.typography.labelMedium,
                    color = FypColors.TextSecondary,
                )
                Text(
                    text = if (ru) "По вашему времени: $localResetClock · до сброса $resetCountdown"
                    else "Your local time: $localResetClock · resets in $resetCountdown",
                    style = MaterialTheme.typography.labelSmall.tnum(),
                    color = FypColors.Gold,
                )
                Spacer(Modifier.height(6.dp))
                val servers = listOf("EU", "Asia", "NA")
                FypSegmentBar(
                    items = servers,
                    selectedIndex = servers.indexOf(settings.server).coerceAtLeast(0),
                    onSelect = { vm.setServer(servers[it]) },
                )

                Spacer(Modifier.height(12.dp))

                // Link Browser Mode: Chrome Custom Tabs vs External Browser
                Text(if (ru) "Открытие ссылок и промокодов" else "Open Links & Promo Codes", style = MaterialTheme.typography.labelMedium, color = FypColors.TextSecondary)
                Spacer(Modifier.height(6.dp))
                FypSegmentBar(
                    items = if (ru) listOf("Chrome Custom Tabs", "Внешний браузер") else listOf("Chrome Custom Tabs", "External Browser"),
                    selectedIndex = if (settings.linkBrowserMode == "external") 1 else 0,
                    onSelect = { vm.setLinkBrowserMode(if (it == 1) "external" else "custom_tabs") },
                )

                Spacer(Modifier.height(10.dp))

                // Toggles: Показывать бету, Уведомления смолы, Скрыть баннер Новичка
                SettingToggleRow(
                    title = if (ru) "Показывать бету" else "Show Beta Content",
                    subtitle = if (ru) "Бета-персонажи с полными китами и бета-баффы старых героев (Lunaris)"
                    else "Upcoming beta characters with full kits & beta buffs for existing characters (Lunaris)",
                    checked = settings.showBeta,
                    onCheckedChange = { vm.setShowBeta(it) },
                )
                SettingToggleRow(
                    title = if (ru) "Уведомления о смоле (160 / 200)" else "Resin Alerts (160 / 200)",
                    subtitle = if (ru) "Пересчитываются точно при каждом изменении смолы" else "Recalculated accurately on every resin edit",
                    checked = settings.resinNotifyEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            vm.setResinNotifyEnabled(enabled)
                        }
                    },
                )
                SettingToggleRow(
                    title = if (ru) "Скрыть баннер Новичка" else "Hide Novice Banner",
                    subtitle = if (ru) "Убирает вкладку Новичка из трекера круток" else "Hides Novice tab in Wishes tracker",
                    checked = settings.hideNoviceBanner,
                    onCheckedChange = { vm.setHideNoviceBanner(it) },
                )

                Spacer(Modifier.height(12.dp))

                // Dataset sync row with date & version
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(FypColors.SurfaceRaised)
                        .padding(10.dp),
                ) {
                    Text(
                        text = if (ru) "Локальная база данных" else "Local Game Dataset",
                        style = MaterialTheme.typography.titleSmall,
                        color = FypColors.TextPrimary,
                    )
                    Text(
                        text = if (ru) "Версия: ${settings.datasetVersion.ifBlank { dataset.manifest.dataVersion }} · Обновлено: ${settings.lastSyncIso.take(10).ifBlank { dataset.manifest.generatedAt.take(10) }}"
                        else "Version: ${settings.datasetVersion.ifBlank { dataset.manifest.dataVersion }} · Updated: ${settings.lastSyncIso.take(10).ifBlank { dataset.manifest.generatedAt.take(10) }}",
                        style = MaterialTheme.typography.labelSmall.tnum(),
                        color = FypColors.TextSecondary,
                    )
                    Spacer(Modifier.height(8.dp))
                    FypOutlinedButton(
                        text = if (ru) "Обновить базу с GitHub сейчас" else "Sync Dataset from GitHub",
                        icon = Icons.Rounded.Sync,
                        onClick = { vm.syncDatasetFromRemote() },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Spacer(Modifier.height(10.dp))

                // In-app update check (GitHub Releases)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(FypColors.SurfaceRaised)
                        .padding(10.dp),
                ) {
                    Text(
                        text = if (ru) "Обновление приложения" else "App Updates",
                        style = MaterialTheme.typography.titleSmall,
                        color = FypColors.TextPrimary,
                    )
                    Text(
                        text = if (ru) "Текущая версия: v${BuildConfig.VERSION_NAME}"
                        else "Current version: v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelSmall.tnum(),
                        color = FypColors.TextSecondary,
                    )
                    val statusLine: Pair<String, androidx.compose.ui.graphics.Color>? = when (updateState.status) {
                        UpdateCheckStatus.IDLE -> null
                        UpdateCheckStatus.CHECKING -> (if (ru) "Проверяем GitHub Releases..." else "Checking GitHub Releases...") to FypColors.TextSecondary
                        UpdateCheckStatus.UP_TO_DATE -> (if (ru) "Установлена последняя версия" else "You are on the latest version") to FypColors.SemOk
                        UpdateCheckStatus.UPDATE_AVAILABLE -> {
                            val tag = updateState.release?.tagName.orEmpty()
                            (if (ru) "Доступно обновление $tag" else "Update $tag available") to FypColors.Gold
                        }
                        UpdateCheckStatus.ERROR -> (if (ru) "Ошибка сети — попробуйте ещё раз" else "Network error — please try again") to FypColors.SemDanger
                    }
                    if (statusLine != null) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = statusLine.first,
                            style = MaterialTheme.typography.labelSmall.tnum(),
                            color = statusLine.second,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    if (updateState.status == UpdateCheckStatus.UPDATE_AVAILABLE && updateState.release != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            FypParchmentButton(
                                text = if (ru) "Обновить (${updateState.release?.tagName.orEmpty()})"
                                else "Update (${updateState.release?.tagName.orEmpty()})",
                                icon = Icons.Rounded.SystemUpdate,
                                onClick = { vm.openAvailableUpdateDialog() },
                                modifier = Modifier.weight(1f),
                            )
                            FypOutlinedButton(
                                text = if (ru) "Проверить" else "Recheck",
                                icon = Icons.Rounded.Refresh,
                                enabled = !updateState.checking,
                                onClick = { vm.checkForAppUpdates(manual = true) },
                            )
                        }
                    } else {
                        FypOutlinedButton(
                            text = when {
                                updateState.checking -> if (ru) "Проверяем..." else "Checking..."
                                else -> if (ru) "Проверить обновления" else "Check for Updates"
                            },
                            icon = Icons.Rounded.SystemUpdate,
                            enabled = !updateState.checking,
                            onClick = { vm.checkForAppUpdates(manual = true) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                // AI Skill Viewer
                FypOutlinedButton(
                    text = if (ru) "AI-скилл планировщика (SKILL.md + схема)" else "AI Planner Skill (SKILL.md + schema)",
                    icon = Icons.Rounded.AutoAwesome,
                    onClick = { vm.setAiSkillVisible(true) },
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(10.dp))

                // Unified Local Backup (single .json, strictly NO "(SAF)" jargon, NO authkey/cookies)
                Text(
                    text = if (ru) "Полный локальный бэкап в один .json-файл" else "Full Local Backup (.json file)",
                    style = MaterialTheme.typography.labelMedium,
                    color = FypColors.TextSecondary,
                )
                Text(
                    text = if (ru) "Включает задачи, смолу, промокоды, GOOD, профиль ГГ, крутки и Сияние. Временные authkey и куки не сохраняются."
                    else "Includes tasks, resin, promos, GOOD, Traveler, wishes & Radiance. Temporary authkey & cookies are excluded.",
                    style = MaterialTheme.typography.labelSmall,
                    color = FypColors.TextMuted,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FypParchmentButton(
                        text = if (ru) "Экспорт .json" else "Export .json",
                        icon = Icons.Rounded.FileDownload,
                        onClick = { exportBackupLauncher.launch("fyp-full-backup.json") },
                        modifier = Modifier.weight(1f),
                    )
                    FypOutlinedButton(
                        text = if (ru) "Импорт .json" else "Import .json",
                        icon = Icons.Rounded.FileUpload,
                        onClick = { importBackupLauncher.launch(arrayOf("application/json", "text/*")) },
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(Modifier.height(12.dp))

                // Feedback -> Telegram Bot (@fyp_support_bot)
                Text(if (ru) "Обратная связь" else "Feedback", style = MaterialTheme.typography.labelMedium, color = FypColors.TextSecondary)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FypOutlinedButton(
                        text = if (ru) "Сообщить о баге" else "Report Bug",
                        icon = Icons.Rounded.BugReport,
                        onClick = { ExternalLinksHelper.openUrl(context, ExternalLinksHelper.feedbackBugUrl(), settings.linkBrowserMode) },
                        modifier = Modifier.weight(1f),
                    )
                    FypOutlinedButton(
                        text = if (ru) "Предложить идею" else "Suggest Idea",
                        icon = Icons.Rounded.Lightbulb,
                        onClick = { ExternalLinksHelper.openUrl(context, ExternalLinksHelper.feedbackIdeaUrl(), settings.linkBrowserMode) },
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(Modifier.height(14.dp))

                // Full Reset of all user data & settings (with confirmation modal)
                FypOutlinedButton(
                    text = if (ru) "Сбросить все данные" else "Reset All Data",
                    icon = Icons.Rounded.DeleteForever,
                    accentColor = FypColors.SemDanger,
                    borderColor = FypColors.SemDanger.copy(alpha = 0.65f),
                    onClick = { showResetConfirm = true },
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    androidx.compose.foundation.Image(
                        painter = androidx.compose.ui.res.painterResource(id = com.sirezhakrutoi.fyp.R.drawable.ic_fyp_logo),
                        contentDescription = "FYP",
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "FYP (ИНП) v${BuildConfig.VERSION_NAME} · 100% ${if (ru) "локально на устройстве" else "local on-device"}",
                        style = MaterialTheme.typography.labelSmall.tnum(),
                        color = FypColors.TextMuted,
                    )
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showResetConfirm) {
        FypGameModal(
            title = if (ru) "Сбросить все данные?" else "Reset all data?",
            subtitle = if (ru) "Действие необратимо" else "This action cannot be undone",
            onDismiss = { showResetConfirm = false },
        ) {
            Text(
                text = if (ru) {
                    "Будут удалены все цели планировщика, прогресс и остатки, импортированные персонажи/оружие/артефакты GOOD, профиль ГГ, история круток, промокоды и настройки приложения. Локальная база данных игры останется на месте."
                } else {
                    "This will erase all planner goals, progress and stocks, GOOD characters/weapons/artifacts, Traveler profile, wish history, redeemed codes, and app settings. The local game dataset will remain intact."
                },
                style = MaterialTheme.typography.bodySmall,
                color = FypColors.TextSecondary,
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FypOutlinedButton(
                    text = if (ru) "Отмена" else "Cancel",
                    onClick = { showResetConfirm = false },
                    modifier = Modifier.weight(1f),
                )
                FypOutlinedButton(
                    text = if (ru) "Сбросить всё" else "Reset All",
                    icon = Icons.Rounded.DeleteForever,
                    accentColor = FypColors.SemDanger,
                    borderColor = FypColors.SemDanger,
                    onClick = {
                        showResetConfirm = false
                        vm.resetAllUserData()
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private data class MoreTileSpec(
    val label: String,
    val icon: ImageVector,
    val highlightIndicator: Boolean,
    val onClick: () -> Unit,
)

@Composable
private fun ParchmentMenuTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlightIndicator: Boolean = false,
) {
    val shape = RoundedCornerShape(FypDimens.RadiusCard)
    Surface(
        modifier = modifier
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = FypColors.ParchmentTile,
        border = BorderStroke(
            width = if (highlightIndicator) 1.75.dp else 1.dp,
            color = if (highlightIndicator) FypColors.SemWarn else FypColors.GoldMuted.copy(alpha = 0.55f),
        ),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = FypColors.ParchmentInk,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(9.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = FypColors.ParchmentInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (highlightIndicator) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 6.dp, end = 6.dp)
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(FypColors.SemWarn)
                        .border(1.5.dp, FypColors.ParchmentTile, CircleShape),
                )
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = FypColors.TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = FypColors.TextMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = FypColors.ParchmentInk,
                checkedTrackColor = FypColors.Gold,
                uncheckedThumbColor = FypColors.TextSecondary,
                uncheckedTrackColor = FypColors.SurfaceRaised,
            ),
        )
    }
}
