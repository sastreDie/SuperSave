package com.diegodavid.supersave.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// SuperSave's own palette. The idea: the app itself is quiet (ink and pale, slightly green
// greys), so that color only ever talks about money. Buttons are ink, not green, because
// green means "healthy". Every text pair here is checked for contrast in PaletteContrastTest.

/** Everything that isn't about money, light mode. */
val LightColors = lightColorScheme(
    primary = Color(0xFF17392D),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD3EFDF),
    onPrimaryContainer = Color(0xFF0A3B27),
    inversePrimary = Color(0xFFCDEEDD),
    secondary = Color(0xFF4A5A52),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDFE8E3),
    onSecondaryContainer = Color(0xFF1D2B24),
    tertiary = Color(0xFF1B5AA8),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD8E7FB),
    onTertiaryContainer = Color(0xFF0A2F5E),
    error = Color(0xFFB3362B),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFBDDD8),
    onErrorContainer = Color(0xFF6B1810),
    // Keep the background in sync with res/values/colors.xml (the launch window).
    background = Color(0xFFF1F5F3),
    onBackground = Color(0xFF14211B),
    surface = Color(0xFFF1F5F3),
    onSurface = Color(0xFF14211B),
    surfaceVariant = Color(0xFFDFE8E3),
    onSurfaceVariant = Color(0xFF4A5A52),
    surfaceTint = Color(0xFF17392D),
    inverseSurface = Color(0xFF26332C),
    inverseOnSurface = Color(0xFFEDF3EF),
    outline = Color(0xFF6C7C74),
    outlineVariant = Color(0xFFCBD6D0),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFD9E1DD),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFAFCFB),
    surfaceContainer = Color(0xFFE9EFEC),
    surfaceContainerHigh = Color(0xFFFAFCFB),
    surfaceContainerHighest = Color(0xFFE1E9E5),
)

/** Everything that isn't about money, dark mode. */
val DarkColors = darkColorScheme(
    primary = Color(0xFFCDEEDD),
    onPrimary = Color(0xFF0C2A1E),
    primaryContainer = Color(0xFF123D2B),
    onPrimaryContainer = Color(0xFFBFF0D5),
    inversePrimary = Color(0xFF17392D),
    secondary = Color(0xFFA9B9B0),
    onSecondary = Color(0xFF16211C),
    secondaryContainer = Color(0xFF26342D),
    onSecondaryContainer = Color(0xFFD3E1D9),
    tertiary = Color(0xFF9CC5FF),
    onTertiary = Color(0xFF062E5C),
    tertiaryContainer = Color(0xFF12355F),
    onTertiaryContainer = Color(0xFFD5E6FF),
    error = Color(0xFFFFB0A4),
    onError = Color(0xFF5C130B),
    errorContainer = Color(0xFF5A1F18),
    onErrorContainer = Color(0xFFFFDAD4),
    // Keep the background in sync with res/values-night/colors.xml (the launch window).
    background = Color(0xFF0D1411),
    onBackground = Color(0xFFE6EEE9),
    surface = Color(0xFF0D1411),
    onSurface = Color(0xFFE6EEE9),
    surfaceVariant = Color(0xFF26342D),
    onSurfaceVariant = Color(0xFFA9B9B0),
    surfaceTint = Color(0xFFCDEEDD),
    inverseSurface = Color(0xFFE6EEE9),
    inverseOnSurface = Color(0xFF1C2822),
    outline = Color(0xFF7F8F87),
    outlineVariant = Color(0xFF33413A),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF2B3832),
    surfaceDim = Color(0xFF0D1411),
    surfaceContainerLowest = Color(0xFF17211C),
    surfaceContainerLow = Color(0xFF151E1A),
    surfaceContainer = Color(0xFF1B2620),
    surfaceContainerHigh = Color(0xFF1E2A24),
    surfaceContainerHighest = Color(0xFF283530),
)

internal val LightMoneyColors = MoneyColors(
    healthy = ToneColors(Color(0xFFD3EFDF), Color(0xFF0A3B27), Color(0xFF16794F), Color(0xFF126843)),
    tight = ToneColors(Color(0xFFFCE6B8), Color(0xFF4A3000), Color(0xFFAD6B00), Color(0xFF875300)),
    over = ToneColors(Color(0xFFFBDDD8), Color(0xFF6B1810), Color(0xFFC4473A), Color(0xFFB3362B)),
    savings = ToneColors(Color(0xFFD8E7FB), Color(0xFF0A2F5E), Color(0xFF2A6CC4), Color(0xFF1B5AA8)),
    neutral = ToneColors(Color(0xFFE1E9E5), Color(0xFF14211B), Color(0xFF5F7168), Color(0xFF4A5A52)),
)

internal val DarkMoneyColors = MoneyColors(
    healthy = ToneColors(Color(0xFF123D2B), Color(0xFFBFF0D5), Color(0xFF4CC38A), Color(0xFF7BDCAB)),
    tight = ToneColors(Color(0xFF46320A), Color(0xFFFFE2A6), Color(0xFFE5A93B), Color(0xFFF2C063)),
    over = ToneColors(Color(0xFF5A1F18), Color(0xFFFFDAD4), Color(0xFFF0796A), Color(0xFFFFB0A4)),
    savings = ToneColors(Color(0xFF12355F), Color(0xFFD5E6FF), Color(0xFF6FA8F5), Color(0xFF9CC5FF)),
    neutral = ToneColors(Color(0xFF26342D), Color(0xFFE6EEE9), Color(0xFF8FA198), Color(0xFFA9B9B0)),
)
