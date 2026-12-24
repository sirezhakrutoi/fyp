package com.sirezhakrutoi.fyp.ui.screens

import android.annotation.SuppressLint
import android.os.Message
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.sirezhakrutoi.fyp.domain.ExternalLinksHelper
import com.sirezhakrutoi.fyp.ui.theme.FypColors

/**
 * Fullscreen embedded WebView dedicated to AppSample Interactive Map:
 *  - Proper mobile viewport (loadWithOverviewMode = false, builtInZoomControls = false) so Leaflet
 *    touch gestures and the mobile filter/pin drawer work natively without viewport distortion.
 *  - Clean Chrome Mobile User-Agent + multi-window popup WebView support so pin search and login
 *    flows (including OAuth popups) work cleanly with persistent cookies & DOM storage.
 *  - Dedicated top-bar "Фильтры" toggle button that directly triggers AppSample's drawer button.
 *  - Sub-map switcher + option to open in Chrome Custom Tabs / external browser.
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
    var popupWebView by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            CookieManager.getInstance().flush()
            popupWebView?.destroy()
            popupWebView = null
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    BackHandler {
        val popup = popupWebView
        val wv = webViewRef
        when {
            popup != null && popup.canGoBack() -> popup.goBack()
            popup != null -> {
                popup.destroy()
                popupWebView = null
            }
            wv != null && wv.canGoBack() -> wv.goBack()
            else -> onClose()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FypColors.NavBar)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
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
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            // Quick drawer toggle button — reliably opens/closes AppSample's filter & pin panel
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = FypColors.SurfaceRaised,
                border = BorderStroke(1.dp, FypColors.GoldMuted),
                modifier = Modifier.clickable {
                    webViewRef?.evaluateJavascript(APPSAMPLE_TOGGLE_DRAWER_JS, null)
                },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Rounded.FilterList,
                        contentDescription = null,
                        tint = FypColors.Gold,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (ru) "Фильтры" else "Filters",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = FypColors.TextPrimary,
                    )
                }
            }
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
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        configureMapWebView(this)

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                val uri = request?.url ?: return false
                                val scheme = uri.scheme.orEmpty().lowercase()
                                if (scheme == "http" || scheme == "https") {
                                    return false
                                }
                                ExternalLinksHelper.openUrl(ctx, uri.toString(), browserMode)
                                return true
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                CookieManager.getInstance().flush()
                            }
                        }

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                loadProgress = newProgress
                            }

                            override fun onCreateWindow(
                                view: WebView?,
                                isDialog: Boolean,
                                isUserGesture: Boolean,
                                resultMsg: Message?,
                            ): Boolean {
                                val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                                val child = WebView(ctx).apply {
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                    )
                                    configureMapWebView(this)
                                    webViewClient = object : WebViewClient() {
                                        override fun onPageFinished(v: WebView?, url: String?) {
                                            CookieManager.getInstance().flush()
                                        }
                                    }
                                    webChromeClient = object : WebChromeClient() {
                                        override fun onCloseWindow(window: WebView?) {
                                            popupWebView?.destroy()
                                            popupWebView = null
                                        }
                                    }
                                }
                                popupWebView = child
                                transport.webView = child
                                resultMsg.sendToTarget()
                                return true
                            }
                        }

                        loadUrl(subMaps[selectedMapIdx].second)
                        webViewRef = this
                    }
                },
            )

            // In-app popup overlay for OAuth / sign-in windows opened via window.open
            popupWebView?.let { child ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(FypColors.Canvas),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(FypColors.NavBar)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (ru) "Авторизация AppSample" else "AppSample Sign-In",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = {
                                child.destroy()
                                popupWebView = null
                            },
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = null, tint = FypColors.TextPrimary)
                        }
                    }
                    AndroidView(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        factory = { child },
                    )
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun configureMapWebView(webView: WebView) {
    val cm = CookieManager.getInstance()
    cm.setAcceptCookie(true)
    cm.setAcceptThirdPartyCookies(webView, true)

    webView.isFocusable = true
    webView.isFocusableInTouchMode = true

    val s = webView.settings
    s.javaScriptEnabled = true
    s.domStorageEnabled = true
    s.useWideViewPort = true
    // Keep loadWithOverviewMode = false and builtInZoomControls = false so Next.js mobile layout
    // renders at true 1:1 CSS pixels and Leaflet map gestures/drawer buttons are never intercepted.
    s.loadWithOverviewMode = false
    s.setSupportZoom(false)
    s.builtInZoomControls = false
    s.displayZoomControls = false
    s.javaScriptCanOpenWindowsAutomatically = true
    s.setSupportMultipleWindows(true)
    s.mediaPlaybackRequiresUserGesture = false
    s.cacheMode = WebSettings.LOAD_DEFAULT
    s.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE

    // Remove WebView marker "; wv" & "Version/x.y" so OAuth providers & responsive drawer treat it as Chrome Mobile
    val baseUa = s.userAgentString.orEmpty()
    if (baseUa.isNotBlank()) {
        s.userAgentString = baseUa
            .replace("; wv)", ")")
            .replace(Regex("Version/\\d+\\.\\d+\\s+"), "")
    }
}

private const val APPSAMPLE_TOGGLE_DRAWER_JS = """
(function() {
  var btn = document.querySelector('button[aria-label="Expand panel"], button[aria-label="Collapse panel"]');
  if (btn) { btn.click(); return 'toggled'; }
  var candidates = Array.from(document.querySelectorAll('aside button, header button, button'));
  for (var i = 0; i < candidates.length; i++) {
    var label = (candidates[i].getAttribute('aria-label') || candidates[i].textContent || '').toLowerCase();
    if (label.indexOf('panel') !== -1 || label.indexOf('menu') !== -1 || label.indexOf('filter') !== -1 || label.indexOf('marker') !== -1) {
      candidates[i].click();
      return 'clicked-fallback';
    }
  }
  return 'not-found';
})();
"""
