package com.droidjunkie.multitool.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.ColorUtils
import com.droidjunkie.multitool.data.AccentSource
import com.droidjunkie.multitool.data.AppPreferences
import com.droidjunkie.multitool.data.RgbColor
import com.droidjunkie.multitool.data.SurfaceMode
import com.droidjunkie.multitool.data.ThemePreset

@Immutable
data class AccentGradientState(
    val enabled: Boolean,
    val startColor: Color,
    val endColor: Color
) {
    fun horizontalBrush(alpha: Float = 1f): Brush = Brush.horizontalGradient(
        colors = listOf(startColor.copy(alpha = alpha), endColor.copy(alpha = alpha))
    )
}

val LocalAccentGradient = staticCompositionLocalOf {
    AccentGradientState(
        enabled = true,
        startColor = PhosphorEmerald,
        endColor = ElectricCyan
    )
}

val PresetRgbSwatches: List<Pair<String, RgbColor>> = listOf(
    "Phosphor" to RgbColor(0, 230, 118),
    "Electric" to RgbColor(56, 189, 248),
    "Cyan" to RgbColor(0, 188, 212),
    "Amber" to RgbColor(251, 191, 36),
    "Crimson" to RgbColor(229, 57, 53),
    "Violet" to RgbColor(124, 77, 255),
    "Cobalt" to RgbColor(41, 121, 255),
    "Silver" to RgbColor(226, 232, 240)
)

@Composable
fun AndroidMultiToolTheme(
    preferences: AppPreferences = AppPreferences(),
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (preferences.surfaceMode) {
        SurfaceMode.SYSTEM -> systemDark
        SurfaceMode.LIGHT -> false
        SurfaceMode.DARK, SurfaceMode.OLED_BLACK -> true
    }
    val isOled = preferences.surfaceMode == SurfaceMode.OLED_BLACK
    val context = LocalContext.current

    val finalScheme: ColorScheme = when (preferences.themePreset) {
        ThemePreset.MATERIAL_YOU_DYNAMIC -> {
            val dynamicBase = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                generateTonalColorScheme(preferences.customRgb, null, useDark)
            }
            if (isOled && useDark) applyOledStealthSurfaces(dynamicBase) else dynamicBase
        }

        ThemePreset.GRAPHENE_MONOCHROME -> {
            if (useDark) grapheneMonochromeDarkScheme(isOled) else grapheneMonochromeLightScheme()
        }

        ThemePreset.PURE_OLED_STEALTH -> {
            val accentScheme = when (preferences.accentSource) {
                AccentSource.WALLPAPER_DYNAMIC -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
                    } else {
                        pureOledStealthBaseScheme()
                    }
                }

                AccentSource.CUSTOM_RGB -> {
                    if (preferences.customRgb == RgbColor(0, 230, 118) && useDark) {
                        pureOledStealthBaseScheme()
                    } else {
                        generateTonalColorScheme(preferences.customRgb, null, useDark)
                    }
                }

                AccentSource.GRADIENT_ACCENT -> generateTonalColorScheme(
                    primaryRgb = preferences.gradientStartRgb,
                    tertiaryRgb = preferences.gradientEndRgb,
                    darkTheme = useDark
                )
            }
            if (isOled || useDark) applyOledStealthSurfaces(accentScheme) else accentScheme
        }
    }

    val gradientState = when (preferences.themePreset) {
        ThemePreset.GRAPHENE_MONOCHROME -> AccentGradientState(
            enabled = preferences.gradientEnabled,
            startColor = GrapheneSilver,
            endColor = GrapheneMuted
        )

        ThemePreset.MATERIAL_YOU_DYNAMIC -> AccentGradientState(
            enabled = preferences.gradientEnabled,
            startColor = finalScheme.primary,
            endColor = finalScheme.tertiary
        )

        ThemePreset.PURE_OLED_STEALTH -> AccentGradientState(
            enabled = preferences.gradientEnabled,
            startColor = if (preferences.accentSource == AccentSource.GRADIENT_ACCENT) {
                Color(preferences.gradientStartRgb.toArgbInt())
            } else {
                finalScheme.primary
            },
            endColor = if (preferences.accentSource == AccentSource.GRADIENT_ACCENT) {
                Color(preferences.gradientEndRgb.toArgbInt())
            } else {
                ElectricCyan
            }
        )
    }

    CompositionLocalProvider(LocalAccentGradient provides gradientState) {
        MaterialTheme(
            colorScheme = finalScheme,
            typography = Typography,
            content = content
        )
    }
}

private fun pureOledStealthBaseScheme(): ColorScheme = darkColorScheme(
    primary = PhosphorEmerald,
    onPrimary = Color(0xFF021A0E),
    primaryContainer = PhosphorEmeraldContainer,
    onPrimaryContainer = PhosphorEmeraldOnContainer,
    secondary = ElectricCyan,
    onSecondary = Color(0xFF041C2B),
    secondaryContainer = ElectricCyanContainer,
    onSecondaryContainer = ElectricCyanOnContainer,
    tertiary = ElectricCyan,
    onTertiary = Color(0xFF041C2B),
    tertiaryContainer = ElectricCyanContainer,
    onTertiaryContainer = ElectricCyanOnContainer,
    error = BadgeCritical,
    onError = Color(0xFF2B0606)
)

private fun applyOledStealthSurfaces(base: ColorScheme): ColorScheme = base.copy(
    background = OledStealthBlack,
    onBackground = OledStealthTextPrimary,
    surface = OledStealthBlack,
    onSurface = OledStealthTextPrimary,
    surfaceVariant = OledStealthSurface,
    onSurfaceVariant = OledStealthTextSecondary,
    surfaceContainerLowest = OledStealthSurfaceLowest,
    surfaceContainerLow = OledStealthSurfaceLow,
    surfaceContainer = OledStealthSurface,
    surfaceContainerHigh = OledStealthSurfaceHigh,
    surfaceContainerHighest = OledStealthSurfaceHighest,
    outline = OledStealthOutline,
    outlineVariant = OledStealthOutlineVariant
)

private fun grapheneMonochromeDarkScheme(pureBlack: Boolean): ColorScheme = darkColorScheme(
    primary = Color.White,
    onPrimary = Color(0xFF090B0E),
    primaryContainer = Color(0xFF2B323D),
    onPrimaryContainer = Color(0xFFF8FAFC),
    secondary = GrapheneSlateAccent,
    onSecondary = Color(0xFF0E1217),
    secondaryContainer = Color(0xFF202630),
    onSecondaryContainer = GrapheneSilver,
    tertiary = GrapheneMuted,
    onTertiary = Color(0xFF090B0E),
    tertiaryContainer = Color(0xFF1A2028),
    onTertiaryContainer = GrapheneSilver,
    background = if (pureBlack) Color.Black else GrapheneBlack,
    onBackground = Color(0xFFF8FAFC),
    surface = if (pureBlack) Color.Black else GrapheneBlack,
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = GrapheneSurface,
    onSurfaceVariant = GrapheneMuted,
    surfaceContainerLowest = if (pureBlack) Color.Black else GrapheneBlack,
    surfaceContainerLow = GrapheneSurfaceLow,
    surfaceContainer = GrapheneSurface,
    surfaceContainerHigh = GrapheneSurfaceHigh,
    surfaceContainerHighest = GrapheneSurfaceHighest,
    outline = GrapheneOutline,
    outlineVariant = Color(0xFF2D3644),
    error = BadgeCritical
)

private fun grapheneMonochromeLightScheme(): ColorScheme = lightColorScheme(
    primary = Color(0xFF111827),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE2E8F0),
    onPrimaryContainer = Color(0xFF0F172A),
    secondary = Color(0xFF334155),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF1F5F9),
    onSecondaryContainer = Color(0xFF1E293B),
    tertiary = Color(0xFF475569),
    onTertiary = Color.White,
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFF94A3B8),
    outlineVariant = Color(0xFFCBD5E1)
)

private fun generateTonalColorScheme(
    primaryRgb: RgbColor,
    tertiaryRgb: RgbColor?,
    darkTheme: Boolean
): ColorScheme {
    val seedArgb = primaryRgb.toArgbInt()
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(seedArgb, hsl)

    val primaryHue = hsl[0]
    val primarySat = hsl[1].coerceIn(0.28f, 0.92f)

    val secondaryHue = (primaryHue + 32f) % 360f
    val tertiaryHsl = FloatArray(3)
    if (tertiaryRgb != null) {
        ColorUtils.colorToHSL(tertiaryRgb.toArgbInt(), tertiaryHsl)
    } else {
        tertiaryHsl[0] = (primaryHue + 320f) % 360f
        tertiaryHsl[1] = (primarySat * 0.85f).coerceIn(0.25f, 0.9f)
        tertiaryHsl[2] = hsl[2]
    }

    fun tone(hue: Float, sat: Float, lightness: Float): Color {
        val argb = ColorUtils.HSLToColor(floatArrayOf(hue, sat.coerceIn(0f, 1f), lightness.coerceIn(0f, 1f)))
        return Color(argb)
    }

    fun contrastingOn(bg: Color): Color =
        if (bg.luminance() > 0.42f) Color(0xFF0E1116) else Color(0xFFFFFFFF)

    return if (darkTheme) {
        val primary = tone(primaryHue, primarySat, 0.68f)
        val primaryContainer = tone(primaryHue, primarySat * 0.72f, 0.24f)
        val secondary = tone(secondaryHue, primarySat * 0.58f, 0.72f)
        val secondaryContainer = tone(secondaryHue, primarySat * 0.48f, 0.25f)
        val tertiary = tone(tertiaryHsl[0], tertiaryHsl[1].coerceIn(0.28f, 0.9f), 0.70f)
        val tertiaryContainer = tone(tertiaryHsl[0], tertiaryHsl[1] * 0.65f, 0.24f)

        darkColorScheme(
            primary = primary,
            onPrimary = contrastingOn(primary),
            primaryContainer = primaryContainer,
            onPrimaryContainer = tone(primaryHue, primarySat * 0.85f, 0.90f),
            secondary = secondary,
            onSecondary = contrastingOn(secondary),
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = tone(secondaryHue, primarySat * 0.7f, 0.90f),
            tertiary = tertiary,
            onTertiary = contrastingOn(tertiary),
            tertiaryContainer = tertiaryContainer,
            onTertiaryContainer = tone(tertiaryHsl[0], tertiaryHsl[1] * 0.8f, 0.92f)
        )
    } else {
        val primary = tone(primaryHue, primarySat, 0.42f)
        val primaryContainer = tone(primaryHue, primarySat * 0.75f, 0.89f)
        val secondary = tone(secondaryHue, primarySat * 0.55f, 0.44f)
        val secondaryContainer = tone(secondaryHue, primarySat * 0.52f, 0.90f)
        val tertiary = tone(tertiaryHsl[0], tertiaryHsl[1].coerceIn(0.28f, 0.9f), 0.44f)
        val tertiaryContainer = tone(tertiaryHsl[0], tertiaryHsl[1] * 0.70f, 0.90f)

        lightColorScheme(
            primary = primary,
            onPrimary = contrastingOn(primary),
            primaryContainer = primaryContainer,
            onPrimaryContainer = tone(primaryHue, primarySat * 0.9f, 0.16f),
            secondary = secondary,
            onSecondary = contrastingOn(secondary),
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = tone(secondaryHue, primarySat * 0.8f, 0.18f),
            tertiary = tertiary,
            onTertiary = contrastingOn(tertiary),
            tertiaryContainer = tertiaryContainer,
            onTertiaryContainer = tone(tertiaryHsl[0], tertiaryHsl[1] * 0.85f, 0.16f)
        )
    }
}
