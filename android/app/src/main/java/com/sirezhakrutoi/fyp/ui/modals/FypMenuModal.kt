package com.sirezhakrutoi.fyp.ui.modals

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sirezhakrutoi.fyp.domain.ExternalLinksHelper
import com.sirezhakrutoi.fyp.ui.FypViewModel
import com.sirezhakrutoi.fyp.ui.components.FypGameModal
import com.sirezhakrutoi.fyp.ui.components.FypParchmentButton
import kotlinx.coroutines.launch

/**
 * Release "Меню FYP" modal:
 *  - Single inset #888172 frame on #383F4E slate panel + warm parchment capsule buttons
 *  - ZERO test loading button, ZERO duplicate bottom Close button, ZERO "(SAF)" jargon!
 */
@Composable
fun FypMenuModal(
    vm: FypViewModel,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by vm.settings.collectAsState()
    val ru = settings.language == "ru"

    val exportBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val json = vm.buildFullBackupJson()
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                }.onSuccess {
                    vm.showMessage(if (ru) "Полный бэкап сохранён в .json-файл" else "Full backup saved to .json file")
                }
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val raw = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.getOrNull()
            if (!raw.isNullOrBlank()) {
                vm.restoreFullBackupJson(raw)
                onDismiss()
            }
        }
    }

    FypGameModal(
        title = if (ru) "Меню FYP" else "FYP Menu",
        subtitle = if (ru) "Версия базы: ${settings.datasetVersion.ifBlank { "seed" }}" else "Dataset: ${settings.datasetVersion.ifBlank { "seed" }}",
        onDismiss = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FypParchmentButton(
                text = if (ru) "Обновить базу данных" else "Update Dataset Now",
                icon = Icons.Rounded.Sync,
                capsule = true,
                onClick = {
                    onDismiss()
                    vm.syncDatasetFromRemote()
                },
                modifier = Modifier.fillMaxWidth(),
            )
            FypParchmentButton(
                text = if (ru) "Импорт инвентаря GOOD" else "Import GOOD Inventory",
                icon = Icons.Rounded.Inventory2,
                capsule = true,
                onClick = {
                    onDismiss()
                    vm.setGoodImportVisible(true)
                },
                modifier = Modifier.fillMaxWidth(),
            )
            FypParchmentButton(
                text = if (ru) "Мастер настройки ГГ" else "Traveler Setup Wizard",
                icon = Icons.Rounded.Person,
                capsule = true,
                onClick = {
                    onDismiss()
                    vm.setTravelerWizardVisible(true)
                },
                modifier = Modifier.fillMaxWidth(),
            )
            FypParchmentButton(
                text = if (ru) "AI-скилл планировщика (SKILL.md)" else "AI Planner Skill (SKILL.md)",
                icon = Icons.Rounded.AutoAwesome,
                capsule = true,
                onClick = {
                    onDismiss()
                    vm.setAiSkillVisible(true)
                },
                modifier = Modifier.fillMaxWidth(),
            )
            FypParchmentButton(
                text = if (ru) "Полный бэкап в один .json-файл" else "Export Full Backup (.json)",
                icon = Icons.Rounded.FileDownload,
                capsule = true,
                onClick = { exportBackupLauncher.launch("fyp-full-backup.json") },
                modifier = Modifier.fillMaxWidth(),
            )
            FypParchmentButton(
                text = if (ru) "Восстановить из .json-бэкапа" else "Restore from .json Backup",
                icon = Icons.Rounded.FileUpload,
                capsule = true,
                onClick = { importBackupLauncher.launch(arrayOf("application/json", "text/*")) },
                modifier = Modifier.fillMaxWidth(),
            )
            FypParchmentButton(
                text = if (ru) "Сообщить о баге / Предложить идею" else "Report Bug / Suggest Idea",
                icon = Icons.Rounded.BugReport,
                capsule = true,
                onClick = {
                    onDismiss()
                    ExternalLinksHelper.openUrl(context, ExternalLinksHelper.feedbackBugUrl(), settings.linkBrowserMode)
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
