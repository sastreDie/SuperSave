package com.diegodavid.supersave.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The palette stays readable (WCAG AA) in light and dark, and tones start where they should. */
class PaletteTest {
    private fun contrast(a: Color, b: Color): Float {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05f) / (lo + 0.05f)
    }

    private fun check(what: String, front: Color, back: Color, atLeast: Float) {
        val c = contrast(front, back)
        assertTrue("$what: contrast $c, needs $atLeast", c >= atLeast)
    }

    @Test fun textAndBarsAreReadable() {
        for ((mode, scheme, money) in listOf(
            Triple("light", LightColors, LightMoneyColors), Triple("dark", DarkColors, DarkMoneyColors),
        )) {
            val backgrounds = listOf(
                scheme.background, scheme.surfaceContainerLowest, scheme.surfaceContainerLow,
                scheme.surfaceContainer, scheme.surfaceContainerHigh, scheme.surfaceContainerHighest,
            )
            for (back in backgrounds) {
                check("$mode onSurface", scheme.onSurface, back, 4.5f)
                check("$mode onSurfaceVariant", scheme.onSurfaceVariant, back, 4.5f)
            }
            pairs(scheme).forEachIndexed { i, (front, back) -> check("$mode pair $i", front, back, 4.5f) }
            check("$mode outline", scheme.outline, scheme.background, 3f)
            check("$mode outline on field", scheme.outline, scheme.surfaceContainerLowest, 3f)
            for (tone in MoneyTone.entries) {
                val c = money[tone]
                check("$mode $tone content", c.content, c.container, 4.5f)
                for (back in listOf(scheme.background, scheme.surfaceContainerLowest)) {
                    check("$mode $tone text", c.text, back, 4.5f)
                    check("$mode $tone accent", c.accent, back, 3f)
                }
                check("$mode $tone accent on its panel", c.accent, c.container, 3f)
            }
        }
    }

    private fun pairs(s: ColorScheme) = listOf(
        s.onPrimary to s.primary, s.onPrimaryContainer to s.primaryContainer,
        s.onSecondary to s.secondary, s.onSecondaryContainer to s.secondaryContainer,
        s.onTertiary to s.tertiary, s.onTertiaryContainer to s.tertiaryContainer,
        s.onError to s.error, s.onErrorContainer to s.errorContainer,
        s.error to s.background, s.error to s.surfaceContainerLowest, s.error to s.primaryContainer,
        s.primary to s.background, s.inverseOnSurface to s.inverseSurface,
    )

    @Test fun tones() {
        assertEquals(MoneyTone.HEALTHY, moneyTone(20, 100))
        assertEquals(MoneyTone.TIGHT, moneyTone(19, 100))
        assertEquals(MoneyTone.TIGHT, moneyTone(0, 100))
        assertEquals(MoneyTone.OVER, moneyTone(-1, 100))
        assertEquals(MoneyTone.OVER, moneyTone(-1, 0))
        assertEquals(MoneyTone.NEUTRAL, moneyTone(0, 0))
        assertEquals(MoneyTone.HEALTHY, moneyTone(5, -100))
        assertEquals(MoneyTone.HEALTHY, moneyTone(Long.MAX_VALUE / 2, Long.MAX_VALUE))
    }
}
