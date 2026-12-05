/* klob // Standard Design kit 2.0.0. Shared Compose theme.
   Copy this file unchanged into an Android app, anywhere under the source root.
   Needs Compose Material 3 1.2 or newer. Pass the bundled Space Grotesk as fontFamily.
   Dynamic color stays off, every theme shape is square, and no Material default color shows through. */
package io.klob.design

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

/** The theme setting. Show the choices in this order and default to [System]. */
enum class KlobThemeMode { System, Light, Dark }

/** The role tokens from standard.css. Read them with [KlobTheme.colors]. */
@Immutable
data class KlobColors(
    val isDark: Boolean,
    val surface: Color,
    val text: Color,
    val muted: Color,
    val line: Color,
    val edge: Color,
    val hover: Color,
    val accent: Color,
    val accentSoft: Color,
    val accentBorder: Color,
    val error: Color,
    val errorSoft: Color,
    val warning: Color,
    val warningSoft: Color,
    val brandGreen: Color = Color(0xFF00FF00),
    val onBrandGreen: Color = Color(0xFF171717),
)

val LightKlobColors = KlobColors(
    isDark = false,
    surface = Color(0xFFFAFAF8),
    text = Color(0xFF202020),
    muted = Color(0xFF686862),
    line = Color(0xFFDEDED7),
    edge = Color(0xFF8A8A84),
    hover = Color(0xFFF0F0EB),
    accent = Color(0xFF007500),
    accentSoft = Color(0xFFECF8E8),
    accentBorder = Color(0xFF8BBF82),
    error = Color(0xFFB42318),
    errorSoft = Color(0xFFFBECEB),
    warning = Color(0xFF9A5B00),
    warningSoft = Color(0xFFFBF2DD),
)

val DarkKlobColors = KlobColors(
    isDark = true,
    surface = Color(0xFF171717),
    text = Color(0xFFEEEEEA),
    muted = Color(0xFFA5A5A0),
    line = Color(0xFF363634),
    edge = Color(0xFF6C6C68),
    hover = Color(0xFF222220),
    accent = Color(0xFF00FF00),
    accentSoft = Color(0xFF172B15),
    accentBorder = Color(0xFF3B6434),
    error = Color(0xFFFF6B6B),
    errorSoft = Color(0xFF2E1614),
    warning = Color(0xFFF0B429),
    warningSoft = Color(0xFF2B220C),
)

/** Colors for the hidden rainbow effect. Draw them over the animated rainbow background. */
val RainbowKlobColors = LightKlobColors.copy(
    surface = Color(0xCCFFFFFF),
    text = Color(0xFF23142D),
    muted = Color(0xFF4A3550),
    line = Color(0x5223142D),
    edge = Color(0x9423142D),
    hover = Color(0x94FFFFFF),
    accent = Color(0xFF005E18),
    accentSoft = Color(0xFFE2F4DF),
    accentBorder = Color(0xFF64866A),
    error = Color(0xFF8F1A12),
    errorSoft = Color(0xFFFCE9E7),
    warning = Color(0xFF6F4100),
    warningSoft = Color(0xFFFBF0D6),
)

val LocalKlobColors = staticCompositionLocalOf { DarkKlobColors }

/** Square corners. Pass it to components that ignore theme shapes, such as Button. */
val KlobShape: Shape = RectangleShape

private val Square = RoundedCornerShape(0.dp)

val KlobShapes = Shapes(
    extraSmall = Square,
    small = Square,
    medium = Square,
    large = Square,
    extraLarge = Square,
)

/** Material 3 type scale with one family. Sizes stay at the Material defaults. */
fun klobTypography(fontFamily: FontFamily): Typography {
    val base = Typography()
    return Typography(
        displayLarge = base.displayLarge.copy(fontFamily = fontFamily),
        displayMedium = base.displayMedium.copy(fontFamily = fontFamily),
        displaySmall = base.displaySmall.copy(fontFamily = fontFamily),
        headlineLarge = base.headlineLarge.copy(fontFamily = fontFamily),
        headlineMedium = base.headlineMedium.copy(fontFamily = fontFamily),
        headlineSmall = base.headlineSmall.copy(fontFamily = fontFamily),
        titleLarge = base.titleLarge.copy(fontFamily = fontFamily),
        titleMedium = base.titleMedium.copy(fontFamily = fontFamily),
        titleSmall = base.titleSmall.copy(fontFamily = fontFamily),
        bodyLarge = base.bodyLarge.copy(fontFamily = fontFamily),
        bodyMedium = base.bodyMedium.copy(fontFamily = fontFamily),
        bodySmall = base.bodySmall.copy(fontFamily = fontFamily),
        labelLarge = base.labelLarge.copy(fontFamily = fontFamily),
        labelMedium = base.labelMedium.copy(fontFamily = fontFamily),
        labelSmall = base.labelSmall.copy(fontFamily = fontFamily),
    )
}

/** Maps every Material 3 color role to a role token. */
fun klobColorScheme(colors: KlobColors): ColorScheme {
    val onAccent = if (colors.isDark) colors.onBrandGreen else Color(0xFFFAFAF8)
    val base = if (colors.isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = colors.accent,
        onPrimary = onAccent,
        primaryContainer = colors.accentSoft,
        onPrimaryContainer = colors.text,
        inversePrimary = if (colors.isDark) Color(0xFF007500) else colors.brandGreen,
        secondary = colors.accent,
        onSecondary = onAccent,
        secondaryContainer = colors.accentSoft,
        onSecondaryContainer = colors.text,
        tertiary = colors.accent,
        onTertiary = onAccent,
        tertiaryContainer = colors.accentSoft,
        onTertiaryContainer = colors.text,
        background = colors.surface,
        onBackground = colors.text,
        surface = colors.surface,
        onSurface = colors.text,
        surfaceVariant = colors.hover,
        onSurfaceVariant = colors.muted,
        surfaceTint = colors.surface,
        inverseSurface = colors.text,
        inverseOnSurface = colors.surface,
        error = colors.error,
        onError = onAccent,
        errorContainer = colors.errorSoft,
        onErrorContainer = colors.text,
        outline = colors.edge,
        outlineVariant = colors.line,
        scrim = Color.Black,
        surfaceBright = colors.surface,
        surfaceDim = colors.surface,
        surfaceContainerLowest = colors.surface,
        surfaceContainerLow = colors.surface,
        surfaceContainer = colors.surface,
        surfaceContainerHigh = colors.hover,
        surfaceContainerHighest = colors.hover,
    )
}

object KlobTheme {
    /** The role tokens of the active theme, including error, warning, edge and line. */
    val colors: KlobColors
        @Composable
        @ReadOnlyComposable
        get() = LocalKlobColors.current
}

/**
 * Wrap the app in this theme.
 *
 * @param mode the saved theme setting. System follows the device.
 * @param fontFamily the bundled Space Grotesk.
 * @param rainbow true while the hidden rainbow effect is on.
 * @param typography pass a custom scale to change sizes. It should use the same family.
 */
@Composable
fun KlobTheme(
    mode: KlobThemeMode = KlobThemeMode.System,
    fontFamily: FontFamily = FontFamily.Default,
    rainbow: Boolean = false,
    typography: Typography? = null,
    content: @Composable () -> Unit,
) {
    val dark = when (mode) {
        KlobThemeMode.System -> isSystemInDarkTheme()
        KlobThemeMode.Light -> false
        KlobThemeMode.Dark -> true
    }
    val colors = when {
        rainbow -> RainbowKlobColors
        dark -> DarkKlobColors
        else -> LightKlobColors
    }
    val scheme = remember(colors) { klobColorScheme(colors) }
    val type = typography ?: remember(fontFamily) { klobTypography(fontFamily) }
    CompositionLocalProvider(LocalKlobColors provides colors) {
        MaterialTheme(colorScheme = scheme, typography = type, shapes = KlobShapes, content = content)
    }
}
