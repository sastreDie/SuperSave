package com.diegodavid.supersave.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

private fun words(size: Int, line: Int, weight: FontWeight, spacing: Float = 0f) =
    TextStyle(fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, letterSpacing = spacing.em)

/** Text styles for words. Bold, tight titles over plain, roomy body text. */
internal val SuperSaveTypography = Typography(
    displayLarge = words(56, 60, FontWeight.ExtraBold, -0.03f),
    displayMedium = words(48, 52, FontWeight.ExtraBold, -0.03f),
    displaySmall = words(40, 44, FontWeight.ExtraBold, -0.025f),
    headlineLarge = words(32, 38, FontWeight.Bold, -0.02f),
    headlineMedium = words(28, 34, FontWeight.Bold, -0.02f),
    headlineSmall = words(24, 30, FontWeight.Bold, -0.015f),
    titleLarge = words(22, 28, FontWeight.Bold, -0.01f),
    titleMedium = words(17, 23, FontWeight.Bold),
    titleSmall = words(15, 20, FontWeight.Bold),
    bodyLarge = words(17, 25, FontWeight.Normal),
    bodyMedium = words(15, 22, FontWeight.Normal),
    bodySmall = words(13, 19, FontWeight.Normal),
    labelLarge = words(16, 22, FontWeight.Bold),
    labelMedium = words(13, 18, FontWeight.Medium),
    labelSmall = words(12, 16, FontWeight.Medium),
)

/**
 * Text styles for amounts. "tnum" makes every digit equally wide, so numbers line up in
 * columns and don't wobble while they count.
 */
object MoneyType {
    private fun number(size: Int, line: Int, weight: FontWeight, spacing: Float) =
        words(size, line, weight, spacing).copy(fontFeatureSettings = "tnum")

    /** The one number a screen is about. */
    val hero = number(56, 62, FontWeight.ExtraBold, -0.035f)
    /** A big number that shares the screen, or a big input. */
    val large = number(40, 46, FontWeight.ExtraBold, -0.03f)
    /** Month and savings, below the week. */
    val medium = number(28, 34, FontWeight.ExtraBold, -0.025f)
    /** Stat tiles and totals. */
    val title = number(22, 28, FontWeight.Bold, -0.015f)
    /** Amounts in rows. */
    val body = number(16, 22, FontWeight.SemiBold, 0f)
}
