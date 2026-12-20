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
        primary = c.action, onPrimary = c.onAction, primaryContainer = c.surface3, onPrimaryContainer = c.ink,
        secondary = c.info, onSecondary = c.onAction, secondaryContainer = c.infoTint, onSecondaryContainer = c.ink,
        tertiary = c.up, onTertiary = c.onAction, tertiaryContainer = c.upTint, onTertiaryContainer = c.ink,
        background = c.bg, onBackground = c.ink,
        surface = c.surface, onSurface = c.ink, surfaceVariant = c.surface2, onSurfaceVariant = c.ink2,
        surfaceContainerLowest = c.bg, surfaceContainerLow = c.surface, surfaceContainer = c.surface,
        surfaceContainerHigh = c.surface2, surfaceContainerHighest = c.surface3,
        outline = c.outline, outlineVariant = c.line,
        error = c.less, onError = c.onAction,
        scrim = Color(0x9E000000),
        inverseSurface = c.ink, inverseOnSurface = c.bg, inversePrimary = c.action,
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
