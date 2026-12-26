package com.sirezhakrutoi.fyp.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.sirezhakrutoi.fyp.data.local.TravelerProfileEntity
import com.sirezhakrutoi.fyp.data.model.ArtifactSetRecord
import com.sirezhakrutoi.fyp.data.model.CharacterRecord
import com.sirezhakrutoi.fyp.data.model.KqmArtifactSetItem
import com.sirezhakrutoi.fyp.data.model.KqmBuild
import com.sirezhakrutoi.fyp.data.model.KqmGraphic
import com.sirezhakrutoi.fyp.data.model.KqmGuideRecord
import com.sirezhakrutoi.fyp.data.model.KqmNamedItem
import com.sirezhakrutoi.fyp.data.model.KqmRotation
import com.sirezhakrutoi.fyp.data.model.KqmStatBuild
import com.sirezhakrutoi.fyp.data.model.KqmTeamItem
import com.sirezhakrutoi.fyp.data.model.KqmTeamSlot
import com.sirezhakrutoi.fyp.data.model.KqmWeaponItem
import com.sirezhakrutoi.fyp.data.model.LoadedDataset
import com.sirezhakrutoi.fyp.data.model.WeaponRecord
import com.sirezhakrutoi.fyp.domain.ExternalLinksHelper
import com.sirezhakrutoi.fyp.domain.KqmGuideFormatter
import com.sirezhakrutoi.fyp.ui.components.FypCard
import com.sirezhakrutoi.fyp.ui.components.FypOutlinedButton
import com.sirezhakrutoi.fyp.ui.components.FypParchmentButton
import com.sirezhakrutoi.fyp.ui.components.RarityPortrait
import com.sirezhakrutoi.fyp.ui.theme.FypColors
import com.sirezhakrutoi.fyp.ui.theme.FypDimens
import com.sirezhakrutoi.fyp.ui.theme.tnum
import kotlinx.coroutines.launch

/**
 * Completely redesigned Archive "KQM Guide" tab:
 *  - Compact top strip with version + direct KQM link
 *  - Multi-build switcher (for characters like Venti, Keqing, Raiden, Diluc, Hydro Traveler)
 *  - Visual 2-second TL;DR summary card (best weapon, best artifact set(s), main stats, ER/talents)
 *  - Smooth section jump navigation bar (Stats / Sets / Weapons / Teams / Graphics / Overview)
 *  - Element-accented visual slot cards, dual-icon 2+2 sets, multi-weapon grouped cards,
 *    4-avatar clickable teams with cleanly separated rotations & footnotes, and fullscreen zoomable graphics
 *  - Clean Extended-only (infographic + full-guide CTA) and Pending ("guide in progress") states
 */
@Composable
fun KqmGuideTab(
    character: CharacterRecord,
    displayName: String,
    guide: KqmGuideRecord?,
    dataset: LoadedDataset,
    traveler: TravelerProfileEntity,
    lang: String,
    showBeta: Boolean,
    browserMode: String,
    onSelectCharacter: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ru = lang == "ru"
    val elementAccent = remember(character.element) { FypColors.elementColor(character.element) }

    // Hoisted UI state keyed on character.id so scrolling or Flow updates never reset user state
    var selectedBuildIdx by remember(character.id) { mutableIntStateOf(0) }
    var expandedKeys by remember(character.id) { mutableStateOf(emptySet<String>()) }
    var zoomedGraphic by remember(character.id) { mutableStateOf<KqmGraphic?>(null) }
    val listState = rememberLazyListState()

    fun toggleExpanded(key: String) {
        expandedKeys = if (key in expandedKeys) expandedKeys - key else expandedKeys + key
    }

    // State 1: Fresh / Pending character with no published KQM guide yet
    if (guide == null) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 28.dp),
        ) {
            item {
                KqmPendingGuideCard(
                    characterName = displayName,
                    elementAccent = elementAccent,
                    ru = ru,
                    onOpenKqm = { ExternalLinksHelper.openUrl(context, "https://keqingmains.com/", browserMode) },
                )
            }
        }
        return
    }

    val graphics = remember(guide) {
        if (guide.graphics.isNotEmpty()) {
            guide.graphics
        } else if (!guide.infographicUrl.isNullOrBlank()) {
            listOf(KqmGraphic(url = guide.infographicUrl, caption = if (ru) "Инфографика" else "Infographic", kind = "infographic"))
        } else {
            emptyList()
        }
    }

    // State 2: Extended-only character (Anemo/Geo/Electro Traveler, Xinyan) -> infographic(s) + full-guide card
    if (guide.guideType == "extended_only") {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                KqmTopMetaBar(
                    guide = guide,
                    elementAccent = elementAccent,
                    ru = ru,
                    onOpenOriginal = { ExternalLinksHelper.openUrl(context, guide.url, browserMode) },
                )
            }
            if (graphics.isNotEmpty()) {
                item {
                    KqmGraphicsSection(
                        graphics = graphics,
                        elementAccent = elementAccent,
                        ru = ru,
                        onOpenZoom = { zoomedGraphic = it },
                    )
                }
            }
            item {
                FypCard(borderColor = elementAccent.copy(alpha = 0.42f)) {
                    Text(
                        text = if (ru) "Опубликован только расширенный гайд" else "Extended Guide Only",
                        style = MaterialTheme.typography.titleSmall,
                        color = FypColors.TextPrimary,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (ru) {
                            "Для «$displayName» на KeqingMains нет краткого Quick Guide — доступен подробный расширенный гайд на сайте."
                        } else {
                            "KeqingMains does not have a Quick Guide for $displayName yet — you can browse the infographic above or open the full Extended Guide."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = FypColors.TextSecondary,
                    )
                    Spacer(Modifier.height(12.dp))
                    FypParchmentButton(
                        text = if (ru) "Открыть полный гайд на KQM" else "Open Full Guide on KQM",
                        icon = Icons.AutoMirrored.Rounded.OpenInNew,
                        onClick = { ExternalLinksHelper.openUrl(context, guide.url, browserMode) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        zoomedGraphic?.let { gr ->
            KqmZoomableImageLightbox(
                graphic = gr,
                ru = ru,
                onDismiss = { zoomedGraphic = null },
                onOpenBrowser = { ExternalLinksHelper.openUrl(context, gr.url, browserMode) },
            )
        }
        return
    }

    // State 3: Full Quick Guide (single-build or multi-build)
    val builds = remember(guide) { KqmGuideFormatter.effectiveBuilds(guide) }
    val safeBuildIdx = selectedBuildIdx.coerceIn(0, (builds.size - 1).coerceAtLeast(0))
    val activeBuild: KqmBuild? = builds.getOrNull(safeBuildIdx)

    val weaponsById = remember(dataset, lang, showBeta) { dataset.weapons(lang, true).associateBy { it.id } }
    val charsById = remember(dataset, lang, showBeta) { dataset.characters(lang, true).associateBy { it.id } }

    val effectiveErItems = remember(activeBuild, guide) {
        val buildEr = activeBuild?.erItems.orEmpty()
        if (buildEr.isNotEmpty()) buildEr else guide.erItems
    }
    val effectiveErNotes = remember(activeBuild, guide) {
        val buildNotes = activeBuild?.erNotes.orEmpty()
        buildNotes.ifBlank { guide.erNotes }
    }

    val hasStats = (activeBuild?.statBuilds?.isNotEmpty() == true) || effectiveErItems.isNotEmpty()
    val hasSets = activeBuild?.artifactSets?.isNotEmpty() == true
    val hasWeapons = activeBuild?.weapons?.isNotEmpty() == true
    val hasTeams = activeBuild?.teams?.isNotEmpty() == true
    val hasGraphics = graphics.isNotEmpty()
    val hasOverview = guide.talentPriority.isNotBlank() ||
        guide.pros.isNotEmpty() ||
        guide.cons.isNotEmpty() ||
        guide.playstyles.isNotEmpty() ||
        guide.combosList.isNotEmpty() ||
        guide.constellationsList.isNotEmpty() ||
        guide.extraSections.isNotEmpty()

    val rawSectionsFallback = guide.fallbackTier == 2 && activeBuild == null && guide.rawSections.isNotEmpty()
    val sectionLabels = remember(hasStats, hasSets, hasWeapons, hasTeams, hasGraphics, hasOverview, ru) {
        buildList {
            if (hasStats) add(if (ru) "Статы" else "Stats")
            if (hasSets) add(if (ru) "Сеты" else "Sets")
            if (hasWeapons) add(if (ru) "Оружие" else "Weapons")
            if (hasTeams) add(if (ru) "Отряды" else "Teams")
            if (hasGraphics) add(if (ru) "Графика" else "Charts")
            if (hasOverview) add(if (ru) "Обзор" else "Overview")
        }
    }
    val showJumpBar = sectionLabels.size >= 2

    // Compute exact LazyColumn item indices for instant section jump navigation
    val jumpEntries = remember(builds.size, activeBuild != null, showJumpBar, sectionLabels) {
        var nextIdx = 1 // 0 = TopMetaBar
        if (builds.size > 1) nextIdx++ // Multi-build switcher
        if (activeBuild != null) nextIdx++ // Quick visual summary card
        if (showJumpBar) nextIdx++ // Jump bar itself
        sectionLabels.mapIndexed { offset, label -> label to (nextIdx + offset) }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // 0. Compact top meta strip + original KQM link
        item(key = "meta") {
            KqmTopMetaBar(
                guide = guide,
                elementAccent = elementAccent,
                ru = ru,
                onOpenOriginal = { ExternalLinksHelper.openUrl(context, guide.url, browserMode) },
            )
        }

        // 1 (optional). Multi-Build Switcher (Venti, Keqing 6.6, Raiden, Diluc, etc.)
        if (builds.size > 1) {
            item(key = "build_switcher") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (ru) "Сборка / роль" else "Build / Playstyle",
                        style = MaterialTheme.typography.labelSmall,
                        color = FypColors.TextMuted,
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(builds) { idx, b ->
                            val selected = idx == safeBuildIdx
                            val label = b.name.ifBlank { if (ru) "Основная" else "General" }
                            Surface(
                                shape = RoundedCornerShape(FypDimens.RadiusControl),
                                color = if (selected) elementAccent.copy(alpha = 0.22f) else FypColors.Surface,
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (selected) elementAccent else FypColors.BorderFrame,
                                ),
                                modifier = Modifier
                                    .heightIn(min = 38.dp)
                                    .clip(RoundedCornerShape(FypDimens.RadiusControl))
                                    .clickable { selectedBuildIdx = idx },
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        ),
                                        color = if (selected) FypColors.TextPrimary else FypColors.TextSecondary,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2 (optional). Instant Visual TL;DR Summary Card
        if (activeBuild != null) {
            item(key = "summary_$safeBuildIdx") {
                KqmQuickSummaryCard(
                    build = activeBuild,
                    erItems = effectiveErItems,
                    elementAccent = elementAccent,
                    dataset = dataset,
                    weaponsById = weaponsById,
                    lang = lang,
                    ru = ru,
                )
            }
        }

        // 3 (optional). Quick Section Navigation Bar
        if (showJumpBar) {
            item(key = "jump_bar") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    itemsIndexed(jumpEntries) { _, (label, targetIndex) ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = FypColors.SurfaceRaised,
                            border = BorderStroke(1.dp, FypColors.BorderSubtle),
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    scope.launch { listState.animateScrollToItem(targetIndex) }
                                },
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = FypColors.TextPrimary,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Artifact Stats & ER Requirements
        if (hasStats) {
            item(key = "stats_$safeBuildIdx") {
                KqmStatsSection(
                    statBuilds = activeBuild?.statBuilds.orEmpty(),
                    erItems = effectiveErItems,
                    erNotes = effectiveErNotes,
                    elementAccent = elementAccent,
                    ru = ru,
                    expandedKeys = expandedKeys,
                    keyPrefix = "b${safeBuildIdx}_stat",
                    onToggleExpand = ::toggleExpanded,
                )
            }
        }

        // 5. Artifact Sets (single icon 4pc & dual side-by-side icons 2+2)
        if (hasSets) {
            item(key = "sets_$safeBuildIdx") {
                KqmArtifactSetsSection(
                    items = activeBuild?.artifactSets.orEmpty(),
                    dataset = dataset,
                    elementAccent = elementAccent,
                    lang = lang,
                    ru = ru,
                    expandedKeys = expandedKeys,
                    keyPrefix = "b${safeBuildIdx}_art",
                    onToggleExpand = ::toggleExpanded,
                )
            }
        }

        // 6. Weapons (single & grouped multi-weapon visual rows)
        if (hasWeapons) {
            item(key = "weapons_$safeBuildIdx") {
                KqmWeaponsSection(
                    items = activeBuild?.weapons.orEmpty(),
                    weaponsById = weaponsById,
                    elementAccent = elementAccent,
                    ru = ru,
                    expandedKeys = expandedKeys,
                    keyPrefix = "b${safeBuildIdx}_weap",
                    onToggleExpand = ::toggleExpanded,
                )
            }
        }

        // 7. Teams & Rotations (4 clickable avatars + clean rotation strip + separated footnotes)
        if (hasTeams) {
            item(key = "teams_$safeBuildIdx") {
                KqmTeamsSection(
                    teams = activeBuild?.teams.orEmpty(),
                    charsById = charsById,
                    traveler = traveler,
                    elementAccent = elementAccent,
                    ru = ru,
                    expandedKeys = expandedKeys,
                    keyPrefix = "b${safeBuildIdx}_team",
                    onToggleExpand = ::toggleExpanded,
                    onSelectCharacter = onSelectCharacter,
                )
            }
        }

        // 8. Infographics & Charts (tap for fullscreen zoomable lightbox)
        if (hasGraphics) {
            item(key = "graphics") {
                KqmGraphicsSection(
                    graphics = graphics,
                    elementAccent = elementAccent,
                    ru = ru,
                    onOpenZoom = { zoomedGraphic = it },
                )
            }
        }

        // 9. Overview, Talents, Combos, Constellations & Extra (collapsible theory)
        if (hasOverview) {
            item(key = "overview") {
                KqmOverviewSection(
                    guide = guide,
                    elementAccent = elementAccent,
                    ru = ru,
                    expandedKeys = expandedKeys,
                    onToggleExpand = ::toggleExpanded,
                )
            }
        }

        // Legacy Tier-2 raw section safety fallback
        if (rawSectionsFallback) {
            itemsIndexed(guide.rawSections) { ridx, sec ->
                KqmCollapsibleGroupCard(
                    title = sec.heading,
                    badge = null,
                    expanded = "raw_$ridx" in expandedKeys,
                    onToggle = { toggleExpanded("raw_$ridx") },
                ) {
                    Text(
                        text = sec.content,
                        style = MaterialTheme.typography.bodySmall,
                        color = FypColors.TextSecondary,
                    )
                }
            }
        }
    }

    zoomedGraphic?.let { gr ->
        KqmZoomableImageLightbox(
            graphic = gr,
            ru = ru,
            onDismiss = { zoomedGraphic = null },
            onOpenBrowser = { ExternalLinksHelper.openUrl(context, gr.url, browserMode) },
        )
    }
}

// =================================================================================================
// Top Meta Bar & Empty / Pending State
// =================================================================================================

@Composable
private fun KqmTopMetaBar(
    guide: KqmGuideRecord,
    elementAccent: Color,
    ru: Boolean,
    onOpenOriginal: () -> Unit,
) {
    val typeLabel = when (guide.guideType) {
        "extended_only" -> if (ru) "Расширенный гайд KQM" else "KQM Extended Guide"
        else -> if (ru) "Гайд KQM" else "KQM Quick Guide"
    }
    val metaLine = buildString {
        append(typeLabel)
        if (!guide.updatedVersion.isNullOrBlank()) {
            append(" · ")
            append(guide.updatedVersion)
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(FypColors.Surface)
            .border(1.dp, FypColors.BorderSubtle, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(26.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(elementAccent),
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = metaLine,
                    style = MaterialTheme.typography.labelLarge.tnum().copy(fontWeight = FontWeight.SemiBold),
                    color = FypColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (ru) "Пояснения KQM на английском · статы и предметы локализованы" else "Structured from KeqingMains",
                    style = MaterialTheme.typography.labelSmall,
                    color = FypColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = FypColors.SurfaceRaised,
            border = BorderStroke(1.dp, FypColors.BorderFrame),
            modifier = Modifier
                .heightIn(min = 36.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onOpenOriginal),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = if (ru) "На KQM" else "KQM",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = FypColors.Gold,
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null,
                    tint = FypColors.Gold,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
private fun KqmPendingGuideCard(
    characterName: String,
    elementAccent: Color,
    ru: Boolean,
    onOpenKqm: () -> Unit,
) {
    FypCard(
        borderColor = elementAccent.copy(alpha = 0.35f),
        padding = PaddingValues(18.dp),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(elementAccent.copy(alpha = 0.14f))
                .border(1.dp, elementAccent.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                contentDescription = null,
                tint = elementAccent,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = if (ru) "Гайд KQM ещё в работе" else "KQM Guide In Progress",
            style = MaterialTheme.typography.titleMedium,
            color = FypColors.TextPrimary,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (ru) {
                "Для «$characterName» гайд на KeqingMains пока не опубликован. Когда он выйдет, приложение подтянет его при следующем обновлении базы."
            } else {
                "No KeqingMains guide has been published for $characterName yet. Once released, sync the dataset to load it here."
            },
            style = MaterialTheme.typography.bodySmall,
            color = FypColors.TextSecondary,
        )
        Spacer(Modifier.height(14.dp))
        FypOutlinedButton(
            text = if (ru) "Проверить на KeqingMains" else "Check KeqingMains",
            icon = Icons.AutoMirrored.Rounded.OpenInNew,
            onClick = onOpenKqm,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

// =================================================================================================
// Visual TL;DR Summary Card (Reads at a Glance in 2 Seconds)
// =================================================================================================

@Composable
private fun KqmQuickSummaryCard(
    build: KqmBuild,
    erItems: List<KqmNamedItem>,
    elementAccent: Color,
    dataset: LoadedDataset,
    weaponsById: Map<String, WeaponRecord>,
    lang: String,
    ru: Boolean,
) {
    val topWeaponItem = build.weapons.firstOrNull { it.weaponIds.isNotEmpty() } ?: build.weapons.firstOrNull()
    val topWeapon = topWeaponItem?.weaponIds?.firstOrNull()?.let { weaponsById[it] }
    val topArtItem = build.artifactSets.firstOrNull { it.setIds.isNotEmpty() } ?: build.artifactSets.firstOrNull()
    val topArtSets = topArtItem?.setIds?.mapNotNull { dataset.artifactSetById(it) }.orEmpty()
    val firstStats = build.statBuilds.firstOrNull()
    val mainStatsLine = remember(firstStats, ru) { KqmGuideFormatter.compactMainStatsLine(firstStats, ru) }

    if (topWeaponItem == null && topArtItem == null && mainStatsLine.isBlank()) return

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FypDimens.RadiusCard),
        color = FypColors.Surface,
        border = BorderStroke(1.dp, elementAccent.copy(alpha = 0.42f)),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Subtle element top accent line
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(elementAccent.copy(alpha = 0.78f)),
            )
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (ru) "Быстрая выжимка" else "At a Glance",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = elementAccent,
                    )
                    if (build.name.isNotBlank()) {
                        Text(
                            text = build.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = FypColors.TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Best Weapon + Best Artifact Set side-by-side
                if (topWeaponItem != null || topArtItem != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (topWeaponItem != null) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(FypColors.SurfaceRaised)
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (topWeapon != null) {
                                    RarityPortrait(
                                        imageUrl = topWeapon.iconUrl,
                                        rarity = topWeapon.rarity,
                                        contentDescription = topWeapon.name,
                                        size = 36.dp,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (ru) "Топ оружие" else "Top Weapon",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = FypColors.TextMuted,
                                    )
                                    Text(
                                        text = topWeapon?.name ?: topWeaponItem.title,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = FypColors.TextPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        if (topArtItem != null) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(FypColors.SurfaceRaised)
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (topArtSets.isNotEmpty()) {
                                    KqmArtifactIconCluster(sets = topArtSets.take(2), compact = true)
                                    Spacer(Modifier.width(8.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    val badge = KqmGuideFormatter.localizePiecesBadge(topArtItem.piecesLabel, ru)
                                    Text(
                                        text = if (badge.isNotBlank()) {
                                            if (ru) "Топ сет · $badge" else "Top Set · $badge"
                                        } else {
                                            if (ru) "Топ сет" else "Top Set"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = FypColors.TextMuted,
                                    )
                                    val setTitle = if (topArtSets.isNotEmpty()) {
                                        topArtSets.take(2).joinToString(" + ") { it.localizedName(lang) }
                                    } else {
                                        topArtItem.title
                                    }
                                    Text(
                                        text = setTitle,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = FypColors.TextPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                // Compact Main Stats + ER highlight line
                if (mainStatsLine.isNotBlank() || erItems.isNotEmpty()) {
                    HorizontalDivider(color = FypColors.BorderSubtle)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (mainStatsLine.isNotBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (ru) "Мейнстаты: " else "Main stats: ",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = FypColors.TextMuted,
                                )
                                Text(
                                    text = mainStatsLine,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                    color = FypColors.TextPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        val firstEr = erItems.firstOrNull()
                        if (firstEr != null && firstEr.details.isNotBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (ru) "Ориентир ВЭ: " else "ER target: ",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = FypColors.TextMuted,
                                )
                                Text(
                                    text = "${firstEr.details} (${firstEr.title})",
                                    style = MaterialTheme.typography.labelMedium.tnum(),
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

// =================================================================================================
// Section Header Helper
// =================================================================================================

@Composable
private fun KqmSectionHeader(
    title: String,
    accent: Color,
    trailing: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(16.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accent),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = FypColors.TextPrimary,
            )
        }
        if (!trailing.isNullOrBlank()) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelSmall.tnum(),
                color = FypColors.TextMuted,
            )
        }
    }
}

// =================================================================================================
// 1. Artifact Stats & ER Section
// =================================================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KqmStatsSection(
    statBuilds: List<KqmStatBuild>,
    erItems: List<KqmNamedItem>,
    erNotes: String,
    elementAccent: Color,
    ru: Boolean,
    expandedKeys: Set<String>,
    keyPrefix: String,
    onToggleExpand: (String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        KqmSectionHeader(
            title = if (ru) "Статы артефактов" else "Artifact Stats",
            accent = elementAccent,
            trailing = if (statBuilds.size > 1) "${statBuilds.size} ${if (ru) "вар." else "builds"}" else null,
        )

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            statBuilds.forEachIndexed { idx, sb ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(FypDimens.RadiusCard))
                        .background(FypColors.Surface)
                        .border(1.dp, FypColors.BorderSubtle, RoundedCornerShape(FypDimens.RadiusCard))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (sb.label.isNotBlank()) {
                        Text(
                            text = sb.label,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = FypColors.Gold,
                        )
                    }

                    // 3-Column Visual Slot Cards (Sands / Goblet / Circlet)
                    if (sb.sands.isNotBlank() || sb.goblet.isNotBlank() || sb.circlet.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            KqmSlotTile(
                                slotName = if (ru) "Часы" else "Sands",
                                statValue = KqmGuideFormatter.localizeStatText(sb.sands.ifBlank { "—" }, ru),
                                icon = Icons.Rounded.Schedule,
                                accentColor = FypColors.Gold,
                                borderHighlight = false,
                                modifier = Modifier.weight(1f),
                            )
                            KqmSlotTile(
                                slotName = if (ru) "Кубок" else "Goblet",
                                statValue = KqmGuideFormatter.localizeStatText(sb.goblet.ifBlank { "—" }, ru),
                                icon = Icons.Rounded.EmojiEvents,
                                accentColor = elementAccent,
                                borderHighlight = true,
                                modifier = Modifier.weight(1f),
                            )
                            KqmSlotTile(
                                slotName = if (ru) "Корона" else "Circlet",
                                statValue = KqmGuideFormatter.localizeStatText(sb.circlet.ifBlank { "—" }, ru),
                                icon = Icons.Rounded.WorkspacePremium,
                                accentColor = FypColors.Gold,
                                borderHighlight = false,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    // Clean Readable Substat Priority Chain
                    val parsedSubs = remember(sb.substats, ru) {
                        KqmGuideFormatter.parseSubstatPriorityLines(sb.substats, ru)
                    }
                    if (parsedSubs.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(FypColors.SurfaceRaised)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = if (ru) "Приоритет сабстатов" else "Substat Priority",
                                style = MaterialTheme.typography.labelSmall,
                                color = FypColors.TextMuted,
                            )
                            parsedSubs.forEach { (prefix, steps) ->
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    if (prefix.isNotBlank()) {
                                        Text(
                                            text = prefix,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = FypColors.Gold,
                                        )
                                    }
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        steps.forEachIndexed { stepIdx, step ->
                                            Text(
                                                text = step,
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = if (stepIdx == 0) FontWeight.SemiBold else FontWeight.Normal,
                                                ),
                                                color = if (stepIdx == 0) FypColors.TextPrimary else FypColors.TextSecondary,
                                            )
                                            if (stepIdx < steps.lastIndex) {
                                                Text(
                                                    text = ">",
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                    color = FypColors.GoldMuted,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Collapsible Stat Notes
                    if (sb.notes.isNotBlank()) {
                        val noteKey = "${keyPrefix}_note_$idx"
                        KqmInlineDisclosure(
                            label = if (ru) "Пояснение к статам" else "Stat notes",
                            body = sb.notes,
                            expanded = noteKey in expandedKeys,
                            onToggle = { onToggleExpand(noteKey) },
                        )
                    }
                }
            }

            // ER Requirements Block
            if (erItems.isNotEmpty() || erNotes.isNotBlank()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(FypDimens.RadiusCard))
                        .background(FypColors.Surface)
                        .border(1.dp, FypColors.BorderSubtle, RoundedCornerShape(FypDimens.RadiusCard))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = if (ru) "Требования к восстановлению энергии (ВЭ)" else "ER Requirements",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = FypColors.Gold,
                    )
                    erItems.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(FypColors.SurfaceRaised)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.bodySmall,
                                color = FypColors.TextPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            if (item.details.isNotBlank()) {
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = item.details,
                                    style = MaterialTheme.typography.labelMedium.tnum().copy(fontWeight = FontWeight.SemiBold),
                                    color = FypColors.Gold,
                                    textAlign = TextAlign.End,
                                )
                            }
                        }
                    }
                    if (erNotes.isNotBlank()) {
                        val erKey = "${keyPrefix}_er_notes"
                        KqmInlineDisclosure(
                            label = if (ru) "Примечания по ВЭ" else "ER notes",
                            body = erNotes,
                            expanded = erKey in expandedKeys,
                            onToggle = { onToggleExpand(erKey) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KqmSlotTile(
    slotName: String,
    statValue: String,
    icon: ImageVector,
    accentColor: Color,
    borderHighlight: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(FypColors.SurfaceRaised)
            .border(
                width = 1.dp,
                color = if (borderHighlight) accentColor.copy(alpha = 0.45f) else FypColors.BorderSubtle,
                shape = RoundedCornerShape(10.dp),
            )
            .padding(horizontal = 9.dp, vertical = 9.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = slotName,
                style = MaterialTheme.typography.labelSmall,
                color = if (borderHighlight) accentColor else FypColors.TextMuted,
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = statValue,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.SemiBold,
                lineHeight = 16.sp,
            ),
            color = FypColors.TextPrimary,
        )
    }
}

// =================================================================================================
// 2. Artifact Sets Section (Single 4pc Icon & Side-by-Side Dual 2+2 Icons)
// =================================================================================================

@Composable
private fun KqmArtifactSetsSection(
    items: List<KqmArtifactSetItem>,
    dataset: LoadedDataset,
    elementAccent: Color,
    lang: String,
    ru: Boolean,
    expandedKeys: Set<String>,
    keyPrefix: String,
    onToggleExpand: (String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        KqmSectionHeader(
            title = if (ru) "Сеты артефактов" else "Artifact Sets",
            accent = elementAccent,
            trailing = "${items.size}",
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items.forEachIndexed { idx, item ->
                val matchedSets = remember(item.setIds, dataset) {
                    item.setIds.mapNotNull { dataset.artifactSetById(it) }
                }
                val key = "${keyPrefix}_$idx"
                val expanded = key in expandedKeys
                val hasDetails = item.details.isNotBlank()
                val piecesBadge = KqmGuideFormatter.localizePiecesBadge(item.piecesLabel, ru)
                val primaryTitle = when {
                    matchedSets.size >= 2 -> matchedSets.joinToString(" + ") { it.localizedName(lang) }
                    matchedSets.size == 1 -> matchedSets.first().localizedName(lang)
                    else -> item.title
                }
                val showOriginalNote = matchedSets.isNotEmpty() &&
                    (item.title.contains("(") || matchedSets.size == 1 && item.piecesLabel.contains("2"))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(FypColors.Surface)
                        .border(
                            width = 1.dp,
                            color = if (idx == 0) FypColors.GoldMuted.copy(alpha = 0.65f) else FypColors.BorderSubtle,
                            shape = RoundedCornerShape(10.dp),
                        )
                        .clickable(enabled = hasDetails) { onToggleExpand(key) }
                        .padding(11.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (matchedSets.isNotEmpty()) {
                            KqmArtifactIconCluster(sets = matchedSets, compact = false)
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(FypColors.SurfaceRaised)
                                    .border(1.dp, FypColors.BorderFrame, RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = piecesBadge.ifBlank { "2+2" },
                                    style = MaterialTheme.typography.labelSmall.tnum().copy(fontWeight = FontWeight.SemiBold),
                                    color = FypColors.Gold,
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (piecesBadge.isNotBlank()) {
                                    Text(
                                        text = piecesBadge,
                                        style = MaterialTheme.typography.labelSmall.tnum().copy(fontWeight = FontWeight.SemiBold),
                                        color = if (item.piecesLabel.contains("2")) elementAccent else FypColors.Gold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(
                                                (if (item.piecesLabel.contains("2")) elementAccent else FypColors.Gold).copy(alpha = 0.14f),
                                            )
                                            .padding(horizontal = 5.dp, vertical = 1.dp),
                                    )
                                }
                                if (idx == 0) {
                                    Text(
                                        text = if (ru) "Лучший выбор" else "Top Pick",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = FypColors.Gold,
                                    )
                                }
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = primaryTitle,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = FypColors.TextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (showOriginalNote && !item.title.equals(primaryTitle, ignoreCase = true)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = FypColors.TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (hasDetails) {
                            Icon(
                                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = FypColors.TextMuted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    AnimatedVisibility(visible = expanded && hasDetails) {
                        Column(modifier = Modifier.padding(top = 9.dp)) {
                            HorizontalDivider(color = FypColors.BorderSubtle)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = item.details,
                                style = MaterialTheme.typography.bodySmall,
                                color = FypColors.TextSecondary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KqmArtifactIconCluster(
    sets: List<ArtifactSetRecord>,
    compact: Boolean,
) {
    val iconSize = if (compact) 32.dp else 40.dp
    if (sets.size == 1) {
        val s = sets.first()
        RarityPortrait(
            imageUrl = s.iconUrl,
            rarity = s.maxRarity,
            contentDescription = s.nameEn,
            size = if (compact) 36.dp else 44.dp,
        )
    } else {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            sets.take(2).forEachIndexed { idx, s ->
                RarityPortrait(
                    imageUrl = s.iconUrl,
                    rarity = s.maxRarity,
                    contentDescription = s.nameEn,
                    size = iconSize,
                )
                if (idx == 0) {
                    Text(
                        text = "+",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = FypColors.GoldMuted,
                    )
                }
            }
            if (!compact && sets.size > 2) {
                Text(
                    text = "+${sets.size - 2}",
                    style = MaterialTheme.typography.labelSmall.tnum(),
                    color = FypColors.TextMuted,
                    modifier = Modifier.padding(start = 2.dp),
                )
            }
        }
    }
}

// =================================================================================================
// 3. Weapons Section (Single & Grouped Multi-Weapon Visual Rows)
// =================================================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KqmWeaponsSection(
    items: List<KqmWeaponItem>,
    weaponsById: Map<String, WeaponRecord>,
    elementAccent: Color,
    ru: Boolean,
    expandedKeys: Set<String>,
    keyPrefix: String,
    onToggleExpand: (String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        KqmSectionHeader(
            title = if (ru) "Рекомендуемое оружие" else "Weapons",
            accent = elementAccent,
            trailing = "${items.size}",
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items.forEachIndexed { idx, item ->
                val matchedWeapons = remember(item.weaponIds, weaponsById) {
                    item.weaponIds.mapNotNull { weaponsById[it] }
                }
                val key = "${keyPrefix}_$idx"
                val expanded = key in expandedKeys
                val hasDetails = item.details.isNotBlank()

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(FypColors.Surface)
                        .border(
                            width = 1.dp,
                            color = if (idx == 0) FypColors.GoldMuted.copy(alpha = 0.65f) else FypColors.BorderSubtle,
                            shape = RoundedCornerShape(10.dp),
                        )
                        .clickable(enabled = hasDetails) { onToggleExpand(key) }
                        .padding(11.dp),
                ) {
                    when {
                        // Single matched weapon: rich row with icon, localized name & substat meta
                        matchedWeapons.size == 1 -> {
                            val w = matchedWeapons.first()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RarityPortrait(
                                    imageUrl = w.iconUrl,
                                    rarity = w.rarity,
                                    contentDescription = w.name,
                                    size = 44.dp,
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = w.name,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = FypColors.TextPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val metaParts = buildList {
                                        add("${w.rarity}★")
                                        if (w.subStatName.isNotBlank()) {
                                            val sub = if (w.subStatValue90.isNotBlank()) "${w.subStatName} ${w.subStatValue90}" else w.subStatName
                                            add(sub)
                                        }
                                    }
                                    Text(
                                        text = metaParts.joinToString(" · "),
                                        style = MaterialTheme.typography.labelSmall.tnum(),
                                        color = if (w.rarity >= 5) FypColors.Gold else FypColors.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (hasDetails) {
                                    Icon(
                                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        tint = FypColors.TextMuted,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }

                        // Grouped multiple weapons: display ALL matched weapon icons + localized names cleanly!
                        matchedWeapons.size >= 2 -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        matchedWeapons.forEach { w ->
                                            Row(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(FypColors.SurfaceRaised)
                                                    .border(1.dp, FypColors.BorderSubtle, RoundedCornerShape(8.dp))
                                                    .padding(horizontal = 7.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                RarityPortrait(
                                                    imageUrl = w.iconUrl,
                                                    rarity = w.rarity,
                                                    contentDescription = w.name,
                                                    size = 30.dp,
                                                )
                                                Spacer(Modifier.width(7.dp))
                                                Column {
                                                    Text(
                                                        text = w.name,
                                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                                        color = FypColors.TextPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Text(
                                                        text = "${w.rarity}★",
                                                        style = MaterialTheme.typography.labelSmall.tnum(),
                                                        color = if (w.rarity >= 5) FypColors.Gold else FypColors.TextMuted,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                if (hasDetails) {
                                    Icon(
                                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        tint = FypColors.TextMuted,
                                        modifier = Modifier
                                            .padding(start = 4.dp, top = 4.dp)
                                            .size(18.dp),
                                    )
                                }
                            }
                        }

                        // Generic bucket row (e.g. "5★ CRIT Swords", "Other ER Bows")
                        else -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(FypColors.SurfaceRaised)
                                        .border(1.dp, FypColors.BorderFrame, RoundedCornerShape(8.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "${idx + 1}",
                                        style = MaterialTheme.typography.labelSmall.tnum().copy(fontWeight = FontWeight.SemiBold),
                                        color = FypColors.Gold,
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = FypColors.TextPrimary,
                                    modifier = Modifier.weight(1f),
                                )
                                if (hasDetails) {
                                    Icon(
                                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        tint = FypColors.TextMuted,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = expanded && hasDetails) {
                        Column(modifier = Modifier.padding(top = 9.dp)) {
                            HorizontalDivider(color = FypColors.BorderSubtle)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = item.details,
                                style = MaterialTheme.typography.bodySmall,
                                color = FypColors.TextSecondary,
                            )
                        }
                    }
                }
            }
        }
    }
}

// =================================================================================================
// 4. Teams & Rotations Section (4 Clickable Avatars + Clean Rotation Strip + Separated Footnotes)
// =================================================================================================

@Composable
private fun KqmTeamsSection(
    teams: List<KqmTeamItem>,
    charsById: Map<String, CharacterRecord>,
    traveler: TravelerProfileEntity,
    elementAccent: Color,
    ru: Boolean,
    expandedKeys: Set<String>,
    keyPrefix: String,
    onToggleExpand: (String) -> Unit,
    onSelectCharacter: (String) -> Unit,
) {
    val realTeams = remember(teams) { teams.filter { !it.isTemplate } }
    val templateTeams = remember(teams) { teams.filter { it.isTemplate } }
    val primaryList = if (realTeams.isNotEmpty()) realTeams else templateTeams
    val secondaryTemplates = if (realTeams.isNotEmpty()) templateTeams else emptyList()
    val templatesToggleKey = "${keyPrefix}_show_templates"

    Column(modifier = Modifier.fillMaxWidth()) {
        KqmSectionHeader(
            title = if (ru) "Отряды и ротации" else "Teams & Rotations",
            accent = elementAccent,
            trailing = "${primaryList.size}",
        )
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            primaryList.forEachIndexed { idx, team ->
                KqmTeamCard(
                    team = team,
                    charsById = charsById,
                    traveler = traveler,
                    elementAccent = elementAccent,
                    ru = ru,
                    notesExpanded = "${keyPrefix}_notes_$idx" in expandedKeys,
                    onToggleNotes = { onToggleExpand("${keyPrefix}_notes_$idx") },
                    onSelectCharacter = onSelectCharacter,
                )
            }

            if (secondaryTemplates.isNotEmpty()) {
                val showTemplates = templatesToggleKey in expandedKeys
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = FypColors.Surface,
                    border = BorderStroke(1.dp, FypColors.BorderSubtle),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 36.dp)
                                .clickable { onToggleExpand(templatesToggleKey) },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (ru) "Шаблоны архетипов (${secondaryTemplates.size})" else "Archetype Templates (${secondaryTemplates.size})",
                                style = MaterialTheme.typography.labelLarge.tnum(),
                                color = FypColors.TextSecondary,
                            )
                            Icon(
                                imageVector = if (showTemplates) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = FypColors.TextMuted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        AnimatedVisibility(visible = showTemplates) {
                            Column(
                                modifier = Modifier.padding(top = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                secondaryTemplates.forEachIndexed { tidx, tpl ->
                                    KqmTeamCard(
                                        team = tpl,
                                        charsById = charsById,
                                        traveler = traveler,
                                        elementAccent = elementAccent,
                                        ru = ru,
                                        notesExpanded = "${keyPrefix}_tpl_$tidx" in expandedKeys,
                                        onToggleNotes = { onToggleExpand("${keyPrefix}_tpl_$tidx") },
                                        onSelectCharacter = onSelectCharacter,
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
private fun KqmTeamCard(
    team: KqmTeamItem,
    charsById: Map<String, CharacterRecord>,
    traveler: TravelerProfileEntity,
    elementAccent: Color,
    ru: Boolean,
    notesExpanded: Boolean,
    onToggleNotes: () -> Unit,
    onSelectCharacter: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(FypDimens.RadiusCard))
            .background(FypColors.Surface)
            .border(1.dp, FypColors.BorderSubtle, RoundedCornerShape(FypDimens.RadiusCard))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (team.archetype.isNotBlank()) {
            Text(
                text = team.archetype,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = elementAccent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Row of 4 clickable character avatars / flex slot tiles
        if (team.slots.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                team.slots.take(4).forEach { slot ->
                    KqmTeamSlotTile(
                        slot = slot,
                        charsById = charsById,
                        traveler = traveler,
                        ru = ru,
                        onSelectCharacter = onSelectCharacter,
                        modifier = Modifier.weight(1f),
                    )
                }
                // Pad to 4 columns if a 3-slot template appeared so avatars stay evenly sized
                repeat((4 - team.slots.size).coerceAtLeast(0)) {
                    Spacer(Modifier.weight(1f))
                }
            }
        } else {
            Text(
                text = team.title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = FypColors.TextPrimary,
            )
        }

        // Clean Rotation Strips with Separated Footnotes
        if (team.rotations.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                team.rotations.forEach { rot ->
                    KqmRotationStrip(rot = rot, ru = ru)
                }
            }
        }

        // Collapsible Team Notes
        if (team.details.isNotBlank()) {
            KqmInlineDisclosure(
                label = if (ru) "Пояснение к отряду" else "Team notes",
                body = team.details,
                expanded = notesExpanded,
                onToggle = onToggleNotes,
            )
        }
    }
}

@Composable
private fun KqmTeamSlotTile(
    slot: KqmTeamSlot,
    charsById: Map<String, CharacterRecord>,
    traveler: TravelerProfileEntity,
    ru: Boolean,
    onSelectCharacter: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val resolvedId = slot.characterId?.let { KqmGuideFormatter.resolveTravelerTwinId(it, traveler.twin) }
    val matchedChar = resolvedId?.let { charsById[it] } ?: slot.characterId?.let { charsById[it] }

    if (matchedChar != null) {
        val charDisplayName = resolveArchiveCharName(matchedChar, traveler, ru)
        val altChar = slot.altCharacterIds.firstOrNull()?.let { altId ->
            val rAlt = KqmGuideFormatter.resolveTravelerTwinId(altId, traveler.twin)
            charsById[rAlt] ?: charsById[altId]
        }
        Column(
            modifier = modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable { onSelectCharacter(matchedChar.id) }
                .padding(vertical = 4.dp, horizontal = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            RarityPortrait(
                imageUrl = matchedChar.iconUrl,
                rarity = matchedChar.rarity,
                contentDescription = charDisplayName,
                element = matchedChar.element,
                size = 48.dp,
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = charDisplayName,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = FypColors.TextPrimary,
                maxLines = 2,
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 13.sp,
            )
            if (slot.note.isNotBlank()) {
                Text(
                    text = slot.note,
                    style = MaterialTheme.typography.labelSmall.tnum().copy(fontSize = 10.sp),
                    color = FypColors.Gold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else if (altChar != null) {
                Text(
                    text = "/ ${resolveArchiveCharName(altChar, traveler, ru)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = FypColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    } else {
        // Flex / Element / Role Slot
        val hasElem = slot.flexElement.isNotBlank()
        val flexColor = if (hasElem) FypColors.elementColor(slot.flexElement) else FypColors.TextSecondary
        val flexLabel = KqmGuideFormatter.localizeFlexLabel(slot.label, ru)
        Column(
            modifier = modifier.padding(vertical = 4.dp, horizontal = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (hasElem) flexColor.copy(alpha = 0.14f) else FypColors.SurfaceRaised)
                    .border(
                        width = 1.dp,
                        color = if (hasElem) flexColor.copy(alpha = 0.45f) else FypColors.BorderFrame,
                        shape = RoundedCornerShape(10.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (hasElem) {
                    Image(
                        painter = painterResource(id = FypColors.elementIconRes(slot.flexElement)),
                        contentDescription = flexLabel,
                        colorFilter = ColorFilter.tint(flexColor),
                        modifier = Modifier.size(22.dp),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = flexLabel,
                        tint = FypColors.TextSecondary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Spacer(Modifier.height(5.dp))
            Text(
                text = flexLabel,
                style = MaterialTheme.typography.labelSmall,
                color = if (hasElem) flexColor else FypColors.TextSecondary,
                maxLines = 2,
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 13.sp,
            )
        }
    }
}

@Composable
private fun KqmRotationStrip(
    rot: KqmRotation,
    ru: Boolean,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(FypColors.Canvas)
            .border(1.dp, FypColors.BorderSubtle, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        val headerText = buildString {
            append(if (ru) "Ротация" else "Rotation")
            if (rot.label.isNotBlank()) {
                append(" · ")
                append(rot.label)
            }
        }
        Text(
            text = headerText,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = FypColors.Gold,
        )
        Text(
            text = rot.steps,
            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
            color = FypColors.TextPrimary,
        )
        if (rot.footnotes.isNotEmpty()) {
            HorizontalDivider(color = FypColors.BorderSubtle, modifier = Modifier.padding(vertical = 2.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                rot.footnotes.forEach { fn ->
                    Text(
                        text = fn,
                        style = MaterialTheme.typography.labelSmall.copy(lineHeight = 15.sp),
                        color = FypColors.TextMuted,
                    )
                }
            }
        }
    }
}

// =================================================================================================
// 5. Infographics & Charts Section + Fullscreen Zoomable Lightbox
// =================================================================================================

@Composable
private fun KqmGraphicsSection(
    graphics: List<KqmGraphic>,
    elementAccent: Color,
    ru: Boolean,
    onOpenZoom: (KqmGraphic) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        KqmSectionHeader(
            title = if (ru) "Инфографика и графики" else "Infographics & Charts",
            accent = elementAccent,
            trailing = "${graphics.size}",
        )
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            graphics.forEach { gr ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(FypDimens.RadiusCard))
                        .background(FypColors.Surface)
                        .border(1.dp, FypColors.BorderFrame, RoundedCornerShape(FypDimens.RadiusCard))
                        .clickable { onOpenZoom(gr) },
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 150.dp, max = 230.dp)
                            .background(FypColors.Canvas),
                        contentAlignment = Alignment.Center,
                    ) {
                        AsyncImage(
                            model = gr.url,
                            contentDescription = gr.caption,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 150.dp, max = 230.dp),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Image,
                                contentDescription = null,
                                tint = FypColors.Gold,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = gr.caption.ifBlank { if (ru) "Инфографика KQM" else "KQM Infographic" },
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                color = FypColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ZoomIn,
                                contentDescription = null,
                                tint = elementAccent,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = if (ru) "Открыть" else "Zoom",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = elementAccent,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KqmZoomableImageLightbox(
    graphic: KqmGraphic,
    ru: Boolean,
    onDismiss: () -> Unit,
    onOpenBrowser: () -> Unit,
) {
    var scale by remember(graphic.url) { mutableFloatStateOf(1f) }
    var offset by remember(graphic.url) { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        BackHandler(onBack = onDismiss)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f))
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            // Zoomable & pannable image canvas
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(graphic.url) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val newScale = (scale * zoom).coerceIn(1f, 5f)
                            scale = newScale
                            offset = if (newScale > 1.02f) {
                                val maxX = (size.width * (newScale - 1f)) / 2f
                                val maxY = (size.height * (newScale - 1f)) / 2f
                                Offset(
                                    x = (offset.x + pan.x).coerceIn(-maxX, maxX),
                                    y = (offset.y + pan.y).coerceIn(-maxY, maxY),
                                )
                            } else {
                                Offset.Zero
                            }
                        }
                    }
                    .pointerInput(graphic.url) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (scale > 1.2f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    scale = 2.5f
                                }
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = graphic.url,
                    contentDescription = graphic.caption,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = 56.dp)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        },
                )
            }

            // Top overlay toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = graphic.caption.ifBlank { if (ru) "Инфографика KQM" else "KQM Infographic" },
                    style = MaterialTheme.typography.titleSmall,
                    color = FypColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 8.dp),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (scale > 1.05f) {
                        IconButton(onClick = { scale = 1f; offset = Offset.Zero }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = FypColors.Gold)
                        }
                    }
                    IconButton(onClick = onOpenBrowser) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = FypColors.TextPrimary)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = null, tint = FypColors.TextPrimary)
                    }
                }
            }

            // Subtle bottom hint
            Text(
                text = if (ru) "Сводите пальцы или дважды нажмите для зума" else "Pinch or double-tap to zoom",
                style = MaterialTheme.typography.labelSmall,
                color = FypColors.TextSecondary,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp),
            )
        }
    }
}

// =================================================================================================
// 6. Overview, Talents, Combos, Constellations & Extra (All Theory Neatly Collapsible!)
// =================================================================================================

@Composable
private fun KqmOverviewSection(
    guide: KqmGuideRecord,
    elementAccent: Color,
    ru: Boolean,
    expandedKeys: Set<String>,
    onToggleExpand: (String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        KqmSectionHeader(
            title = if (ru) "Обзор и теория" else "Overview & Theory",
            accent = elementAccent,
        )
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Talent Priority highlight card
            if (guide.talentPriority.isNotBlank()) {
                val talentKey = "ov_talents"
                val isShort = guide.talentPriority.length <= 160
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(FypColors.Surface)
                        .border(1.dp, FypColors.BorderSubtle, RoundedCornerShape(10.dp))
                        .padding(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.TrendingUp,
                            contentDescription = null,
                            tint = FypColors.Gold,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (ru) "Приоритет талантов" else "Talent Priority",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = FypColors.Gold,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    if (isShort) {
                        Text(
                            text = guide.talentPriority,
                            style = MaterialTheme.typography.bodySmall,
                            color = FypColors.TextPrimary,
                        )
                    } else {
                        val firstLine = guide.talentPriority.lineSequence().firstOrNull().orEmpty()
                        Text(
                            text = firstLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = FypColors.TextPrimary,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val rest = guide.talentPriority.removePrefix(firstLine).trim()
                        if (rest.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            KqmInlineDisclosure(
                                label = if (ru) "Полный разбор талантов" else "Read full talent notes",
                                body = rest,
                                expanded = talentKey in expandedKeys,
                                onToggle = { onToggleExpand(talentKey) },
                            )
                        }
                    }
                }
            }

            // Pros & Cons compact cards
            if (guide.pros.isNotEmpty() || guide.cons.isNotEmpty()) {
                val pcKey = "ov_pros_cons"
                val expanded = pcKey in expandedKeys
                KqmCollapsibleGroupCard(
                    title = if (ru) "Плюсы и минусы" else "Pros & Cons",
                    badge = "+${guide.pros.size} / −${guide.cons.size}",
                    expanded = expanded,
                    onToggle = { onToggleExpand(pcKey) },
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (guide.pros.isNotEmpty()) {
                            KqmBulletSubBlock(
                                label = if (ru) "Плюсы" else "Pros",
                                accent = FypColors.SemOk,
                                bullet = "+",
                                items = guide.pros,
                            )
                        }
                        if (guide.cons.isNotEmpty()) {
                            KqmBulletSubBlock(
                                label = if (ru) "Минусы" else "Cons",
                                accent = FypColors.SemDanger,
                                bullet = "−",
                                items = guide.cons,
                            )
                        }
                    }
                }
            }

            // Playstyles
            if (guide.playstyles.isNotEmpty()) {
                val psKey = "ov_playstyles"
                KqmCollapsibleGroupCard(
                    title = if (ru) "Стили игры" else "Playstyles",
                    badge = "${guide.playstyles.size}",
                    expanded = psKey in expandedKeys,
                    onToggle = { onToggleExpand(psKey) },
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        guide.playstyles.forEachIndexed { idx, ps ->
                            KqmNestedNoteItem(
                                title = ps.title,
                                subtitle = null,
                                details = ps.details,
                                expanded = "ov_ps_$idx" in expandedKeys || guide.playstyles.size <= 2,
                                onToggle = { onToggleExpand("ov_ps_$idx") },
                            )
                        }
                    }
                }
            }

            // Combos & Cancels
            if (guide.combosList.isNotEmpty()) {
                val cbKey = "ov_combos"
                KqmCollapsibleGroupCard(
                    title = if (ru) "Комбо и отмены анимаций" else "Combos & Mechanics",
                    badge = "${guide.combosList.size}",
                    expanded = cbKey in expandedKeys,
                    onToggle = { onToggleExpand(cbKey) },
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        guide.combosList.forEachIndexed { idx, cb ->
                            KqmNestedNoteItem(
                                title = cb.title,
                                subtitle = cb.tag.ifBlank { null },
                                details = cb.details,
                                expanded = "ov_cb_$idx" in expandedKeys || guide.combosList.size <= 3,
                                onToggle = { onToggleExpand("ov_cb_$idx") },
                            )
                        }
                    }
                }
            }

            // Constellations Review (C1–C6)
            if (guide.constellationsList.isNotEmpty()) {
                val conKey = "ov_constellations"
                KqmCollapsibleGroupCard(
                    title = if (ru) "Оценка созвездий (KQM)" else "Constellations Review",
                    badge = "${guide.constellationsList.size}",
                    expanded = conKey in expandedKeys,
                    onToggle = { onToggleExpand(conKey) },
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        guide.constellationsList.forEachIndexed { idx, c ->
                            KqmNestedNoteItem(
                                title = c.title,
                                subtitle = null,
                                details = c.details,
                                expanded = "ov_con_$idx" in expandedKeys,
                                onToggle = { onToggleExpand("ov_con_$idx") },
                            )
                        }
                    }
                }
            }

            // Extra Sections (New Content, C1 vs R1, etc.)
            guide.extraSections.forEachIndexed { idx, sec ->
                val exKey = "ov_extra_$idx"
                KqmCollapsibleGroupCard(
                    title = sec.heading,
                    badge = null,
                    expanded = exKey in expandedKeys,
                    onToggle = { onToggleExpand(exKey) },
                ) {
                    Text(
                        text = sec.content,
                        style = MaterialTheme.typography.bodySmall,
                        color = FypColors.TextSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun KqmInlineDisclosure(
    label: String,
    body: String,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 36.dp)
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onToggle)
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = FypColors.TextSecondary,
            )
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = FypColors.TextMuted,
                modifier = Modifier.size(18.dp),
            )
        }
        AnimatedVisibility(visible = expanded) {
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = FypColors.TextSecondary,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun KqmCollapsibleGroupCard(
    title: String,
    badge: String?,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(FypColors.Surface)
            .border(1.dp, FypColors.BorderSubtle, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 36.dp)
                .clickable(onClick = onToggle),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = FypColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!badge.isNullOrBlank()) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall.tnum(),
                        color = FypColors.TextMuted,
                    )
                }
            }
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = FypColors.TextMuted,
                modifier = Modifier.size(18.dp),
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.padding(top = 8.dp)) {
                HorizontalDivider(color = FypColors.BorderSubtle)
                Spacer(Modifier.height(8.dp))
                content()
            }
        }
    }
}

@Composable
private fun KqmBulletSubBlock(
    label: String,
    accent: Color,
    bullet: String,
    items: List<String>,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(FypColors.SurfaceRaised)
            .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(8.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = accent,
        )
        items.forEach { line ->
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = bullet,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = accent,
                    modifier = Modifier.width(14.dp),
                )
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodySmall,
                    color = FypColors.TextPrimary,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun KqmNestedNoteItem(
    title: String,
    subtitle: String?,
    details: String,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val hasDetails = details.isNotBlank()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(FypColors.SurfaceRaised)
            .clickable(enabled = hasDetails, onClick = onToggle)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = FypColors.Gold,
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = FypColors.TextPrimary,
                )
            }
            if (hasDetails) {
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = FypColors.TextMuted,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        AnimatedVisibility(visible = expanded && hasDetails) {
            Text(
                text = details,
                style = MaterialTheme.typography.bodySmall,
                color = FypColors.TextSecondary,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}
