package com.diegodavid.supersave.ui.screenshots

import android.app.Application
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.diegodavid.supersave.data.ExpensePlan
import com.diegodavid.supersave.engine.MonthlyPlan
import com.diegodavid.supersave.ui.HomeScreen
import com.diegodavid.supersave.ui.MainViewModel
import com.diegodavid.supersave.ui.SettingsScreen
import com.diegodavid.supersave.ui.WeighScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Pictures of home and of recording a cost in every way (D38-D41), with the fake November data. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = Application::class)
class CostShots {
    @get:Rule val rule = createEmptyComposeRule()
    private val nov18 = LocalDate.of(2026, 11, 18)

    private fun ComposeTestRule.waitFor(vararg texts: String) = waitUntil(10_000) {
        texts.any { onAllNodesWithText(it, substring = true).fetchSemanticsNodes().isNotEmpty() }
    }
    private fun ComposeTestRule.type(text: String, field: Int = 0) =
        onAllNodes(hasSetTextAction())[field].performTextReplacement(text)

    private fun home(vm: MainViewModel, name: String, open: Boolean = false, wait: String = "Uber") = ALL_LOOKS.forEach { look ->
        rule.shoot(name, look, height = 2600, before = {
            waitFor(wait)
            if (open) (if (look.spanish) listOf("Gastado", "Gastos repartidos", "Gastos mensuales") else listOf("Spent", "Spread costs", "Monthly costs"))
                .forEach { onAllNodesWithText(it).onFirst().performClick() }
            waitForIdle()
        }) { HomeScreen(vm, {}, {}, {}, {}, {}) }
    }

    @Test fun homePlain() = home(MainViewModel(freshApp(nov18)), "home")

    @Test fun homeWithEverything() {
        val vm = MainViewModel(freshApp(nov18))
        vm.addExpense(90_000, "Tires", nov18, ExpensePlan.SPREAD)
        vm.addExpense(60_000, "Vet", nov18, ExpensePlan.FROM_SAVINGS)
        vm.addMonthlyCost("Laptop", MonthlyPlan.Split(1_000_000, 12), nov18)
        home(vm, "home-full", open = true, wait = "Laptop")
        ALL_LOOKS.forEach { look ->
            rule.shoot("settings-split", look, height = 2300, before = { waitFor("Laptop") }) { SettingsScreen(vm, {}) }
        }
    }

    @Test fun oneTime() {
        val vm = MainViewModel(freshApp(nov18))
        ALL_LOOKS.forEach { look ->
            rule.shoot("weigh-savings", look, before = {
                waitFor("Left this week", "Te queda"); save("weigh-empty-${look.name}")
                type("50"); waitFor("It fits!", "¡Sí cabe!", "It fits", "Sí cabe"); waitForIdle(); save("weigh-fits-${look.name}")
                type("3000"); waitFor("more than", "más de lo"); waitForIdle(); save("weigh-over-${look.name}")
                val es = look.spanish
                onNodeWithText(if (es) "Repartirlo en 30 días" else "Spread it over 30 days").performScrollTo().performClick()
                waitForIdle(); save("weigh-spread-${look.name}")
                onNodeWithText(if (es) "Es una emergencia" else "It's an emergency").performScrollTo().performClick()
                waitFor("Your savings would", "Tus ahorros quedar"); waitForIdle()
            }) { WeighScreen(vm, {}) }
        }
    }

    @Test fun monthly() {
        val vm = MainViewModel(freshApp(nov18))
        ALL_LOOKS.forEach { look ->
            rule.shoot("weigh-split", look, height = 1100, before = {
                waitFor("Left this week", "Te queda")
                type("199"); onNodeWithText(if (look.spanish) "Cada mes" else "Every month").performClick()
                waitFor("From each week", "De cada semana"); waitForIdle(); save("weigh-monthly-${look.name}")
                onNodeWithText(if (look.spanish) "A meses" else "Split up").performClick()
                type("10000"); onNodeWithText("12").performClick()
                waitFor("The last one", "El último"); waitForIdle()
            }) { WeighScreen(vm, {}) }
        }
    }
}
