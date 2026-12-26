package com.sirezhakrutoi.fyp.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Visibility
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sirezhakrutoi.fyp.data.local.TravelerProfileEntity
import com.sirezhakrutoi.fyp.data.model.BossGuideRecord
import com.sirezhakrutoi.fyp.data.model.CharacterRecord
import com.sirezhakrutoi.fyp.data.model.LoadedDataset
import com.sirezhakrutoi.fyp.data.model.MaterialRecord
import com.sirezhakrutoi.fyp.data.model.WeaponRecord
import com.sirezhakrutoi.fyp.domain.ExternalLinksHelper
import com.sirezhakrutoi.fyp.domain.LlmCopyFormatter
import com.sirezhakrutoi.fyp.domain.TodayDungeonResolver
import com.sirezhakrutoi.fyp.ui.FypViewModel
import com.sirezhakrutoi.fyp.ui.components.FypCard
import com.sirezhakrutoi.fyp.ui.components.FypGameModal
import com.sirezhakrutoi.fyp.ui.components.FypOutlinedButton
import com.sirezhakrutoi.fyp.ui.components.FypParchmentButton
import com.sirezhakrutoi.fyp.ui.components.FypSegmentBar
import com.sirezhakrutoi.fyp.ui.components.MaterialSourceModal
import com.sirezhakrutoi.fyp.ui.components.RarityPortrait
import com.sirezhakrutoi.fyp.ui.theme.FypColors
import com.sirezhakrutoi.fyp.ui.theme.FypDimens
import com.sirezhakrutoi.fyp.ui.theme.tnum

internal fun filterSelectedTravelerTwin(
    chars: List<CharacterRecord>,
    traveler: TravelerProfileEntity,
): List<CharacterRecord> {
    val keepPrefix = if (traveler.twin.equals("lumine", ignoreCase = true)) "10000007-" else "10000005-"
    return chars.filter { c -> !c.isTraveler || c.id.startsWith(keepPrefix) }
}

internal fun resolveArchiveCharName(
    c: CharacterRecord,
    traveler: TravelerProfileEntity,
    ru: Boolean,
): String {
    if (!c.isTraveler) return c.name
    val baseName = traveler.customName.trim().ifBlank { c.name }
    val elem = LlmCopyFormatter.localizeElement(c.element, ru)
    return if (c.element.equals("None", true) || c.element.isBlank()) baseName else "$baseName ($elem)"
}

@Composable
fun ArchiveScreen(vm: FypViewModel) {
    val ds by vm.dataset.collectAsState()
    val settings by vm.settings.collectAsState()
    val traveler by vm.travelerProfile.collectAsState()
    val accountStock by vm.materialInventory.collectAsState()
    val pendingBossId by vm.pendingArchiveBossId.collectAsState()
    val lang = settings.language
    val ru = lang == "ru"

    var topSegment by remember { mutableIntStateOf(0) } // 0=Characters, 1=Weapons, 2=Bosses & Legends
    var searchQuery by remember { mutableStateOf("") }
    var elementFilter by remember { mutableStateOf<String?>(null) }
    var weaponFilter by remember { mutableStateOf<String?>(null) }
    var rarityFilter by remember { mutableStateOf<Int?>(null) }
    var bossCatFilter by remember { mutableStateOf<String?>(null) }

    var selectedCharId by remember { mutableStateOf<String?>(null) }
    var activeCharTab by remember { mutableIntStateOf(0) }
    var charHistory by remember { mutableStateOf<List<Pair<String, Int>>>(emptyList()) }
    var selectedWeaponId by remember { mutableStateOf<String?>(null) }
    var selectedBossId by remember { mutableStateOf<String?>(null) }

    // Deep-link directly to a specific Boss page when jumped from Plan / Calculator / Character materials!
    LaunchedEffect(pendingBossId) {
        val bid = pendingBossId
        if (!bid.isNullOrBlank()) {
            topSegment = 2
            selectedCharId = null
            activeCharTab = 0
            charHistory = emptyList()
            selectedWeaponId = null
            selectedBossId = bid
            vm.consumePendingArchiveBossId()
        }
    }

    val allChars = remember(ds, lang, settings.showBeta) { ds.characters(lang, settings.showBeta) }
    val chars = remember(allChars, traveler.twin) { filterSelectedTravelerTwin(allChars, traveler) }
    val weapons = remember(ds, lang, settings.showBeta) { ds.weapons(lang, settings.showBeta) }
    val serverDay = remember(settings.server) { TodayDungeonResolver.currentServerDayOfWeek(settings.server) }

    val navigateBackFromChar: () -> Unit = {
        if (charHistory.isNotEmpty()) {
            val (prevId, prevTab) = charHistory.last()
            charHistory = charHistory.dropLast(1)
            selectedCharId = prevId
            activeCharTab = prevTab
        } else {
            selectedCharId = null
            activeCharTab = 0
        }
    }

    BackHandler(enabled = selectedCharId != null || selectedWeaponId != null || selectedBossId != null || searchQuery.isNotEmpty()) {
        when {
            selectedCharId != null -> navigateBackFromChar()
            selectedWeaponId != null -> selectedWeaponId = null
            selectedBossId != null -> selectedBossId = null
            searchQuery.isNotEmpty() -> searchQuery = ""
        }
    }

    // Detail screens
    val activeChar = selectedCharId?.let { id ->
        chars.firstOrNull { it.id == id } ?: allChars.firstOrNull { it.id == id }
    }
    if (activeChar != null) {
        CharacterDetailView(
            character = activeChar,
            displayName = resolveArchiveCharName(activeChar, traveler, ru),
            dataset = ds,
            traveler = traveler,
            accountStock = accountStock,
            serverDay = serverDay,
            lang = lang,
            showBeta = settings.showBeta,
            browserMode = settings.linkBrowserMode,
            innerTab = activeCharTab,
            onSelectInnerTab = { activeCharTab = it },
            onBack = navigateBackFromChar,
            onSelectCharacter = { targetId ->
                if (targetId != activeChar.id) {
                    charHistory = (charHistory + (activeChar.id to activeCharTab)).takeLast(12)
                    activeCharTab = 0
                    selectedCharId = targetId
                }
            },
            onOpenCalculator = { vm.openCharacterInCalculator(activeChar.id) },
            onOpenBoss = { bossId ->
                topSegment = 2
                selectedCharId = null
                activeCharTab = 0
                charHistory = emptyList()
                selectedWeaponId = null
                selectedBossId = bossId
            },
            onToast = { vm.showMessage(it) },
        )
        return
    }

    val activeWeapon = selectedWeaponId?.let { id -> weapons.firstOrNull { it.id == id } }
    if (activeWeapon != null) {
        WeaponDetailView(
            weapon = activeWeapon,
            dataset = ds,
            lang = lang,
            onBack = { selectedWeaponId = null },
            onOpenCalculator = { vm.openWeaponInCalculator(activeWeapon.id) },
            onToast = { vm.showMessage(it) },
        )
        return
    }

    val activeBoss = selectedBossId?.let { id -> ds.bosses.firstOrNull { it.id == id } }
    if (activeBoss != null) {
        BossDetailView(
            boss = activeBoss,
            dataset = ds,
            traveler = traveler,
            lang = lang,
            showBeta = settings.showBeta,
            browserMode = settings.linkBrowserMode,
            onBack = { selectedBossId = null },
            onSelectCharacter = { cid ->
                selectedBossId = null
                charHistory = emptyList()
                activeCharTab = 0
                selectedCharId = cid
            },
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
    ) {
        // Header + RU/EN data language toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    text = if (ru) "Архив" else "Archive",
                    style = MaterialTheme.typography.titleLarge,
                    color = FypColors.TextPrimary,
                )
                Text(
                    text = if (ru) "Скиллсеты, гайды KQM и боссы" else "Skillsets, KQM guides & bosses",
                    style = MaterialTheme.typography.bodySmall,
                    color = FypColors.TextSecondary,
                )
            }
            Surface(
                shape = RoundedCornerShape(FypDimens.RadiusControl),
                color = FypColors.Surface,
                border = BorderStroke(1.dp, FypColors.BorderFrame),
                modifier = Modifier.clickable { vm.setLanguage(if (ru) "en" else "ru") },
            ) {
                Text(
                    text = if (ru) "RU / EN" else "EN / RU",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = FypColors.Gold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }

        // All 3 required top segments: Персонажи · Оружие · Боссы и Легенды
        FypSegmentBar(
            items = if (ru) listOf("Персонажи", "Оружие", "Боссы и Легенды")
            else listOf("Characters", "Weapons", "Bosses & Legends"),
            selectedIndex = topSegment,
            onSelect = { topSegment = it },
        )

        Spacer(Modifier.height(10.dp))

        // Search box
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = {
                Text(
                    text = when (topSegment) {
                        0 -> if (ru) "Поиск персонажа..." else "Search character..."
                        1 -> if (ru) "Поиск оружия..." else "Search weapon..."
                        else -> if (ru) "Поиск босса или легенды..." else "Search boss or legend..."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = FypColors.TextMuted,
                )
            },
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = FypColors.TextSecondary, modifier = Modifier.size(19.dp))
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = null, tint = FypColors.TextSecondary, modifier = Modifier.size(18.dp))
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(FypDimens.RadiusControl),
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

        when (topSegment) {
            0 -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilterTab(if (ru) "Все" else "All", elementFilter == null && rarityFilter == null && weaponFilter == null) {
                        elementFilter = null; rarityFilter = null; weaponFilter = null
                    }
                    listOf(5, 4).forEach { r ->
                        FilterTab("${r}★", rarityFilter == r) { rarityFilter = if (rarityFilter == r) null else r }
                    }
                    listOf("Pyro", "Hydro", "Anemo", "Electro", "Dendro", "Cryo", "Geo").forEach { el ->
                        FilterTab(LlmCopyFormatter.localizeElement(el, ru), elementFilter == el) {
                            elementFilter = if (elementFilter == el) null else el
                        }
                    }
                    listOf("Sword", "Claymore", "Polearm", "Catalyst", "Bow").forEach { wt ->
                        FilterTab(LlmCopyFormatter.localizeWeaponType(wt, ru), weaponFilter == wt) {
                            weaponFilter = if (weaponFilter == wt) null else wt
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))

                val filtered = remember(chars, traveler.customName, searchQuery, elementFilter, weaponFilter, rarityFilter, ru) {
                    val q = searchQuery.trim().lowercase()
                    chars.filter { c ->
                        val disp = resolveArchiveCharName(c, traveler, ru).lowercase()
                        (q.isEmpty() || disp.contains(q) || c.name.lowercase().contains(q) || c.goodKey.lowercase().contains(q)) &&
                            (elementFilter == null || c.element.equals(elementFilter, true)) &&
                            (weaponFilter == null || c.weaponType.equals(weaponFilter, true)) &&
                            (rarityFilter == null || c.rarity == rarityFilter)
                    }.sortedWith(
                        compareByDescending<CharacterRecord> { it.beta }
                            .thenByDescending { it.release }
                            .thenByDescending { it.rarity }
                            .thenBy { it.name },
                    )
                }

                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 104.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 18.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    items(filtered, key = { it.id }) { ch ->
                        CharacterGridCard(
                            c = ch,
                            displayName = resolveArchiveCharName(ch, traveler, ru),
                            showBeta = settings.showBeta,
                            ru = ru,
                            onClick = {
                                charHistory = emptyList()
                                activeCharTab = 0
                                selectedCharId = ch.id
                            },
                        )
                    }
                }
            }

            1 -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilterTab(if (ru) "Все" else "All", weaponFilter == null && rarityFilter == null) {
                        weaponFilter = null; rarityFilter = null
                    }
                    listOf(5, 4, 3).forEach { r ->
                        FilterTab("${r}★", rarityFilter == r) { rarityFilter = if (rarityFilter == r) null else r }
                    }
                    listOf("Sword", "Claymore", "Polearm", "Catalyst", "Bow").forEach { wt ->
                        FilterTab(LlmCopyFormatter.localizeWeaponType(wt, ru), weaponFilter == wt) {
                            weaponFilter = if (weaponFilter == wt) null else wt
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))

                val filtered = remember(weapons, searchQuery, weaponFilter, rarityFilter) {
                    val q = searchQuery.trim().lowercase()
                    weapons.filter { w ->
                        w.rarity >= 3 &&
                            (q.isEmpty() || w.name.lowercase().contains(q) || w.goodKey.lowercase().contains(q)) &&
                            (weaponFilter == null || w.weaponType.equals(weaponFilter, true)) &&
                            (rarityFilter == null || w.rarity == rarityFilter)
                    }.sortedWith(compareByDescending<WeaponRecord> { it.rarity }.thenBy { it.name })
                }

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 18.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    items(filtered, key = { it.id }) { w ->
                        FypCard(
                            padding = PaddingValues(10.dp),
                            onClick = { selectedWeaponId = w.id },
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RarityPortrait(
                                    imageUrl = w.iconUrl,
                                    rarity = w.rarity,
                                    contentDescription = w.name,
                                    size = 48.dp,
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = w.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = FypColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val sub = if (w.subStatName.isNotBlank()) " · ${w.subStatName} ${w.subStatValue90}" else ""
                                    Text(
                                        text = "${w.rarity}★ · ${LlmCopyFormatter.localizeWeaponType(w.weaponType, ru)} · ${if (ru) "АТК" else "ATK"} ${w.baseAtk90}$sub",
                                        style = MaterialTheme.typography.bodySmall.tnum(),
                                        color = FypColors.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilterTab(if (ru) "Все" else "All", bossCatFilter == null) { bossCatFilter = null }
                    FilterTab(if (ru) "Еженедельные" else "Weekly", bossCatFilter == "weekly") { bossCatFilter = "weekly" }
                    FilterTab(if (ru) "Мировые боссы" else "World Bosses", bossCatFilter == "world") { bossCatFilter = "world" }
                    FilterTab(if (ru) "Местные легенды" else "Local Legends", bossCatFilter == "legend") { bossCatFilter = "legend" }
                }
                Spacer(Modifier.height(8.dp))

                val filteredBosses = remember(ds.bosses, searchQuery, bossCatFilter, lang) {
                    val q = searchQuery.trim().lowercase()
                    ds.bosses.filter { b ->
                        (bossCatFilter == null || b.category == bossCatFilter) &&
                            (
                                q.isEmpty() ||
                                    b.nameRu.lowercase().contains(q) ||
                                    b.nameEn.lowercase().contains(q) ||
                                    b.region.lowercase().contains(q) ||
                                    b.localizedRegion(lang).lowercase().contains(q)
                                )
                    }
                }

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 18.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    items(filteredBosses, key = { it.id }) { b ->
                        val catLabel = when (b.category) {
                            "weekly" -> if (ru) "Еженедельный босс" else "Weekly Boss"
                            "legend" -> if (ru) "Местная легенда" else "Local Legend"
                            else -> if (ru) "Мировой босс" else "World Boss"
                        }
                        val regionLabel = b.localizedRegion(lang)
                        // Clean simplified list card: ONLY icon, name, and category (+ region for legends)
                        FypCard(
                            padding = PaddingValues(10.dp),
                            onClick = { selectedBossId = b.id },
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RarityPortrait(
                                    imageUrl = b.iconUrl,
                                    rarity = if (b.category == "weekly") 5 else if (b.category == "legend") 4 else 3,
                                    contentDescription = b.localizedName(lang),
                                    size = 50.dp,
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = b.localizedName(lang),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = FypColors.TextPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = if (regionLabel.isNotBlank()) "$catLabel · $regionLabel" else catLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = FypColors.Gold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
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
private fun FilterTab(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(FypDimens.RadiusControl)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) FypColors.SurfaceRaised else FypColors.Surface)
            .border(1.dp, if (selected) FypColors.Gold else FypColors.BorderSubtle, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = if (selected) FypColors.Gold else FypColors.TextSecondary,
            maxLines = 1,
        )
    }
}

@Composable
private fun BetaMiniBadge(ru: Boolean, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = FypColors.SemWarn.copy(alpha = 0.22f),
        border = BorderStroke(1.dp, FypColors.SemWarn.copy(alpha = 0.7f)),
        modifier = modifier,
    ) {
        Text(
            text = if (ru) "Бета" else "Beta",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
            color = FypColors.SemWarn,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
        )
    }
}

@Composable
private fun CharacterGridCard(
    c: CharacterRecord,
    displayName: String,
    showBeta: Boolean,
    ru: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    val showBetaTag = showBeta && (c.beta || c.hasBetaBuffs)
    Column(
        modifier = Modifier
            .clip(shape)
            .background(FypColors.Surface)
            .border(1.dp, if (showBetaTag) FypColors.SemWarn.copy(alpha = 0.45f) else FypColors.BorderFrame, shape)
            .clickable(onClick = onClick)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            RarityPortrait(
                imageUrl = c.iconUrl,
                rarity = c.rarity,
                contentDescription = displayName,
                element = c.element,
                size = 76.dp,
            )
            if (showBetaTag) {
                BetaMiniBadge(
                    ru = ru,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(2.dp),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = displayName,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
            color = FypColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        // Always show real rarity (5★ / 4★); append (Стандарт)/(Standard) ONLY for standard 5★ — NEVER "Путь C1"!
        val rarityLabel = when {
            c.isStandard && c.rarity >= 5 -> if (ru) "5★ (Стандарт)" else "5★ (Standard)"
            else -> "${c.rarity}★"
        }
        Text(
            text = rarityLabel,
            style = MaterialTheme.typography.labelSmall.tnum(),
            color = if (c.rarity >= 5) FypColors.Gold else FypColors.TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CharacterDetailView(
    character: CharacterRecord,
    displayName: String,
    dataset: LoadedDataset,
    traveler: TravelerProfileEntity,
    accountStock: Map<String, Long>,
    serverDay: Int,
    lang: String,
    showBeta: Boolean,
    browserMode: String,
    innerTab: Int,
    onSelectInnerTab: (Int) -> Unit,
    onBack: () -> Unit,
    onSelectCharacter: (String) -> Unit,
    onOpenCalculator: () -> Unit,
    onOpenBoss: (String) -> Unit,
    onToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val ru = lang == "ru"
    val effectiveChar = remember(character, showBeta) { character.withEffectiveKit(showBeta) }
    var scalingLevel by remember(character.id) { mutableIntStateOf(10) }
    var previewCopyText by remember(character.id) { mutableStateOf<Pair<String, String>?>(null) }
    var inspectedMaterial by remember(character.id) { mutableStateOf<MaterialRecord?>(null) }

    val copyButtons = remember(effectiveChar, lang, displayName) {
        LlmCopyFormatter.characterButtons(effectiveChar, lang, displayNameOverride = displayName)
    }
    val kqmGuide = dataset.kqmGuides[character.id]

    Column(modifier = Modifier.fillMaxSize()) {
        // Top header bar with Back & character identity
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = FypColors.TextPrimary)
            }
            RarityPortrait(
                imageUrl = character.iconUrl,
                rarity = character.rarity,
                contentDescription = displayName,
                element = character.element,
                size = 44.dp,
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = FypColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (showBeta && (character.beta || character.hasBetaBuffs)) {
                        BetaMiniBadge(ru = ru)
                    }
                }
                val stdSuffix = if (character.isStandard && character.rarity >= 5) {
                    if (ru) " (Стандарт)" else " (Standard)"
                } else ""
                val asc = if (character.stats90.ascensionStatName.isNotBlank()) {
                    " · ${character.stats90.ascensionStatName} +${character.stats90.ascensionStatValue}"
                } else ""
                Text(
                    text = "${character.rarity}★$stdSuffix ${LlmCopyFormatter.localizeElement(character.element, ru)} · ${LlmCopyFormatter.localizeWeaponType(character.weaponType, ru)}$asc",
                    style = MaterialTheme.typography.bodySmall.tnum(),
                    color = FypColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // 3 inner tabs: Скиллсет · Гайд KQM · Прокачка
        Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
            FypSegmentBar(
                items = if (ru) listOf("Скиллсет", "Гайд KQM", "Прокачка") else listOf("Skillset", "KQM Guide", "Ascension"),
                selectedIndex = innerTab,
                onSelect = onSelectInnerTab,
            )
        }

        if (innerTab == 1) {
            Box(modifier = Modifier.weight(1f)) {
                KqmGuideTab(
                    character = character,
                    displayName = displayName,
                    guide = kqmGuide,
                    dataset = dataset,
                    traveler = traveler,
                    lang = lang,
                    showBeta = showBeta,
                    browserMode = browserMode,
                    onSelectCharacter = onSelectCharacter,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (innerTab) {
                    0 -> {
                        // Beta buffs banner when viewing an existing character with active beta changes
                        if (showBeta && character.hasBetaBuffs) {
                            item {
                                FypCard(
                                    backgroundColor = FypColors.SemWarn.copy(alpha = 0.08f),
                                    borderColor = FypColors.SemWarn.copy(alpha = 0.55f),
                                    padding = PaddingValues(12.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        BetaMiniBadge(ru = ru)
                                        Text(
                                            text = if (ru) {
                                                "Показаны бета-изменения${character.betaVersion?.let { " ($it)" } ?: ""}"
                                            } else {
                                                "Showing beta buffs${character.betaVersion?.let { " ($it)" } ?: ""}"
                                            },
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = FypColors.SemWarn,
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = if (ru) "Новые и усиленные в бете таланты и созвездия отмечены меткой «Бета»."
                                        else "Talents and constellations added or buffed in beta are highlighted with a Beta badge.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = FypColors.TextSecondary,
                                    )
                                }
                            }
                        }

                        // Clean Copy block — simply "Скопировать" / "Copy" (no AI wording!)
                        item {
                            FypCard {
                                Text(
                                    text = if (ru) "Скопировать" else "Copy",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = FypColors.Gold,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (ru) "Дословный игровой текст, подсказки терминов и точные скейлы."
                                    else "Verbatim official game text, term tooltips, and exact scalings.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = FypColors.TextSecondary,
                                )
                                Spacer(Modifier.height(10.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    copyButtons.forEach { btn ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            FypParchmentButton(
                                                text = btn.label(lang),
                                                icon = Icons.Rounded.ContentCopy,
                                                onClick = {
                                                    ExternalLinksHelper.copyToClipboard(context, displayName, btn.content)
                                                    onToast(if (ru) "Скопировано: ${btn.label(lang)}" else "Copied: ${btn.label(lang)}")
                                                },
                                                modifier = Modifier.weight(1f),
                                            )
                                            IconButton(
                                                onClick = { previewCopyText = btn.label(lang) to btn.content },
                                                modifier = Modifier
                                                    .size(42.dp)
                                                    .clip(RoundedCornerShape(FypDimens.RadiusControl))
                                                    .background(FypColors.SurfaceRaised)
                                                    .border(1.dp, FypColors.BorderFrame, RoundedCornerShape(FypDimens.RadiusControl)),
                                            ) {
                                                Icon(Icons.Rounded.Visibility, contentDescription = null, tint = FypColors.TextPrimary, modifier = Modifier.size(19.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Standalone GI Gacha Base link button (decoupled visually from copy block)
                        item {
                            FypOutlinedButton(
                                text = if (ru) "Открыть на GI Gacha Base" else "Open on GI Gacha Base",
                                icon = Icons.AutoMirrored.Rounded.OpenInNew,
                                onClick = {
                                    ExternalLinksHelper.openUrl(
                                        context,
                                        ExternalLinksHelper.gachaBaseCharacterUrl(effectiveChar, showBeta),
                                        browserMode,
                                    )
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        // Lv.90 Stats + Scaling level selector (10 / 13)
                        item {
                            FypCard(padding = PaddingValues(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = if (ru) "Статы 90 ур." else "Lv.90 Stats",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = FypColors.TextPrimary,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        FilterTab(if (ru) "10 ур." else "Lv.10", scalingLevel == 10) { scalingLevel = 10 }
                                        FilterTab(if (ru) "13 ур." else "Lv.13", scalingLevel == 13) { scalingLevel = 13 }
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    StatMiniCell("HP", effectiveChar.stats90.hp.toInt().toString())
                                    StatMiniCell(if (ru) "АТК" else "ATK", effectiveChar.stats90.atk.toInt().toString())
                                    StatMiniCell(if (ru) "Защита" else "DEF", effectiveChar.stats90.def.toInt().toString())
                                    if (effectiveChar.stats90.ascensionStatValue.isNotBlank()) {
                                        StatMiniCell(
                                            effectiveChar.stats90.ascensionStatName.take(12),
                                            "+${effectiveChar.stats90.ascensionStatValue}",
                                        )
                                    }
                                }
                            }
                        }

                        // Full Verbatim Talents (with Beta badge ONLY on genuinely new/buffed beta talents!)
                        items(effectiveChar.talents) { t ->
                            val slotTitle = when (t.slot) {
                                "normal" -> if (ru) "Обычная атака" else "Normal Attack"
                                "skill" -> if (ru) "Элементальный навык" else "Elemental Skill"
                                "burst" -> if (ru) "Взрыв стихии" else "Elemental Burst"
                                "sprint" -> if (ru) "Альтернативный спринт" else "Alternate Sprint"
                                else -> if (ru) "Пассивный талант" else "Passive Talent"
                            }
                            val rows = if (scalingLevel == 13 && t.scalings13.isNotEmpty()) t.scalings13 else t.scalings10
                            val highlightBeta = showBeta && t.isBetaNew
                            FypCard(
                                borderColor = if (highlightBeta) FypColors.SemWarn.copy(alpha = 0.65f) else FypColors.BorderFrame,
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = slotTitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (highlightBeta) FypColors.SemWarn else FypColors.Gold,
                                    )
                                    if (highlightBeta) {
                                        BetaMiniBadge(ru = ru)
                                    }
                                }
                                Text(
                                    text = t.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = FypColors.TextPrimary,
                                )
                                if (t.description.isNotBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = t.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = FypColors.TextSecondary,
                                    )
                                }
                                if (rows.isNotEmpty()) {
                                    Spacer(Modifier.height(8.dp))
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(FypColors.Canvas.copy(alpha = 0.55f))
                                            .padding(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        rows.forEach { row ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Text(
                                                    text = row.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = FypColors.TextSecondary,
                                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                                )
                                                Text(
                                                    text = row.value,
                                                    style = MaterialTheme.typography.labelSmall.tnum().copy(fontWeight = FontWeight.SemiBold),
                                                    color = FypColors.TextPrimary,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // In-game term tooltips (Yatta dictionary + Lunaris beta hyperlinks)
                        if (effectiveChar.dictionary.isNotEmpty()) {
                            item {
                                FypCard(borderColor = FypColors.GoldMuted.copy(alpha = 0.5f)) {
                                    Text(
                                        text = if (ru) "Игровые термины и подсказки" else "In-Game Term Tooltips",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = FypColors.Gold,
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    effectiveChar.dictionary.forEach { term ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = term.name,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = FypColors.TextPrimary,
                                            )
                                            if (showBeta && term.isBetaNew) {
                                                BetaMiniBadge(ru = ru)
                                            }
                                        }
                                        Text(
                                            text = term.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = FypColors.TextSecondary,
                                        )
                                        Spacer(Modifier.height(8.dp))
                                    }
                                }
                            }
                        }

                        // Full Verbatim Constellations C1-C6
                        if (effectiveChar.constellations.isNotEmpty()) {
                            item {
                                Text(
                                    text = if (ru) "Созвездия" else "Constellations",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = FypColors.TextPrimary,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                            items(effectiveChar.constellations.sortedBy { it.index }) { con ->
                                val highlightBeta = showBeta && con.isBetaNew
                                FypCard(
                                    borderColor = if (highlightBeta) FypColors.SemWarn.copy(alpha = 0.65f) else FypColors.BorderFrame,
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "C${con.index} — ${con.name}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (highlightBeta) FypColors.SemWarn else FypColors.Gold,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (highlightBeta) {
                                            Spacer(Modifier.width(6.dp))
                                            BetaMiniBadge(ru = ru)
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = con.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = FypColors.TextSecondary,
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        // Tab 3: Прокачка (Ascension & Talent materials + deep link into Calculator)
                        item {
                            FypCard {
                                Text(
                                    text = if (ru) "Материалы возвышения и талантов" else "Ascension & Talent Materials",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = FypColors.Gold,
                                )
                                Spacer(Modifier.height(8.dp))
                                val matIds = remember(effectiveChar) {
                                    val set = linkedSetOf<String>()
                                    effectiveChar.ascensionCosts.forEach { st -> set.addAll(st.items.keys) }
                                    effectiveChar.talentCosts.forEach { tc -> set.addAll(tc.items.keys) }
                                    set.toList()
                                }
                                if (matIds.isEmpty()) {
                                    Text(
                                        text = if (ru) "Список материалов пока недоступен." else "Material requirements not available yet.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = FypColors.TextSecondary,
                                    )
                                } else {
                                    matIds.forEach { mid ->
                                        val m = dataset.materials[mid]
                                        if (m != null) {
                                            val linkedBoss = remember(m.id, dataset.bosses) { dataset.findBossByMaterialId(m.id) }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable { inspectedMaterial = m }
                                                    .padding(vertical = 5.dp, horizontal = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                RarityPortrait(m.iconUrl, m.rarity, m.localizedName(lang), size = 36.dp)
                                                Spacer(Modifier.width(10.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        m.localizedName(lang),
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = FypColors.TextPrimary,
                                                    )
                                                    val daysStr = TodayDungeonResolver.formatDaysShort(m.days, lang)
                                                    if (linkedBoss != null) {
                                                        Text(
                                                            text = linkedBoss.localizedName(lang),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = FypColors.Gold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    } else if (daysStr.isNotBlank()) {
                                                        val shortDungeon = TodayDungeonResolver.cleanDungeonName(m.localizedDungeon(lang))
                                                        Text(
                                                            text = if (shortDungeon.isNotBlank()) "$daysStr · $shortDungeon" else daysStr,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = FypColors.Gold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                }
                                                if (linkedBoss != null) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.ChevronRight,
                                                        contentDescription = null,
                                                        tint = FypColors.GoldMuted,
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                                FypParchmentButton(
                                    text = if (ru) "Рассчитать прокачку" else "Open in Calculator",
                                    icon = Icons.Rounded.Calculate,
                                    onClick = onOpenCalculator,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    inspectedMaterial?.let { mat ->
        MaterialSourceModal(
            material = mat,
            dataset = dataset,
            accountOwned = accountStock[mat.id],
            serverDay = serverDay,
            lang = lang,
            onDismiss = { inspectedMaterial = null },
            onOpenBoss = onOpenBoss,
        )
    }

    previewCopyText?.let { (title, text) ->
        FypGameModal(
            title = title,
            subtitle = if (ru) "Предпросмотр текста" else "Plain-text copy preview",
            onDismiss = { previewCopyText = null },
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall.tnum(),
                color = FypColors.TextPrimary,
            )
            Spacer(Modifier.height(12.dp))
            FypParchmentButton(
                text = if (ru) "Скопировать" else "Copy",
                icon = Icons.Rounded.ContentCopy,
                onClick = {
                    ExternalLinksHelper.copyToClipboard(context, title, text)
                    onToast(if (ru) "Скопировано в буфер" else "Copied to clipboard")
                    previewCopyText = null
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun StatMiniCell(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = FypColors.TextMuted, maxLines = 1)
        Text(value, style = MaterialTheme.typography.titleSmall.tnum(), color = FypColors.TextPrimary, maxLines = 1)
    }
}

@Composable
private fun GuideTextCard(title: String, body: String) {
    FypCard {
        Text(title, style = MaterialTheme.typography.titleSmall, color = FypColors.Gold)
        Spacer(Modifier.height(4.dp))
        Text(body, style = MaterialTheme.typography.bodySmall, color = FypColors.TextSecondary)
    }
}

@Composable
private fun WeaponDetailView(
    weapon: WeaponRecord,
    dataset: LoadedDataset,
    lang: String,
    onBack: () -> Unit,
    onOpenCalculator: () -> Unit,
    onToast: (String) -> Unit,
) {
    val context = LocalContext.current
    val ru = lang == "ru"
    val buttons = remember(weapon, lang) { LlmCopyFormatter.weaponButtons(weapon, lang) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = FypColors.TextPrimary)
            }
            RarityPortrait(weapon.iconUrl, weapon.rarity, weapon.name, size = 46.dp)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    weapon.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = FypColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val sub = if (weapon.subStatName.isNotBlank()) " · ${weapon.subStatName} ${weapon.subStatValue90}" else ""
                Text(
                    text = "${weapon.rarity}★ · ${LlmCopyFormatter.localizeWeaponType(weapon.weaponType, ru)} · ${if (ru) "Баз. АТК" else "Base ATK"} ${weapon.baseAtk90}$sub",
                    style = MaterialTheme.typography.bodySmall.tnum(),
                    color = FypColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                FypCard {
                    Text(
                        text = if (ru) "Скопировать" else "Copy",
                        style = MaterialTheme.typography.titleSmall,
                        color = FypColors.Gold,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        buttons.forEach { btn ->
                            FypParchmentButton(
                                text = btn.label(lang),
                                icon = Icons.Rounded.ContentCopy,
                                onClick = {
                                    ExternalLinksHelper.copyToClipboard(context, weapon.name, btn.content)
                                    onToast(if (ru) "Скопировано: ${btn.label(lang)}" else "Copied: ${btn.label(lang)}")
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    FypOutlinedButton(
                        text = if (ru) "Рассчитать прокачку" else "Calculate Upgrade",
                        icon = Icons.Rounded.Calculate,
                        onClick = onOpenCalculator,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            if (weapon.passiveName.isNotBlank() || weapon.passiveR1R5.isNotBlank()) {
                item {
                    FypCard {
                        Text(weapon.passiveName.ifBlank { if (ru) "Пассивный эффект" else "Passive" }, style = MaterialTheme.typography.titleSmall, color = FypColors.Gold)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = weapon.passiveR1R5.ifBlank { weapon.passiveR1 },
                            style = MaterialTheme.typography.bodySmall,
                            color = FypColors.TextSecondary,
                        )
                    }
                }
            }

            val ascMats = weapon.ascensionCosts.flatMap { it.items.keys }.distinct().mapNotNull { dataset.materials[it] }
            if (ascMats.isNotEmpty()) {
                item {
                    FypCard {
                        Text(if (ru) "Материалы возвышения" else "Ascension Materials", style = MaterialTheme.typography.titleSmall, color = FypColors.Gold)
                        Spacer(Modifier.height(8.dp))
                        ascMats.forEach { m ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RarityPortrait(m.iconUrl, m.rarity, m.localizedName(lang), size = 34.dp)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(m.localizedName(lang), style = MaterialTheme.typography.bodyMedium, color = FypColors.TextPrimary)
                                    val days = TodayDungeonResolver.formatDaysShort(m.days, lang)
                                    if (days.isNotBlank()) {
                                        val shortD = TodayDungeonResolver.cleanDungeonName(m.localizedDungeon(lang))
                                        Text(
                                            text = if (shortD.isNotBlank()) "$days · $shortD" else days,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = FypColors.Gold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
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
}

@Composable
private fun BossDetailView(
    boss: BossGuideRecord,
    dataset: LoadedDataset,
    traveler: TravelerProfileEntity,
    lang: String,
    showBeta: Boolean,
    browserMode: String,
    onBack: () -> Unit,
    onSelectCharacter: (String) -> Unit,
) {
    val context = LocalContext.current
    val ru = lang == "ru"
    val charsMap = remember(dataset, lang, showBeta, traveler.twin) {
        filterSelectedTravelerTwin(dataset.characters(lang, showBeta), traveler).associateBy { it.id }
    }
    val regionLabel = boss.localizedRegion(lang)
    val immuneSet = remember(boss.immunities) { boss.immunities.map { it.lowercase() }.toSet() }
    val dropMats = remember(boss.dropMaterialIds, dataset.materials) {
        boss.dropMaterialIds.mapNotNull { dataset.materials[it] }
    }
    val linkedChars = remember(boss.characterIds, charsMap) {
        boss.characterIds.mapNotNull { charsMap[it] }
    }
    val wikiUrl = boss.localizedWikiUrl(lang).ifBlank {
        "https://genshin-impact.fandom.com/wiki/Special:Search?query=${android.net.Uri.encode(boss.nameEn)}"
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = FypColors.TextPrimary)
            }
            RarityPortrait(
                imageUrl = boss.iconUrl,
                rarity = if (boss.category == "weekly") 5 else if (boss.category == "legend") 4 else 3,
                contentDescription = boss.localizedName(lang),
                size = 46.dp,
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = boss.localizedName(lang),
                    style = MaterialTheme.typography.titleMedium,
                    color = FypColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val cat = when (boss.category) {
                    "weekly" -> if (ru) "Еженедельный босс" else "Weekly Boss"
                    "legend" -> if (ru) "Местная легенда" else "Local Legend"
                    else -> if (ru) "Мировой босс" else "World Boss"
                }
                Text(
                    text = if (regionLabel.isNotBlank()) "$cat · $regionLabel" else cat,
                    style = MaterialTheme.typography.bodySmall,
                    color = FypColors.Gold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // 1. Resistances & True Immunities
            if (boss.resistances.isNotEmpty() || boss.immunities.isNotEmpty()) {
                item {
                    FypCard {
                        Text(
                            text = if (ru) "Сопротивления и иммунитеты" else "Resistances & Immunities",
                            style = MaterialTheme.typography.titleSmall,
                            color = FypColors.Gold,
                        )
                        if (boss.immunities.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            val immNames = boss.immunities.joinToString(", ") { el ->
                                if (el.equals("Physical", true)) (if (ru) "Физ." else "Physical")
                                else LlmCopyFormatter.localizeElement(el, ru)
                            }
                            Text(
                                text = if (ru) "Иммунитет (не пробивается срезом): $immNames" else "Immune (cannot be shredded): $immNames",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = FypColors.SemDanger,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        val orderedElements = listOf("Pyro", "Hydro", "Anemo", "Electro", "Dendro", "Cryo", "Geo", "Physical")
                        val displayElements = orderedElements.filter { el ->
                            boss.resistances.containsKey(el) || immuneSet.contains(el.lowercase())
                        }.ifEmpty { boss.resistances.keys.toList() }

                        displayElements.chunked(4).forEach { row ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                row.forEach { el ->
                                    val isImmune = immuneSet.contains(el.lowercase())
                                    val pct = boss.resistances[el] ?: 10
                                    val color = when {
                                        isImmune -> FypColors.SemDanger
                                        pct >= 50 -> FypColors.SemDanger
                                        pct < 10 -> FypColors.SemOk
                                        else -> FypColors.TextPrimary
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Text(
                                            text = if (el == "Physical") (if (ru) "Физ." else "Phys") else LlmCopyFormatter.localizeElement(el, ru),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = FypColors.TextMuted,
                                            maxLines = 1,
                                        )
                                        Text(
                                            text = if (isImmune) (if (ru) "Иммунитет" else "Immune") else "$pct%",
                                            style = if (isImmune) {
                                                MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                                            } else {
                                                MaterialTheme.typography.labelLarge.tnum()
                                            },
                                            color = color,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Drops (shown for ALL Weekly Bosses & World Bosses!)
            if (dropMats.isNotEmpty()) {
                item {
                    FypCard {
                        Text(
                            text = if (ru) "Выпадающие материалы" else "Material Drops",
                            style = MaterialTheme.typography.titleSmall,
                            color = FypColors.Gold,
                        )
                        Spacer(Modifier.height(8.dp))
                        // Highlight signature weekly/boss drops as clean rows; gems compactly below
                        val primaryDrops = dropMats.filter { it.category == "weekly" || it.category == "boss" }
                        val gemDrops = dropMats.filter { it.category == "gem" }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            primaryDrops.forEach { mat ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RarityPortrait(mat.iconUrl, mat.rarity, mat.localizedName(lang), size = 36.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = mat.localizedName(lang),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = FypColors.TextPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (gemDrops.isNotEmpty()) {
                                Spacer(Modifier.height(2.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    gemDrops.forEach { gem ->
                                        RarityPortrait(gem.iconUrl, gem.rarity, gem.localizedName(lang), size = 34.dp)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Characters Using Drops
            if (linkedChars.isNotEmpty()) {
                item {
                    FypCard {
                        Text(
                            text = if (ru) "Кому нужны материалы" else "Characters Using Drops",
                            style = MaterialTheme.typography.titleSmall,
                            color = FypColors.Gold,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            linkedChars.forEach { ch ->
                                val disp = resolveArchiveCharName(ch, traveler, ru)
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .width(58.dp)
                                        .clickable { onSelectCharacter(ch.id) },
                                ) {
                                    RarityPortrait(ch.iconUrl, ch.rarity, disp, element = ch.element, size = 48.dp)
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = disp,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = FypColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Official Description
            if (boss.localizedDesc(lang).isNotBlank()) {
                item { GuideTextCard(if (ru) "Описание" else "Description", boss.localizedDesc(lang)) }
            }

            // 5. Open on Wiki button (clean, zero broken auto-parsed combat mechanics)
            item {
                FypParchmentButton(
                    text = if (ru) "Открыть на Wiki" else "Open on Wiki",
                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                    onClick = { ExternalLinksHelper.openUrl(context, wikiUrl, browserMode) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
