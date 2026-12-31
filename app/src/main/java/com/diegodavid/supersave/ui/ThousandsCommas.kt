package com.diegodavid.supersave.ui

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

/**
 * Shows "1234567.5" as "1,234,567.5" while typing. Only what's on screen changes, not the
 * text itself. Anything that isn't plain digits (or already has commas) is left alone.
 */
object ThousandsCommas : VisualTransformation {
    private val plain = Regex("-?\\d{4,}(\\.\\d*)?")

    /** Where the whole part (without the minus) starts and ends, or null if there's nothing to group. */
    private fun wholePart(text: String): IntRange? {
        if (!plain.matches(text)) return null
        val start = if (text.startsWith("-")) 1 else 0
        val end = text.indexOf('.').let { if (it < 0) text.length else it }
        return start until end
    }

    /** How many commas go before position [offset] of the original text. */
    private fun commasBefore(offset: Int, whole: IntRange): Int {
        val end = whole.last + 1
        return (whole.first + 1 until end).count { it < offset && (end - it) % 3 == 0 }
    }

    fun group(text: String): String {
        val whole = wholePart(text) ?: return text
        val end = whole.last + 1
        return buildString {
            text.forEachIndexed { i, c ->
                if (i > whole.first && i < end && (end - i) % 3 == 0) append(',')
                append(c)
            }
        }
    }

    override fun filter(text: AnnotatedString): TransformedText {
        val whole = wholePart(text.text) ?: return TransformedText(text, OffsetMapping.Identity)
        return TransformedText(
            AnnotatedString(group(text.text)),
            object : OffsetMapping {
                override fun originalToTransformed(offset: Int) = offset + commasBefore(offset, whole)
                override fun transformedToOriginal(offset: Int) =
                    (0..text.length).last { originalToTransformed(it) <= offset }
            },
        )
    }
}
