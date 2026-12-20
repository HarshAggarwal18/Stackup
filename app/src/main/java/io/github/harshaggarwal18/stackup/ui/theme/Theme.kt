package io.github.harshaggarwal18.stackup.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

enum class ThemeMode { SYSTEM, LIGHT, DARK }

object StackUpTheme {
    val colors: StackUpColors
        @Composable @ReadOnlyComposable get() = LocalStackUpColors.current
    val type: StackUpType
        @Composable @ReadOnlyComposable get() = LocalStackUpType.current
    /** True when Android's "Remove animations" is on. */
    val reducedMotion: Boolean
        @Composable @ReadOnlyComposable get() = LocalReducedMotion.current
}

private fun scheme(c: StackUpColors): ColorScheme {
    val base = if (c.isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = c.tealD, onPrimary = c.onTeal, primaryContainer = c.tealL, onPrimaryContainer = c.ink,
        secondary = c.coralD, onSecondary = c.onCoral, secondaryContainer = c.coralL, onSecondaryContainer = c.ink,
        tertiary = c.gold, onTertiary = c.onBright, tertiaryContainer = c.goldL, onTertiaryContainer = c.ink,
        background = c.bg, onBackground = c.ink,
        surface = c.surface, onSurface = c.ink, surfaceVariant = c.surface2, onSurfaceVariant = c.ink2,
        surfaceContainerLowest = c.surface, surfaceContainerLow = c.surface, surfaceContainer = c.surface,
        surfaceContainerHigh = c.surface, surfaceContainerHighest = c.surface2,
        outline = c.line, outlineVariant = c.soft,
        error = if (c.isDark) Color(0xFFFFB4AB) else Color(0xFFB3261E),
        onError = if (c.isDark) Color(0xFF690005) else Color.White,
        scrim = Color(0x99000000),
    )
}

@Composable
fun StackUpTheme(mode: ThemeMode = ThemeMode.SYSTEM, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colors = if (dark) DarkColors else LightColors
    val type = StackUpType()
    val reduced = rememberReducedMotion()
    CompositionLocalProvider(LocalStackUpColors provides colors, LocalStackUpType provides type, LocalReducedMotion provides reduced) {
        MaterialTheme(colorScheme = scheme(colors), typography = materialTypography(type), content = content)
    }
}
