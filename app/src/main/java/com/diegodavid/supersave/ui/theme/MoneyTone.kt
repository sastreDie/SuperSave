package com.diegodavid.supersave.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * What an amount of money is telling the user. Color never says it alone: every
 * component that uses a tone also shows an icon, a pattern or words.
 */
enum class MoneyTone { HEALTHY, TIGHT, OVER, SAVINGS, NEUTRAL }

/**
 * The four colors of a tone.
 * [container] is a calm background and [content] the text on it.
 * [accent] is for bars, icons and borders (3:1 against backgrounds).
 * [text] is for colored text straight on the screen's background (4.5:1).
 */
@Immutable
data class ToneColors(val container: Color, val content: Color, val accent: Color, val text: Color)

@Immutable
data class MoneyColors(
    val healthy: ToneColors,
    val tight: ToneColors,
    val over: ToneColors,
    val savings: ToneColors,
    val neutral: ToneColors,
) {
    operator fun get(tone: MoneyTone): ToneColors = when (tone) {
        MoneyTone.HEALTHY -> healthy
        MoneyTone.TIGHT -> tight
        MoneyTone.OVER -> over
        MoneyTone.SAVINGS -> savings
        MoneyTone.NEUTRAL -> neutral
    }
}

val LocalMoneyColors = staticCompositionLocalOf { LightMoneyColors }

/** `MoneyTone.TIGHT.colors.container`, in the current light or dark mode. */
val MoneyTone.colors: ToneColors
    @Composable @ReadOnlyComposable get() = LocalMoneyColors.current[this]

/** Less than this share of the budget left = getting tight. */
const val TIGHT_BELOW = 0.20

/**
 * How [left] looks next to [budget], both in cents.
 * Below zero is OVER, whatever the budget. With no budget to compare with (zero or
 * negative), any money left is HEALTHY and exactly zero is NEUTRAL: nothing to judge.
 */
fun moneyTone(left: Long, budget: Long): MoneyTone = when {
    left < 0 -> MoneyTone.OVER
    budget <= 0 -> if (left > 0) MoneyTone.HEALTHY else MoneyTone.NEUTRAL
    left.toDouble() / budget < TIGHT_BELOW -> MoneyTone.TIGHT
    else -> MoneyTone.HEALTHY
}
