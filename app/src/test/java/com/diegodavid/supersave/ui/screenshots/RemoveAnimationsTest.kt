package com.diegodavid.supersave.ui.screenshots

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.diegodavid.supersave.ui.components.BudgetMeter
import com.diegodavid.supersave.ui.components.BudgetPart
import com.diegodavid.supersave.ui.components.HoldToConfirmButton
import com.diegodavid.supersave.ui.components.MoneyHero
import com.diegodavid.supersave.ui.theme.MoneyTone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** With Android's "Remove animations", everything jumps to its end, except the effort of holding. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = Application::class)
class RemoveAnimationsTest {
    private val noMotion = object : MotionDurationScale { override val scaleFactor = 0f }
    @get:Rule val rule = createEmptyComposeRule(noMotion)

    @Test fun moneyAndMeterJump() {
        rule.mainClock.autoAdvance = false
        var cost by mutableLongStateOf(0)
        rule.shoot("no-motion", LIGHT, height = 240, before = {
            fun picture() = onRoot().captureToImage().asAndroidBitmap()
            mainClock.advanceTimeBy(100)
            val before = picture()
            change { cost = 50_000 }
            mainClock.advanceTimeBy(50)
            val soon = picture()
            mainClock.advanceTimeBy(2_000)
            assertTrue("something changed", !before.sameAs(soon))
            assertTrue("already at the end after 50 ms", soon.sameAs(picture()))
        }) {
            MoneyHero("Left", 95_000 - cost, MoneyTone.HEALTHY) {
                BudgetMeter(95_000, listOf(BudgetPart("cost", "This cost", cost)))
            }
        }
    }

    @Test fun aTapStillDoesNotConfirm() {
        rule.mainClock.autoAdvance = false
        var confirmed = 0
        rule.shoot("no-motion-hold", LIGHT, height = 160, before = {
            mainClock.advanceTimeBy(100)
            onNodeWithText("Hold").performTouchInput { click() }
            mainClock.advanceTimeBy(500)
            assertEquals(0, confirmed)
        }) { Column { HoldToConfirmButton("Hold", { confirmed++ }, "Body") } }
    }
}
