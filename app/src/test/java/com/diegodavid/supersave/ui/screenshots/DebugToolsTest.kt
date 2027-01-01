package com.diegodavid.supersave.ui.screenshots

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.diegodavid.supersave.AppClock
import com.diegodavid.supersave.ui.HomeScreen
import com.diegodavid.supersave.ui.MainViewModel
import com.diegodavid.supersave.ui.setup.SetupScreen
import com.diegodavid.supersave.ui.setup.SetupViewModel
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** The real app can't load test data, wipe itself or run on a pretend date. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = Application::class)
class DebugToolsTest {
    @get:Rule val rule = createEmptyComposeRule()
    private val nov18 = LocalDate.of(2026, 11, 18)
    private val tools = listOf("Load test data", "Clear all data", "Pretend today is…")

    @Test fun homeHasNone() {
        val vm = MainViewModel(freshApp(nov18))
        rule.shoot("home-no-debug-tools", LIGHT, height = 2600, before = {
            waitUntil(10_000) { onAllNodesWithText("Savings").fetchSemanticsNodes().isNotEmpty() }
            tools.forEach { onAllNodesWithText(it).assertCountEquals(0) }
        }) { HomeScreen(vm, {}, {}, {}, {}, {}) }
    }

    @Test fun setupHasNone() {
        val vm = SetupViewModel(freshApp(nov18, withData = false))
        rule.shoot("setup-no-debug-tools", LIGHT, before = {
            tools.forEach { onAllNodesWithText(it).assertCountEquals(0) }
        }) { SetupScreen(vm = vm) }
    }

    @Test fun aSavedPretendDateIsIgnored() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        AppClock.setPretend(null)
        app.getSharedPreferences("debug", Context.MODE_PRIVATE).edit().putString("pretend_today", "2026-11-18").commit()
        AppClock.init(app)
        assertNull(AppClock.pretend.value)
    }
}
