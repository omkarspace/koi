package io.github.omkarspace.koi.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

val LocalKoiDarkTheme = staticCompositionLocalOf { true }

// Obsidian Pond Dark — velvety warm obsidian canvas + molten coral accent
private val ObsidianDarkColorScheme = darkColorScheme(
    primary = KoiCoral,
    onPrimary = KoiOnCoral,
    primaryContainer = KoiObsidianElevated,
    onPrimaryContainer = KoiInkDark,
    secondary = KoiCoralGlow,
    onSecondary = KoiObsidianBg,
    secondaryContainer = KoiObsidianBorder,
    onSecondaryContainer = KoiInkDark,
    tertiary = KoiLilyPadDark,
    onTertiary = KoiInkDark,
    background = KoiObsidianBg,
    onBackground = KoiInkDark,
    surface = KoiObsidianSurface,
    onSurface = KoiInkDark,
    surfaceVariant = KoiObsidianElevated,
    onSurfaceVariant = KoiInkMutedDark,
    surfaceContainerLowest = KoiObsidianBg,
    surfaceContainerLow = Color(0xFF141211),
    surfaceContainer = KoiObsidianSurface,
    surfaceContainerHigh = KoiObsidianElevated,
    surfaceContainerHighest = KoiObsidianBorder,
    outline = KoiObsidianBorder,
    outlineVariant = Color(0xFF3A3430),
    error = ErrorRedDark,
    errorContainer = ErrorContainerDark,
    onError = KoiObsidianBg,
    onErrorContainer = ErrorRedDark
)

private val AmoledDarkColorScheme = ObsidianDarkColorScheme.copy(
    background = Color.Black,
    surface = Color(0xFF0E0D0C),
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0B0A0A),
    surfaceContainer = Color(0xFF12100F)
)

// True Washi Ceramic Light — sunlit handmade paper & stone + deep charcoal ink + coral accent
private val WashiLightColorScheme = lightColorScheme(
    primary = KoiCoralLightMode,
    onPrimary = KoiOnCoral,
    primaryContainer = Color(0xFFFFE2DA),
    onPrimaryContainer = Color(0xFF471206),
    secondary = KoiCoral,
    onSecondary = KoiOnCoral,
    secondaryContainer = KoiWashiElevated,
    onSecondaryContainer = KoiInkLight,
    tertiary = KoiLilyPadLight,
    onTertiary = Color.White,
    background = KoiWashiBg,
    onBackground = KoiInkLight,
    surface = KoiWashiSurface,
    onSurface = KoiInkLight,
    surfaceVariant = KoiWashiElevated,
    onSurfaceVariant = KoiInkMutedLight,
    surfaceContainerLowest = Color(0xFFFAF6F0),
    surfaceContainerLow = KoiWashiBg,
    surfaceContainer = KoiWashiSurface,
    surfaceContainerHigh = KoiWashiElevated,
    surfaceContainerHighest = KoiWashiBorder,
    outline = KoiWashiBorder,
    outlineVariant = Color(0xFFC8B9A8),
    error = ErrorRedLight,
    errorContainer = ErrorContainerLight,
    onError = Color.White,
    onErrorContainer = ErrorRedLight
)

@Composable
fun StowTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    amoledDark: Boolean = false,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) {
                val base = dynamicDarkColorScheme(context)
                if (amoledDark) {
                    base.copy(
                        background = Color.Black,
                        surface = Color(0xFF0E0D0C),
                        surfaceContainerLowest = Color.Black
                    )
                } else {
                    base
                }
            } else {
                dynamicLightColorScheme(context)
            }
        }
        darkTheme && amoledDark -> AmoledDarkColorScheme
        darkTheme -> ObsidianDarkColorScheme
        else -> WashiLightColorScheme
    }

    CompositionLocalProvider(LocalKoiDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
