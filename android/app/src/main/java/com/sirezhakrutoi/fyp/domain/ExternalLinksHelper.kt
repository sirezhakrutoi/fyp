package com.sirezhakrutoi.fyp.domain

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import com.sirezhakrutoi.fyp.BuildConfig

object ExternalLinksHelper {
    const val HOYOLAB_CHECKIN_URL =
        "https://act.hoyolab.com/ys/event/signin-sea-v3/index.html?act_id=e202102251931481"
    const val APPSAMPLE_MAP_URL = "https://genshin-impact-map.appsample.com/"
    const val GACHABASE_BASE_URL = "https://gi.gachabase.net"

    fun promoRedeemUrl(code: String, lang: String): String {
        val locale = if (lang == "ru") "ru" else "en"
        return "https://genshin.hoyoverse.com/$locale/gift?code=${Uri.encode(code.trim())}"
    }

    /**
     * Builds GitHub Issue URL prefilling ONLY FYP version, Android version, and device model
     * (NEVER includes authkey, cookies, GOOD exports, or user backups).
     */
    fun feedbackBugUrl(): String {
        val appVer = Uri.encode(BuildConfig.VERSION_NAME)
        val androidVer = Uri.encode("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        val model = Uri.encode("${Build.MANUFACTURER} ${Build.MODEL}".trim())
        return "https://github.com/sirezhakrutoi/fyp/issues/new?template=bug_report.yml&app_version=$appVer&android_version=$androidVer&device_model=$model"
    }

    fun feedbackIdeaUrl(): String =
        "https://github.com/sirezhakrutoi/fyp/issues/new?template=feature_request.yml"

    fun copyToClipboard(context: Context, label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun readClipboardText(context: Context): String? {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
        val clip = cm.primaryClip ?: return null
        if (clip.itemCount == 0) return null
        return clip.getItemAt(0)?.coerceToText(context)?.toString()
    }

    /** Opens URL via Chrome Custom Tabs (default) or external browser, with safe fallback. */
    fun openUrl(context: Context, url: String, browserMode: String = "custom_tabs") {
        val uri = Uri.parse(url)
        if (browserMode == "custom_tabs") {
            val openedCustomTab = runCatching {
                val colorScheme = CustomTabColorSchemeParams.Builder()
                    .setToolbarColor(0xFF202229.toInt())
                    .setNavigationBarColor(0xFF1C1D22.toInt())
                    .build()
                val intent = CustomTabsIntent.Builder()
                    .setDefaultColorSchemeParams(colorScheme)
                    .setShowTitle(true)
                    .build()
                intent.launchUrl(context, uri)
            }.isSuccess
            if (openedCustomTab) return
        }
        runCatching {
            val viewIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(viewIntent)
        }
    }
}
