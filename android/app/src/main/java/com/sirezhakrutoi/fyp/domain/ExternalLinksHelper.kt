package com.sirezhakrutoi.fyp.domain

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import com.sirezhakrutoi.fyp.data.model.CharacterRecord

data class AppSampleSubMap(
    val id: String,
    val titleRu: String,
    val titleEn: String,
    val subtitleRu: String,
    val subtitleEn: String,
    val url: String,
) {
    fun title(lang: String): String = if (lang == "ru") titleRu else titleEn
    fun subtitle(lang: String): String = if (lang == "ru") subtitleRu else subtitleEn
}

object ExternalLinksHelper {
    const val HOYOLAB_CHECKIN_URL =
        "https://act.hoyolab.com/ys/event/signin-sea-v3/index.html?act_id=e202102251931481"
    const val APPSAMPLE_MAP_URL = "https://genshin-impact-map.appsample.com/?map=teyvat"
    const val GACHABASE_BASE_URL = "https://gi.gachabase.net"
    const val TELEGRAM_SUPPORT_BOT_URL = "https://t.me/fyp_support_bot"

    val APPSAMPLE_SUB_MAPS = listOf(
        AppSampleSubMap(
            id = "teyvat",
            titleRu = "Тейват",
            titleEn = "Teyvat",
            subtitleRu = "Основная карта мира",
            subtitleEn = "Main overworld map",
            url = "https://genshin-impact-map.appsample.com/?map=teyvat",
        ),
        AppSampleSubMap(
            id = "enkanomiya",
            titleRu = "Энканомия",
            titleEn = "Enkanomiya",
            subtitleRu = "Подводные руины Инадзумы",
            subtitleEn = "Subterranean Inazuma",
            url = "https://genshin-impact-map.appsample.com/?map=enkanomiya",
        ),
        AppSampleSubMap(
            id = "chasm",
            titleRu = "Разлом: Подземные шахты",
            titleEn = "The Chasm: Underground",
            subtitleRu = "Шахты Ли Юэ",
            subtitleEn = "Liyue underground mines",
            url = "https://genshin-impact-map.appsample.com/?map=chasm",
        ),
        AppSampleSubMap(
            id = "bygone",
            titleRu = "Море древности",
            titleEn = "Sea of Bygone Eras",
            subtitleRu = "Подземная область Фонтейна",
            subtitleEn = "Fontaine submerged region",
            url = "https://genshin-impact-map.appsample.com/?map=bygone",
        ),
        AppSampleSubMap(
            id = "sacred-mountain",
            titleRu = "Древняя священная гора",
            titleEn = "Ancient Sacred Mountain",
            subtitleRu = "Подземная область Натлана",
            subtitleEn = "Natlan ancient underground",
            url = "https://genshin-impact-map.appsample.com/?map=sacred-mountain",
        ),
    )

    fun promoRedeemUrl(code: String, lang: String): String {
        val locale = if (lang == "ru") "ru" else "en"
        return "https://genshin.hoyoverse.com/$locale/gift?code=${Uri.encode(code.trim())}"
    }

    /** Direct character page on GI Gacha Base (with beta branch query when viewing beta content). */
    fun gachaBaseCharacterUrl(character: CharacterRecord, showBeta: Boolean = false): String {
        val slug = when {
            character.isTraveler -> "traveler-${character.element.lowercase()}"
            character.goodKey.isNotBlank() -> {
                // Convert PascalCase goodKey (e.g. KaedeharaKazuha, HuTao, Pingmo) to kebab-case slug
                character.goodKey
                    .replace(Regex("([a-z0-9])([A-Z])"), "$1-$2")
                    .lowercase()
            }
            else -> character.id
        }
        val base = "$GACHABASE_BASE_URL/characters/$slug"
        return if (showBeta && (character.beta || character.hasBetaBuffs)) "$base?branch=beta" else base
    }

    fun feedbackBugUrl(): String = "$TELEGRAM_SUPPORT_BOT_URL?start=bug"

    fun feedbackIdeaUrl(): String = "$TELEGRAM_SUPPORT_BOT_URL?start=idea"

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

    /**
     * Always opens via Chrome Custom Tabs (ignoring browserMode setting) with safe external fallback.
     * Used for AppSample Interactive Map so Google OAuth, filter drawer, and pin sync work natively.
     */
    fun openInCustomTabs(context: Context, url: String) {
        openUrl(context, url, browserMode = "custom_tabs")
    }

    /** Opens URL via Chrome Custom Tabs (default) or external browser, with native Telegram handoff. */
    fun openUrl(context: Context, url: String, browserMode: String = "custom_tabs") {
        val uri = Uri.parse(url)
        val isTelegram = uri.host.equals("t.me", ignoreCase = true) || uri.scheme.equals("tg", ignoreCase = true)
        if (browserMode == "custom_tabs" && !isTelegram) {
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
