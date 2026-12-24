package com.sirezhakrutoi.fyp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sirezhakrutoi.fyp.ui.components.FypSevenElementLoadingScreen
import com.sirezhakrutoi.fyp.ui.modals.AiSkillModal
import com.sirezhakrutoi.fyp.ui.modals.FypMenuModal
import com.sirezhakrutoi.fyp.ui.modals.GoodImportModal
import com.sirezhakrutoi.fyp.ui.modals.TravelerWizardModal
import com.sirezhakrutoi.fyp.ui.modals.WishImportModal
import com.sirezhakrutoi.fyp.ui.screens.AppSampleMapScreen
import com.sirezhakrutoi.fyp.ui.screens.ArchiveScreen
import com.sirezhakrutoi.fyp.ui.screens.CalculatorScreen
import com.sirezhakrutoi.fyp.ui.screens.MoreScreen
import com.sirezhakrutoi.fyp.ui.screens.PlanScreen
import com.sirezhakrutoi.fyp.ui.screens.WishesScreen
import com.sirezhakrutoi.fyp.ui.theme.FypColors
import com.sirezhakrutoi.fyp.ui.theme.FypMotion

/**
 * Root Compose shell:
 *  - Approved 5-tab navigation (zero clipping at 360dp): План · Расчёт · Архив · Крутки · Ещё
 *  - Hierarchical BackHandler: closes overlays/modals -> sub-screens -> previous tab / PLAN -> exit only at root PLAN
 *  - Fullscreen AppSample Map overlay (launched from TopBar or More)
 *  - Real 7-Element Loading Screen (ONLY on genuine seed unpack or remote dataset sync!)
 *  - Global modals (FYP Menu, Traveler Wizard, GOOD Import, Wish Import, AI Skill)
 */
@Composable
fun FypRoot(vm: FypViewModel) {
    val activeTab by vm.activeTab.collectAsState()
    val settings by vm.settings.collectAsState()
    val showMap by vm.showMapOverlay.collectAsState()
    val showMenu by vm.showFypMenu.collectAsState()
    val showTraveler by vm.showTravelerWizard.collectAsState()
    val showAiSkill by vm.showAiSkillModal.collectAsState()
    val showGoodImport by vm.showGoodImportModal.collectAsState()
    val showWishImport by vm.showWishImportModal.collectAsState()
    val loading by vm.loadingOverlay.collectAsState()
    val ru = settings.language == "ru"

    // Tab-level BackHandler: when on any non-PLAN tab (and no modal/overlay/detail screen intercepts first),
    // return to previous tab or PLAN instead of exiting the app immediately!
    BackHandler(enabled = activeTab != MainTab.PLAN && !showMap && !loading.visible) {
        vm.navigateBackTab()
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        vm.snackbar.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(FypColors.Canvas)) {
        Scaffold(
            containerColor = FypColors.Canvas,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = FypColors.ModalSurface,
                        contentColor = FypColors.TextPrimary,
                        shape = RoundedCornerShape(10.dp),
                    )
                }
            },
            bottomBar = {
                FypBottomNavBar(
                    activeTab = activeTab,
                    ru = ru,
                    onSelect = { vm.selectTab(it) },
                )
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(bottom = innerPadding.calculateBottomPadding())
                    .consumeWindowInsets(innerPadding)
                    .imePadding(),
            ) {
                Crossfade(
                    targetState = activeTab,
                    animationSpec = tween(FypMotion.DurationFast, easing = FypMotion.Ease),
                    label = "tabFade",
                ) { tab ->
                    when (tab) {
                        MainTab.PLAN -> PlanScreen(vm)
                        MainTab.CALC -> CalculatorScreen(vm)
                        MainTab.ARCHIVE -> ArchiveScreen(vm)
                        MainTab.WISHES -> WishesScreen(vm)
                        MainTab.MORE -> MoreScreen(vm)
                    }
                }
            }
        }

        // Fullscreen AppSample Map Overlay
        AnimatedVisibility(
            visible = showMap,
            enter = fadeIn(tween(FypMotion.DurationFast, easing = FypMotion.Ease)),
            exit = fadeOut(tween(FypMotion.DurationFast, easing = FypMotion.Ease)),
        ) {
            AppSampleMapScreen(
                lang = settings.language,
                browserMode = settings.linkBrowserMode,
                onClose = { vm.openMap(false) },
            )
        }

        // Real 7-Element Loading Screen Overlay (ONLY on genuine seed unpack or GitHub dataset sync!)
        AnimatedVisibility(
            visible = loading.visible,
            enter = fadeIn(tween(FypMotion.DurationFast)),
            exit = fadeOut(tween(FypMotion.DurationMedium)),
        ) {
            FypSevenElementLoadingScreen(
                progress = loading.progress,
                statusText = loading.status,
                dynamicTip = loading.tip,
            )
        }
    }

    // Global Game Modals
    if (showMenu) {
        FypMenuModal(vm = vm, onDismiss = { vm.setFypMenuVisible(false) })
    }
    if (showTraveler) {
        TravelerWizardModal(vm = vm, onDismiss = { vm.setTravelerWizardVisible(false) })
    }
    if (showAiSkill) {
        AiSkillModal(vm = vm, onDismiss = { vm.setAiSkillVisible(false) })
    }
    if (showGoodImport) {
        GoodImportModal(vm = vm, onDismiss = { vm.setGoodImportVisible(false) })
    }
    if (showWishImport) {
        WishImportModal(vm = vm, onDismiss = { vm.setWishImportVisible(false) })
    }
}

private data class NavTabSpec(
    val tab: MainTab,
    val labelRu: String,
    val labelEn: String,
    val icon: ImageVector,
)

@Composable
private fun FypBottomNavBar(
    activeTab: MainTab,
    ru: Boolean,
    onSelect: (MainTab) -> Unit,
) {
    val tabs = remember {
        listOf(
            NavTabSpec(MainTab.PLAN, "План", "Plan", Icons.Rounded.Checklist),
            NavTabSpec(MainTab.CALC, "Расчёт", "Calc", Icons.Rounded.Calculate),
            NavTabSpec(MainTab.ARCHIVE, "Архив", "Archive", Icons.AutoMirrored.Rounded.MenuBook),
            NavTabSpec(MainTab.WISHES, "Крутки", "Wishes", Icons.Rounded.AutoAwesome),
            NavTabSpec(MainTab.MORE, "Ещё", "More", Icons.Rounded.GridView),
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(FypColors.NavBar)
            .navigationBarsPadding(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(FypColors.BorderSubtle),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { spec ->
                val selected = spec.tab == activeTab
                val tint = if (selected) FypColors.Gold else FypColors.TextMuted
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelect(spec.tab) },
                        )
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = spec.icon,
                        contentDescription = if (ru) spec.labelRu else spec.labelEn,
                        tint = tint,
                        modifier = Modifier.size(21.dp),
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = if (ru) spec.labelRu else spec.labelEn,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = tint,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                    )
                }
            }
        }
    }
}
