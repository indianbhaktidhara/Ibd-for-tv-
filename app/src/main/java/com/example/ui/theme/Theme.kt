package com.example.ui.theme

import androidx.compose.material3.MaterialTheme as M3MaterialTheme
import androidx.compose.material3.darkColorScheme as m3DarkColorScheme
import androidx.compose.runtime.Composable
import androidx.tv.material3.MaterialTheme as TvMaterialTheme
import androidx.tv.material3.darkColorScheme as tvDarkColorScheme

private val TvDarkColorScheme = tvDarkColorScheme(
    primary = SacredSaffron,
    onPrimary = TempleObsidian,
    primaryContainer = DeepSaffron,
    onPrimaryContainer = WarmIvory,
    secondary = TempleGold,
    onSecondary = TempleObsidian,
    secondaryContainer = TempleSurfaceVariant,
    onSecondaryContainer = WarmIvory,
    tertiary = SindoorTerracotta,
    onTertiary = WarmIvory,
    background = TempleObsidian,
    onBackground = WarmIvory,
    surface = TempleSurface,
    onSurface = WarmIvory,
    surfaceVariant = TempleSurfaceVariant,
    onSurfaceVariant = Sandstone,
    border = TempleBorderSubtle
)

private val M3DarkColorScheme = m3DarkColorScheme(
    primary = SacredSaffron,
    onPrimary = TempleObsidian,
    primaryContainer = DeepSaffron,
    onPrimaryContainer = WarmIvory,
    secondary = TempleGold,
    onSecondary = TempleObsidian,
    secondaryContainer = TempleSurfaceVariant,
    onSecondaryContainer = WarmIvory,
    tertiary = SindoorTerracotta,
    onTertiary = WarmIvory,
    background = TempleObsidian,
    onBackground = WarmIvory,
    surface = TempleSurface,
    onSurface = WarmIvory,
    surfaceVariant = TempleSurfaceVariant,
    onSurfaceVariant = Sandstone,
    outline = TempleBorderSubtle
)

@Composable
fun IbdBhaktiTvTheme(content: @Composable () -> Unit) {
    M3MaterialTheme(
        colorScheme = M3DarkColorScheme,
        typography = IbdM3Typography
    ) {
        TvMaterialTheme(
            colorScheme = TvDarkColorScheme,
            typography = IbdTvTypography,
            content = content
        )
    }
}
