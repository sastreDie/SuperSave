package com.diegodavid.supersave.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

/**
 * App-wide look: SuperSave's own colors (not the phone's wallpaper), so green, amber,
 * red and blue always mean the same thing. Follows the phone's light or dark mode.
 *
 * MaterialTheme.colorScheme and .typography are for everything that isn't money;
 * for money use [MoneyTone] and [MoneyType].
 */
@Composable
fun SuperSaveTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalMoneyColors provides if (darkTheme) DarkMoneyColors else LightMoneyColors) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = SuperSaveTypography,
            shapes = SuperSaveShapes,
            content = content,
        )
    }
}
