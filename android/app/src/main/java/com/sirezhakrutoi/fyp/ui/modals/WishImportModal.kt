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
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sirezhakrutoi.fyp.domain.ExternalLinksHelper
import com.sirezhakrutoi.fyp.domain.WishImportEngine
import com.sirezhakrutoi.fyp.ui.FypViewModel
import com.sirezhakrutoi.fyp.ui.components.FypGameModal
import com.sirezhakrutoi.fyp.ui.components.FypOutlinedButton
import com.sirezhakrutoi.fyp.ui.components.FypParchmentButton
import com.sirezhakrutoi.fyp.ui.theme.FypColors

@Composable
fun WishImportModal(
    vm: FypViewModel,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsState()
    val pendingUrl by vm.pendingAuthkeyUrl.collectAsState()
    val progressText by vm.wishSyncProgress.collectAsState()
    val ru = settings.language == "ru"

    var authUrlInput by remember { mutableStateOf(pendingUrl.orEmpty()) }
    var clipboardDetected by remember { mutableStateOf(false) }

    // Auto-detect getGachaLog URL in clipboard on modal open (RAM only!)
    LaunchedEffect(pendingUrl) {
        val incoming = pendingUrl
        if (!incoming.isNullOrBlank()) {
            authUrlInput = incoming
        } else {
            val clip = vm.checkClipboardForAuthkey()
            if (clip != null) {
                authUrlInput = clip
                clipboardDetected = true
            }
        }
    }

    val importFileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val bytes = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()
            if (bytes != null && bytes.isNotEmpty()) {
                if (WishImportEngine.isZipOrXlsxBytes(bytes)) {
                    vm.importWishesFromXlsx(bytes)
                } else {
                    val raw = bytes.toString(Charsets.UTF_8)
                    if (raw.isNotBlank()) vm.importWishesFromJson(raw)
                }
            }
        }
    }

    val exportUigfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) {
            val content = vm.exportWishesUigf()
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(content.toByteArray(Charsets.UTF_8)) }
            }.onSuccess {
                vm.showMessage(if (ru) "История экспортирована в UIGF v4" else "Exported UIGF v4 JSON")
            }
        }
    }

    val exportPaimonLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) {
            val content = vm.exportWishesPaimonMoe()
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(content.toByteArray(Charsets.UTF_8)) }
            }.onSuccess {
                vm.showMessage(if (ru) "История экспортирована в Paimon.moe JSON" else "Exported Paimon.moe JSON")
            }
        }
    }

    FypGameModal(
        title = if (ru) "Импорт и экспорт круток" else "Import & Export Wishes",
        subtitle = if (ru) "authkey хранится только в ОЗУ и не сохраняется" else "authkey stays in RAM only and is never saved",
        onDismiss = onDismiss,
    ) {
        Text(
            text = if (ru) "1. Ссылка истории молитв (действует ~24 часа)" else "1. Wish History Link (~24h temporary authkey)",
            style = MaterialTheme.typography.titleSmall,
            color = FypColors.Gold,
        )
        Spacer(Modifier.height(6.dp))
        if (clipboardDetected) {
            Text(
                text = if (ru) "Ссылка getGachaLog автоматически найдена в буфере обмена." else "getGachaLog URL auto-detected from clipboard.",
                style = MaterialTheme.typography.labelSmall,
                color = FypColors.SemOk,
            )
            Spacer(Modifier.height(4.dp))
        }
        OutlinedTextField(
            value = authUrlInput,
            onValueChange = { authUrlInput = it },
            placeholder = { Text("https://public-operation-hk4e-sg.hoyoverse.com/...getGachaLog?...") },
            minLines = 2,
            maxLines = 3,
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

        progressText?.let { status ->
            Text(status, style = MaterialTheme.typography.labelSmall, color = FypColors.Gold)
            Spacer(Modifier.height(4.dp))
            LinearProgressIndicator(
                color = FypColors.Gold,
                trackColor = FypColors.Surface,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
        }

        FypParchmentButton(
            text = if (ru) "Загрузить свежие крутки" else "Fetch Recent Pulls",
            icon = Icons.Rounded.Link,
            enabled = progressText == null && WishImportEngine.extractAuthkeyUrl(authUrlInput) != null,
            onClick = {
                val valid = WishImportEngine.extractAuthkeyUrl(authUrlInput)
                if (valid != null) vm.importWishesFromAuthkey(valid)
            },
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(8.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(FypColors.Surface)
                .padding(10.dp),
        ) {
            Text(
                text = if (ru) "Как получить ссылку с ПК (PowerShell):" else "Get link from PC (PowerShell):",
                style = MaterialTheme.typography.labelMedium,
                color = FypColors.TextSecondary,
            )
            Text(
                text = if (ru) "Откройте историю молитв в игре на ПК, выполните команду ниже и отправьте ссылку на телефон (можно через системное «Поделиться» в FYP)."
                else "Open Wish History in Genshin on PC, run this PowerShell command, and share the link to FYP.",
                style = MaterialTheme.typography.labelSmall,
                color = FypColors.TextMuted,
            )
            Spacer(Modifier.height(6.dp))
            FypOutlinedButton(
                text = if (ru) "Скопировать команду PowerShell" else "Copy PowerShell Command",
                icon = Icons.Rounded.ContentCopy,
                onClick = {
                    ExternalLinksHelper.copyToClipboard(context, "PowerShell", WishImportEngine.POWERSHELL_PC_COMMAND)
                    vm.showMessage(if (ru) "Команда PowerShell скопирована" else "PowerShell command copied")
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(Modifier.height(14.dp))
        Text(
            text = if (ru) "2. Файл Paimon.moe (.xlsx / .json) или UIGF v3 / v4" else "2. Paimon.moe (.xlsx / .json) or UIGF v3 / v4 File",
            style = MaterialTheme.typography.titleSmall,
            color = FypColors.Gold,
        )
        Spacer(Modifier.height(8.dp))
        FypOutlinedButton(
            text = if (ru) "Импортировать .xlsx / .json (Paimon.moe / UIGF)" else "Import .xlsx / .json (Paimon.moe / UIGF)",
            icon = Icons.Rounded.FileUpload,
            onClick = {
                importFileLauncher.launch(
                    arrayOf(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        "application/json",
                        "application/octet-stream",
                        "text/*",
                        "*/*",
                    ),
                )
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FypOutlinedButton(
                text = if (ru) "Экспорт UIGF v4" else "Export UIGF v4",
                icon = Icons.Rounded.FileDownload,
                onClick = { exportUigfLauncher.launch("fyp-wishes-uigf-v4.json") },
                modifier = Modifier.weight(1f),
            )
            FypOutlinedButton(
                text = if (ru) "Экспорт Paimon" else "Export Paimon",
                icon = Icons.Rounded.FileDownload,
                onClick = { exportPaimonLauncher.launch("fyp-wishes-paimon.json") },
                modifier = Modifier.weight(1f),
            )
        }
    }
}
