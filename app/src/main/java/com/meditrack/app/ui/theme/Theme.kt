package com.meditrack.app.ui.theme

import android.os.Build
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import com.meditrack.app.data.AppearanceSettings

/** Motion tokens. When motion is off every spec snaps, so nothing animates. */
@Immutable
class Motion(val enabled: Boolean) {
    private val standardEasing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)

    fun <T> spring(): FiniteAnimationSpec<T> =
        if (enabled) spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow) else snap()

    fun <T> bouncy(): FiniteAnimationSpec<T> =
        if (enabled) spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium) else snap()

    fun <T> tween(durationMillis: Int = 250): FiniteAnimationSpec<T> =
        if (enabled) tween(durationMillis, easing = standardEasing) else snap()

    fun <T> slow(): FiniteAnimationSpec<T> =
        if (enabled) spring(dampingRatio = 1f, stiffness = Spring.StiffnessVeryLow) else snap()
}

/** Haptics honour the in-app setting; Android's own touch-feedback setting still applies on top. */
@Stable
class Haptics(private val view: View, private val enabled: Boolean) {
    fun confirm() = perform(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY)
    fun undo() = perform(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.VIRTUAL_KEY)
    fun selection() = perform(HapticFeedbackConstants.CLOCK_TICK)
    fun heavy() = perform(HapticFeedbackConstants.LONG_PRESS)
    private fun perform(constant: Int) {
        if (enabled) view.performHapticFeedback(constant)
    }
}

val LocalAppColors = staticCompositionLocalOf { buildColors(false, DarkStyle.OLED, AccentOption.EMERALD, 0) }
val LocalAppTypography = staticCompositionLocalOf { AppTypography() }
val LocalMotion = staticCompositionLocalOf { Motion(true) }
val LocalHaptics = staticCompositionLocalOf<Haptics> { error("No haptics provided") }
val LocalAppearance = staticCompositionLocalOf { AppearanceSettings() }

/** True inside a bottom sheet, where grouped rows sit one level higher. */
val LocalInSheet = staticCompositionLocalOf { false }

object MediTrackTheme {
    val colors: AppColors @Composable get() = LocalAppColors.current
    val type: AppTypography @Composable get() = LocalAppTypography.current
    val motion: Motion @Composable get() = LocalMotion.current
    val haptics: Haptics @Composable get() = LocalHaptics.current
    val appearance: AppearanceSettings @Composable get() = LocalAppearance.current
}

@Composable
fun resolveDark(settings: AppearanceSettings): Boolean = when (settings.themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
private fun systemAnimationsOff(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

@Composable
fun MediTrackTheme(
    settings: AppearanceSettings,
    forceDark: Boolean? = null,
    content: @Composable () -> Unit,
) {
    val dark = forceDark ?: resolveDark(settings)
    val motion = Motion(settings.animations && !settings.reduceMotion && !systemAnimationsOff())
    val target = buildColors(dark, settings.darkStyle, settings.accent, settings.customAccent)
    val colors = animateColors(target, motion)
    val view = LocalView.current
    val haptics = remember(view, settings.haptics) { Haptics(view, settings.haptics) }

    MaterialTheme(colorScheme = colors.toMaterial()) {
        CompositionLocalProvider(
            LocalAppColors provides colors,
            LocalAppTypography provides AppTypography(),
            LocalMotion provides motion,
            LocalHaptics provides haptics,
            LocalAppearance provides settings,
            LocalTextSelectionColors provides TextSelectionColors(colors.accent, colors.accent.copy(alpha = 0.3f)),
            content = content,
        )
    }
}

@Composable
private fun animateColors(t: AppColors, motion: Motion): AppColors {
    val spec = motion.tween<Color>(300)
    @Composable
    fun a(c: Color): Color = animateColorAsState(c, spec, label = "theme").value
    return t.copy(
        background = a(t.background),
        secondaryBackground = a(t.secondaryBackground),
        card = a(t.card),
        elevatedCard = a(t.elevatedCard),
        sheetBackground = a(t.sheetBackground),
        sheetCard = a(t.sheetCard),
        fill = a(t.fill),
        separator = a(t.separator),
        textPrimary = a(t.textPrimary),
        textSecondary = a(t.textSecondary),
        accent = a(t.accent),
        onAccent = a(t.onAccent),
        success = a(t.success),
        info = a(t.info),
        warning = a(t.warning),
        danger = a(t.danger),
        segmentSelected = a(t.segmentSelected),
        barSurface = a(t.barSurface),
    )
}

private fun AppColors.toMaterial() = if (isDark) {
    darkColorScheme(
        primary = accent, onPrimary = onAccent,
        secondary = accent, onSecondary = onAccent,
        primaryContainer = accentSoft, onPrimaryContainer = textPrimary,
        background = background, onBackground = textPrimary,
        surface = sheetBackground, onSurface = textPrimary,
        surfaceVariant = elevatedCard, onSurfaceVariant = textSecondary,
        surfaceContainerHigh = sheetBackground, surfaceContainer = card,
        surfaceContainerLow = card, surfaceContainerHighest = elevatedCard,
        outline = controlStroke, outlineVariant = separator,
        error = danger, onError = onDanger,
    )
} else {
    lightColorScheme(
        primary = accent, onPrimary = onAccent,
        secondary = accent, onSecondary = onAccent,
        primaryContainer = accentSoft, onPrimaryContainer = textPrimary,
        background = background, onBackground = textPrimary,
        surface = sheetBackground, onSurface = textPrimary,
        surfaceVariant = fill, onSurfaceVariant = textSecondary,
        surfaceContainerHigh = sheetBackground, surfaceContainer = card,
        surfaceContainerLow = card, surfaceContainerHighest = card,
        outline = controlStroke, outlineVariant = separator,
        error = danger, onError = onDanger,
    )
}
