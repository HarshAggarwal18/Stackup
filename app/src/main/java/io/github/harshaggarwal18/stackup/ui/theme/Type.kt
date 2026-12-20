package io.github.harshaggarwal18.stackup.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.harshaggarwal18.stackup.R

val Barlow = FontFamily(
    Font(R.font.barlow_regular, FontWeight.Normal),
    Font(R.font.barlow_medium, FontWeight.Medium),
    Font(R.font.barlow_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_bold, FontWeight.Bold),
)
val BarlowCondensed = FontFamily(
    Font(R.font.barlow_condensed_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_condensed_bold, FontWeight.Bold),
)

private const val TABULAR = "tnum"
private fun num(size: Int, line: Int = size) =
    TextStyle(fontFamily = BarlowCondensed, fontWeight = FontWeight.Bold, fontSize = size.sp, lineHeight = line.sp, fontFeatureSettings = TABULAR)

/**
 * Type scale from the C final design. Barlow for words, Barlow Condensed for numbers only,
 * sentence case everywhere (no tracked capitals). Nothing below 12 sp.
 */
@Immutable
data class StackUpType(
    val screenTitle: TextStyle = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 30.sp, letterSpacing = (-0.01).em),
    val h2: TextStyle = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Bold, fontSize = 19.sp, lineHeight = 24.sp),
    val h3: TextStyle = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 22.sp),
    val numberHero: TextStyle = num(80, 80),
    val numberXl: TextStyle = num(52, 54),
    val numberL: TextStyle = num(30, 32),
    val numberM: TextStyle = num(22, 24),
    val numberS: TextStyle = num(19, 22),
    val body: TextStyle = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 21.sp),
    val bodyStrong: TextStyle = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 21.sp),
    val small: TextStyle = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp),
    val bubble: TextStyle = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    val label: TextStyle = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp),
    val button: TextStyle = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp),
    val buttonLarge: TextStyle = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 22.sp),
    val tag: TextStyle = num(14, 16),
    val field: TextStyle = num(22, 26),
    val nav: TextStyle = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp),
)

val LocalStackUpType = staticCompositionLocalOf { StackUpType() }

/** Material 3 components (dialogs, text fields, snackbars) read these, so they match the custom scale. */
fun materialTypography(t: StackUpType) = Typography(
    displayLarge = t.numberXl,
    headlineLarge = t.screenTitle,
    headlineMedium = t.screenTitle.copy(fontSize = 23.sp, lineHeight = 28.sp),
    headlineSmall = t.h2,
    titleLarge = t.h2,
    titleMedium = t.h3,
    titleSmall = t.bodyStrong,
    bodyLarge = t.body.copy(fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = t.body,
    bodySmall = t.small,
    labelLarge = t.button,
    labelMedium = t.small,
    labelSmall = t.label,
)
