package com.diegodavid.supersave.ui.screenshots

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.diegodavid.supersave.ui.components.ChangeLabel
import com.diegodavid.supersave.ui.components.MoneyChange
import com.diegodavid.supersave.ui.components.MoneyHero
import com.diegodavid.supersave.ui.components.TYPING_PAUSE_MILLIS
import com.diegodavid.supersave.ui.components.formatChange
import com.diegodavid.supersave.ui.theme.MoneyTone
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** When the difference next to a number appears, and when it must not (D43). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = Application::class)
class ChangeIndicatorTest {
    @get:Rule val rule = createEmptyComposeRule()

    private fun ComposeTestRule.differences() =
        onAllNodesWithContentDescription("Week: ", substring = true).fetchSemanticsNodes().size

    private fun check(change: MoneyChange, steps: ComposeTestRule.(set: (Long) -> Unit) -> Unit) {
        rule.mainClock.autoAdvance = false
        var cents by mutableLongStateOf(100_000)
        rule.shoot("change-end", LIGHT, height = 260, before = {
            mainClock.advanceTimeBy(100)
            val before = onNodeWithText("Below").getUnclippedBoundsInRoot()
            assertEquals(0, differences())
            steps { value -> change { cents = value } }
            assertEquals("nothing moved", before, onNodeWithText("Below").getUnclippedBoundsInRoot())
        }) {
            Column(Modifier.padding(16.dp)) {
                MoneyHero("Week", cents, MoneyTone.HEALTHY, change = change)
                Text("Below")
            }
        }
    }

    @Test fun typingShowsTheTotalAfterAPause() = check(MoneyChange(100_000, TYPING_PAUSE_MILLIS)) { set ->
        set(99_000)
        mainClock.advanceTimeBy(300); assertEquals("still typing", 0, differences())
        set(88_000)
        mainClock.advanceTimeBy(400); assertEquals("the pause starts again", 0, differences())
        mainClock.advanceTimeBy(500)
        onNodeWithContentDescription("Week: -$120").assertIsDisplayed()
        save("change-down")
        mainClock.advanceTimeBy(3_500); assertEquals("faded", 0, differences())
    }

    @Test fun goingBackShowsNothing() = check(MoneyChange(100_000)) { set ->
        set(88_000)
        mainClock.advanceTimeBy(300); assertEquals(1, differences())
        set(100_000)
        repeat(8) { mainClock.advanceTimeBy(500); assertEquals(0, differences()) }
        set(88_000)
        mainClock.advanceTimeBy(300); assertEquals("a new change shows again", 1, differences())
    }

    @Test fun savingsStay() = check(MoneyChange(100_000, stays = true)) { set ->
        set(88_000)
        mainClock.advanceTimeBy(20_000)
        onNodeWithContentDescription("Week: -$120").assertIsDisplayed()
        set(100_000)
        mainClock.advanceTimeBy(1_000); assertEquals(0, differences())
    }

    @Test fun looks() {
        assertEquals("+$120", formatChange(12_000))
        assertEquals("-$1,120.50", formatChange(-112_050))
        ALL_LOOKS.forEach { look ->
            rule.shoot("change", look, height = 420) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MoneyHero("Te queda esta semana", 88_000, MoneyTone.HEALTHY, change = MoneyChange(100_000, stays = true))
                    MoneyHero("Ahorros", 88_000, MoneyTone.SAVINGS, change = MoneyChange(76_000, stays = true))
                    // Half of a narrow phone, with a long amount.
                    Row(Modifier.width(150.dp)) { ChangeLabel("Este mes", 0, MoneyChange(1_234_567, stays = true)) }
                }
            }
        }
    }
}

/** With "Remove animations" the difference still shows for a moment, without fading. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = Application::class)
class ChangeIndicatorNoMotionTest {
    private val noMotion = object : MotionDurationScale { override val scaleFactor = 0f }
    @get:Rule val rule = createEmptyComposeRule(noMotion)

    @Test fun showsThenGoes() {
        rule.mainClock.autoAdvance = false
        var cents by mutableLongStateOf(100_000)
        rule.shoot("change-no-motion", LIGHT, height = 200, before = {
            fun shown() = onAllNodesWithContentDescription("Week: -$120").fetchSemanticsNodes().size
            mainClock.advanceTimeBy(100)
            change { cents = 88_000 }
            mainClock.advanceTimeBy(100); assertEquals(1, shown())
            mainClock.advanceTimeBy(2_000); assertEquals(1, shown())
            mainClock.advanceTimeBy(600); assertEquals(0, shown())
        }) { MoneyHero("Week", cents, MoneyTone.HEALTHY, change = MoneyChange(100_000)) }
    }
}
