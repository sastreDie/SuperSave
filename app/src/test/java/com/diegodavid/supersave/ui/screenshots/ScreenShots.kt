package com.diegodavid.supersave.ui.screenshots

import android.app.Application
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.diegodavid.supersave.ui.CorrectBalanceScreen
import com.diegodavid.supersave.ui.ExtraMoneyScreen
import com.diegodavid.supersave.ui.HomeScreen
import com.diegodavid.supersave.ui.MainViewModel
import com.diegodavid.supersave.ui.MonthReviewScreen
import com.diegodavid.supersave.ui.SettingsScreen
import com.diegodavid.supersave.ui.WeighScreen
import com.diegodavid.supersave.ui.setup.SetupScreen
import com.diegodavid.supersave.ui.setup.SetupViewModel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Pictures of whole screens, with the fake November data. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = Application::class) // 36: the test libraries don't support 37 yet
class ScreenShots {
    @get:Rule val rule = createEmptyComposeRule()
    private val nov22 = LocalDate.of(2026, 11, 22)

    private fun ComposeTestRule.waitFor(vararg texts: String) = waitUntil(10_000) {
        texts.any { onAllNodesWithText(it, substring = true).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun ComposeTestRule.typeFirst(text: String) =
        onAllNodes(hasSetTextAction()).onFirst().performTextInput(text)

    @Test fun settings() {
        val vm = MainViewModel(freshApp(nov22))
        ALL_LOOKS.forEach { look ->
            rule.shoot("settings", look, height = 2100, before = { waitFor("Internet") }) { SettingsScreen(vm, {}) }
        }
        rule.shoot("settings-form", TIGHT_FIT, height = 2600, before = {
            waitFor("Internet")
            onNodeWithText("Agregar gasto mensual").performClick()
            onNodeWithText("Cada ciertos días").performClick()
        }) { SettingsScreen(vm, {}) }
    }

    @Test fun correct() {
        val vm = MainViewModel(freshApp(nov22))
        ALL_LOOKS.forEach { look ->
            rule.shoot("correct", look, before = { waitFor("SuperSave thinks", "SuperSave cree"); typeFirst("4500.50") }) {
                CorrectBalanceScreen(vm, {})
            }
        }
    }

    @Test fun extra() {
        val vm = MainViewModel(freshApp(nov22))
        ALL_LOOKS.forEach { look ->
            rule.shoot("extra", look, before = { typeFirst("1250") }) { ExtraMoneyScreen(vm, {}) }
        }
        rule.shoot("extra-spend", LIGHT, before = { onNodeWithText("Spend it").performClick() }) { ExtraMoneyScreen(vm, {}) }
    }

    @Test fun review() {
        val vm = MainViewModel(freshApp(LocalDate.of(2026, 12, 2)))
        ALL_LOOKS.forEach { look ->
            rule.shoot("review", look, before = { waitFor("You saved", "Ahorraste") }) { MonthReviewScreen(vm, {}) }
        }
    }

    @Test fun setup() {
        val app = freshApp(nov22, withData = false)
        ALL_LOOKS.forEach { look ->
            val vm = SetupViewModel(app)
            rule.shoot("setup-5", look, before = {
                save("setup-1-${look.name}")
                fun next() { runOnUiThread { vm.next() }; waitForIdle() }
                next()
                runOnUiThread { vm.balanceText = "15000"; vm.savingsText = "20000" }
                waitForIdle(); save("setup-2-error-${look.name}")
                runOnUiThread { vm.savingsText = "5000" }
                waitForIdle(); save("setup-2-${look.name}")
                next()
                onNodeWithText(if (look.spanish) "Agregar ingreso" else "Add income").performClick()
                waitForIdle(); save("setup-3-${look.name}")
                next()
                save("setup-4-${look.name}")
                next()
            }) { SetupScreen(vm = vm) }
        }
    }

}
