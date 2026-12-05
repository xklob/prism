package com.caleb.prism

import android.animation.ValueAnimator
import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.klob.design.KlobShape
import io.klob.design.KlobTheme
import io.klob.design.KlobThemeMode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalTextApi::class)
val SpaceGrotesk = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.space_grotesk, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.space_grotesk, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.space_grotesk, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
)

internal val LocalPrismRainbow = staticCompositionLocalOf { false }
internal val LocalPrismRainbowPhase = staticCompositionLocalOf { 0f }
internal val LocalTextFieldFocusChanged = staticCompositionLocalOf<(Boolean) -> Unit> { {} }

private val RainbowStops = listOf(
    Color(0xFFFF8CC8),
    Color(0xFFFFBC78),
    Color(0xFFFFE783),
    Color(0xFFA0F793),
    Color(0xFF6EECD8),
    Color(0xFF8DB9FF),
    Color(0xFFC99CFF),
    Color(0xFFFF8CC8),
)

internal object PrismThemePrefs {
    private const val PREFS_NAME = "prism_theme"
    private const val KEY = "klob-theme"

    fun load(context: Context): KlobThemeMode =
        when (context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY, null)) {
            "light" -> KlobThemeMode.Light
            "dark" -> KlobThemeMode.Dark
            else -> KlobThemeMode.System
        }

    fun save(context: Context, mode: KlobThemeMode) {
        val value = when (mode) {
            KlobThemeMode.System -> "system"
            KlobThemeMode.Light -> "light"
            KlobThemeMode.Dark -> "dark"
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().putString(KEY, value).apply()
    }
}

internal fun isReducedMotion(context: Context): Boolean =
    runCatching {
        val scale = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        scale == 0f || !ValueAnimator.areAnimatorsEnabled()
    }.getOrDefault(false)

@Composable
internal fun rememberRainbowPhase(active: Boolean, reducedMotion: Boolean): Float {
    if (!active || reducedMotion) return 0f
    val transition = rememberInfiniteTransition(label = "Rainbow")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 24_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "Rainbow phase",
    )
    return phase
}

private fun shiftedRainbowColors(phase: Float): List<Color> {
    if (phase == 0f) return RainbowStops
    val count = RainbowStops.size - 1
    return List(RainbowStops.size) { index ->
        val pos = ((index.toFloat() / count) + phase) % 1f
        val scaled = pos * count
        val low = scaled.toInt().coerceIn(0, count - 1)
        val frac = scaled - low
        val a = RainbowStops[low]
        val b = RainbowStops[low + 1]
        Color(
            red = a.red + (b.red - a.red) * frac,
            green = a.green + (b.green - a.green) * frac,
            blue = a.blue + (b.blue - a.blue) * frac,
            alpha = 1f,
        )
    }
}

/** Draws a square Standard Design panel, with the rainbow treatment underneath when active. */
internal fun Modifier.prismPanel(alpha: Float = 0.92f): Modifier = composed {
    val colors = KlobTheme.colors
    val rainbow = LocalPrismRainbow.current
    val phase = LocalPrismRainbowPhase.current
    if (rainbow) {
        val gradientColors = shiftedRainbowColors(phase)
        this
            .clip(KlobShape)
            .drawBehind {
                val angle = (135.0 + phase * 360.0) * PI / 180.0
                val dx = (cos(angle) * size.width * 0.7f).toFloat()
                val dy = (sin(angle) * size.height * 0.7f).toFloat()
                val cx = size.width * 0.5f
                val cy = size.height * 0.5f
                drawRect(
                    brush = Brush.linearGradient(
                        colors = gradientColors,
                        start = Offset(cx - dx, cy - dy),
                        end = Offset(cx + dx, cy + dy),
                    )
                )
            }
            .background(colors.surface)
            .border(1.dp, colors.line, KlobShape)
    } else {
        this
            .clip(KlobShape)
            .background(colors.surface.copy(alpha = alpha))
            .border(1.dp, colors.line, KlobShape)
    }
}

@Composable
internal fun prismPanelColor(alpha: Float = 0.92f): Color {
    val colors = KlobTheme.colors
    return if (LocalPrismRainbow.current) colors.surface else colors.surface.copy(alpha = alpha)
}

/**
 * The surface for anything that floats over other content: menus, dialogs and help.
 * The rainbow surface is translucent so the gradient shows through panels; a floating layer needs a solid one,
 * or the text underneath reads through it.
 */
@Composable internal fun floatingSurface(): Color = KlobTheme.colors.surface.compositeOver(Color.White)

/** Heading Case for a title built from a sentence-case label: every word starts with a capital and the rest is kept. */
internal fun headingCase(label: String) =
    label.split(' ').joinToString(" ") { word -> word.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() } }

/** Space Grotesk with fixed-width digits, for read-outs whose value changes in place. */
@Composable
internal fun readoutStyle() = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")

/** One choice in a short set. The selected one carries the accent border and fill, so it never relies on color alone. */
@Composable
internal fun ChoiceButton(
    label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier,
    enabled: Boolean = true, fontSize: TextUnit = 12.sp,
) {
    val colors = KlobTheme.colors
    TextButton(
        onClick = onClick, enabled = enabled, shape = KlobShape, contentPadding = PaddingValues(4.dp),
        modifier = modifier
            .background(if (selected) colors.accentSoft else Color.Transparent, KlobShape)
            .border(1.dp, if (selected) colors.accentBorder else if (enabled) colors.edge else colors.line, KlobShape),
    ) {
        Text(label, fontSize = fontSize, maxLines = 1, softWrap = false,
            color = if (selected) colors.accent else if (enabled) colors.text else colors.muted)
    }
}

@Composable
internal fun klobPrimaryButtonColors() = ButtonDefaults.buttonColors(
    containerColor = KlobTheme.colors.brandGreen,
    contentColor = KlobTheme.colors.onBrandGreen,
    disabledContainerColor = KlobTheme.colors.hover,
    disabledContentColor = KlobTheme.colors.muted,
)

@Composable
internal fun klobPrimaryButtonBorder(enabled: Boolean = true) =
    BorderStroke(1.dp, if (enabled) KlobTheme.colors.accent else KlobTheme.colors.edge)

@Composable
internal fun klobFilterChipColors() = FilterChipDefaults.filterChipColors(
    containerColor = Color.Transparent,
    labelColor = KlobTheme.colors.text,
    selectedContainerColor = KlobTheme.colors.accentSoft,
    selectedLabelColor = KlobTheme.colors.accent,
    disabledContainerColor = Color.Transparent,
    disabledLabelColor = KlobTheme.colors.muted,
    disabledSelectedContainerColor = KlobTheme.colors.hover,
)

@Composable
internal fun klobFilterChipBorder(selected: Boolean, enabled: Boolean = true) =
    FilterChipDefaults.filterChipBorder(
        enabled = enabled,
        selected = selected,
        borderColor = KlobTheme.colors.edge,
        selectedBorderColor = KlobTheme.colors.accentBorder,
        disabledBorderColor = KlobTheme.colors.line,
        disabledSelectedBorderColor = KlobTheme.colors.line,
        borderWidth = 1.dp,
        selectedBorderWidth = 1.dp,
    )
