package net.millida.launcher.ui.abyss

import androidx.compose.ui.graphics.Color

/**
 * Shared Abyss design language for Android (matches Desktop abyss-theme.css).
 * Black background, purple + electric-blue accents, glass surfaces & rarity tiers.
 */
object AbyssPalette {
    val Bg = Color(0xFF05050A)
    val Surface = Color(0xCC0E0E1A)
    val SurfaceRaised = Color(0xE6141228)
    val Purple = Color(0xFFA855F7)
    val ElectricBlue = Color(0xFF00E5FF)
    val Border = Color(0x55A855F7)
    val BorderGlow = Color(0x8000E5FF)
    val Text = Color(0xFFF3F6FF)
    val Muted = Color(0xFF98A2B8)
    val Online = Color(0xFF34D399)
    val Danger = Color(0xFFFB7185)
    val CoinGold = Color(0xFFFBBF24)

    fun rarityColor(rarity: String): Color = when (rarity.lowercase()) {
        "rare" -> Color(0xFF38BDF8)
        "epic" -> Color(0xFFC084FC)
        "legendary" -> Color(0xFFFBBF24)
        "mythic" -> Color(0xFF00E5FF)
        else -> Color(0xFFCBD5E1)
    }

    fun parseHex(hex: String, fallback: Color = ElectricBlue): Color {
        return runCatching {
            Color(android.graphics.Color.parseColor(hex))
        }.getOrDefault(fallback)
    }
}
