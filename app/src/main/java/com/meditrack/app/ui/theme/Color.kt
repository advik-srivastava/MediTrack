package com.meditrack.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import com.meditrack.app.data.TreatmentCategory
import kotlin.math.max
import kotlin.math.min

enum class ThemeMode(val label: String) { SYSTEM("System"), LIGHT("Light"), DARK("Dark") }

enum class DarkStyle(val label: String) { OLED("OLED black"), GRAPHITE("Graphite") }

/**
 * Curated accents. Light variants hold at least 4.5:1 against #F2F2F7 and white;
 * dark variants hold at least 4.5:1 against #1C1C1E cards.
 */
enum class AccentOption(val label: String, val light: Color, val dark: Color) {
    EMERALD("Emerald", Color(0xFF1E7B34), Color(0xFF30D158)),
    OCEAN("Ocean Blue", Color(0xFF0062CC), Color(0xFF409CFF)),
    AMETHYST("Amethyst", Color(0xFF8944AB), Color(0xFFDA8FFF)),
    ROSE("Rose", Color(0xFFC8174C), Color(0xFFFF6482)),
    SKY("Sky Blue", Color(0xFF0071A4), Color(0xFF64D2FF)),
    AMBER("Amber", Color(0xFF9A5A00), Color(0xFFFFB340)),
    GRAPHITE("Graphite", Color(0xFF545458), Color(0xFFAEAEB2)),
    CUSTOM("Custom", Color.Unspecified, Color.Unspecified),
}

@Immutable
data class AppColors(
    val isDark: Boolean,
    val background: Color,
    val secondaryBackground: Color,
    val card: Color,
    val elevatedCard: Color,
    val sheetBackground: Color,
    val sheetCard: Color,
    val fill: Color,
    val separator: Color,
    val controlStroke: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val onAccent: Color,
    val success: Color,
    val onSuccess: Color,
    val info: Color,
    val warning: Color,
    val danger: Color,
    val onDanger: Color,
    val segmentSelected: Color,
    val barSurface: Color,
) {
    val accentSoft: Color get() = accent.copy(alpha = if (isDark) 0.22f else 0.12f)
}

private val LightBase = AppColors(
    isDark = false,
    background = Color(0xFFF2F2F7),
    secondaryBackground = Color(0xFFFFFFFF),
    card = Color(0xFFFFFFFF),
    elevatedCard = Color(0xFFFFFFFF),
    sheetBackground = Color(0xFFF2F2F7),
    sheetCard = Color(0xFFFFFFFF),
    fill = Color(0x1F767680),
    separator = Color(0xFFD1D1D6),
    controlStroke = Color(0xFF8E8E93),
    textPrimary = Color(0xFF1C1C1E),
    textSecondary = Color(0xFF636366),
    accent = AccentOption.EMERALD.light,
    onAccent = Color.White,
    success = Color(0xFF1E7B34),
    onSuccess = Color.White,
    info = Color(0xFF0062CC),
    warning = Color(0xFFA65D00),
    danger = Color(0xFFD70015),
    onDanger = Color.White,
    segmentSelected = Color(0xFFFFFFFF),
    barSurface = Color(0xFFF9F9F9),
)

private val DarkOled = AppColors(
    isDark = true,
    background = Color(0xFF000000),
    secondaryBackground = Color(0xFF121212),
    card = Color(0xFF1C1C1E),
    elevatedCard = Color(0xFF2C2C2E),
    sheetBackground = Color(0xFF1C1C1E),
    sheetCard = Color(0xFF2C2C2E),
    fill = Color(0x3D767680),
    separator = Color(0xFF38383A),
    controlStroke = Color(0xFF8E8E93),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFF98989D),
    accent = AccentOption.EMERALD.dark,
    onAccent = Color.Black,
    success = Color(0xFF30D158),
    onSuccess = Color.Black,
    info = Color(0xFF0A84FF),
    warning = Color(0xFFFF9F0A),
    danger = Color(0xFFFF453A),
    onDanger = Color.White,
    segmentSelected = Color(0xFF636366),
    barSurface = Color(0xFF121212),
)

private val DarkGraphite = DarkOled.copy(
    background = Color(0xFF1C1C1E),
    secondaryBackground = Color(0xFF242426),
    card = Color(0xFF2C2C2E),
    elevatedCard = Color(0xFF3A3A3C),
    sheetBackground = Color(0xFF2C2C2E),
    sheetCard = Color(0xFF3A3A3C),
    separator = Color(0xFF48484A),
    barSurface = Color(0xFF242426),
    textSecondary = Color(0xFFA1A1A6),
)

fun buildColors(dark: Boolean, style: DarkStyle, accent: AccentOption, customSeed: Int): AppColors {
    val base = when {
        !dark -> LightBase
        style == DarkStyle.GRAPHITE -> DarkGraphite
        else -> DarkOled
    }
    val accentColor = accentColor(accent, customSeed, dark)
    return base.copy(accent = accentColor, onAccent = bestOn(accentColor))
}

fun accentColor(accent: AccentOption, customSeed: Int, dark: Boolean): Color = when (accent) {
    AccentOption.CUSTOM -> deriveAccessibleAccent(Color(customSeed), dark)
    else -> if (dark) accent.dark else accent.light
}

fun contrastRatio(a: Color, b: Color): Float {
    val la = a.luminance() + 0.05f
    val lb = b.luminance() + 0.05f
    return max(la, lb) / min(la, lb)
}

/** White when it reaches 4.5:1 on [background], otherwise whichever of black or white reads better. */
fun bestOn(background: Color): Color {
    val white = contrastRatio(Color.White, background)
    if (white >= 4.5f) return Color.White
    return if (contrastRatio(Color.Black, background) > white) Color.Black else Color.White
}

/**
 * Keeps the hue and saturation of a custom colour and moves its lightness until it reaches
 * 4.5:1 against the surfaces it sits on: #F2F2F7 in light mode, #2C2C2E in dark mode.
 */
fun deriveAccessibleAccent(seed: Color, dark: Boolean): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(seed.toArgb(), hsl)
    val surface = if (dark) Color(0xFF2C2C2E) else Color(0xFFF2F2F7)
    var l = if (dark) max(hsl[2], 0.5f) else min(hsl[2], 0.5f)
    repeat(60) {
        val c = Color(ColorUtils.HSLToColor(floatArrayOf(hsl[0], hsl[1], l)))
        if (contrastRatio(c, surface) >= 4.5f) return c
        l = (l + if (dark) 0.02f else -0.02f).coerceIn(0f, 1f)
    }
    return if (dark) Color.White else Color.Black
}

/** Small category accents. Used only for icons and dots, never for whole cards. */
fun categoryColor(category: TreatmentCategory, dark: Boolean): Color = when (category) {
    TreatmentCategory.GENERAL -> if (dark) Color(0xFFAEAEB2) else Color(0xFF636366)
    TreatmentCategory.NEUROLOGY -> if (dark) Color(0xFFBF5AF2) else Color(0xFF8944AB)
    TreatmentCategory.SKIN -> if (dark) Color(0xFFFF9F0A) else Color(0xFFA65D00)
    TreatmentCategory.ENT -> if (dark) Color(0xFF64D2FF) else Color(0xFF0071A4)
    TreatmentCategory.EYE -> if (dark) Color(0xFF40C8E0) else Color(0xFF00788A)
    TreatmentCategory.HEART -> if (dark) Color(0xFFFF6482) else Color(0xFFC8174C)
    TreatmentCategory.RESPIRATORY -> if (dark) Color(0xFF409CFF) else Color(0xFF0062CC)
    TreatmentCategory.DIGESTIVE -> if (dark) Color(0xFFFFD60A) else Color(0xFF8A6A00)
    TreatmentCategory.BONES -> if (dark) Color(0xFFAC8E68) else Color(0xFF7F6545)
    TreatmentCategory.DIABETES -> if (dark) Color(0xFF66D4CF) else Color(0xFF0C7C77)
}
