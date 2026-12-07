package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = DuoGreen,
    onPrimary = Color.White,
    primaryContainer = DuoGreenContainer,
    onPrimaryContainer = DuoOnGreenContainer,
    secondary = SkyBlue,
    onSecondary = Color.White,
    secondaryContainer = SkyBlueContainer,
    onSecondaryContainer = OnSkyBlueContainer,
    tertiary = AmberGold,
    onTertiary = InkPrimary,
    tertiaryContainer = AmberGoldContainer,
    onTertiaryContainer = OnAmberGoldContainer,
    error = SakuraCoral,
    onError = Color.White,
    errorContainer = SakuraCoralContainer,
    onErrorContainer = OnSakuraCoralContainer,
    background = WashiBackground,
    onBackground = InkPrimary,
    surface = WashiSurface,
    onSurface = InkPrimary,
    surfaceVariant = WashiSurfaceVariant,
    onSurfaceVariant = InkSecondary,
    outline = WashiOutline,
    outlineVariant = WashiOutline
)

private val DarkColorScheme = darkColorScheme(
    primary = DuoGreen,
    onPrimary = Color(0xFF0A2200),
    primaryContainer = Color(0xFF244700),
    onPrimaryContainer = DuoGreenContainer,
    secondary = SkyBlue,
    onSecondary = Color(0xFF002438),
    secondaryContainer = Color(0xFF00476B),
    onSecondaryContainer = SkyBlueContainer,
    tertiary = AmberGold,
    onTertiary = Color(0xFF332100),
    tertiaryContainer = Color(0xFF543800),
    onTertiaryContainer = AmberGoldContainer,
    error = SakuraCoral,
    onError = Color(0xFF470002),
    errorContainer = Color(0xFF701414),
    onErrorContainer = SakuraCoralContainer,
    background = NightBackground,
    onBackground = NightInkPrimary,
    surface = NightSurface,
    onSurface = NightInkPrimary,
    surfaceVariant = NightSurfaceVariant,
    onSurfaceVariant = NightInkSecondary,
    outline = NightOutline,
    outlineVariant = NightOutline
)

val KotobaShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun KotobaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = KotobaTypography,
        shapes = KotobaShapes,
        content = content
    )
}
