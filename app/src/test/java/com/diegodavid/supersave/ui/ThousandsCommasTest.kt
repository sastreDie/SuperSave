package com.diegodavid.supersave.ui

import androidx.compose.ui.text.AnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Test

class ThousandsCommasTest {
    @Test fun groupsOnlyPlainNumbers() {
        assertEquals("999", ThousandsCommas.group("999"))
        assertEquals("1,234", ThousandsCommas.group("1234"))
        assertEquals("-1,234,567.89", ThousandsCommas.group("-1234567.89"))
        assertEquals("1234.", ThousandsCommas.group("1234.").replace(",", ""))
        assertEquals("1,2345", ThousandsCommas.group("1,2345"))
        assertEquals("abc", ThousandsCommas.group("abc"))
    }

    /** The cursor always lands on a real position, and there and back is the same place. */
    @Test fun cursorSurvivesTheRoundTrip() {
        for (text in listOf("1234", "123456", "1234567.5", "-1234567.89")) {
            val t = ThousandsCommas.filter(AnnotatedString(text))
            for (i in 0..text.length) {
                assertEquals(i, t.offsetMapping.transformedToOriginal(t.offsetMapping.originalToTransformed(i)))
            }
            assertEquals(t.text.length, t.offsetMapping.originalToTransformed(text.length))
            for (i in 0..t.text.length) assert(t.offsetMapping.transformedToOriginal(i) in 0..text.length)
        }
    }
}
