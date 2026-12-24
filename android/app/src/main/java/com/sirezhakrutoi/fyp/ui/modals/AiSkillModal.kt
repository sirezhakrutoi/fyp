package com.sirezhakrutoi.fyp.ui.modals

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sirezhakrutoi.fyp.domain.ExternalLinksHelper
import com.sirezhakrutoi.fyp.ui.FypViewModel
import com.sirezhakrutoi.fyp.ui.components.FypGameModal
import com.sirezhakrutoi.fyp.ui.components.FypParchmentButton
import com.sirezhakrutoi.fyp.ui.components.FypSegmentBar
import com.sirezhakrutoi.fyp.ui.theme.FypColors

/** Standalone AI Skill viewer/copier (SKILL.md + schema.json + examples.json, NO Gemini Gem). */
@Composable
fun AiSkillModal(
    vm: FypViewModel,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsState()
    val ru = settings.language == "ru"
    var tab by remember { mutableIntStateOf(0) }

    val files = listOf("SKILL.md", "schema.json", "examples.json")
    val currentFile = files[tab]
    val content = remember(currentFile) { vm.syncRepo.readBundledSkillFile(currentFile) }

    FypGameModal(
        title = if (ru) "AI-скилл планировщика" else "AI Planner Skill",
        subtitle = if (ru) "Передайте нейросети — получите готовый JSON для импорта" else "Give to any AI to generate valid fyp-plan-v1 JSON",
        onDismiss = onDismiss,
    ) {
        FypSegmentBar(
            items = files,
            selectedIndex = tab,
            onSelect = { tab = it },
        )
        Spacer(Modifier.height(10.dp))
        FypParchmentButton(
            text = if (ru) "Скопировать $currentFile" else "Copy $currentFile",
            icon = Icons.Rounded.ContentCopy,
            onClick = {
                ExternalLinksHelper.copyToClipboard(context, currentFile, content)
                vm.showMessage(if (ru) "Скопировано: $currentFile" else "Copied: $currentFile")
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = content.ifBlank { "File not bundled." },
            style = MaterialTheme.typography.bodySmall,
            color = FypColors.TextSecondary,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(FypColors.Surface)
                .padding(10.dp),
        )
    }
}
