package app.stride.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.stride.R

// "Soft Volt": tonal lavender surfaces, one loud accent, violet for primary actions.
object StrideColors {
    val Ink = Color(0xFF1A1720)
    val InkMuted = Color(0xFF5C5668)
    val Surface = Color(0xFFF7F5FB)
    val SurfaceContainer = Color(0xFFEEEAF5)
    val SurfaceCard = Color(0xFFFFFFFF)
    val Outline = Color(0xFFD6D0E2)
    val Primary = Color(0xFF4B2FD1)
    val PrimaryContainer = Color(0xFFD9CFFF)
    val PrimarySoft = Color(0xFFE3DCFF)
    val Night = Color(0xFF15121B)
    val NightCard = Color(0xFF221E2A)
    val NightChip = Color(0xFF2A2533)
    val NightText = Color(0xFFF4F1FA)
    val NightMuted = Color(0xFFB4ACC4)
    val RouteNight = Color(0xFF9D8CFF)
    val Peach = Color(0xFFFFE1C2)
    val PeachInk = Color(0xFF8A4B0F)
    val Success = Color(0xFF2E9E5B)
    val Error = Color(0xFFB3261E)
    val MapGround = Color(0xFFE9E5F0)
    val MapPark = Color(0xFFD5EBCF)
    val MapWater = Color(0xFFCFE2F6)
}

/** The swappable accent (Material You-style personalisation). Defaults to volt lime. */
@Immutable
data class Accent(val color: Color, val name: String)

val AccentOptions = listOf(
    Accent(Color(0xFFD6F74C), "Volt"),
    Accent(Color(0xFFFFB8DE), "Bubblegum"),
    Accent(Color(0xFF9EE7FF), "Ice"),
    Accent(Color(0xFFFFC97A), "Mango"),
)

val LocalAccent = staticCompositionLocalOf { AccentOptions.first().color }

private fun bricolage(weight: FontWeight, opticalSize: Float) = Font(
    R.font.bricolage_grotesque,
    weight = weight,
    variationSettings = FontVariation.Settings(
        FontVariation.weight(weight.weight),
        FontVariation.Setting("opsz", opticalSize),
    ),
)

private val displayWeights = listOf(FontWeight.Medium, FontWeight.Bold, FontWeight.ExtraBold)

/** Big numbers and lowercase headlines. */
val DisplayFont = FontFamily(displayWeights.map { bricolage(it, 72f) })

/** Card titles and smaller headlines. */
val HeadingFont = FontFamily(displayWeights.map { bricolage(it, 24f) })

// Body text uses the platform sans (Roboto / Google Sans), the closest bundled match to Inter.
private val Body = FontFamily.Default

private val StrideTypography = Typography(
    displayLarge = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold, fontSize = 64.sp, lineHeight = 64.sp, letterSpacing = (-3).sp),
    displayMedium = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.ExtraBold, fontSize = 44.sp, lineHeight = 44.sp, letterSpacing = (-2).sp),
    headlineLarge = TextStyle(fontFamily = HeadingFont, fontWeight = FontWeight.ExtraBold, fontSize = 34.sp, lineHeight = 36.sp, letterSpacing = (-1.4).sp),
    headlineMedium = TextStyle(fontFamily = HeadingFont, fontWeight = FontWeight.ExtraBold, fontSize = 28.sp, lineHeight = 30.sp, letterSpacing = (-1).sp),
    headlineSmall = TextStyle(fontFamily = HeadingFont, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 27.sp, letterSpacing = (-0.6).sp),
    titleLarge = TextStyle(fontFamily = Body, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, letterSpacing = (-0.6).sp),
    titleMedium = TextStyle(fontFamily = Body, fontWeight = FontWeight.Bold, fontSize = 15.sp),
    titleSmall = TextStyle(fontFamily = Body, fontWeight = FontWeight.Bold, fontSize = 14.sp),
    bodyLarge = TextStyle(fontFamily = Body, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontFamily = Body, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontFamily = Body, fontWeight = FontWeight.Bold, fontSize = 14.sp),
    labelMedium = TextStyle(fontFamily = Body, fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
    labelSmall = TextStyle(fontFamily = Body, fontWeight = FontWeight.SemiBold, fontSize = 12.sp),
)

private val StrideShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(32.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

private val LightScheme = lightColorScheme(
    primary = StrideColors.Primary,
    onPrimary = Color.White,
    primaryContainer = StrideColors.PrimaryContainer,
    onPrimaryContainer = StrideColors.Ink,
    secondary = StrideColors.Ink,
    onSecondary = StrideColors.Surface,
    background = StrideColors.Surface,
    onBackground = StrideColors.Ink,
    surface = StrideColors.Surface,
    onSurface = StrideColors.Ink,
    onSurfaceVariant = StrideColors.InkMuted,
    surfaceContainer = StrideColors.SurfaceContainer,
    surfaceContainerHighest = StrideColors.SurfaceContainer,
    outline = StrideColors.Outline,
    outlineVariant = StrideColors.Outline,
    error = StrideColors.Error,
)

@Composable
fun StrideTheme(accent: Color = AccentOptions.first().color, content: @Composable () -> Unit) {
    androidx.compose.runtime.CompositionLocalProvider(LocalAccent provides accent) {
        MaterialTheme(
            colorScheme = LightScheme,
            typography = StrideTypography,
            shapes = StrideShapes,
            content = content,
        )
    }
}
