package com.example.vani.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class VaniColors(
    val isDark: Boolean,
    // backgrounds
    val bgTop: Color,
    val bgBottom: Color,
    val card: Color,
    val cardBorder: Color,
    val divider: Color,
    val navBar: Color,
    // text
    val textPrimary: Color,
    val textSecondary: Color,
    // brand
    val primary: Color,
    val primaryLight: Color,
    val primaryDark: Color,
    // tile colors (background + icon tint)
    val torchBg: Color, val torch: Color,
    val wifiBg: Color, val wifi: Color,
    val volUpBg: Color, val volUp: Color,
    val volDownBg: Color, val volDown: Color,
    val youtube: Color,
)

// Light theme: soft lavender background, white cards (bottom row of the design)
val LightVaniColors = VaniColors(
    isDark = false,
    bgTop = Color(0xFFECE7FF),
    bgBottom = Color(0xFFF8F6FF),
    card = Color(0xFFFFFFFF),
    cardBorder = Color(0xFFE6E0FA),
    divider = Color(0xFFEFEBFA),
    navBar = Color(0xFFFFFFFF),
    textPrimary = Color(0xFF15132B),
    textSecondary = Color(0xFF7D7A96),
    primary = Color(0xFF6E45F5),
    primaryLight = Color(0xFF9B78FF),
    primaryDark = Color(0xFF4F2BD9),
    torchBg = Color(0xFFEDE6FF), torch = Color(0xFF6E45F5),
    wifiBg = Color(0xFFE3EEFF), wifi = Color(0xFF2F7CFF),
    volUpBg = Color(0xFFDDF6EA), volUp = Color(0xFF1FBF84),
    volDownBg = Color(0xFFFFEDDF), volDown = Color(0xFFFF8A3D),
    youtube = Color(0xFFFF2D2D),
)

// Dark theme: deep purple-navy background, purple-tinted glass cards (top row of the design)
val DarkVaniColors = VaniColors(
    isDark = true,
    bgTop = Color(0xFF1B1450),
    bgBottom = Color(0xFF0A0919),
    card = Color(0xFF171530),
    cardBorder = Color(0xFF2B2656),
    divider = Color(0xFF26224A),
    navBar = Color(0xFF0E0C22),
    textPrimary = Color(0xFFF4F2FF),
    textSecondary = Color(0xFFA19CC4),
    primary = Color(0xFF8457FF),
    primaryLight = Color(0xFFA685FF),
    primaryDark = Color(0xFF5A30E6),
    torchBg = Color(0xFF2C2260), torch = Color(0xFFA685FF),
    wifiBg = Color(0xFF172C55), wifi = Color(0xFF3D9BFF),
    volUpBg = Color(0xFF123A33), volUp = Color(0xFF2ED69C),
    volDownBg = Color(0xFF3D2A1F), volDown = Color(0xFFFF9A55),
    youtube = Color(0xFFFF2D2D),
)

val LocalVaniColors = staticCompositionLocalOf { LightVaniColors }