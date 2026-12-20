package io.github.harshaggarwal18.stackup.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * StackUp 1.3 tokens, from the "C final" design. Colour has a job, never decoration:
 * - action (lime fill): the one main button on a screen.
 * - up: more than last time, and records.
 * - info (cyan): last time's numbers, and other reference information.
 * - less (coral): less than last time, and problems to fix.
 * - selected: a choice you made (white fill on dark).
 * Text on any tint uses the matching text colour, which passes 4.5:1 in both themes.
 */
@Immutable
data class StackUpColors(
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val surface3: Color,
    val line: Color,
    val outline: Color,
    val ink: Color,
    val ink2: Color,
    val ink3: Color,
    val action: Color,
    val onAction: Color,
    val up: Color,
    val upTint: Color,
    val info: Color,
    val infoTint: Color,
    val less: Color,
    val lessTint: Color,
    val selected: Color,
    val onSelected: Color,
    val isDark: Boolean,
) {
    // Older names, kept so every screen maps onto the new jobs.
    val teal get() = action
    val tealD get() = up
    val tealL get() = surface3
    val onTeal get() = onAction
    val coral get() = less
    val coralD get() = less
    val coralL get() = lessTint
    val onCoral get() = onAction
    val gold get() = action
    val goldL get() = upTint
    val sprout get() = up
    val sproutL get() = upTint
    val shadow get() = Color.Transparent
    val tile get() = surface
    val onBright get() = onAction
    val soft get() = surface2
}

val DarkColors = StackUpColors(
    bg = Color(0xFF0D0F11), surface = Color(0xFF16191D), surface2 = Color(0xFF1F2328), surface3 = Color(0xFF262B31),
    line = Color(0xFF1F2328), outline = Color(0xFF2E343B),
    ink = Color(0xFFF2F4F5), ink2 = Color(0xFF9BA3AB), ink3 = Color(0xFF5B6168),
    action = Color(0xFFC5F04A), onAction = Color(0xFF0D0F11),
    up = Color(0xFFC5F04A), upTint = Color(0x24C5F04A),
    info = Color(0xFF5CC8F0), infoTint = Color(0x1F5CC8F0),
    less = Color(0xFFFF6B5A), lessTint = Color(0x24FF6B5A),
    selected = Color(0xFFF2F4F5), onSelected = Color(0xFF0D0F11),
    isDark = true,
)

val LightColors = StackUpColors(
    bg = Color(0xFFF3F4F6), surface = Color(0xFFFFFFFF), surface2 = Color(0xFFE9ECEF), surface3 = Color(0xFFDDE1E5),
    line = Color(0xFFE3E6E9), outline = Color(0xFFCDD2D7),
    ink = Color(0xFF0D0F11), ink2 = Color(0xFF59616A), ink3 = Color(0xFF8A929A),
    action = Color(0xFFC5F04A), onAction = Color(0xFF0D0F11),
    up = Color(0xFF3F6212), upTint = Color(0xFFECF7CF),
    info = Color(0xFF0A6E96), infoTint = Color(0xFFE1F3FB),
    less = Color(0xFFC2321F), lessTint = Color(0xFFFDE8E5),
    selected = Color(0xFF0D0F11), onSelected = Color(0xFFFFFFFF),
    isDark = false,
)

val LocalStackUpColors = staticCompositionLocalOf { DarkColors }
