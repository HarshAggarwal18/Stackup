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

val Fredoka = FontFamily(
    Font(R.font.fredoka_medium, FontWeight.Medium),
    Font(R.font.fredoka_semibold, FontWeight.SemiBold),
    Font(R.font.fredoka_bold, FontWeight.Bold),
)

val Nunito = FontFamily(
    Font(R.font.nunito_medium, FontWeight.Medium),
    Font(R.font.nunito_semibold, FontWeight.SemiBold),
    Font(R.font.nunito_bold, FontWeight.Bold),
    Font(R.font.nunito_extrabold, FontWeight.ExtraBold),
    Font(R.font.nunito_black, FontWeight.Black),
)

private const val TABULAR = "tnum"

/** Type scale from the canvas. Fredoka for headings and numbers, Nunito for everything else. Nothing below 12 sp. */
@Immutable
data class StackUpType(
    val screenTitle: TextStyle = TextStyle(fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 31.sp, letterSpacing = (-0.01).em),
    val h2: TextStyle = TextStyle(fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 24.sp),
    val h3: TextStyle = TextStyle(fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 22.sp),
    val numberXl: TextStyle = TextStyle(fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 40.sp, lineHeight = 40.sp, fontFeatureSettings = TABULAR),
    val numberL: TextStyle = TextStyle(fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 30.sp, fontFeatureSettings = TABULAR),
    val body: TextStyle = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 22.sp),
    val bodyStrong: TextStyle = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, lineHeight = 22.sp),
    val small: TextStyle = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 18.sp),
    val bubble: TextStyle = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 20.sp),
    val label: TextStyle = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.Black, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.08.em),
    val button: TextStyle = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, lineHeight = 20.sp),
    val buttonLarge: TextStyle = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, lineHeight = 22.sp),
    val tag: TextStyle = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.Black, fontSize = 12.sp, lineHeight = 16.sp),
    val field: TextStyle = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, lineHeight = 24.sp, fontFeatureSettings = TABULAR),
    val nav: TextStyle = TextStyle(fontFamily = Nunito, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, lineHeight = 16.sp),
)

val LocalStackUpType = staticCompositionLocalOf { StackUpType() }

/** Material 3 components (dialogs, text fields, snackbars) read these, so they match the custom scale. */
fun materialTypography(t: StackUpType) = Typography(
    displayLarge = t.numberXl,
    headlineLarge = t.screenTitle,
    headlineMedium = t.screenTitle.copy(fontSize = 24.sp, lineHeight = 28.sp),
    headlineSmall = t.h2,
    titleLarge = t.h2,
    titleMedium = t.h3,
    titleSmall = t.bodyStrong,
    bodyLarge = t.body.copy(fontSize = 16.sp, lineHeight = 23.sp),
    bodyMedium = t.body,
    bodySmall = t.small,
    labelLarge = t.button,
    labelMedium = t.small,
    labelSmall = t.label,
)
