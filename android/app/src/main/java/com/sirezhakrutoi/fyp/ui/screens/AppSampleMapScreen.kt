package com.sirezhakrutoi.fyp.ui.screens

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.sirezhakrutoi.fyp.domain.ExternalLinksHelper
import com.sirezhakrutoi.fyp.ui.theme.FypColors

/**
 * Fullscreen embedded WebView dedicated to AppSample Interactive Map:
 *  - Session & cookies preserved (CookieManager + DOM storage)
 *  - Sub-map switcher (Teyvat, Enkanomiya, The Chasm, Sea of Bygone Eras, Nod-Krai)
 *  - Option to open in Chrome Custom Tabs / external browser (e.g. for Google sign-in)
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AppSampleMapScreen(
    lang: String,
    browserMode: String,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val ru = lang == "ru"

    val subMaps = remember(ru) {
        listOf(
            (if (ru) "Тейват" else "Teyvat") to "https://genshin-impact-map.appsample.com/?map=teyvat",
            (if (ru) "Энканомия" else "Enkanomiya") to "https://genshin-impact-map.appsample.com/?map=enkanomiya",
            (if (ru) "Разлом" else "The Chasm") to "https://genshin-impact-map.appsample.com/?map=chasm",
            (if (ru) "Море древности" else "Bygone Eras") to "https://genshin-impact-map.appsample.com/?map=bygone",
            (if (ru) "Древняя гора" else "Ancient Sacred Mt.") to "https://genshin-impact-map.appsample.com/?map=sacred-mountain",
        )
    }

    var selectedMapIdx by remember { mutableIntStateOf(0) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    BackHandler {
        val wv = webViewRef
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            onClose()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FypColors.NavBar)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Top Map Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = FypColors.TextPrimary)
            }
            Text(
                text = if (ru) "Карта AppSample" else "AppSample Map",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { webViewRef?.reload() }) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = FypColors.TextSecondary, modifier = Modifier.size(20.dp))
            }
            IconButton(
                onClick = {
                    val url = webViewRef?.url ?: subMaps[selectedMapIdx].second
                    ExternalLinksHelper.openUrl(context, url, browserMode)
                },
            ) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = FypColors.Gold, modifier = Modifier.size(20.dp))
            }
        }

        // Sub-map Switcher Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            subMaps.forEachIndexed { idx, (label, url) ->
                val active = idx == selectedMapIdx
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (active) FypColors.Parchment else FypColors.Surface,
                    border = BorderStroke(1.dp, if (active) FypColors.Gold else FypColors.BorderSubtle),
                    modifier = Modifier.clickable {
                        selectedMapIdx = idx
                        webViewRef?.loadUrl(url)
                    },
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        ),
                        color = if (active) FypColors.ParchmentInk else FypColors.TextSecondary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }

        if (loadProgress in 1..99) {
            LinearProgressIndicator(
                progress = { loadProgress / 100f },
                color = FypColors.Gold,
                trackColor = FypColors.Surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
            )
        } else {
            Spacer(Modifier.height(2.dp))
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        val cm = CookieManager.getInstance()
                        cm.setAcceptCookie(true)
                        cm.setAcceptThirdPartyCookies(this, true)

                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        settings.builtInZoomControls = true
                        settings.displayZoomControls = false
                        settings.cacheMode = WebSettings.LOAD_DEFAULT

                        webViewClient = object : WebViewClient() {}
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                loadProgress = newProgress
                            }
                        }
                        loadUrl(subMaps[selectedMapIdx].second)
                        webViewRef = this
                    }
                },
            )
        }
    }
}
