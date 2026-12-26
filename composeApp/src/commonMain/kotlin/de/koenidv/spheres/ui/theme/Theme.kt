package de.koenidv.spheres.ui.theme

import androidx.compose.ui.graphics.isSpecified
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.ExperimentalMaterial3Api
import kotlin.math.abs
import androidx.compose.ui.graphics.luminance
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import de.koenidv.spheres.resources.*
import org.jetbrains.compose.resources.Font

val Ink = Color(0xFF000000)
val Muted = Color(0xFF6B6B6B)
val Line = Color(0xFFECECEC)
val CardBg = Color(0xFFF6F6F6)
val FieldBg = Color(0xFFF3F3F3)
val Scrim = Color(0xFFC1C1C1)
val WeeklyPink = Color(0xFFEB78B0)
val BiweeklyOrange = Color(0xFFEC7B4A)
val MonthlyPurple = Color(0xFF9D7CE7)
val QuarterlyBlue = Color(0xFF5B9CF0)
val HalfYearlyGreen = Color(0xFF3FBF9F)
val Coral = Color(0xFFE36F73)
val Amber = Color(0xFFF0A83C)
val DangerText = Color(0xFFC2383F)
val DangerFill = Color(0xFFFDE8E9)
val DangerShadow = Color(0xFFF2B8BB)

fun parseHexColor(hex: String): Color {
    val clean = hex.removePrefix("#").trim()
    return when (clean.length) {
        3 -> {
            val r = clean[0].digitToInt(16) * 17
            val g = clean[1].digitToInt(16) * 17
            val b = clean[2].digitToInt(16) * 17
            Color(r, g, b)
        }
        4 -> {
            val r = clean[0].digitToInt(16) * 17
            val g = clean[1].digitToInt(16) * 17
            val b = clean[2].digitToInt(16) * 17
            val a = clean[3].digitToInt(16) * 17
            Color(r, g, b, a)
        }
        6 -> {
            val num = clean.toLong(16)
            Color(0xFF000000L or num)
        }
        8 -> {
            val num = clean.toLong(16)
            val r = ((num shr 24) and 0xFF).toInt()
            val g = ((num shr 16) and 0xFF).toInt()
            val b = ((num shr 8) and 0xFF).toInt()
            val a = (num and 0xFF).toInt()
            Color(r, g, b, a)
        }
        else -> Color.Black
    }
}

fun mixColors(a: Color, b: Color, amountA: Float): Color {
    val clamped = amountA.coerceIn(0f, 1f)
    val amountB = 1f - clamped
    return Color(
        red = a.red * clamped + b.red * amountB,
        green = a.green * clamped + b.green * amountB,
        blue = a.blue * clamped + b.blue * amountB,
        alpha = a.alpha * clamped + b.alpha * amountB
    )
}

fun tintColor(color: Color, pct: Int = 20): Color {
    return mixColors(color, Color.White, pct / 100f)
}

/** A [fill] and the [text] colour that is easy to read on it. */
class LabelColors(val fill: Color, val text: Color)

/**
 * Pale colours keep dark text. Strong ones get white text on a deeper shade of the same hue, dark enough
 * for small text, because black on a saturated colour looks muddy.
 */
fun labelColors(color: Color): LabelColors {
    if (color.luminance() > 0.45f) return LabelColors(color, Ink)
    val high = maxOf(color.red, color.green, color.blue)
    val low = minOf(color.red, color.green, color.blue)
    val range = high - low
    var lightness = (high + low) / 2f
    val saturation = if (range == 0f) 0f else range / (1f - abs(2f * lightness - 1f))
    val hue = when {
        range == 0f -> 0f
        high == color.red -> ((color.green - color.blue) / range + 6f) % 6f
        high == color.green -> (color.blue - color.red) / range + 2f
        else -> (color.red - color.green) / range + 4f
    } * 60f
    var fill = color
    while (1.05f / (fill.luminance() + 0.05f) < 4.5f && lightness > 0.1f) {
        lightness -= 0.01f
        fill = Color.hsl(hue, saturation.coerceIn(0f, 1f), lightness)
    }
    return LabelColors(fill, Color.White)
}

private class AppFonts(val pixel: FontFamily, val sans: FontFamily)

/** Loaded once in [SpheresTheme], as looking the font files up again for every text is slow. */
private val LocalAppFonts = staticCompositionLocalOf<AppFonts?> { null }

@Composable
fun PixelFontFamily(): FontFamily = LocalAppFonts.current?.pixel ?: loadPixelFont()

@Composable
fun SansFontFamily(): FontFamily = LocalAppFonts.current?.sans ?: loadSansFont()

@Composable
private fun loadPixelFont(): FontFamily {
    return FontFamily(
        Font(Res.font.pixelify_sans_regular, FontWeight.Normal),
        Font(Res.font.pixelify_sans_medium, FontWeight.Medium),
        Font(Res.font.pixelify_sans_semibold, FontWeight.SemiBold),
        Font(Res.font.pixelify_sans_bold, FontWeight.Bold),
    )
}

@Composable
private fun loadSansFont(): FontFamily {
    return FontFamily(
        Font(Res.font.inter_regular, FontWeight.Normal),
        Font(Res.font.inter_medium, FontWeight.Medium),
        Font(Res.font.inter_semibold, FontWeight.SemiBold),
        Font(Res.font.inter_bold, FontWeight.Bold),
    )
}

private val LightColorScheme = lightColorScheme(
    primary = Ink,
    onPrimary = Color.White,
    secondary = Muted,
    onSecondary = Color.White,
    background = Color.White,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = CardBg,
    onSurfaceVariant = Ink,
    outline = Line,
    error = DangerText,
    onError = Color.White
)

/** Quieter than Material's under the mouse, as most of what can be tapped has a color already. */
@OptIn(ExperimentalMaterial3Api::class)
private val Ripples = ripples(Color.Unspecified)

/** For what can be tapped on something that has [color], so that it's tinted instead of grey. */
@OptIn(ExperimentalMaterial3Api::class)
fun ripples(color: Color) = RippleConfiguration(color, rippleAlpha = RippleAlpha(draggedAlpha = 0.1f, focusedAlpha = 0.1f, hoveredAlpha = if (color.isSpecified) 0.09f else 0.045f, pressedAlpha = 0.1f))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpheresTheme(content: @Composable () -> Unit) {
    val pixelFont = loadPixelFont()
    val sansFont = loadSansFont()
    // FontFamily compares by content, so this only changes when a font file has finished loading
    val fonts = remember(pixelFont, sansFont) { AppFonts(pixelFont, sansFont) }
    val typography = Typography(
        bodyLarge = TextStyle(
            fontFamily = sansFont,
            fontWeight = FontWeight.Normal,
            fontSize = 16.sp,
            lineHeight = 24.sp
        ),
        bodyMedium = TextStyle(
            fontFamily = sansFont,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 20.sp
        ),
        bodySmall = TextStyle(
            fontFamily = sansFont,
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            lineHeight = 16.sp
        ),
        titleLarge = TextStyle(
            fontFamily = sansFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 20.sp,
            lineHeight = 28.sp
        ),
        titleMedium = TextStyle(
            fontFamily = sansFont,
            fontWeight = FontWeight.Medium,
            fontSize = 16.sp,
            lineHeight = 24.sp
        )
    )

    MaterialTheme(
        colorScheme = LightColorScheme,
        typography = typography
    ) {
        CompositionLocalProvider(LocalAppFonts provides fonts, LocalRippleConfiguration provides Ripples) {
            Surface(
                color = Color.White,
                contentColor = Ink,
                content = content
            )
        }
    }
}

/** [color] strong enough for text and icons on a light tint of itself. */
fun strongOnTint(color: Color): Color = labelColors(color).let { if (it.text == Color.White) it.fill else mixColors(it.fill, Ink, 0.62f) }

/** Numbers are hard to read in the pixel font, so [text] with any in it is set in the plain one. */
@Composable
fun TextStyle.readable(text: String): TextStyle =
    if (text.any { it.isDigit() }) copy(fontFamily = SansFontFamily(), fontWeight = FontWeight.SemiBold) else this
