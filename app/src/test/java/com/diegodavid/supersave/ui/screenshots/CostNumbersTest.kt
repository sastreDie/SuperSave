package com.diegodavid.supersave.ui.screenshots

import android.app.Application
import android.view.View
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.diegodavid.supersave.ui.MainViewModel
import com.diegodavid.supersave.ui.WeighScreen
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Record a cost: the three numbers follow what's typed and chosen (D43). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = Application::class)
class CostNumbersTest {
    @get:Rule val rule = createEmptyComposeRule()
    private val nov18 = LocalDate.of(2026, 11, 18)

    @After fun clockBack() { rule.mainClock.autoAdvance = true }

    private fun ComposeTestRule.shows(text: String) =
        onAllNodes(hasContentDescription(text, substring = true)).fetchSemanticsNodes().size
    private fun ComposeTestRule.hasNumber(text: String) = onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
    private fun ComposeTestRule.type(text: String) = onAllNodes(hasSetTextAction()).onFirst().performTextReplacement(text)
    /** Waits for real work (the database) while the animation clock moves frame by frame. */
    private fun ComposeTestRule.until(check: () -> Boolean) = waitUntil(10_000) { mainClock.advanceTimeByFrame(); check() }
    private fun ComposeTestRule.start() {
        waitUntil(10_000) { onAllNodesWithText("Month left").fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        mainClock.autoAdvance = false
    }

    @Test fun typingChoosingAndClearing() {
        val vm = MainViewModel(freshApp(nov18))
        rule.shoot("cost-cleared", LIGHT, before = {
            start()
            type("50"); until { hasNumber("$2,895.79") }
            mainClock.advanceTimeBy(200)
            type("3000"); until { hasNumber("-$54.21") }
            assertEquals("still typing", 0, shows(": -$"))
            mainClock.advanceTimeBy(1_000)
            assertEquals(1, shows("Left this week: -$3,000"))
            assertEquals(1, shows("Month left: -$3,000"))
            assertEquals("savings don't move", 0, shows("Savings: "))
            save("cost-typed")

            onNodeWithText("Every month").performClick()
            until { !hasNumber("-$54.21") }
            assertEquals("no jump back to the start in between", false, hasNumber("$2,945.79"))
            mainClock.advanceTimeBy(1_000)
            assertEquals(1, shows("Month left: -$3,000"))
            save("cost-monthly")

            type("")
            until { hasNumber("$2,945.79") }
            repeat(6) { mainClock.advanceTimeBy(500); assertEquals("cleared: no difference", 0, shows(": -$") + shows(": +$")) }
        }) { WeighScreen(vm, {}) }
    }

    @Test fun savingsStayRedUntilBackingOut() = listOf(LIGHT, DARK).forEach { look ->
        val vm = MainViewModel(freshApp(nov18))
        rule.mainClock.autoAdvance = true
        rule.shoot("cost-savings-back", look, before = {
            start()
            type("3000"); until { hasNumber("-$54.21") }
            mainClock.advanceTimeBy(500)
            onNodeWithText("It's an emergency").performScrollTo().performClick()
            until { shows("Savings: -$3,000") > 0 }
            mainClock.advanceTimeBy(600); save("cost-savings-counting-${look.name}")
            mainClock.advanceTimeBy(15_000)
            onNodeWithContentDescription("Savings: -$3,000").assertIsDisplayed()
            assertEquals("the week doesn't pay", true, hasNumber("$2,945.79"))
            save("cost-savings-${look.name}")
            onNodeWithContentDescription("Back").performClick()
            until { hasNumber("-$54.21") }
            repeat(6) { mainClock.advanceTimeBy(500); assertEquals(0, shows("Savings: ")) }
            assertEquals(true, hasNumber("$11,218.67"))
        }) { WeighScreen(vm, {}) }
    }

    /** A Pixel's screen with its keyboard open: everything that matters fits above it. */
    @Test fun fitsAboveTheKeyboard() {
        val vm = MainViewModel(freshApp(nov18))
        ALL_LOOKS.forEach { look ->
            var view: View? = null
            // 923 dp minus the system bars.
            rule.shoot("cost-keyboard", look, height = 850, before = {
                waitUntil(10_000) { onAllNodesWithText(if (look.spanish) "Este mes" else "Month left").fetchSemanticsNodes().isNotEmpty() }
                runOnUiThread {
                    val height = (320 * view!!.resources.displayMetrics.density).toInt()
                    ViewCompat.dispatchApplyWindowInsets(
                        view!!.rootView,
                        WindowInsetsCompat.Builder().setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, height))
                            .setVisible(WindowInsetsCompat.Type.ime(), true).build(),
                    )
                }
                type("3000")
                waitUntil(10_000) { hasNumber("-$54.21") }
                waitForIdle()
                save("cost-keyboard-${look.name}")
                if (look != TIGHT_FIT) {
                    val field = onAllNodes(hasSetTextAction()).onFirst()
                    val button = onAllNodesWithText("Spread it over 30 days").onLast().assertIsDisplayed()
                    val (top, bottom) = field.getUnclippedBoundsInRoot().run { top to bottom }
                    assertTrue("the whole amount shows: $top-$bottom", bottom <= button.getUnclippedBoundsInRoot().top)
                    for (text in listOf("Left this week", "Month left", "Savings")) {
                        onAllNodesWithText(text, substring = true).onFirst().assertIsDisplayed()
                    }
                }
            }) {
                val current = LocalView.current
                SideEffect { view = current }
                WeighScreen(vm, {})
            }
        }
    }
}
