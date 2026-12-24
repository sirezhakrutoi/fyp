package com.sirezhakrutoi.fyp.ui.modals

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sirezhakrutoi.fyp.domain.ExternalLinksHelper
import com.sirezhakrutoi.fyp.ui.FypViewModel
import com.sirezhakrutoi.fyp.ui.components.FypGameModal
import com.sirezhakrutoi.fyp.ui.components.FypOutlinedButton
import com.sirezhakrutoi.fyp.ui.components.FypParchmentButton
import com.sirezhakrutoi.fyp.ui.theme.FypColors
import com.sirezhakrutoi.fyp.ui.theme.tnum

@Composable
fun GoodImportModal(
    vm: FypViewModel,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsState()
    val report by vm.lastGoodReport.collectAsState()
    val mats by vm.inventoryMaterials.collectAsState()
    val chars by vm.accountCharacters.collectAsState()
    val weapons by vm.accountWeapons.collectAsState()
    val artifacts by vm.accountArtifacts.collectAsState()
    val ru = settings.language == "ru"

    val openGoodLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val raw = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.getOrNull()
            if (!raw.isNullOrBlank()) vm.importGoodJson(raw)
        }
    }

    FypGameModal(
        title = if (ru) "Импорт инвентаря GOOD" else "Import GOOD Inventory",
        subtitle = if (ru) "Материалы, персонажи, оружие и артефакты" else "Materials, characters, weapons & artifacts",
        onDismiss = onDismiss,
    ) {
        Text(
            text = if (ru) "Загрузите экспорт формата GOOD (.json) из Inventory Kamera, Artiscan или Genshin Optimizer. Все данные хранятся строго локально на телефоне."
            else "Import a GOOD (.json) export from Inventory Kamera, Artiscan, or Genshin Optimizer. Stored 100% locally on device.",
            style = MaterialTheme.typography.bodySmall,
            color = FypColors.TextSecondary,
        )
        Spacer(Modifier.height(10.dp))

        // Current stored summary
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(FypColors.Surface)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = if (ru) "Сейчас в локальной базе:" else "Currently stored locally:",
                style = MaterialTheme.typography.labelMedium,
                color = FypColors.Gold,
            )
            Text(
                text = if (ru) "Материалы: ${mats.size} · Персонажи: ${chars.size} · Оружие: ${weapons.size} · Артефакты: ${artifacts.size}"
                else "Materials: ${mats.size} · Characters: ${chars.size} · Weapons: ${weapons.size} · Artifacts: ${artifacts.size}",
                style = MaterialTheme.typography.bodySmall.tnum(),
                color = FypColors.TextPrimary,
            )
        }

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FypParchmentButton(
                text = if (ru) "Выбрать .json" else "Pick .json",
                icon = Icons.Rounded.FileUpload,
                onClick = { openGoodLauncher.launch(arrayOf("application/json", "text/*")) },
                modifier = Modifier.weight(1f),
            )
            FypOutlinedButton(
                text = if (ru) "Из буфера" else "Paste",
                icon = Icons.Rounded.ContentCopy,
                onClick = {
                    val clip = ExternalLinksHelper.readClipboardText(context)
                    if (!clip.isNullOrBlank()) vm.importGoodJson(clip)
                    else vm.showMessage(if (ru) "Буфер обмена пуст" else "Clipboard is empty")
                },
                modifier = Modifier.weight(1f),
            )
        }

        // Transparent unmapped report (never silently dropped!)
        report?.let { rep ->
            Spacer(Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(FypColors.Surface)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = if (ru) "Отчёт последнего импорта (GOOD v${rep.formatVersion})" else "Last Import Report (GOOD v${rep.formatVersion})",
                    style = MaterialTheme.typography.labelLarge,
                    color = FypColors.SemOk,
                )
                Text(
                    text = if (ru) "Импортировано: ${rep.materialsImported} мат., ${rep.charactersImported} перс., ${rep.weaponsImported} оруж., ${rep.artifactsImported} арт."
                    else "Imported: ${rep.materialsImported} mats, ${rep.charactersImported} chars, ${rep.weaponsImported} weapons, ${rep.artifactsImported} artifacts",
                    style = MaterialTheme.typography.bodySmall.tnum(),
                    color = FypColors.TextPrimary,
                )
                if (rep.totalUnmapped > 0) {
                    val allUnmapped = (rep.unmappedCharacters + rep.unmappedWeapons + rep.unmappedMaterials)
                    Text(
                        text = if (ru) "Нераспознано ключей (${rep.totalUnmapped}): ${allUnmapped.take(12).joinToString(", ")}"
                        else "Unrecognized keys (${rep.totalUnmapped}): ${allUnmapped.take(12).joinToString(", ")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = FypColors.SemWarn,
                    )
                    FypOutlinedButton(
                        text = if (ru) "Скопировать список для баг-репорта" else "Copy unmapped keys",
                        icon = Icons.Rounded.ContentCopy,
                        onClick = {
                            ExternalLinksHelper.copyToClipboard(context, "GOOD Unmapped", allUnmapped.joinToString("\n"))
                            vm.showMessage(if (ru) "Список скопирован" else "Copied")
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        FypOutlinedButton(
            text = if (ru) "Открыть Мастер настройки ГГ" else "Open Traveler Setup Wizard",
            icon = Icons.Rounded.Person,
            onClick = {
                onDismiss()
                vm.setTravelerWizardVisible(true)
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
