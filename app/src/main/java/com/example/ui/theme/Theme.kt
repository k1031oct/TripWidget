package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = AviationNavyLight,
    onPrimary = Color(0xFF092038),
    primaryContainer = AviationNavyContainerDark,
    onPrimaryContainer = Color(0xFFD9E8F8),
    secondary = TransitSlateLight,
    onSecondary = Color(0xFF1A2C40),
    secondaryContainer = TransitSlateContainerDark,
    onSecondaryContainer = Color(0xFFDDE7F3),
    tertiary = SignalAmberLight,
    onTertiary = Color(0xFF4F1D06),
    tertiaryContainer = SignalAmberContainerDark,
    onTertiaryContainer = Color(0xFFFFD8C4),
    background = NightDeck,
    onBackground = NightInk,
    surface = NightSurface,
    onSurface = NightInk,
    surfaceVariant = NightSurfaceVariant,
    onSurfaceVariant = NightMutedInk,
    outline = NightOutline,
    outlineVariant = Color(0xFF243549),
)

private val LightColorScheme = lightColorScheme(
    primary = AviationNavy,
    onPrimary = Color.White,
    primaryContainer = AviationNavyContainer,
    onPrimaryContainer = AviationNavy,
    secondary = TransitSlate,
    onSecondary = Color.White,
    secondaryContainer = TransitSlateContainer,
    onSecondaryContainer = TransitSlate,
    tertiary = SignalAmber,
    onTertiary = Color.White,
    tertiaryContainer = SignalAmberContainer,
    onTertiaryContainer = Color(0xFF6B2809),
    background = BoardingPaper,
    onBackground = BoardingInk,
    surface = BoardingSurface,
    onSurface = BoardingInk,
    surfaceVariant = BoardingSurfaceVariant,
    onSurfaceVariant = BoardingMutedInk,
    outline = BoardingOutline,
    outlineVariant = Color(0xFFDCE4EE),
)

@Composable
fun TripWidgetTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content,
    )
}
