package com.sirezhakrutoi.fyp.ui.modals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import com.sirezhakrutoi.fyp.data.local.AccountCharacterEntity
import com.sirezhakrutoi.fyp.data.local.ArtifactSlotPlan
import com.sirezhakrutoi.fyp.data.local.GoalMeta
import com.sirezhakrutoi.fyp.data.local.PlannerSubtaskEntity
import com.sirezhakrutoi.fyp.data.local.PlannerTaskWithSubtasks
import com.sirezhakrutoi.fyp.data.local.TravelerProfileEntity
import com.sirezhakrutoi.fyp.data.local.WeaponBuildMeta
import com.sirezhakrutoi.fyp.data.model.ArtifactSetRecord
import com.sirezhakrutoi.fyp.data.model.CharacterRecord
import com.sirezhakrutoi.fyp.data.model.LoadedDataset
import com.sirezhakrutoi.fyp.data.model.MaterialRecord
import com.sirezhakrutoi.fyp.data.model.WeaponRecord
import com.sirezhakrutoi.fyp.domain.LlmCopyFormatter
import com.sirezhakrutoi.fyp.domain.ResourceCalculatorEngine
import com.sirezhakrutoi.fyp.ui.components.FypGameModal
import com.sirezhakrutoi.fyp.ui.components.FypOutlinedButton
import com.sirezhakrutoi.fyp.ui.components.FypParchmentButton
import com.sirezhakrutoi.fyp.ui.components.FypSegmentBar
import com.sirezhakrutoi.fyp.ui.components.RarityPortrait
import com.sirezhakrutoi.fyp.ui.screens.filterSelectedTravelerTwin
import com.sirezhakrutoi.fyp.ui.screens.resolveArchiveCharName
import com.sirezhakrutoi.fyp.ui.theme.FypColors
import com.sirezhakrutoi.fyp.ui.theme.FypDimens
import com.sirezhakrutoi.fyp.ui.theme.tnum
import java.util.UUID

data class PlannerGoalDraft(
    val existingTaskId: String?,
    val title: String,
    val notes: String,
    val priority: String,
    val category: String,
    val characterId: String?,
    val weaponId: String?,
    val artifactSetIds: List<String>,
    val goalMetaJson: String = "",
    val estimatedResin: Int,
    val subtasks: List<PlannerSubtaskEntity>,
)

private data class DraftSubtask(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val current: String = "0",
    val target: String = "1",
    val materialId: String? = null,
    val dungeonDaysCsv: String = "",
    val sourceGroup: String = "",
    val weeklyCollectedWeekKey: String = "",
)

private enum class EditorPickerKind { CHARACTER, WEAPON, ARTIFACT_SET, MATERIAL }

@Composable
fun PlanTaskEditorModal(
    existing: PlannerTaskWithSubtasks?,
    dataset: LoadedDataset,
    traveler: TravelerProfileEntity,
    accountCharacters: List<AccountCharacterEntity>,
    showBeta: Boolean,
    lang: String,
    onDismiss: () -> Unit,
    onSave: (PlannerGoalDraft) -> Unit,
) {
    val ru = lang == "ru"
    val chars = remember(dataset, lang, showBeta, traveler.twin) {
        filterSelectedTravelerTwin(dataset.characters(lang, showBeta), traveler)
    }
    val weapons = remember(dataset, lang, showBeta) {
        dataset.weapons(lang, showBeta).filter { it.rarity >= 3 }
    }
    val artifactSets = dataset.artifactSets
    val accCharsById = remember(accountCharacters) { accountCharacters.associateBy { it.characterId } }
    val existingMeta = remember(existing) { existing?.task?.parsedMeta() ?: GoalMeta() }

    val initialIsGame = remember(existing) {
        if (existing == null) true
        else existing.task.characterId != null ||
            existing.task.weaponId != null ||
            existing.task.artifactSetIds().isNotEmpty() ||
            existing.task.category in setOf("characters", "weapons", "artifacts") ||
            existing.subtasks.any { it.materialId != null }
    }
    var editorMode by remember { mutableIntStateOf(if (initialIsGame) 0 else 1) } // 0 = Game Goal, 1 = Manual Note
    var gameSubMode by remember {
        mutableIntStateOf(
            when (existing?.task?.category) {
                "weapons" -> 1
                "artifacts" -> 2
                else -> 0
            },
        )
    }

    var title by remember { mutableStateOf(existing?.task?.title ?: "") }
    var titleTouched by remember { mutableStateOf(existing != null) }
    var notes by remember { mutableStateOf(existing?.task?.notes ?: "") }
    var priority by remember { mutableStateOf(existing?.task?.priority ?: "P1") }

    // Game entity selections
    var selectedCharId by remember { mutableStateOf(existing?.task?.characterId) }
    var selectedWeaponId by remember { mutableStateOf(existing?.task?.weaponId) }
    val selectedArtifactIds = remember {
        mutableStateListOf<String>().apply {
            existing?.task?.artifactSetIds()?.forEach { add(it) }
        }
    }

    // Character / Weapon level & talent builders (initialized from saved GoalMeta!)
    var curLevel by remember { mutableIntStateOf(existingMeta.currentLevel?.coerceIn(1, 90) ?: 1) }
    var curAscended by remember { mutableStateOf(existingMeta.currentAscended) }
    var tgtLevel by remember { mutableIntStateOf(existingMeta.targetLevel?.coerceIn(1, 90) ?: 90) }
    var tgtAscended by remember { mutableStateOf(existingMeta.targetAscended) }
    var curT1 by remember { mutableIntStateOf(existingMeta.currentTalents?.getOrNull(0)?.coerceIn(1, 10) ?: 1) }
    var curT2 by remember { mutableIntStateOf(existingMeta.currentTalents?.getOrNull(1)?.coerceIn(1, 10) ?: 1) }
    var curT3 by remember { mutableIntStateOf(existingMeta.currentTalents?.getOrNull(2)?.coerceIn(1, 10) ?: 1) }
    var tgtT1 by remember { mutableIntStateOf(existingMeta.targetTalents?.getOrNull(0)?.coerceIn(1, 10) ?: 1) }
    var tgtT2 by remember { mutableIntStateOf(existingMeta.targetTalents?.getOrNull(1)?.coerceIn(1, 10) ?: 9) }
    var tgtT3 by remember { mutableIntStateOf(existingMeta.targetTalents?.getOrNull(2)?.coerceIn(1, 10) ?: 9) }

    val initWeaponUpgrade = existingMeta.weaponBuild?.needsUpgrade
        ?: (existing?.subtasks?.any { it.sourceGroup == "weapon" } == true && existing.task.category == "characters")
    var includeWeaponMats by remember { mutableStateOf(initWeaponUpgrade) }
    var weaponCurLevel by remember { mutableIntStateOf(existingMeta.weaponBuild?.currentLevel?.coerceIn(1, 90) ?: 1) }
    var weaponCurAscended by remember { mutableStateOf(existingMeta.weaponBuild?.currentAscended ?: false) }
    var weaponTgtLevel by remember { mutableIntStateOf(existingMeta.weaponBuild?.targetLevel?.coerceIn(1, 90) ?: 90) }
    var weaponTgtAscended by remember { mutableStateOf(existingMeta.weaponBuild?.targetAscended ?: false) }

    var artifactNote by remember { mutableStateOf(existingMeta.artifactNote) }
    var artifactRunsTarget by remember {
        mutableStateOf(
            if (existing?.task?.category == "artifacts") {
                existing.sortedSubtasks.firstOrNull()?.target?.toString() ?: "0"
            } else "0",
        )
    }
    var calcMaterialsDirty by remember { mutableStateOf(existing == null) }

    // Manual / Custom subtasks (preserve sourceGroup and weeklyCollectedWeekKey!)
    val draftSubs = remember {
        mutableStateListOf<DraftSubtask>().apply {
            existing?.sortedSubtasks?.forEach { s ->
                add(
                    DraftSubtask(
                        id = s.id,
                        title = s.title,
                        current = s.current.toString(),
                        target = s.target.toString(),
                        materialId = s.materialId,
                        dungeonDaysCsv = s.dungeonDaysCsv,
                        sourceGroup = s.sourceGroup,
                        weeklyCollectedWeekKey = s.weeklyCollectedWeekKey,
                    ),
                )
            }
        }
    }

    var activePicker by remember { mutableStateOf<EditorPickerKind?>(null) }

    val selectedChar = remember(chars, selectedCharId) { selectedCharId?.let { id -> chars.firstOrNull { it.id == id } } }
    val selectedWeapon = remember(weapons, selectedWeaponId) { selectedWeaponId?.let { id -> weapons.firstOrNull { it.id == id } } }
    val selectedCharName = selectedChar?.let { resolveArchiveCharName(it, traveler, ru) }
    val kqmForChar = remember(selectedCharId, dataset.kqmGuides) { selectedCharId?.let { dataset.kqmGuides[it] } }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = FypColors.Surface,
        unfocusedContainerColor = FypColors.Surface,
        focusedBorderColor = FypColors.Gold,
        unfocusedBorderColor = FypColors.BorderFrame,
        focusedTextColor = FypColors.TextPrimary,
        unfocusedTextColor = FypColors.TextPrimary,
    )

    // Helper: compute auto materials for current Game Goal selections (keeping weapon subtasks tagged sourceGroup="weapon"!)
    fun previewGameBuild(): Pair<Int, List<PlannerSubtaskEntity>> {
        val existingByGroupMat = existing?.sortedSubtasks
            ?.filter { !it.materialId.isNullOrBlank() }
            ?.associateBy { "${it.sourceGroup}:${it.materialId}" }
            .orEmpty()
        val existingByMat = existing?.sortedSubtasks
            ?.filter { !it.materialId.isNullOrBlank() }
            ?.associateBy { it.materialId!! }
            .orEmpty()

        return when (gameSubMode) {
            0 -> {
                val ch = selectedChar ?: return 0 to emptyList()
                val charCalc = ResourceCalculatorEngine.calculateCharacter(
                    character = ch,
                    currentLevel = curLevel,
                    targetLevel = tgtLevel,
                    currentTalents = Triple(curT1, curT2, curT3),
                    targetTalents = Triple(tgtT1, tgtT2, tgtT3),
                    materialsCatalog = dataset.materials,
                    lang = lang,
                    currentAscended = curAscended,
                    targetAscended = tgtAscended,
                    displayNameOverride = selectedCharName,
                )
                var totalResin = charCalc.estimatedResin
                val generated = mutableListOf<PlannerSubtaskEntity>()
                ResourceCalculatorEngine.toPlannerGoal(
                    result = charCalc,
                    category = "characters",
                    characterId = ch.id,
                    weaponId = selectedWeaponId,
                    sortOrder = 0,
                    lang = lang,
                    sourceGroup = "character",
                ).second.forEach { s ->
                    val prev = s.materialId?.let { mid -> existingByGroupMat["character:$mid"] ?: existingByMat[mid] }
                    val cur = prev?.current ?: 0
                    generated.add(
                        s.copy(
                            current = cur,
                            done = (prev?.done == true) || cur >= s.target,
                            weeklyCollectedWeekKey = prev?.weeklyCollectedWeekKey.orEmpty(),
                        ),
                    )
                }
                if (includeWeaponMats && selectedWeapon != null) {
                    val wCalc = ResourceCalculatorEngine.calculateWeapon(
                        weapon = selectedWeapon,
                        currentLevel = weaponCurLevel,
                        targetLevel = weaponTgtLevel,
                        materialsCatalog = dataset.materials,
                        lang = lang,
                        currentAscended = weaponCurAscended,
                        targetAscended = weaponTgtAscended,
                    )
                    totalResin += wCalc.estimatedResin
                    ResourceCalculatorEngine.toPlannerGoal(
                        result = wCalc,
                        category = "weapons",
                        characterId = null,
                        weaponId = selectedWeapon.id,
                        sortOrder = 0,
                        lang = lang,
                        sourceGroup = "weapon",
                    ).second.forEach { s ->
                        val prev = s.materialId?.let { mid -> existingByGroupMat["weapon:$mid"] }
                        val cur = prev?.current ?: 0
                        generated.add(
                            s.copy(
                                current = cur,
                                done = (prev?.done == true) || cur >= s.target,
                                weeklyCollectedWeekKey = prev?.weeklyCollectedWeekKey.orEmpty(),
                            ),
                        )
                    }
                }
                totalResin to generated
            }
            1 -> {
                val w = selectedWeapon ?: return 0 to emptyList()
                val wCalc = ResourceCalculatorEngine.calculateWeapon(
                    weapon = w,
                    currentLevel = curLevel,
                    targetLevel = tgtLevel,
                    materialsCatalog = dataset.materials,
                    lang = lang,
                    currentAscended = curAscended,
                    targetAscended = tgtAscended,
                )
                val subs = ResourceCalculatorEngine.toPlannerGoal(
                    result = wCalc,
                    category = "weapons",
                    characterId = null,
                    weaponId = w.id,
                    sortOrder = 0,
                    lang = lang,
                    sourceGroup = "weapon",
                ).second.map { s ->
                    val prev = s.materialId?.let { existingByMat[it] }
                    val cur = prev?.current ?: 0
                    s.copy(
                        current = cur,
                        done = (prev?.done == true) || cur >= s.target,
                        weeklyCollectedWeekKey = prev?.weeklyCollectedWeekKey.orEmpty(),
                    )
                }
                wCalc.estimatedResin to subs
            }
            else -> {
                val runs = (artifactRunsTarget.toIntOrNull() ?: 0).coerceIn(0, 500)
                if (runs <= 0) {
                    0 to emptyList()
                } else {
                    val resin = runs * 20
                    val setNames = selectedArtifactIds.mapNotNull { dataset.artifactSetById(it)?.localizedName(lang) }
                    val stepTitle = if (setNames.isNotEmpty()) {
                        if (ru) "Заходы в данж: ${setNames.joinToString(" + ")}" else "Domain runs: ${setNames.joinToString(" + ")}"
                    } else {
                        if (ru) "Заходы в данж артефактов" else "Artifact domain runs"
                    }
                    val prev = existing?.sortedSubtasks?.firstOrNull()
                    resin to listOf(
                        PlannerSubtaskEntity(
                            id = prev?.id ?: UUID.randomUUID().toString(),
                            taskId = existing?.task?.id ?: "",
                            title = stepTitle,
                            current = prev?.current ?: 0,
                            target = runs,
                            done = prev?.done ?: false,
                            materialId = null,
                            sortOrder = 0,
                        ),
                    )
                }
            }
        }
    }

    fun autoTitle(): String = when (gameSubMode) {
        0 -> selectedChar?.let {
            val cLbl = ResourceCalculatorEngine.formatLevel(curLevel, curAscended)
            val tLbl = ResourceCalculatorEngine.formatLevel(tgtLevel, tgtAscended)
            if (ru) "Прокачать ${selectedCharName ?: it.name} ($cLbl→$tLbl, $tgtT1/$tgtT2/$tgtT3)"
            else "Build ${selectedCharName ?: it.name} ($cLbl→$tLbl, $tgtT1/$tgtT2/$tgtT3)"
        } ?: ""
        1 -> selectedWeapon?.let {
            val cLbl = ResourceCalculatorEngine.formatLevel(curLevel, curAscended)
            val tLbl = ResourceCalculatorEngine.formatLevel(tgtLevel, tgtAscended)
            if (ru) "Прокачать ${it.name} ($cLbl→$tLbl)" else "Upgrade ${it.name} ($cLbl→$tLbl)"
        } ?: ""
        else -> {
            val names = selectedArtifactIds.mapNotNull { dataset.artifactSetById(it)?.localizedName(lang) }
            if (names.isEmpty()) "" else if (ru) "Артефакты: ${names.joinToString(" + ")}" else "Artifacts: ${names.joinToString(" + ")}"
        }
    }

    FypGameModal(
        title = if (existing == null) (if (ru) "Новая цель" else "New Goal") else (if (ru) "Редактировать цель" else "Edit Goal"),
        onDismiss = onDismiss,
    ) {
        // Two clear modes: Игровая цель (из базы) vs Ручная заметка
        FypSegmentBar(
            items = if (ru) listOf("Игровая цель", "Ручная заметка") else listOf("Game Goal", "Manual Note"),
            selectedIndex = editorMode,
            onSelect = { editorMode = it },
        )

        Spacer(Modifier.height(10.dp))

        if (editorMode == 0) {
            // Game Goal sub-mode: Персонаж / Оружие / Артефакты
            FypSegmentBar(
                items = if (ru) listOf("Персонаж", "Оружие", "Артефакты") else listOf("Character", "Weapon", "Artifacts"),
                selectedIndex = gameSubMode,
                onSelect = { idx ->
                    gameSubMode = idx
                    calcMaterialsDirty = true
                    if (!titleTouched) title = autoTitle()
                },
            )
            Spacer(Modifier.height(10.dp))

            when (gameSubMode) {
                0 -> {
                    // Character selector card
                    EntitySelectorCard(
                        label = if (ru) "Персонаж" else "Character",
                        selectedName = selectedCharName,
                        iconUrl = selectedChar?.iconUrl,
                        rarity = selectedChar?.rarity ?: 5,
                        element = selectedChar?.element,
                        placeholder = if (ru) "Выбрать персонажа из базы" else "Pick character from database",
                        onClick = { activePicker = EditorPickerKind.CHARACTER },
                    )

                    if (selectedChar != null) {
                        Spacer(Modifier.height(8.dp))
                        // Exact level & ascension strip
                        CompactLevelRow(
                            curLevel = curLevel,
                            curAscended = curAscended,
                            tgtLevel = tgtLevel,
                            tgtAscended = tgtAscended,
                            ru = ru,
                            onChange = { cl, ca, tl, ta ->
                                curLevel = cl; curAscended = ca; tgtLevel = tl; tgtAscended = ta
                                calcMaterialsDirty = true
                                if (!titleTouched) title = autoTitle()
                            },
                        )

                        Spacer(Modifier.height(8.dp))
                        // Compact talent targets
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(if (ru) "Таланты (цель)" else "Target Talents", style = MaterialTheme.typography.labelMedium, color = FypColors.TextSecondary)
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                listOf(Triple(1, 9, 9) to "1/9/9", Triple(1, 10, 10) to "1/10/10", Triple(10, 10, 10) to "10/10/10").forEach { (tr, lbl) ->
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = FypColors.Surface,
                                        border = BorderStroke(1.dp, FypColors.BorderFrame),
                                        modifier = Modifier.clickable {
                                            tgtT1 = maxOf(curT1, tr.first)
                                            tgtT2 = maxOf(curT2, tr.second)
                                            tgtT3 = maxOf(curT3, tr.third)
                                            calcMaterialsDirty = true
                                            if (!titleTouched) title = autoTitle()
                                        },
                                    ) {
                                        Text(lbl, style = MaterialTheme.typography.labelSmall.tnum(), color = FypColors.Gold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(5.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            CompactTalentChip(if (ru) "Атака" else "AA", curT1, tgtT1, Modifier.weight(1f)) { nc, nt ->
                                curT1 = nc; tgtT1 = nt; calcMaterialsDirty = true; if (!titleTouched) title = autoTitle()
                            }
                            CompactTalentChip(if (ru) "Навык" else "Skill", curT2, tgtT2, Modifier.weight(1f)) { nc, nt ->
                                curT2 = nc; tgtT2 = nt; calcMaterialsDirty = true; if (!titleTouched) title = autoTitle()
                            }
                            CompactTalentChip(if (ru) "Ульта" else "Burst", curT3, tgtT3, Modifier.weight(1f)) { nc, nt ->
                                curT3 = nc; tgtT3 = nt; calcMaterialsDirty = true; if (!titleTouched) title = autoTitle()
                            }
                        }

                        // Optional attached Weapon (KQM-recommended first!)
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (ru) "Оружие (опционально)" else "Weapon (optional)",
                                style = MaterialTheme.typography.labelMedium,
                                color = FypColors.Gold,
                            )
                            if (selectedWeapon != null) {
                                Text(
                                    text = if (ru) "Убрать" else "Clear",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = FypColors.SemDanger,
                                    modifier = Modifier.clickable {
                                        selectedWeaponId = null
                                        includeWeaponMats = false
                                        calcMaterialsDirty = true
                                    },
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        EntitySelectorCard(
                            label = null,
                            selectedName = selectedWeapon?.name,
                            iconUrl = selectedWeapon?.iconUrl,
                            rarity = selectedWeapon?.rarity ?: 4,
                            element = null,
                            placeholder = if (ru) "Прикрепить оружие (сначала KQM)" else "Attach weapon (KQM first)",
                            onClick = { activePicker = EditorPickerKind.WEAPON },
                        )
                        if (selectedWeapon != null) {
                            Spacer(Modifier.height(6.dp))
                            FypSegmentBar(
                                items = if (ru) listOf("Уже готово", "Нужно прокачивать") else listOf("Already ready", "Needs upgrade"),
                                selectedIndex = if (includeWeaponMats) 1 else 0,
                                onSelect = { idx ->
                                    includeWeaponMats = (idx == 1)
                                    calcMaterialsDirty = true
                                },
                            )
                            if (includeWeaponMats) {
                                Spacer(Modifier.height(6.dp))
                                CompactLevelRow(
                                    curLevel = weaponCurLevel,
                                    curAscended = weaponCurAscended,
                                    tgtLevel = weaponTgtLevel,
                                    tgtAscended = weaponTgtAscended,
                                    ru = ru,
                                    onChange = { cl, ca, tl, ta ->
                                        weaponCurLevel = cl
                                        weaponCurAscended = ca
                                        weaponTgtLevel = tl
                                        weaponTgtAscended = ta
                                        calcMaterialsDirty = true
                                    },
                                )
                            }
                        }

                        // Optional attached Artifact Set(s) (KQM-recommended first!)
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (ru) "Артефакты (до 2 сетов, опционально)" else "Artifact Sets (up to 2, optional)",
                                style = MaterialTheme.typography.labelMedium,
                                color = FypColors.Gold,
                            )
                            if (selectedArtifactIds.isNotEmpty()) {
                                Text(
                                    text = if (ru) "Очистить" else "Clear",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = FypColors.SemDanger,
                                    modifier = Modifier.clickable { selectedArtifactIds.clear() },
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        ArtifactSetMultiChipRow(
                            selectedIds = selectedArtifactIds,
                            dataset = dataset,
                            lang = lang,
                            onAddClick = { activePicker = EditorPickerKind.ARTIFACT_SET },
                            onRemove = { selectedArtifactIds.remove(it) },
                        )
                        if (selectedArtifactIds.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(
                                value = artifactNote,
                                onValueChange = { artifactNote = it },
                                label = {
                                    Text(
                                        if (ru) "Желаемые статы сета (напр. КШ/КУ, ВЭ, АТК%)"
                                        else "Desired stats (e.g. CRIT, ER, ATK%)",
                                    )
                                },
                                singleLine = true,
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                1 -> {
                    // Standalone Weapon Goal
                    EntitySelectorCard(
                        label = if (ru) "Оружие" else "Weapon",
                        selectedName = selectedWeapon?.name,
                        iconUrl = selectedWeapon?.iconUrl,
                        rarity = selectedWeapon?.rarity ?: 5,
                        element = null,
                        placeholder = if (ru) "Выбрать оружие из базы" else "Pick weapon from database",
                        onClick = { activePicker = EditorPickerKind.WEAPON },
                    )
                    if (selectedWeapon != null) {
                        Spacer(Modifier.height(8.dp))
                        CompactLevelRow(
                            curLevel = curLevel,
                            curAscended = curAscended,
                            tgtLevel = tgtLevel,
                            tgtAscended = tgtAscended,
                            ru = ru,
                            onChange = { cl, ca, tl, ta ->
                                curLevel = cl; curAscended = ca; tgtLevel = tl; tgtAscended = ta
                                calcMaterialsDirty = true
                                if (!titleTouched) title = autoTitle()
                            },
                        )
                    }
                }

                else -> {
                    // Standalone Artifact Set Goal (5-slot interactive checklist + optional domain runs target)
                    Text(
                        text = if (ru) "Выберите сет артефактов (1 для 4 кусков или 2 для 2+2)" else "Pick artifact set (1 for 4pc or 2 for 2+2)",
                        style = MaterialTheme.typography.labelMedium,
                        color = FypColors.TextSecondary,
                    )
                    Spacer(Modifier.height(6.dp))
                    ArtifactSetMultiChipRow(
                        selectedIds = selectedArtifactIds,
                        dataset = dataset,
                        lang = lang,
                        onAddClick = { activePicker = EditorPickerKind.ARTIFACT_SET },
                        onRemove = { selectedArtifactIds.remove(it) },
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = artifactNote,
                        onValueChange = { artifactNote = it },
                        label = {
                            Text(
                                if (ru) "Желаемые мейнстаты/сабстаты (напр. Часы АТК%, Кубок Крио, КШ/КУ)"
                                else "Desired main/substats (e.g. ATK% Sands, Cryo Goblet, CRIT)",
                            )
                        },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = artifactRunsTarget,
                        onValueChange = {
                            artifactRunsTarget = it.filter { ch -> ch.isDigit() }.take(3)
                            calcMaterialsDirty = true
                        },
                        label = {
                            Text(
                                if (ru) "Заходов в данж (опционально; 0 = чеклист 5 слотов)"
                                else "Domain runs target (optional; 0 = 5-slot checklist)",
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // Extra DB materials picker (only materials from database, never typed manually!)
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (ru) "Материалы цели" else "Goal Materials",
                    style = MaterialTheme.typography.titleSmall,
                    color = FypColors.TextPrimary,
                )
                FypOutlinedButton(
                    text = if (ru) "+ Материал из базы" else "+ DB Material",
                    icon = Icons.Rounded.Add,
                    onClick = { activePicker = EditorPickerKind.MATERIAL },
                )
            }
            if (existing != null && !calcMaterialsDirty) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (ru) "Текущие материалы цели сохранены (${draftSubs.size}). Измените уровень/таланты выше, чтобы пересчитать их автоматически."
                    else "Existing goal materials kept (${draftSubs.size}). Adjust levels/talents above to auto-recalculate.",
                    style = MaterialTheme.typography.labelSmall,
                    color = FypColors.TextMuted,
                )
            } else if (selectedChar != null || selectedWeapon != null || selectedArtifactIds.isNotEmpty()) {
                val (estResin, previewSubs) = remember(
                    gameSubMode, selectedCharId, selectedWeaponId, selectedArtifactIds.toList(),
                    curLevel, curAscended, tgtLevel, tgtAscended, curT1, curT2, curT3, tgtT1, tgtT2, tgtT3,
                    includeWeaponMats, weaponCurLevel, weaponCurAscended, weaponTgtLevel, weaponTgtAscended, artifactRunsTarget,
                ) { previewGameBuild() }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (gameSubMode == 2 && previewSubs.isEmpty()) {
                        if (ru) "В карточке откроется интерактивный чеклист из 5 слотов артефактов"
                        else "Card will show interactive 5-slot artifact checklist"
                    } else {
                        if (ru) "Автоматически добавится материалов: ${previewSubs.size} · ~$estResin смолы"
                        else "Auto-calculated materials: ${previewSubs.size} · ~$estResin resin"
                    },
                    style = MaterialTheme.typography.labelSmall.tnum(),
                    color = FypColors.Gold,
                )
            }

            // Show existing/extra materials (and preserve manual steps if editing an imported goal)
            if (draftSubs.isNotEmpty() && ((existing != null && !calcMaterialsDirty) || draftSubs.any { it.materialId != null })) {
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    draftSubs.forEachIndexed { idx, sub ->
                        val mat = sub.materialId?.let { dataset.materials[it] }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(FypColors.Surface)
                                .border(1.dp, FypColors.BorderSubtle, RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (mat != null) {
                                RarityPortrait(mat.iconUrl, mat.rarity, mat.localizedName(lang), size = 30.dp)
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(
                                text = mat?.localizedName(lang) ?: sub.title,
                                style = MaterialTheme.typography.bodySmall,
                                color = FypColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = sub.target,
                                onValueChange = { v -> draftSubs[idx] = sub.copy(target = v.filter { ch -> ch.isDigit() }.take(8)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                colors = fieldColors,
                                modifier = Modifier.width(86.dp),
                            )
                            IconButton(onClick = { draftSubs.removeAt(idx) }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Rounded.DeleteOutline, null, tint = FypColors.SemDanger, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Common Title + Priority + Notes
        OutlinedTextField(
            value = title,
            onValueChange = {
                title = it
                titleTouched = true
            },
            label = {
                Text(
                    if (editorMode == 0) (if (ru) "Название цели (авто или своё)" else "Goal title (auto or custom)")
                    else (if (ru) "Название заметки" else "Note title"),
                )
            },
            singleLine = true,
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(10.dp))
        Text(if (ru) "Приоритет" else "Priority", style = MaterialTheme.typography.labelMedium, color = FypColors.TextSecondary)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            listOf("P1", "P2", "P3", "P4").forEach { p ->
                val sel = priority == p
                val pColor = FypColors.priorityColor(p)
                Surface(
                    shape = RoundedCornerShape(FypDimens.RadiusControl),
                    color = if (sel) pColor.copy(alpha = 0.22f) else FypColors.Surface,
                    border = BorderStroke(1.dp, if (sel) pColor else FypColors.BorderSubtle),
                    modifier = Modifier.weight(1f).clickable { priority = p },
                ) {
                    Box(Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = p,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = if (sel) pColor else FypColors.TextSecondary,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text(if (ru) "Заметки (опционально)" else "Notes (optional)") },
            minLines = 2,
            maxLines = 4,
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth(),
        )

        // Manual checklist steps ONLY in Manual Note mode
        if (editorMode == 1) {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(if (ru) "Подзадачи" else "Checklist", style = MaterialTheme.typography.titleSmall, color = FypColors.TextPrimary)
                FypOutlinedButton(
                    text = if (ru) "Добавить шаг" else "Add Step",
                    icon = Icons.Rounded.Add,
                    onClick = { draftSubs.add(DraftSubtask()) },
                )
            }
            Spacer(Modifier.height(6.dp))
            draftSubs.forEachIndexed { idx, sub ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(FypColors.Surface)
                        .border(1.dp, FypColors.BorderSubtle, RoundedCornerShape(8.dp))
                        .padding(8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = sub.title,
                            onValueChange = { draftSubs[idx] = sub.copy(title = it) },
                            placeholder = { Text(if (ru) "Название шага" else "Step title") },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { draftSubs.removeAt(idx) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = FypColors.SemDanger, modifier = Modifier.size(20.dp))
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = sub.current,
                            onValueChange = { v -> draftSubs[idx] = sub.copy(current = v.filter { it.isDigit() }) },
                            label = { Text(if (ru) "Есть" else "Now") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = sub.target,
                            onValueChange = { v -> draftSubs[idx] = sub.copy(target = v.filter { it.isDigit() }) },
                            label = { Text(if (ru) "Цель" else "Goal") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        val effectiveTitle = title.trim().ifBlank { if (editorMode == 0) autoTitle() else "" }
        val canSave = if (editorMode == 0) {
            effectiveTitle.isNotBlank() && when (gameSubMode) {
                0 -> selectedChar != null
                1 -> selectedWeapon != null
                else -> selectedArtifactIds.isNotEmpty()
            }
        } else {
            effectiveTitle.isNotBlank()
        }

        FypParchmentButton(
            text = if (ru) "Сохранить цель" else "Save Goal",
            enabled = canSave,
            onClick = {
                val existingSubById = existing?.subtasks?.associateBy { it.id }.orEmpty()
                if (editorMode == 1) {
                    val manualSubs = draftSubs
                        .filter { it.title.isNotBlank() }
                        .mapIndexed { idx, d ->
                            val tgt = (d.target.toIntOrNull() ?: 1).coerceAtLeast(1)
                            val cur = (d.current.toIntOrNull() ?: 0).coerceAtLeast(0)
                            val prevDone = existingSubById[d.id]?.done == true && cur == existingSubById[d.id]?.current
                            PlannerSubtaskEntity(
                                id = d.id,
                                taskId = existing?.task?.id ?: "",
                                title = d.title.trim(),
                                current = cur,
                                target = tgt,
                                done = prevDone || cur >= tgt,
                                materialId = null,
                                dungeonDaysCsv = "",
                                sortOrder = idx,
                                sourceGroup = d.sourceGroup,
                                weeklyCollectedWeekKey = d.weeklyCollectedWeekKey,
                            )
                        }
                    onSave(
                        PlannerGoalDraft(
                            existingTaskId = existing?.task?.id,
                            title = effectiveTitle,
                            notes = notes.trim(),
                            priority = priority,
                            category = if (existing?.task?.category == "content") "content" else "personal",
                            characterId = null,
                            weaponId = null,
                            artifactSetIds = emptyList(),
                            goalMetaJson = existing?.task?.goalMetaJson.orEmpty(),
                            estimatedResin = 0,
                            subtasks = manualSubs,
                        ),
                    )
                } else {
                    val cat = when (gameSubMode) {
                        0 -> "characters"
                        1 -> "weapons"
                        else -> "artifacts"
                    }
                    val hasArtifactChecklist = (gameSubMode == 0 && selectedArtifactIds.isNotEmpty()) || gameSubMode == 2
                    val savedSlots: List<ArtifactSlotPlan> = if (hasArtifactChecklist) {
                        existingMeta.normalizedArtifactSlots()
                    } else {
                        emptyList()
                    }
                    val savedWeaponBuild: WeaponBuildMeta? = if (gameSubMode == 0 && selectedWeaponId != null) {
                        WeaponBuildMeta(
                            needsUpgrade = includeWeaponMats,
                            currentLevel = weaponCurLevel,
                            currentAscended = weaponCurAscended,
                            targetLevel = weaponTgtLevel,
                            targetAscended = weaponTgtAscended,
                        )
                    } else null
                    val savedMeta = GoalMeta(
                        currentLevel = if (gameSubMode in 0..1) curLevel else null,
                        currentAscended = if (gameSubMode in 0..1) curAscended else false,
                        targetLevel = if (gameSubMode in 0..1) tgtLevel else null,
                        targetAscended = if (gameSubMode in 0..1) tgtAscended else false,
                        highCapTarget = if (gameSubMode == 0) existingMeta.highCapTarget else 90,
                        currentTalents = if (gameSubMode == 0) listOf(curT1, curT2, curT3) else null,
                        targetTalents = if (gameSubMode == 0) listOf(tgtT1, tgtT2, tgtT3) else null,
                        weaponBuild = savedWeaponBuild,
                        artifactSlots = savedSlots,
                        artifactNote = if (hasArtifactChecklist) artifactNote.trim() else "",
                    )

                    val (estResin, finalSubs) = if (existing != null && !calcMaterialsDirty) {
                        val kept = draftSubs.mapIndexed { idx, d ->
                            val tgt = (d.target.toIntOrNull() ?: 1).coerceAtLeast(1)
                            val cur = (d.current.toIntOrNull() ?: 0).coerceAtLeast(0)
                            val prev = existingSubById[d.id]
                            PlannerSubtaskEntity(
                                id = d.id,
                                taskId = existing.task.id,
                                title = d.title.trim(),
                                current = cur,
                                target = tgt,
                                done = (prev?.done == true && cur == prev.current) || cur >= tgt,
                                materialId = d.materialId,
                                dungeonDaysCsv = d.dungeonDaysCsv,
                                sortOrder = idx,
                                sourceGroup = d.sourceGroup,
                                weeklyCollectedWeekKey = d.weeklyCollectedWeekKey,
                            )
                        }
                        existing.task.estimatedResin to kept
                    } else {
                        val (autoResin, autoSubs) = previewGameBuild()
                        val merged = linkedMapOf<String, PlannerSubtaskEntity>()
                        autoSubs.forEach { s ->
                            val key = if (s.materialId != null) "${s.sourceGroup}:${s.materialId}" else s.id
                            merged[key] = s
                        }
                        val autoMatIds = autoSubs.mapNotNull { it.materialId }.toSet()
                        // Merge any extra DB materials added via "+ Материал из базы"
                        draftSubs.filter { it.materialId != null && it.materialId !in autoMatIds }.forEach { extra ->
                            val tgt = (extra.target.toIntOrNull() ?: 1).coerceAtLeast(1)
                            val cur = (extra.current.toIntOrNull() ?: 0).coerceAtLeast(0)
                            val prev = existingSubById[extra.id]
                            val key = "${extra.sourceGroup}:${extra.materialId}"
                            merged[key] = PlannerSubtaskEntity(
                                id = extra.id,
                                taskId = existing?.task?.id ?: "",
                                title = extra.title,
                                current = cur,
                                target = tgt,
                                done = (prev?.done == true && cur == prev.current) || cur >= tgt,
                                materialId = extra.materialId,
                                dungeonDaysCsv = extra.dungeonDaysCsv,
                                sourceGroup = extra.sourceGroup,
                                weeklyCollectedWeekKey = extra.weeklyCollectedWeekKey,
                            )
                        }
                        // Preserve any manual non-material subtasks when editing Character/Weapon goals
                        if (gameSubMode != 2) {
                            draftSubs.filter { it.materialId == null && it.title.isNotBlank() }.forEach { manual ->
                                val tgt = (manual.target.toIntOrNull() ?: 1).coerceAtLeast(1)
                                val cur = (manual.current.toIntOrNull() ?: 0).coerceAtLeast(0)
                                val prev = existingSubById[manual.id]
                                merged[manual.id] = PlannerSubtaskEntity(
                                    id = manual.id,
                                    taskId = existing?.task?.id ?: "",
                                    title = manual.title.trim(),
                                    current = cur,
                                    target = tgt,
                                    done = (prev?.done == true && cur == prev.current) || cur >= tgt,
                                    materialId = null,
                                    dungeonDaysCsv = "",
                                    sourceGroup = manual.sourceGroup,
                                    weeklyCollectedWeekKey = manual.weeklyCollectedWeekKey,
                                )
                            }
                        }
                        autoResin to merged.values.mapIndexed { idx, s -> s.copy(sortOrder = idx) }
                    }

                    onSave(
                        PlannerGoalDraft(
                            existingTaskId = existing?.task?.id,
                            title = effectiveTitle,
                            notes = notes.trim(),
                            priority = priority,
                            category = cat,
                            characterId = if (gameSubMode == 0) selectedCharId else null,
                            weaponId = if (gameSubMode == 0 || gameSubMode == 1) selectedWeaponId else null,
                            artifactSetIds = if (gameSubMode == 0 || gameSubMode == 2) selectedArtifactIds.toList() else emptyList(),
                            goalMetaJson = savedMeta.toJson(),
                            estimatedResin = estResin,
                            subtasks = finalSubs,
                        ),
                    )
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }

    // Nested Database Picker Modal (Character / Weapon with KQM-first / Artifact Set with KQM-first / DB Material)
    activePicker?.let { kind ->
        var q by remember(kind) { mutableStateOf("") }
        var filterAllWeaponTypes by remember(kind) { mutableStateOf(false) }
        val pickerTitle = when (kind) {
            EditorPickerKind.CHARACTER -> if (ru) "Выбор персонажа" else "Pick Character"
            EditorPickerKind.WEAPON -> if (ru) "Выбор оружия" else "Pick Weapon"
            EditorPickerKind.ARTIFACT_SET -> if (ru) "Выбор сета артефактов" else "Pick Artifact Set"
            EditorPickerKind.MATERIAL -> if (ru) "Выбор материала из базы" else "Pick Material"
        }
        FypGameModal(
            title = pickerTitle,
            onDismiss = { activePicker = null },
            scrollable = false,
        ) {
            OutlinedTextField(
                value = q,
                onValueChange = { q = it },
                placeholder = { Text(if (ru) "Поиск..." else "Search...") },
                leadingIcon = { Icon(Icons.Rounded.Search, null, tint = FypColors.TextSecondary) },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth(),
            )
            if (kind == EditorPickerKind.WEAPON && gameSubMode == 0 && selectedChar != null) {
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PickerChip(
                        label = LlmCopyFormatter.localizeWeaponType(selectedChar.weaponType, ru),
                        selected = !filterAllWeaponTypes,
                    ) { filterAllWeaponTypes = false }
                    PickerChip(
                        label = if (ru) "Все типы" else "All types",
                        selected = filterAllWeaponTypes,
                    ) { filterAllWeaponTypes = true }
                }
            }
            Spacer(Modifier.height(8.dp))
            val ql = q.trim().lowercase()
            LazyColumn(
                modifier = Modifier.heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                when (kind) {
                    EditorPickerKind.CHARACTER -> {
                        val list = chars.filter {
                            val disp = resolveArchiveCharName(it, traveler, ru).lowercase()
                            ql.isEmpty() || disp.contains(ql) || it.name.lowercase().contains(ql) || it.goodKey.lowercase().contains(ql)
                        }.sortedWith(compareByDescending<CharacterRecord> { it.release }.thenByDescending { it.rarity }.thenBy { it.name })
                        items(list, key = { it.id }) { c ->
                            val disp = resolveArchiveCharName(c, traveler, ru)
                            PickerRow(
                                name = disp,
                                subtitle = "${c.rarity}★ · ${LlmCopyFormatter.localizeElement(c.element, ru)}",
                                iconUrl = c.iconUrl,
                                rarity = c.rarity,
                                element = c.element,
                                isKqmRecommended = false,
                                ru = ru,
                                onClick = {
                                    selectedCharId = c.id
                                    val acc = accCharsById[c.id]
                                    if (acc != null) {
                                        curLevel = acc.level.coerceIn(1, 90)
                                        curAscended = ResourceCalculatorEngine.isAscendedAtBoundary(acc.level, acc.ascension)
                                        curT1 = acc.talentAuto.coerceIn(1, 10)
                                        curT2 = acc.talentSkill.coerceIn(1, 10)
                                        curT3 = acc.talentBurst.coerceIn(1, 10)
                                        tgtT1 = maxOf(curT1, 1)
                                        tgtT2 = maxOf(curT2, 9)
                                        tgtT3 = maxOf(curT3, 9)
                                    }
                                    // Clear attached weapon if weapon type doesn't match new character
                                    if (selectedWeapon != null && !selectedWeapon.weaponType.equals(c.weaponType, true)) {
                                        selectedWeaponId = null
                                        includeWeaponMats = false
                                    }
                                    calcMaterialsDirty = true
                                    if (!titleTouched) title = autoTitle()
                                    activePicker = null
                                },
                            )
                        }
                    }

                    EditorPickerKind.WEAPON -> {
                        val kqmRecIds = if (gameSubMode == 0) kqmForChar?.recommendedWeaponIds.orEmpty() else emptyList()
                        val kqmRecSet = kqmRecIds.toSet()
                        val basePool = weapons.filter { w ->
                            (gameSubMode != 0 || filterAllWeaponTypes || selectedChar == null || w.weaponType.equals(selectedChar.weaponType, true)) &&
                                (ql.isEmpty() || w.name.lowercase().contains(ql) || w.goodKey.lowercase().contains(ql))
                        }
                        val recommended = kqmRecIds.mapNotNull { id -> basePool.firstOrNull { it.id == id } }
                        val others = basePool.filter { it.id !in kqmRecSet }
                            .sortedWith(compareByDescending<WeaponRecord> { it.rarity }.thenBy { it.name })

                        if (recommended.isNotEmpty()) {
                            item {
                                Text(
                                    text = if (ru) "Рекомендовано KQM" else "KQM Recommended",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = FypColors.Gold,
                                    modifier = Modifier.padding(vertical = 2.dp),
                                )
                            }
                            items(recommended, key = { "rec_${it.id}" }) { w ->
                                PickerRow(
                                    name = w.name,
                                    subtitle = "${w.rarity}★ · ${LlmCopyFormatter.localizeWeaponType(w.weaponType, ru)}",
                                    iconUrl = w.iconUrl,
                                    rarity = w.rarity,
                                    element = null,
                                    isKqmRecommended = true,
                                    ru = ru,
                                    onClick = {
                                        selectedWeaponId = w.id
                                        calcMaterialsDirty = true
                                        if (!titleTouched) title = autoTitle()
                                        activePicker = null
                                    },
                                )
                            }
                            item {
                                Text(
                                    text = if (ru) "Все остальные" else "All weapons",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = FypColors.TextMuted,
                                    modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
                                )
                            }
                        }
                        items(others, key = { it.id }) { w ->
                            PickerRow(
                                name = w.name,
                                subtitle = "${w.rarity}★ · ${LlmCopyFormatter.localizeWeaponType(w.weaponType, ru)}",
                                iconUrl = w.iconUrl,
                                rarity = w.rarity,
                                element = null,
                                isKqmRecommended = false,
                                ru = ru,
                                onClick = {
                                    selectedWeaponId = w.id
                                    calcMaterialsDirty = true
                                    if (!titleTouched) title = autoTitle()
                                    activePicker = null
                                },
                            )
                        }
                    }

                    EditorPickerKind.ARTIFACT_SET -> {
                        val kqmArtIds = if (gameSubMode == 0) kqmForChar?.recommendedArtifactSetIds.orEmpty() else emptyList()
                        val kqmArtSet = kqmArtIds.toSet()
                        val pool = artifactSets.filter { a ->
                            ql.isEmpty() || a.nameRu.lowercase().contains(ql) || a.nameEn.lowercase().contains(ql) || a.goodKey.lowercase().contains(ql)
                        }
                        val recommended = kqmArtIds.mapNotNull { id -> pool.firstOrNull { it.id == id } }
                        val others = pool.filter { it.id !in kqmArtSet }

                        if (recommended.isNotEmpty()) {
                            item {
                                Text(
                                    text = if (ru) "Рекомендовано KQM" else "KQM Recommended",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = FypColors.Gold,
                                    modifier = Modifier.padding(vertical = 2.dp),
                                )
                            }
                            items(recommended, key = { "rec_${it.id}" }) { a ->
                                PickerRow(
                                    name = a.localizedName(lang),
                                    subtitle = a.localizedBonus2(lang),
                                    iconUrl = a.iconUrl,
                                    rarity = a.maxRarity,
                                    element = null,
                                    isKqmRecommended = true,
                                    ru = ru,
                                    onClick = {
                                        if (a.id !in selectedArtifactIds) {
                                            if (selectedArtifactIds.size >= 2) selectedArtifactIds.removeAt(0)
                                            selectedArtifactIds.add(a.id)
                                        }
                                        if (!titleTouched) title = autoTitle()
                                        activePicker = null
                                    },
                                )
                            }
                            item {
                                Text(
                                    text = if (ru) "Все сеты артефактов" else "All artifact sets",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = FypColors.TextMuted,
                                    modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
                                )
                            }
                        }
                        items(others, key = { it.id }) { a ->
                            PickerRow(
                                name = a.localizedName(lang),
                                subtitle = a.localizedBonus2(lang),
                                iconUrl = a.iconUrl,
                                rarity = a.maxRarity,
                                element = null,
                                isKqmRecommended = false,
                                ru = ru,
                                onClick = {
                                    if (a.id !in selectedArtifactIds) {
                                        if (selectedArtifactIds.size >= 2) selectedArtifactIds.removeAt(0)
                                        selectedArtifactIds.add(a.id)
                                    }
                                    if (!titleTouched) title = autoTitle()
                                    activePicker = null
                                },
                            )
                        }
                    }

                    EditorPickerKind.MATERIAL -> {
                        val mats = dataset.materials.values
                            .filter { m ->
                                m.category != "other" &&
                                    (ql.isEmpty() || m.nameRu.lowercase().contains(ql) || m.nameEn.lowercase().contains(ql))
                            }
                            .sortedWith(compareByDescending<MaterialRecord> { it.rarity }.thenBy { it.localizedName(lang) })
                            .take(120)
                        items(mats, key = { it.id }) { m ->
                            PickerRow(
                                name = m.localizedName(lang),
                                subtitle = "${m.rarity}★",
                                iconUrl = m.iconUrl,
                                rarity = m.rarity,
                                element = null,
                                isKqmRecommended = false,
                                ru = ru,
                                onClick = {
                                    if (draftSubs.none { it.materialId == m.id }) {
                                        draftSubs.add(
                                            DraftSubtask(
                                                title = m.localizedName(lang),
                                                current = "0",
                                                target = "10",
                                                materialId = m.id,
                                                dungeonDaysCsv = m.days.joinToString(","),
                                            ),
                                        )
                                    }
                                    activePicker = null
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EntitySelectorCard(
    label: String?,
    selectedName: String?,
    iconUrl: String?,
    rarity: Int,
    element: String?,
    placeholder: String,
    onClick: () -> Unit,
) {
    Column {
        if (!label.isNullOrBlank()) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = FypColors.Gold)
            Spacer(Modifier.height(4.dp))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(FypDimens.RadiusControl))
                .background(FypColors.Surface)
                .border(1.dp, FypColors.BorderFrame, RoundedCornerShape(FypDimens.RadiusControl))
                .clickable(onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!iconUrl.isNullOrBlank()) {
                RarityPortrait(iconUrl, rarity, selectedName ?: "", element = element, size = 38.dp)
                Spacer(Modifier.width(10.dp))
            }
            Text(
                text = selectedName ?: placeholder,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (selectedName != null) FontWeight.Medium else FontWeight.Normal,
                ),
                color = if (selectedName != null) FypColors.TextPrimary else FypColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(Icons.Rounded.ChevronRight, null, tint = FypColors.TextSecondary, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun ArtifactSetMultiChipRow(
    selectedIds: List<String>,
    dataset: LoadedDataset,
    lang: String,
    onAddClick: () -> Unit,
    onRemove: (String) -> Unit,
) {
    val ru = lang == "ru"
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        selectedIds.forEach { aid ->
            val set = dataset.artifactSetById(aid)
            if (set != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(FypColors.Surface)
                        .border(1.dp, FypColors.GoldMuted, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RarityPortrait(set.iconUrl, set.maxRarity, set.localizedName(lang), size = 34.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = set.localizedName(lang),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = FypColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { onRemove(aid) }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Close, null, tint = FypColors.TextSecondary, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
        if (selectedIds.size < 2) {
            FypOutlinedButton(
                text = if (selectedIds.isEmpty()) {
                    if (ru) "Выбрать сет артефактов (сначала KQM)" else "Pick artifact set (KQM first)"
                } else {
                    if (ru) "+ Второй сет (2+2)" else "+ Second set (2+2)"
                },
                icon = Icons.Rounded.Add,
                onClick = onAddClick,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun CompactLevelRow(
    curLevel: Int,
    curAscended: Boolean,
    tgtLevel: Int,
    tgtAscended: Boolean,
    ru: Boolean,
    onChange: (Int, Boolean, Int, Boolean) -> Unit,
) {
    val steps = listOf(
        1 to false, 20 to false, 20 to true, 40 to false, 40 to true,
        50 to false, 50 to true, 60 to false, 60 to true,
        70 to false, 70 to true, 80 to false, 80 to true, 85 to false, 90 to false,
    )
    fun stepBy(level: Int, asc: Boolean, delta: Int): Pair<Int, Boolean> {
        val idx = steps.indexOfFirst { it.first == level && it.second == asc }.let {
            if (it >= 0) it else steps.indexOfLast { s -> s.first <= level }.coerceAtLeast(0)
        }
        return steps[(idx + delta).coerceIn(0, steps.lastIndex)]
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .background(FypColors.Surface)
                .border(1.dp, FypColors.BorderSubtle, RoundedCornerShape(8.dp))
                .padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(if (ru) "Текущий ур." else "Current Lv", style = MaterialTheme.typography.labelSmall, color = FypColors.TextMuted)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = {
                    val (nl, na) = stepBy(curLevel, curAscended, -1)
                    onChange(nl, na, maxOf(tgtLevel, nl), tgtAscended)
                }, modifier = Modifier.size(26.dp)) {
                    Icon(Icons.Rounded.Remove, null, tint = FypColors.TextPrimary, modifier = Modifier.size(15.dp))
                }
                Text(ResourceCalculatorEngine.formatLevel(curLevel, curAscended), style = MaterialTheme.typography.titleSmall.tnum(), color = FypColors.Gold)
                IconButton(onClick = {
                    val (nl, na) = stepBy(curLevel, curAscended, +1)
                    val nt = maxOf(tgtLevel, nl)
                    val nta = if (nt == nl && na) true else tgtAscended
                    onChange(nl, na, nt, nta)
                }, modifier = Modifier.size(26.dp)) {
                    Icon(Icons.Rounded.Add, null, tint = FypColors.TextPrimary, modifier = Modifier.size(15.dp))
                }
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .background(FypColors.Surface)
                .border(1.dp, FypColors.BorderSubtle, RoundedCornerShape(8.dp))
                .padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(if (ru) "Целевой ур." else "Target Lv", style = MaterialTheme.typography.labelSmall, color = FypColors.TextMuted)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = {
                    val (nl, na) = stepBy(tgtLevel, tgtAscended, -1)
                    if (nl > curLevel || (nl == curLevel && (!curAscended || na))) {
                        onChange(curLevel, curAscended, nl, na)
                    }
                }, modifier = Modifier.size(26.dp)) {
                    Icon(Icons.Rounded.Remove, null, tint = FypColors.TextPrimary, modifier = Modifier.size(15.dp))
                }
                Text(ResourceCalculatorEngine.formatLevel(tgtLevel, tgtAscended), style = MaterialTheme.typography.titleSmall.tnum(), color = FypColors.Gold)
                IconButton(onClick = {
                    val (nl, na) = stepBy(tgtLevel, tgtAscended, +1)
                    onChange(curLevel, curAscended, nl, na)
                }, modifier = Modifier.size(26.dp)) {
                    Icon(Icons.Rounded.Add, null, tint = FypColors.TextPrimary, modifier = Modifier.size(15.dp))
                }
            }
        }
    }
}

@Composable
private fun CompactTalentChip(
    label: String,
    cur: Int,
    tgt: Int,
    modifier: Modifier = Modifier,
    onChange: (Int, Int) -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(FypColors.Surface)
            .border(1.dp, FypColors.BorderSubtle, RoundedCornerShape(8.dp))
            .padding(horizontal = 6.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = FypColors.TextMuted, maxLines = 1)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(
                "−",
                style = MaterialTheme.typography.labelLarge,
                color = if (tgt > cur) FypColors.TextPrimary else FypColors.TextMuted,
                modifier = Modifier.clickable { if (tgt > cur) onChange(cur, tgt - 1) }.padding(horizontal = 4.dp),
            )
            Text("$cur→$tgt", style = MaterialTheme.typography.labelSmall.tnum().copy(fontWeight = FontWeight.SemiBold), color = FypColors.Gold)
            Text(
                "+",
                style = MaterialTheme.typography.labelLarge,
                color = if (tgt < 10) FypColors.TextPrimary else FypColors.TextMuted,
                modifier = Modifier.clickable { if (tgt < 10) onChange(cur, tgt + 1) }.padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun PickerChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (selected) FypColors.Parchment else FypColors.Surface,
        border = BorderStroke(1.dp, if (selected) FypColors.Gold else FypColors.BorderSubtle),
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = if (selected) FypColors.ParchmentInk else FypColors.TextSecondary,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun PickerRow(
    name: String,
    subtitle: String,
    iconUrl: String,
    rarity: Int,
    element: String?,
    isKqmRecommended: Boolean,
    ru: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(FypColors.Surface)
            .border(1.dp, if (isKqmRecommended) FypColors.GoldMuted else FypColors.BorderSubtle, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RarityPortrait(iconUrl, rarity, name, element = element, size = 38.dp)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = FypColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (isKqmRecommended) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = FypColors.Gold.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, FypColors.GoldMuted),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, null, tint = FypColors.Gold, modifier = Modifier.size(10.dp))
                            Text("KQM", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold), color = FypColors.Gold)
                        }
                    }
                }
            }
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = FypColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
