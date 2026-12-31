package com.diegodavid.supersave.ui.screenshots

import android.app.Application
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.diegodavid.supersave.data.ExpensePlan
import com.diegodavid.supersave.data.HomeData
import com.diegodavid.supersave.ui.HomeScreen
import com.diegodavid.supersave.ui.MainViewModel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Home shows each change once, and only real changes (D43). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = Application::class)
class HomeChangesTest {
    @get:Rule val rule = createEmptyComposeRule()
    private val nov18 = LocalDate.of(2026, 11, 18)

    private fun ComposeTestRule.shows(text: String) =
        onAllNodes(hasContentDescription(text, substring = true)).fetchSemanticsNodes().size

    @Test fun firstOpenAndNewPeriodsAreNotChanges() {
        val vm = MainViewModel(freshApp(nov18, withData = false))
        assertEquals("first time", 500, vm.lastShown("week", "a", 500))
        assertEquals("same", 500, vm.lastShown("week", "a", 500))
        assertEquals("changed", 500, vm.lastShown("week", "a", -300))
        assertEquals("only once", -300, vm.lastShown("week", "a", -300))
        assertEquals("new week", 900, vm.lastShown("week", "b", 900))
        assertEquals("new week with money left over", 700, vm.lastShown("week", "c", 800, atStart = 700))
        assertEquals("numbers don't mix", 5, vm.lastShown("month", "c", 5))
    }

    /** Savings pay for something while home is open: red and slow, then blue again. */
    @Test fun savingsDrop() = listOf(LIGHT, DARK).forEach { look ->
        val vm = MainViewModel(freshApp(nov18))
        rule.mainClock.autoAdvance = true
        rule.shoot("home-savings-settled", look, before = {
            waitUntil(10_000) { onAllNodesWithText("Savings").fetchSemanticsNodes().isNotEmpty() }
            waitForIdle()
            assertEquals("nothing on the first visit", 0, shows(": -$") + shows(": +$"))
            mainClock.autoAdvance = false
            vm.addExpense(60_000, "Vet", nov18, ExpensePlan.FROM_SAVINGS)
            waitUntil(10_000) { mainClock.advanceTimeByFrame(); shows("Savings: -$600") > 0 }
            assertEquals("the week didn't pay", 0, shows("Left this week: -"))
            mainClock.advanceTimeBy(700); save("home-savings-drop-${look.name}")
            mainClock.advanceTimeBy(4_000)
            assertEquals("once", 0, shows("Savings: -$600"))
        }) { HomeScreen(vm, {}, {}, {}, {}, {}) }
        rule.mainClock.autoAdvance = true
    }

    /** Back on home after a normal cost, week and month went down. The next visit is quiet. */
    @Test fun costShowsOnReturn() {
        val vm = MainViewModel(freshApp(nov18))
        fun ComposeTestRule.ready(check: (HomeData) -> Boolean) =
            waitUntil(10_000) { waitForIdle(); vm.home.value?.let(check) == true }
        rule.shoot("home-before", LIGHT, before = { ready { true } }) { HomeScreen(vm, {}, {}, {}, {}, {}) }
        val left = vm.home.value!!.week.left
        // Recorded on another screen: home opens with the new numbers already there.
        rule.shoot("home-elsewhere", LIGHT, height = 100, before = {
            vm.addExpense(12_000, "Tacos", nov18)
            ready { it.week.left == left - 12_000 }
        }) { Text(vm.home.collectAsState().value?.balance.toString()) }
        rule.mainClock.autoAdvance = false
        rule.shoot("home-cost-settled", LIGHT, before = {
            mainClock.advanceTimeBy(900)
            assertEquals(1, shows("Left this week: -$120"))
            assertEquals(1, shows("Month left: -$120"))
            assertEquals(0, shows("Savings: "))
            save("home-cost")
            mainClock.advanceTimeBy(5_000)
        }) { HomeScreen(vm, {}, {}, {}, {}, {}) }
        rule.shoot("home-again", LIGHT, before = {
            mainClock.advanceTimeBy(900)
            assertEquals(0, shows(": -$"))
        }) { HomeScreen(vm, {}, {}, {}, {}, {}) }
        rule.mainClock.autoAdvance = true
    }
}
