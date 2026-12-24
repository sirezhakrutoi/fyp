package com.sirezhakrutoi.fyp.ui.theme

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.sirezhakrutoi.fyp.R

object FypColors {
    // Matte dark surfaces (approved from design_preview.html)
    val Canvas = Color(0xFF1C1D22)
    val Surface = Color(0xFF25272F)
    val SurfaceRaised = Color(0xFF2F333E)
    val ModalSurface = Color(0xFF383F4E)
    val NavBar = Color(0xFF202229)

    // Warm parchment accents & Paimon-menu tiles
    val Parchment = Color(0xFFE2DCD0)
    val ParchmentPressed = Color(0xFFECE7DC)
    val ParchmentTile = Color(0xFFF0ECE4)
    val ParchmentInk = Color(0xFF343B4A)

    // Muted gold & restrained flat thin frames
    val Gold = Color(0xFFD3BE94)
    val GoldMuted = Color(0xFF9A8D6E)
    val BorderSubtle = Color(0x14ECE6DA) // rgba(236,230,218,0.08)
    val BorderFrame = Color(0x52A89C84)  // rgba(168,156,132,0.32)
    val BorderModal = Color(0xFF888172)

    // Three contrast-verified text roles (>= 4.6:1)
    val TextPrimary = Color(0xFFECE6DA)
    val TextSecondary = Color(0xFFB0ABA2)
    val TextMuted = Color(0xFF918E88)

    // Semantic statuses (muted, never neon)
    val SemOk = Color(0xFF6DB98E)
    val SemWarn = Color(0xFFD4A362)
    val SemDanger = Color(0xFFCF6E6E)

    // Priority left accent strips
    val PriorityP1 = Color(0xFFCF6E6E)
    val PriorityP2 = Color(0xFFD4A362)
    val PriorityP3 = Color(0xFF58B4DE)
    val PriorityP4 = Color(0xFF918E88)

    // Seven elements (Electro adjusted to pure violet #B78BF2 for crisp legibility on dark badges)
    val ElPyro = Color(0xFFDF7D4A)
    val ElHydro = Color(0xFF58B4DE)
    val ElAnemo = Color(0xFF6FBBA3)
    val ElElectro = Color(0xFFB78BF2)
    val ElDendro = Color(0xFF98B948)
    val ElCryo = Color(0xFF93CAD8)
    val ElGeo = Color(0xFFD9AC4B)

    // Authentic Genshin rarity tile gradients
    val Rarity5Start = Color(0xFF8C5E30)
    val Rarity5End = Color(0xFFB88145)
    val Rarity4Start = Color(0xFF5A4A7A)
    val Rarity4End = Color(0xFF7E68A6)
    val Rarity3Start = Color(0xFF3F5C78)
    val Rarity3End = Color(0xFF567DA1)
    val Rarity2Start = Color(0xFF3A6152)
    val Rarity2End = Color(0xFF4F7E6C)
    val Rarity1Start = Color(0xFF494D57)
    val Rarity1End = Color(0xFF636875)

    fun elementColor(element: String): Color = when (element.lowercase()) {
        "pyro", "fire" -> ElPyro
        "hydro", "water" -> ElHydro
        "anemo", "wind" -> ElAnemo
        "electro", "electric" -> ElElectro
        "dendro", "grass" -> ElDendro
        "cryo", "ice" -> ElCryo
        "geo", "rock" -> ElGeo
        else -> Gold
    }

    @DrawableRes
    fun elementIconRes(element: String): Int = when (element.lowercase()) {
        "pyro", "fire" -> R.drawable.ic_el_pyro
        "hydro", "water" -> R.drawable.ic_el_hydro
        "anemo", "wind" -> R.drawable.ic_el_anemo
        "electro", "electric" -> R.drawable.ic_el_electro
        "dendro", "grass" -> R.drawable.ic_el_dendro
        "cryo", "ice" -> R.drawable.ic_el_cryo
        "geo", "rock" -> R.drawable.ic_el_geo
        else -> R.drawable.ic_el_anemo
    }

    fun rarityBrush(rarity: Int): Brush = when (rarity) {
        5 -> Brush.verticalGradient(listOf(Rarity5Start, Rarity5End))
        4 -> Brush.verticalGradient(listOf(Rarity4Start, Rarity4End))
        3 -> Brush.verticalGradient(listOf(Rarity3Start, Rarity3End))
        2 -> Brush.verticalGradient(listOf(Rarity2Start, Rarity2End))
        else -> Brush.verticalGradient(listOf(Rarity1Start, Rarity1End))
    }

    fun priorityColor(priority: String): Color = when (priority.uppercase()) {
        "P1" -> PriorityP1
        "P2" -> PriorityP2
        "P3" -> PriorityP3
        else -> PriorityP4
    }
}

object FypDimens {
    val RadiusModal = 18.dp
    val RadiusModalInset = 13.dp
    val RadiusCard = 12.dp
    val RadiusControl = 8.dp
    val RadiusCapsule = 22.dp
}

object FypMotion {
    val Ease = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    const val DurationFast = 160
    const val DurationMedium = 260
    const val DurationSlow = 360
}
