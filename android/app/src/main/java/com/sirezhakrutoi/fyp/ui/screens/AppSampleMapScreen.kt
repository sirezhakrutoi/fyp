package com.sirezhakrutoi.fyp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sirezhakrutoi.fyp.domain.ExternalLinksHelper
import com.sirezhakrutoi.fyp.ui.components.FypGameModal
import com.sirezhakrutoi.fyp.ui.components.FypParchmentButton
import com.sirezhakrutoi.fyp.ui.theme.FypColors
import com.sirezhakrutoi.fyp.ui.theme.FypDimens

/**
 * Interactive AppSample Map launcher modal:
 * Always opens Teyvat and all sub-maps via Chrome Custom Tabs so Google OAuth,
 * AppSample's native filter/pin drawer, and pin progress persistence work reliably.
 */
@Composable
fun AppSampleMapScreen(
    lang: String,
    @Suppress("UNUSED_PARAMETER") browserMode: String,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val ru = lang == "ru"
    val subMaps = ExternalLinksHelper.APPSAMPLE_SUB_MAPS

    FypGameModal(
        title = if (ru) "Карта AppSample" else "AppSample Interactive Map",
        subtitle = if (ru) {
            "Открывается в Chrome Custom Tabs — вход через Google, фильтры и метки работают полностью"
        } else {
            "Opens in Chrome Custom Tabs — Google sign-in, filters & pins work natively"
        },
        onDismiss = onClose,
    ) {
        FypParchmentButton(
            text = if (ru) "Открыть карту Тейвата" else "Open Teyvat Map",
            icon = Icons.Rounded.Map,
            onClick = {
                ExternalLinksHelper.openInCustomTabs(context, ExternalLinksHelper.APPSAMPLE_MAP_URL)
                onClose()
            },
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(12.dp))
        Text(
            text = if (ru) "Подкарты и регионы" else "Sub-maps & regions",
            style = MaterialTheme.typography.titleSmall,
            color = FypColors.Gold,
        )
        Spacer(Modifier.height(6.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            subMaps.forEach { mapItem ->
                Surface(
                    shape = RoundedCornerShape(FypDimens.RadiusControl),
                    color = FypColors.Surface,
                    contentColor = FypColors.TextPrimary,
                    border = BorderStroke(1.dp, FypColors.BorderFrame),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            ExternalLinksHelper.openInCustomTabs(context, mapItem.url)
                            onClose()
                        },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mapItem.title(lang),
                                style = MaterialTheme.typography.titleSmall,
                                color = FypColors.TextPrimary,
                            )
                            Text(
                                text = mapItem.subtitle(lang),
                                style = MaterialTheme.typography.bodySmall,
                                color = FypColors.TextSecondary,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            tint = FypColors.Gold,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}
