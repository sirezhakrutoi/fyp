package com.sirezhakrutoi.fyp.ui.modals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.sirezhakrutoi.fyp.BuildConfig
import com.sirezhakrutoi.fyp.domain.AppUpdateEngine
import com.sirezhakrutoi.fyp.domain.ExternalLinksHelper
import com.sirezhakrutoi.fyp.ui.FypViewModel
import com.sirezhakrutoi.fyp.ui.components.FypGameModal
import com.sirezhakrutoi.fyp.ui.components.FypOutlinedButton
import com.sirezhakrutoi.fyp.ui.components.FypParchmentButton
import com.sirezhakrutoi.fyp.ui.theme.FypColors
import com.sirezhakrutoi.fyp.ui.theme.tnum
import java.io.File

/**
 * In-app GitHub Releases update modal styled in FYP matte dark + warm parchment tokens.
 * Handles changelog preview, streaming APK download with cancel, unknown-sources permission handoff,
 * automatic install resume on returning from Android Settings, and a GitHub fallback link.
 */
@Composable
fun AppUpdateModal(
    vm: FypViewModel,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsState()
    val state by vm.appUpdateState.collectAsState()
    val release = state.release ?: return
    val ru = settings.language == "ru"

    val currentCleanVersion = AppUpdateEngine.normalizeVersion(BuildConfig.VERSION_NAME)
        .ifBlank { BuildConfig.VERSION_NAME }
    val sizeSuffix = if (release.apkSizeBytes > 0L) {
        " · ${AppUpdateEngine.formatBytesMegabytes(release.apkSizeBytes, ru)}"
    } else {
        ""
    }
    val subtitle = "v$currentCleanVersion → ${release.tagName}$sizeSuffix"

    val readyApkFile = state.downloadedApkPath
        ?.takeIf { state.downloadedApkVersion == release.normalizedVersion }
        ?.let(::File)
        ?.takeIf { it.isFile && it.length() > 0L }

    fun launchInstallerOrPermission(apkFile: File) {
        if (AppUpdateEngine.canInstallPackages(context)) {
            vm.setUpdateAwaitingPermission(false)
            vm.setUpdateError(null)
            runCatching {
                context.startActivity(AppUpdateEngine.createInstallIntent(context, apkFile))
            }.onFailure {
                vm.setUpdateError(
                    if (ru) "Не удалось открыть установщик Android. Скачайте APK с GitHub."
                    else "Could not open Android installer. Download the APK from GitHub.",
                )
            }
        } else {
            vm.setUpdateAwaitingPermission(true)
            vm.setUpdateError(null)
            runCatching {
                context.startActivity(AppUpdateEngine.createUnknownSourcesSettingsIntent(context))
            }.onFailure {
                vm.setUpdateError(
                    if (ru) "Откройте Настройки → Установка неизвестных приложений → FYP."
                    else "Open Settings → Install unknown apps → FYP.",
                )
            }
        }
    }

    // Automatically launch installer once APK finishes downloading
    LaunchedEffect(state.pendingAutoInstallTrigger) {
        if (state.pendingAutoInstallTrigger > 0 && readyApkFile != null && !state.downloading) {
            launchInstallerOrPermission(readyApkFile)
        }
    }

    // Resume installation smoothly when returning from Android "Install unknown apps" settings
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (state.awaitingInstallPermission && readyApkFile != null && AppUpdateEngine.canInstallPackages(context)) {
            launchInstallerOrPermission(readyApkFile)
        }
    }

    FypGameModal(
        title = if (ru) "Доступно обновление" else "Update Available",
        subtitle = subtitle,
        onDismiss = onDismiss,
        scrollable = false,
    ) {
        // Scrollable changelog panel
        val changelogText = release.changelog.ifBlank {
            if (ru) "Описание изменений доступно на странице релиза GitHub."
            else "Release notes are available on the GitHub release page."
        }
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp, max = 230.dp),
            shape = RoundedCornerShape(10.dp),
            color = FypColors.Surface,
            border = BorderStroke(1.dp, FypColors.BorderFrame),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp),
            ) {
                Text(
                    text = if (ru) "Что нового" else "What's new",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = FypColors.Gold,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = changelogText,
                    style = MaterialTheme.typography.bodySmall,
                    color = FypColors.TextSecondary,
                )
            }
        }

        if (state.downloading) {
            Spacer(Modifier.height(12.dp))
            val total = state.totalBytes
            val downloaded = state.downloadedBytes
            val progressFraction = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else null
            val progressLabel = if (progressFraction != null) {
                val pct = (progressFraction * 100f).toInt().coerceIn(0, 100)
                val dlMb = AppUpdateEngine.formatBytesMegabytes(downloaded, ru)
                val totalMb = AppUpdateEngine.formatBytesMegabytes(total, ru)
                if (ru) "Скачивание: $dlMb / $totalMb · $pct%"
                else "Downloading: $dlMb / $totalMb · $pct%"
            } else {
                val dlMb = AppUpdateEngine.formatBytesMegabytes(downloaded, ru)
                if (ru) "Скачивание: $dlMb" else "Downloading: $dlMb"
            }

            Text(
                text = progressLabel,
                style = MaterialTheme.typography.labelMedium.tnum(),
                color = FypColors.TextPrimary,
            )
            Spacer(Modifier.height(6.dp))
            if (progressFraction != null) {
                LinearProgressIndicator(
                    progress = { progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = FypColors.Gold,
                    trackColor = FypColors.Surface,
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = FypColors.Gold,
                    trackColor = FypColors.Surface,
                )
            }
            Spacer(Modifier.height(12.dp))
            FypOutlinedButton(
                text = if (ru) "Отмена" else "Cancel",
                icon = Icons.Rounded.Close,
                accentColor = FypColors.SemDanger,
                borderColor = FypColors.SemDanger.copy(alpha = 0.65f),
                onClick = { vm.cancelUpdateDownload() },
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            if (state.awaitingInstallPermission && readyApkFile != null) {
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(FypColors.SurfaceRaised)
                        .padding(10.dp),
                ) {
                    Text(
                        text = if (ru) {
                            "Разрешите установку приложений из этого источника для FYP в настройках Android, затем вернитесь сюда — установка запустится автоматически."
                        } else {
                            "Allow installing apps from this source for FYP in Android settings, then return here — installation will start automatically."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = FypColors.Gold,
                    )
                }
            }

            if (!state.errorMessage.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = state.errorMessage.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = FypColors.SemDanger,
                )
            }

            Spacer(Modifier.height(14.dp))

            // Primary action: Update (download) or Install (if APK already cached) or Open Settings
            if (readyApkFile != null) {
                val hasPerm = AppUpdateEngine.canInstallPackages(context)
                FypParchmentButton(
                    text = when {
                        hasPerm -> if (ru) "Установить ${release.tagName}" else "Install ${release.tagName}"
                        else -> if (ru) "Открыть настройки" else "Open Settings"
                    },
                    icon = if (hasPerm) Icons.Rounded.InstallMobile else Icons.Rounded.Settings,
                    onClick = { launchInstallerOrPermission(readyApkFile) },
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                FypParchmentButton(
                    text = if (ru) "Обновить" else "Update",
                    icon = Icons.Rounded.FileDownload,
                    onClick = { vm.startUpdateDownload() },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(8.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                FypOutlinedButton(
                    text = if (ru) "Позже" else "Later",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                FypOutlinedButton(
                    text = if (ru) "Пропустить" else "Skip",
                    onClick = { vm.skipCurrentUpdate() },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Fallback GitHub release link (touch target >= 38dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 38.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable {
                    ExternalLinksHelper.openUrl(context, release.htmlUrl, settings.linkBrowserMode)
                }
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = null,
                tint = FypColors.TextSecondary,
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (ru) "Открыть релиз на GitHub" else "Open release on GitHub",
                style = MaterialTheme.typography.labelMedium,
                color = FypColors.TextSecondary,
            )
        }
    }
}
