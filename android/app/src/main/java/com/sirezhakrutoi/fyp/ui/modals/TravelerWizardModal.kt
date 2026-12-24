package com.sirezhakrutoi.fyp.ui.modals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sirezhakrutoi.fyp.data.local.TravelerElementBuild
import com.sirezhakrutoi.fyp.domain.LlmCopyFormatter
import com.sirezhakrutoi.fyp.ui.FypViewModel
import com.sirezhakrutoi.fyp.ui.components.FypGameModal
import com.sirezhakrutoi.fyp.ui.components.FypOutlinedButton
import com.sirezhakrutoi.fyp.ui.components.FypParchmentButton
import com.sirezhakrutoi.fyp.ui.components.FypSegmentBar
import com.sirezhakrutoi.fyp.ui.components.RarityPortrait
import com.sirezhakrutoi.fyp.ui.theme.FypColors
import com.sirezhakrutoi.fyp.ui.theme.FypDimens
import com.sirezhakrutoi.fyp.ui.theme.tnum

/**
 * Traveler (MC) Setup Wizard:
 *  - Aether / Lumine twin toggle + custom Cyrillic name
 *  - Default sword: Exaiphanes Blade ("Клинок озарения") — NO 11412 preset, NO raw ID 11521 shown in UI!
 *  - Clearly clickable Weapon & 5-slot GOOD Artifact cards (chevron + action hint) opening pickers
 *  - Per-element editor across all 7 elements for BOTH constellation (C0-C6, default C6) AND all 3 talents (auto/skill/burst)
 */
@Composable
fun TravelerWizardModal(
    vm: FypViewModel,
    onDismiss: () -> Unit,
) {
    val settings by vm.settings.collectAsState()
    val ds by vm.dataset.collectAsState()
    val savedProfile by vm.travelerProfile.collectAsState()
    val accountWeapons by vm.accountWeapons.collectAsState()
    val accountArtifacts by vm.accountArtifacts.collectAsState()
    val lang = settings.language
    val ru = lang == "ru"

    var twin by remember(savedProfile) { mutableStateOf(savedProfile.twin) }
    var customName by remember(savedProfile) { mutableStateOf(savedProfile.customName) }
    var weaponId by remember(savedProfile) { mutableStateOf(savedProfile.weaponId.ifBlank { "11521" }) }
    var flowerId by remember(savedProfile) { mutableStateOf(savedProfile.flowerArtifactId) }
    var plumeId by remember(savedProfile) { mutableStateOf(savedProfile.plumeArtifactId) }
    var sandsId by remember(savedProfile) { mutableStateOf(savedProfile.sandsArtifactId) }
    var gobletId by remember(savedProfile) { mutableStateOf(savedProfile.gobletArtifactId) }
    var circletId by remember(savedProfile) { mutableStateOf(savedProfile.circletArtifactId) }

    val initialBuilds = remember(savedProfile) { vm.decodeTravelerBuilds(savedProfile.elementBuildsJson) }
    val elementBuilds = remember(savedProfile) {
        mutableStateMapOf<String, TravelerElementBuild>().apply {
            initialBuilds.forEach { put(it.element, it) }
        }
    }
    var selectedElement by remember { mutableStateOf("pyro") }

    var showWeaponPicker by remember { mutableStateOf(false) }
    var showArtifactPickerSlot by remember { mutableStateOf<String?>(null) }

    val swordsCatalog = remember(ds, lang, settings.showBeta) {
        ds.weapons(lang, settings.showBeta).filter { it.weaponType.equals("Sword", true) && it.rarity >= 3 }
    }
    val selectedSword = remember(swordsCatalog, weaponId) {
        swordsCatalog.firstOrNull { it.id == weaponId }
            ?: swordsCatalog.firstOrNull { it.id == "11521" }
    }

    val artifactsById = remember(accountArtifacts) { accountArtifacts.associateBy { it.id } }
    val equippedCount = listOf(flowerId, plumeId, sandsId, gobletId, circletId).count { it != null && artifactsById.containsKey(it) }

    FypGameModal(
        title = if (ru) "Мастер настройки ГГ" else "Traveler Setup Wizard",
        subtitle = if (ru) "Сборка Путешественника для расчёта и GOOD" else "Configure Traveler for Calculator & GOOD",
        onDismiss = onDismiss,
    ) {
        // 1. Twin selector (Aether / Lumine)
        FypSegmentBar(
            items = if (ru) listOf("Итер", "Люмин") else listOf("Aether", "Lumine"),
            selectedIndex = if (twin == "lumine") 1 else 0,
            onSelect = { twin = if (it == 1) "lumine" else "aether" },
        )

        Spacer(Modifier.height(10.dp))

        // 2. Custom Cyrillic name
        OutlinedTextField(
            value = customName,
            onValueChange = { customName = it },
            label = { Text(if (ru) "Имя в игре (поддерживает кириллицу)" else "In-game name (Cyrillic supported)") },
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

        // 3. Clearly Clickable Weapon Card (default: Клинок озарения, NO raw ID 11521, NO 11412 preset!)
        Text(
            text = if (ru) "Меч Путешественника" else "Traveler's Sword",
            style = MaterialTheme.typography.labelMedium,
            color = FypColors.TextSecondary,
        )
        Spacer(Modifier.height(6.dp))
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = FypColors.Surface,
            border = BorderStroke(1.dp, FypColors.BorderFrame),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showWeaponPicker = true },
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RarityPortrait(
                    imageUrl = selectedSword?.iconUrl.orEmpty(),
                    rarity = selectedSword?.rarity ?: 5,
                    contentDescription = selectedSword?.name ?: "Клинок озарения",
                    size = 44.dp,
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = selectedSword?.name ?: (if (ru) "Клинок озарения" else "Exaiphanes Blade"),
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (ru) "Нажмите, чтобы выбрать меч" else "Tap to change sword",
                        style = MaterialTheme.typography.labelSmall,
                        color = FypColors.Gold,
                    )
                }
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = FypColors.Gold)
            }
        }

        Spacer(Modifier.height(12.dp))

        // 4. Clearly Clickable 5-Slot GOOD Artifacts Card
        Text(
            text = if (ru) "Артефакты из GOOD ($equippedCount / 5 выбрано)" else "GOOD Artifacts ($equippedCount / 5 equipped)",
            style = MaterialTheme.typography.labelMedium.tnum(),
            color = FypColors.TextSecondary,
        )
        Spacer(Modifier.height(6.dp))
        val slotDefs = listOf(
            Triple("flower", if (ru) "Цветок" else "Flower", flowerId),
            Triple("plume", if (ru) "Перо" else "Plume", plumeId),
            Triple("sands", if (ru) "Часы" else "Sands", sandsId),
            Triple("goblet", if (ru) "Кубок" else "Goblet", gobletId),
            Triple("circlet", if (ru) "Корона" else "Circlet", circletId),
        )
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            slotDefs.forEach { (slotKey, slotLabel, selectedId) ->
                val art = selectedId?.let { artifactsById[it] }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = FypColors.Surface,
                    border = BorderStroke(1.dp, if (art != null) FypColors.GoldMuted else FypColors.BorderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showArtifactPickerSlot = slotKey },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(slotLabel, style = MaterialTheme.typography.labelMedium, color = FypColors.TextSecondary)
                            Text(
                                text = if (art != null) "${art.setKey} · +${art.level} (${art.mainStatKey})"
                                else if (accountArtifacts.isEmpty()) (if (ru) "Импортируйте GOOD для выбора" else "Import GOOD to pick")
                                else (if (ru) "Нажмите, чтобы выбрать артефакт" else "Tap to choose artifact"),
                                style = MaterialTheme.typography.bodySmall.tnum(),
                                color = if (art != null) FypColors.TextPrimary else FypColors.Gold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = FypColors.Gold, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // 5. All 7 Elements: BOTH Constellation (C0-C6, default C6) AND all 3 Talents (auto/skill/burst)!
        Text(
            text = if (ru) "Стихии: созвездия и 3 таланта отдельно" else "Elements: Constellations & 3 Talents each",
            style = MaterialTheme.typography.labelMedium,
            color = FypColors.TextSecondary,
        )
        Spacer(Modifier.height(6.dp))

        val allElems = listOf("anemo", "geo", "electro", "dendro", "hydro", "pyro", "cryo")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            allElems.forEach { el ->
                val sel = selectedElement == el
                val b = elementBuilds[el] ?: TravelerElementBuild(el)
                val color = FypColors.elementColor(el)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (sel) color.copy(alpha = 0.22f) else FypColors.Surface)
                        .border(1.dp, if (sel) color else FypColors.BorderSubtle, RoundedCornerShape(8.dp))
                        .clickable { selectedElement = el }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Image(
                        painter = painterResource(id = FypColors.elementIconRes(el)),
                        contentDescription = el,
                        modifier = Modifier.size(18.dp),
                        colorFilter = ColorFilter.tint(color),
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "C${b.constellation}",
                        style = MaterialTheme.typography.labelSmall.tnum(),
                        color = if (sel) FypColors.TextPrimary else FypColors.TextMuted,
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        val curBuild = elementBuilds[selectedElement] ?: TravelerElementBuild(selectedElement)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(FypColors.Surface)
                .border(1.dp, FypColors.BorderFrame, RoundedCornerShape(10.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = LlmCopyFormatter.localizeElement(selectedElement, ru),
                style = MaterialTheme.typography.titleSmall,
                color = FypColors.elementColor(selectedElement),
            )
            // Constellation C0..C6
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(if (ru) "Созвездие" else "Constellation", style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (0..6).forEach { cVal ->
                        val active = curBuild.constellation == cVal
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (active) FypColors.Parchment else FypColors.SurfaceRaised)
                                .clickable { elementBuilds[selectedElement] = curBuild.copy(constellation = cVal) }
                                .padding(horizontal = 7.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "C$cVal",
                                style = MaterialTheme.typography.labelSmall.tnum().copy(fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal),
                                color = if (active) FypColors.ParchmentInk else FypColors.TextSecondary,
                            )
                        }
                    }
                }
            }
            // All 3 Talent levels (auto / skill / burst)
            TravelerTalentRow(
                label = if (ru) "Обычная атака" else "Normal Attack",
                value = curBuild.talentAuto,
                onChange = { elementBuilds[selectedElement] = curBuild.copy(talentAuto = it) },
            )
            TravelerTalentRow(
                label = if (ru) "Элем. навык" else "Elemental Skill",
                value = curBuild.talentSkill,
                onChange = { elementBuilds[selectedElement] = curBuild.copy(talentSkill = it) },
            )
            TravelerTalentRow(
                label = if (ru) "Взрыв стихии" else "Elemental Burst",
                value = curBuild.talentBurst,
                onChange = { elementBuilds[selectedElement] = curBuild.copy(talentBurst = it) },
            )
        }

        Spacer(Modifier.height(14.dp))
        FypParchmentButton(
            text = if (ru) "Сохранить профиль ГГ" else "Save Traveler Profile",
            onClick = {
                val orderedBuilds = allElems.map { elementBuilds[it] ?: TravelerElementBuild(it) }
                vm.saveTravelerProfile(
                    savedProfile.copy(
                        twin = twin,
                        customName = customName.trim().ifBlank { if (ru) "Путешественник" else "Traveler" },
                        weaponId = weaponId,
                        flowerArtifactId = flowerId,
                        plumeArtifactId = plumeId,
                        sandsArtifactId = sandsId,
                        gobletArtifactId = gobletId,
                        circletArtifactId = circletId,
                        elementBuildsJson = vm.encodeTravelerBuilds(orderedBuilds),
                    ),
                )
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }

    // Sword Picker Sub-Modal (GOOD swords first, then full catalog — Exaiphanes Blade pinned at top, NO 11412 preset!)
    if (showWeaponPicker) {
        var q by remember { mutableStateOf("") }
        val goodSwordIds = remember(accountWeapons) { accountWeapons.map { it.weaponId }.toSet() }
        val sortedSwords = remember(swordsCatalog, goodSwordIds, q) {
            val ql = q.trim().lowercase()
            swordsCatalog
                .filter { ql.isEmpty() || it.name.lowercase().contains(ql) || it.goodKey.lowercase().contains(ql) }
                .sortedWith(
                    compareByDescending<com.sirezhakrutoi.fyp.data.model.WeaponRecord> { it.id == "11521" }
                        .thenByDescending { it.id in goodSwordIds }
                        .thenByDescending { it.rarity }
                        .thenBy { it.name },
                )
        }
        FypGameModal(
            title = if (ru) "Выбор меча для ГГ" else "Select Traveler's Sword",
            onDismiss = { showWeaponPicker = false },
            scrollable = false,
        ) {
            OutlinedTextField(
                value = q,
                onValueChange = { q = it },
                placeholder = { Text(if (ru) "Поиск меча..." else "Search sword...") },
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
            LazyColumn(modifier = Modifier.heightIn(max = 340.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(sortedSwords, key = { it.id }) { w ->
                    val inGood = w.id in goodSwordIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(FypColors.Surface)
                            .clickable {
                                weaponId = w.id
                                showWeaponPicker = false
                            }
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RarityPortrait(w.iconUrl, w.rarity, w.name, size = 38.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(w.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = listOf(
                                    "${w.rarity}★",
                                    if (w.id == "11521") (if (ru) "По умолчанию" else "Default") else "",
                                    if (inGood) "GOOD" else "",
                                ).filter { it.isNotBlank() }.joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (w.id == "11521" || inGood) FypColors.Gold else FypColors.TextMuted,
                            )
                        }
                    }
                }
            }
        }
    }

    // 5-Slot Artifact Picker Sub-Modal (from GOOD artifacts!)
    showArtifactPickerSlot?.let { slot ->
        val slotArts = remember(accountArtifacts, slot) {
            accountArtifacts
                .filter { it.slotKey.equals(slot, true) }
                .sortedWith(compareByDescending<com.sirezhakrutoi.fyp.data.local.AccountArtifactEntity> { it.rarity }.thenByDescending { it.level })
        }
        FypGameModal(
            title = if (ru) "Артефакт: $slot" else "Artifact: $slot",
            subtitle = if (ru) "Доступно из GOOD: ${slotArts.size}" else "From GOOD: ${slotArts.size}",
            onDismiss = { showArtifactPickerSlot = null },
            scrollable = false,
        ) {
            if (slotArts.isEmpty()) {
                Text(
                    text = if (ru) "В инвентаре GOOD пока нет артефактов этого слота. Импортируйте GOOD-файл во вкладке «Ещё» или «Расчёт»."
                    else "No artifacts for this slot found in GOOD. Import a GOOD JSON file first.",
                    style = MaterialTheme.typography.bodySmall,
                    color = FypColors.TextSecondary,
                )
            } else {
                FypOutlinedButton(
                    text = if (ru) "Снять артефакт" else "Unequip",
                    onClick = {
                        when (slot) {
                            "flower" -> flowerId = null
                            "plume" -> plumeId = null
                            "sands" -> sandsId = null
                            "goblet" -> gobletId = null
                            "circlet" -> circletId = null
                        }
                        showArtifactPickerSlot = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(slotArts, key = { it.id }) { art ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(FypColors.Surface)
                                .border(1.dp, FypColors.BorderSubtle, RoundedCornerShape(8.dp))
                                .clickable {
                                    when (slot) {
                                        "flower" -> flowerId = art.id
                                        "plume" -> plumeId = art.id
                                        "sands" -> sandsId = art.id
                                        "goblet" -> gobletId = art.id
                                        "circlet" -> circletId = art.id
                                    }
                                    showArtifactPickerSlot = null
                                }
                                .padding(10.dp),
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(art.setKey, style = MaterialTheme.typography.titleSmall, color = FypColors.TextPrimary)
                                Text("+${art.level} · ${art.rarity}★", style = MaterialTheme.typography.labelMedium.tnum(), color = FypColors.Gold)
                            }
                            Text(
                                text = "${art.mainStatKey}" + (if (art.location.isNotBlank()) " · ${art.location}" else ""),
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
private fun TravelerTalentRow(label: String, value: Int, onChange: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = FypColors.TextSecondary)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(FypColors.SurfaceRaised)
                    .clickable { if (value > 1) onChange(value - 1) },
                contentAlignment = Alignment.Center,
            ) {
                Text("−", style = MaterialTheme.typography.labelLarge, color = if (value > 1) FypColors.TextPrimary else FypColors.TextMuted)
            }
            Text(
                text = "$value",
                style = MaterialTheme.typography.labelLarge.tnum().copy(fontWeight = FontWeight.SemiBold),
                color = FypColors.Gold,
                modifier = Modifier.padding(horizontal = 10.dp),
            )
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(FypColors.SurfaceRaised)
                    .clickable { if (value < 10) onChange(value + 1) },
                contentAlignment = Alignment.Center,
            ) {
                Text("+", style = MaterialTheme.typography.labelLarge, color = if (value < 10) FypColors.TextPrimary else FypColors.TextMuted)
            }
        }
    }
}
