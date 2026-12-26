package com.sirezhakrutoi.fyp.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.sirezhakrutoi.fyp.R
import com.sirezhakrutoi.fyp.ui.theme.FypColors
import com.sirezhakrutoi.fyp.ui.theme.FypDimens
import com.sirezhakrutoi.fyp.ui.theme.FypMotion
import com.sirezhakrutoi.fyp.ui.theme.tnum

/** Restrained matte card with subtle flat thin frame in Genshin spirit. */
@Composable
fun FypCard(
    modifier: Modifier = Modifier,
    borderColor: Color = FypColors.BorderFrame,
    backgroundColor: Color = FypColors.Surface,
    padding: PaddingValues = PaddingValues(14.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(FypDimens.RadiusCard)
    Surface(
        modifier = modifier
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = backgroundColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(modifier = Modifier.padding(padding), content = content)
    }
}

/** Primary warm parchment button with crisp dark ink (#343B4A, 8.7:1 contrast). */
@Composable
fun FypParchmentButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    capsule: Boolean = false,
) {
    val shape = RoundedCornerShape(if (capsule) FypDimens.RadiusCapsule else FypDimens.RadiusControl)
    val contentTint = if (enabled) FypColors.ParchmentInk else FypColors.TextMuted
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 42.dp),
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = FypColors.Parchment,
            contentColor = FypColors.ParchmentInk,
            disabledContainerColor = FypColors.SurfaceRaised,
            disabledContentColor = FypColors.TextMuted,
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentTint,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            color = contentTint,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Secondary dark outlined button with flat muted border and explicit light text/icon contrast. */
@Composable
fun FypOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    accentColor: Color = FypColors.TextPrimary,
    borderColor: Color = FypColors.BorderFrame,
) {
    val contentTint = if (enabled) accentColor else FypColors.TextMuted
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 40.dp),
        shape = RoundedCornerShape(FypDimens.RadiusControl),
        border = BorderStroke(1.dp, if (enabled) borderColor else FypColors.BorderSubtle),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = FypColors.SurfaceRaised.copy(alpha = 0.6f),
            contentColor = accentColor,
            disabledContentColor = FypColors.TextMuted,
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentTint,
                modifier = Modifier.size(17.dp),
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            color = contentTint,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * In-game styled modal dialog (#383F4E matte slate shell with single 1.5dp #888172 inset border).
 * Uses decorFitsSystemWindows = false + imePadding() so soft keyboard never covers inputs inside dialogs.
 * Dismisses cleanly via top-right close button, backdrop tap, or system Back (no duplicate bottom Close button).
 */
@Composable
fun FypGameModal(
    title: String,
    subtitle: String? = null,
    onDismiss: () -> Unit,
    scrollable: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.62f))
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                )
                .padding(horizontal = 14.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
                shape = RoundedCornerShape(FypDimens.RadiusModal),
                color = FypColors.ModalSurface,
                shadowElevation = 12.dp,
            ) {
                Box(
                    modifier = Modifier
                        .padding(6.dp)
                        .border(
                            width = 1.5.dp,
                            color = FypColors.BorderModal,
                            shape = RoundedCornerShape(FypDimens.RadiusModalInset),
                        )
                        .padding(16.dp),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = FypColors.TextPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (!subtitle.isNullOrBlank()) {
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = FypColors.TextSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Закрыть",
                                    tint = FypColors.TextSecondary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(FypColors.BorderSubtle),
                        )
                        Spacer(Modifier.height(12.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (scrollable) {
                                        Modifier
                                            .heightIn(max = 520.dp)
                                            .verticalScroll(rememberScrollState())
                                    } else {
                                        Modifier
                                    },
                                ),
                            content = content,
                        )
                    }
                }
            }
        }
    }
}

/** Canonical element corner badge using verified colors (#B78BF2 pure violet for Electro). */
@Composable
fun ElementCornerBadge(
    element: String,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
) {
    if (element.equals("None", true) || element.isBlank()) return
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(FypColors.Canvas.copy(alpha = 0.88f))
            .border(1.dp, FypColors.BorderSubtle, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(id = FypColors.elementIconRes(element)),
            contentDescription = element,
            modifier = Modifier.size(size * 0.68f),
            colorFilter = ColorFilter.tint(FypColors.elementColor(element)),
        )
    }
}

/** Character / Weapon portrait with rarity gradient and optional element corner badge. */
@Composable
fun RarityPortrait(
    imageUrl: String,
    rarity: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    element: String? = null,
    size: Dp = 52.dp,
) {
    val shape = RoundedCornerShape(FypDimens.RadiusControl)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(FypColors.rarityBrush(rarity))
            .border(1.dp, FypColors.BorderSubtle, shape),
    ) {
        if (imageUrl.isNotBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = contentDescription.take(2).uppercase(),
                    style = MaterialTheme.typography.titleSmall,
                    color = FypColors.TextPrimary,
                )
            }
        }
        if (!element.isNullOrBlank() && !element.equals("None", true)) {
            ElementCornerBadge(
                element = element,
                size = (size.value * 0.38f).coerceIn(16f, 22f).dp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(2.dp),
            )
        }
    }
}

/** Authentic 4-column inventory material tile with rarity gradient and tabular count footer. */
@Composable
fun MaterialRarityTile(
    imageUrl: String,
    name: String,
    rarity: Int,
    countLabel: String,
    isSatisfied: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(FypColors.SurfaceRaised)
            .border(
                width = 1.dp,
                color = if (isSatisfied) FypColors.SemOk.copy(alpha = 0.45f) else FypColors.BorderSubtle,
                shape = shape,
            )
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .background(FypColors.rarityBrush(rarity))
                .padding(6.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (imageUrl.isNotBlank()) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Text(
            text = countLabel,
            style = MaterialTheme.typography.labelMedium.tnum().copy(fontWeight = FontWeight.SemiBold),
            color = if (isSatisfied) FypColors.SemOk else FypColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp, start = 4.dp, end = 4.dp),
        )
        Text(
            text = name,
            style = MaterialTheme.typography.labelSmall,
            color = FypColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(bottom = 5.dp, start = 4.dp, end = 4.dp),
        )
    }
}

/** Clean flat segmented selector without pill-hell. */
@Composable
fun FypSegmentBar(
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(FypDimens.RadiusControl)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(FypColors.Surface)
            .border(1.dp, FypColors.BorderFrame, shape)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        items.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val bg by animateColorAsState(
                targetValue = if (selected) FypColors.Parchment else Color.Transparent,
                animationSpec = tween(FypMotion.DurationFast, easing = FypMotion.Ease),
                label = "segBg",
            )
            val fg by animateColorAsState(
                targetValue = if (selected) FypColors.ParchmentInk else FypColors.TextSecondary,
                animationSpec = tween(FypMotion.DurationFast, easing = FypMotion.Ease),
                label = "segFg",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(bg)
                    .clickable { onSelect(index) }
                    .padding(vertical = 8.dp, horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        fontSize = 12.5.sp,
                    ),
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Authentic 7-Element Genshin loading screen.
 * Shown ONLY during genuine blocking operations (initial seed unpack or remote dataset sync),
 * NEVER as an artificial launch splash delay. Tips come dynamically from dungeons.json.
 */
@Composable
fun FypSevenElementLoadingScreen(
    progress: Float,
    statusText: String,
    dynamicTip: String,
    modifier: Modifier = Modifier,
) {
    val elements = listOf(
        "Pyro" to R.drawable.ic_el_pyro,
        "Hydro" to R.drawable.ic_el_hydro,
        "Anemo" to R.drawable.ic_el_anemo,
        "Electro" to R.drawable.ic_el_electro,
        "Dendro" to R.drawable.ic_el_dendro,
        "Cryo" to R.drawable.ic_el_cryo,
        "Geo" to R.drawable.ic_el_geo,
    )
    val clamped = progress.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = clamped,
        animationSpec = tween(FypMotion.DurationMedium, easing = FypMotion.Ease),
        label = "loadProg",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(FypColors.Canvas)
            .padding(horizontal = 28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 330.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_fyp_logo),
                contentDescription = "FYP",
                modifier = Modifier.size(84.dp),
                contentScale = ContentScale.Fit,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "FYP",
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 24.sp),
                color = FypColors.Gold,
            )
            Spacer(Modifier.height(24.dp))

            // Row of 7 canonical monochrome element emblems lighting up left -> right with real progress
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                elements.forEachIndexed { idx, (name, resId) ->
                    val threshold = (idx + 0.5f) / elements.size.toFloat()
                    val lit = animatedProgress >= threshold
                    val alpha by animateFloatAsState(
                        targetValue = if (lit) 1f else 0.24f,
                        animationSpec = tween(FypMotion.DurationMedium, easing = FypMotion.Ease),
                        label = "elAlpha$idx",
                    )
                    val tint by animateColorAsState(
                        targetValue = if (lit) FypColors.Gold else FypColors.TextMuted,
                        animationSpec = tween(FypMotion.DurationMedium, easing = FypMotion.Ease),
                        label = "elTint$idx",
                    )
                    Image(
                        painter = painterResource(id = resId),
                        contentDescription = name,
                        modifier = Modifier
                            .size(26.dp)
                            .alpha(alpha),
                        colorFilter = ColorFilter.tint(tint),
                    )
                }
            }

            Spacer(Modifier.height(22.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(FypColors.SurfaceRaised),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedProgress.coerceAtLeast(0.04f))
                        .height(3.dp)
                        .background(FypColors.Gold),
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelMedium.tnum(),
                color = FypColors.TextSecondary,
                textAlign = TextAlign.Center,
            )
            if (dynamicTip.isNotBlank()) {
                Spacer(Modifier.height(24.dp))
                Text(
                    text = dynamicTip,
                    style = MaterialTheme.typography.bodySmall,
                    color = FypColors.TextMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 300.dp),
                )
            }
        }
    }
}

/**
 * Shared material info sheet used across Plan, Calculator, and Archive.
 * For World/Weekly Boss drops, displays a clickable Boss card jumping straight to the Boss detail page in Archive.
 */
@Composable
fun MaterialSourceModal(
    material: com.sirezhakrutoi.fyp.data.model.MaterialRecord,
    dataset: com.sirezhakrutoi.fyp.data.model.LoadedDataset,
    accountOwned: Long?,
    serverDay: Int,
    lang: String,
    onDismiss: () -> Unit,
    onOpenBoss: (String) -> Unit,
    onEditStock: (() -> Unit)? = null,
    requiredLabel: String? = null,
) {
    val ru = lang == "ru"
    val boss = remember(material.id, dataset.bosses) { dataset.findBossByMaterialId(material.id) }
    val days = remember(material.id, dataset.dungeons) {
        dataset.dungeons.materialDays[material.id]?.takeIf { it.isNotEmpty() } ?: material.days
    }
    val farmableToday = days.isNotEmpty() && (serverDay == 7 || serverDay in days)
    val cleanDungeon = com.sirezhakrutoi.fyp.domain.TodayDungeonResolver.cleanDungeonName(material.localizedDungeon(lang))
    val categoryLabel = when (material.category) {
        "boss" -> if (ru) "Материал мирового босса" else "World Boss Material"
        "weekly" -> if (ru) "Материал еженедельного босса" else "Weekly Boss Material"
        "book" -> if (ru) "Книга талантов" else "Talent Book"
        "weapon" -> if (ru) "Возвышение оружия" else "Weapon Ascension"
        "gem" -> if (ru) "Драгоценный камень возвышения" else "Ascension Gem"
        "local" -> if (ru) "Диковинка региона" else "Local Specialty"
        "common" -> if (ru) "Дроп с обычных врагов" else "Enemy Drop"
        "exp" -> if (ru) "Опыт персонажа" else "Character EXP"
        "weapon_exp" -> if (ru) "Опыт оружия" else "Weapon EXP"
        "currency" -> if (ru) "Игровая валюта" else "Currency"
        "crown" -> if (ru) "Корона прозрения" else "Crown of Insight"
        else -> if (ru) "Материал прокачки" else "Upgrade Material"
    }

    FypGameModal(
        title = material.localizedName(lang),
        subtitle = categoryLabel,
        onDismiss = onDismiss,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RarityPortrait(
                imageUrl = material.iconUrl,
                rarity = material.rarity,
                contentDescription = material.localizedName(lang),
                size = 54.dp,
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "${material.rarity}★ · $categoryLabel",
                    style = MaterialTheme.typography.labelMedium,
                    color = FypColors.Gold,
                )
                if (!requiredLabel.isNullOrBlank()) {
                    Text(
                        text = requiredLabel,
                        style = MaterialTheme.typography.titleSmall.tnum().copy(fontWeight = FontWeight.SemiBold),
                        color = FypColors.TextPrimary,
                    )
                }
                if (accountOwned != null) {
                    Text(
                        text = if (ru) {
                            "На складе аккаунта: ${com.sirezhakrutoi.fyp.domain.ResourceCalculatorEngine.formatCompactLong(accountOwned, lang)}"
                        } else {
                            "Account stock: ${com.sirezhakrutoi.fyp.domain.ResourceCalculatorEngine.formatCompactLong(accountOwned, lang)}"
                        },
                        style = MaterialTheme.typography.bodySmall.tnum(),
                        color = FypColors.TextSecondary,
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        if (boss != null) {
            val bossCatLabel = when (boss.category) {
                "weekly" -> if (ru) "Еженедельный босс" else "Weekly Boss"
                "local_legend" -> if (ru) "Местная легенда" else "Local Legend"
                else -> if (ru) "Мировой босс" else "World Boss"
            }
            Surface(
                shape = RoundedCornerShape(FypDimens.RadiusCard),
                color = FypColors.Surface,
                border = BorderStroke(1.dp, FypColors.Gold.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onDismiss()
                        onOpenBoss(boss.id)
                    },
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    RarityPortrait(
                        imageUrl = boss.iconUrl,
                        rarity = 5,
                        contentDescription = boss.localizedName(lang),
                        size = 48.dp,
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = boss.localizedName(lang),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = FypColors.TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = bossCatLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = FypColors.Gold,
                        )
                        Text(
                            text = if (ru) "Нажмите, чтобы открыть карточку в Архиве" else "Tap to view in Archive",
                            style = MaterialTheme.typography.labelSmall,
                            color = FypColors.TextMuted,
                        )
                    }
                    Icon(
                        imageVector = androidx.compose.material.icons.Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = FypColors.Gold,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            FypParchmentButton(
                text = if (ru) "Открыть босса в Архиве" else "Open Boss in Archive",
                onClick = {
                    onDismiss()
                    onOpenBoss(boss.id)
                },
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            val sourceText = when {
                days.isNotEmpty() -> {
                    val daysText = com.sirezhakrutoi.fyp.domain.TodayDungeonResolver.formatDaysShort(days, lang)
                    buildString {
                        if (cleanDungeon.isNotBlank()) append("$cleanDungeon\n")
                        append(if (ru) "Дни подземелья: $daysText" else "Domain days: $daysText")
                        if (farmableToday) append(if (ru) " (доступно сегодня)" else " (available today)")
                    }
                }
                cleanDungeon.isNotBlank() -> cleanDungeon
                material.category == "currency" -> if (ru) "Артерии земли (Цветки богатства), задания, события и бездна." else "Ley Line Outcrops (Blossoms of Wealth), quests, events."
                material.category == "exp" -> if (ru) "Артерии земли (Цветки озарения), события и боевой пропуск." else "Ley Line Outcrops (Blossoms of Revelation), events, Battle Pass."
                material.category == "local" -> if (ru) "Собирается в открытом мире (обновляется каждые 48 часов)." else "Gathered in the open world (respawns every 48 hours)."
                material.category == "common" -> if (ru) "Выпадает с врагов открытого мира, перекрафчивается 3:1 в алхимии." else "Dropped by open-world enemies; craftable 3:1 at Alchemy."
                material.category == "gem" -> if (ru) "Мировые и еженедельные боссы, алхимия 3:1 и Пыль Азота." else "World & Weekly Bosses, 3:1 Alchemy, Dust of Azoth."
                material.category == "crown" -> if (ru) "Крупные события версий и системы подношений регионов." else "Flagship events and regional offering systems."
                material.category == "boss" -> if (ru) "Выпадает с мирового босса (40 смолы)." else "Dropped by World Boss (40 Resin)."
                material.category == "weekly" -> if (ru) "Выпадает с еженедельного босса (30/60 смолы, сброс в понедельник)." else "Dropped by Weekly Boss (30/60 Resin, resets Monday)."
                else -> if (ru) "Добывается в игре и на алхимическом верстаке." else "Obtained in-game or via Crafting Bench."
            }
            Surface(
                shape = RoundedCornerShape(FypDimens.RadiusControl),
                color = FypColors.Surface,
                border = BorderStroke(1.dp, if (farmableToday) FypColors.SemOk.copy(alpha = 0.55f) else FypColors.BorderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = sourceText,
                    style = MaterialTheme.typography.bodySmall,
                    color = FypColors.TextSecondary,
                    modifier = Modifier.padding(10.dp),
                )
            }
        }

        if (onEditStock != null) {
            Spacer(Modifier.height(10.dp))
            FypOutlinedButton(
                text = if (ru) "Изменить остаток на складе" else "Edit Account Stock",
                onClick = {
                    onDismiss()
                    onEditStock()
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

