package io.github.harshaggarwal18.stackup.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * StackUp tokens, taken one-for-one from the signed-off design canvas (design/stackup.css).
 * Saturated colours are for actions, finished sets, records and warnings only; the soft tints
 * mark routines (Push teal, Pull coral, Legs gold, Yoga/Surya sprout).
 */
@Immutable
data class StackUpColors(
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val ink: Color,
    val ink2: Color,
    val line: Color,
    val soft: Color,
    val teal: Color,
    val tealD: Color,
    val tealL: Color,
    val onTeal: Color,
    val coral: Color,
    val coralD: Color,
    val coralL: Color,
    val onCoral: Color,
    val gold: Color,
    val goldL: Color,
    val sprout: Color,
    val sproutL: Color,
    val shadow: Color,
    val tile: Color,
    /** Text on the always-bright blocks (gold PR tag, teal/gold/sprout fills). */
    val onBright: Color,
    val isDark: Boolean,
)

val LightColors = StackUpColors(
    bg = Color(0xFFFFF3E2), surface = Color(0xFFFFFFFF), surface2 = Color(0xFFF6E9D3),
    ink = Color(0xFF17302C), ink2 = Color(0xFF4A5C58), line = Color(0xFF17302C), soft = Color(0xFFE7D7BD),
    teal = Color(0xFF18A89C), tealD = Color(0xFF0B6B61), tealL = Color(0xFFBDEBE4), onTeal = Color(0xFFFFFFFF),
    coral = Color(0xFFE0533F), coralD = Color(0xFFB83A2C), coralL = Color(0xFFFFD9CF), onCoral = Color(0xFFFFFFFF),
    gold = Color(0xFFF6B93B), goldL = Color(0xFFFFE9B8), sprout = Color(0xFF7DC567), sproutL = Color(0xFFDDF2D3),
    shadow = Color(0xFF17302C), tile = Color(0xFFFFF8EE), onBright = Color(0xFF17302C), isDark = false,
)

val DarkColors = StackUpColors(
    bg = Color(0xFF0E1615), surface = Color(0xFF192523), surface2 = Color(0xFF22322F),
    ink = Color(0xFFF4EBDC), ink2 = Color(0xFFBFCBC7), line = Color(0xFF6A8A84), soft = Color(0xFF2C3D3A),
    teal = Color(0xFF3FC7B8), tealD = Color(0xFF3FC7B8), tealL = Color(0xFF174A44), onTeal = Color(0xFF062E29),
    coral = Color(0xFFFF8A78), coralD = Color(0xFFFF8A78), coralL = Color(0xFF4A2420), onCoral = Color(0xFF3A0E08),
    gold = Color(0xFFF7C25C), goldL = Color(0xFF43361A), sprout = Color(0xFF9BDB86), sproutL = Color(0xFF1E3A24),
    shadow = Color(0xFF000000), tile = Color(0xFFFFF8EE), onBright = Color(0xFF17302C), isDark = true,
)

val LocalStackUpColors = staticCompositionLocalOf { LightColors }
