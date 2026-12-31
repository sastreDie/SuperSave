package com.diegodavid.supersave.ui.screenshots

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.down
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.up
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.diegodavid.supersave.ui.MoneyField
import com.diegodavid.supersave.ui.StatTile
import com.diegodavid.supersave.ui.components.AnimatedMoney
import com.diegodavid.supersave.ui.components.BreakdownItem
import com.diegodavid.supersave.ui.components.BreakdownList
import com.diegodavid.supersave.ui.components.BudgetMeter
import com.diegodavid.supersave.ui.components.BudgetPart
import com.diegodavid.supersave.ui.components.ChoiceCard
import com.diegodavid.supersave.ui.components.HoldToConfirmButton
import com.diegodavid.supersave.ui.components.MessageBanner
import com.diegodavid.supersave.ui.components.MoneyHero
import com.diegodavid.supersave.ui.components.PartStyle
import com.diegodavid.supersave.ui.components.PrimaryButton
import com.diegodavid.supersave.ui.components.QuietButton
import com.diegodavid.supersave.ui.components.Rise
import com.diegodavid.supersave.ui.components.SecondaryButton
import com.diegodavid.supersave.ui.components.SegmentedChoice
import com.diegodavid.supersave.ui.components.SuperIcons
import com.diegodavid.supersave.ui.components.toBreakdownItem
import com.diegodavid.supersave.ui.theme.MoneyTone
import com.diegodavid.supersave.ui.theme.MoneyType
import com.diegodavid.supersave.ui.theme.moneyTone
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Pictures of the shared components, and checks that their animations and gestures behave. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = Application::class) // 36: the test libraries don't support 37 yet
class ComponentShots {
    @get:Rule val rule = createEmptyComposeRule()

    private fun parts(cost: Long) = listOf(
        BudgetPart("spent", "Spent", 80_000),
        BudgetPart("spread", "Spread costs", 25_000, style = PartStyle.DOTTED),
        BudgetPart("cost", "This cost", cost, style = PartStyle.STRIPED),
    )

    @Composable
    private fun Page(content: @Composable () -> Unit) = Column(
        Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) { content() }

    @Test fun money() = ALL_LOOKS.forEach { look ->
        rule.shoot("money", look, height = 1500) {
            Page {
                for (cost in listOf(0L, 75_000L, 150_000L)) {
                    val left = 95_000 - cost
                    MoneyHero("Left this week", left, moneyTone(left, 200_000)) { BudgetMeter(200_000, parts(cost)) }
                }
                BudgetMeter(0, emptyList())
                BudgetMeter(0, parts(0))
                BreakdownList(
                    listOf(BreakdownItem("budget", "This week's budget", 200_000, icon = SuperIcons.Wallet)) +
                        parts(40_000).map { it.toBreakdownItem(detail = if (it.key == "spread") "3 costs, until Dec 12" else null) } +
                        BreakdownItem("bills", "Fixed payments", -389_900, icon = SuperIcons.Repeat,
                            children = listOf(BreakdownItem("a", "Rent", -350_000, detail = "Start of month"), BreakdownItem("b", "Claude", -39_900))),
                    BreakdownItem("left", "Left", 55_000, tone = MoneyTone.HEALTHY, style = PartStyle.SOLID),
                )
                AnimatedMoney(123_456_789, Modifier.width(180.dp), style = MoneyType.hero)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("Left this month", -452_300, Modifier.weight(1f))
                    StatTile("Balance", 123_456_789, Modifier.weight(1f))
                    StatTile("Saved", 300_000, Modifier.weight(1f), tone = MoneyTone.SAVINGS)
                }
            }
        }
    }

    @Test fun controls() = ALL_LOOKS.forEach { look ->
        rule.shoot("controls", look, height = 1500) {
            Page {
                SegmentedChoice(listOf(0 to "One time", 1 to "Every month", 2 to "Split up"), 0, {})
                MoneyField("1234567.5", {}, "How much is it?", isError = false, big = true)
                MoneyField("", {}, "How much is it?", isError = false, big = true)
                MoneyField("12345678901.25", {}, "How much is it?", isError = false, big = true)
                MoneyField("1.234", {}, "Amount", isError = true)
                MoneyField("15000", {}, "Amount", isError = false)
                ChoiceCard("Spend it", true, {}, detail = "Spread over 30 days.", icon = SuperIcons.Wallet)
                PrimaryButton("Record expense", {}, Modifier.fillMaxWidth(), icon = SuperIcons.Receipt)
                PrimaryButton("Record expense", {}, Modifier.fillMaxWidth(), enabled = false)
                Row {
                    SecondaryButton("Extra money", {}, icon = SuperIcons.Plus)
                    QuietButton("Edit", {})
                }
                HoldToConfirmButton("Hold to use my savings", {}, "This takes $500 out of your savings.")
                MoneyTone.entries.forEach { MessageBanner("A message in the ${it.name.lowercase()} tone.", tone = it) }
                MessageBanner("See how it went", title = "November is over", tone = MoneyTone.SAVINGS, onClick = {})
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(SuperIcons.Spread, SuperIcons.Calendar, SuperIcons.Repeat, SuperIcons.Settings, SuperIcons.Up, SuperIcons.Back, SuperIcons.ChevronDown)
                        .forEach { androidx.compose.material3.Icon(it, null) }
                }
            }
        }
    }

    /** Going up: the number counts, "+$120" floats, and TalkBack only ever hears the final amount. */
    @Test fun riseFrames() {
        rule.mainClock.autoAdvance = false
        var cents by mutableLongStateOf(300_000)
        var rise by mutableStateOf<Rise?>(null)
        rule.shoot("rise-end", DARK, height = 200, before = {
            mainClock.advanceTimeBy(100)
            change { cents = 312_000; rise = Rise("a", 12_000) }
            onNodeWithText("$3,120.00").assertIsDisplayed()
            var at = 0L
            for (t in listOf(150L, 350L, 700L, 1_200L)) {
                mainClock.advanceTimeBy(t - at); at = t
                save("rise-${"%04d".format(t)}")
            }
            mainClock.advanceTimeBy(1_000)
        }) {
            Column(Modifier.padding(16.dp)) { MoneyHero("You saved", cents, MoneyTone.SAVINGS, rise = rise) }
        }
        rule.mainClock.autoAdvance = true
    }

    /** A cost being typed eats into what's left; halfway through, it changes again. */
    @Test fun costFrames() {
        rule.mainClock.autoAdvance = false
        var cost by mutableLongStateOf(0)
        rule.shoot("cost-end", LIGHT, height = 240, before = {
            mainClock.advanceTimeBy(100)
            change { cost = 50_000 }
            mainClock.advanceTimeBy(250); save("cost-1-mid")
            change { cost = 120_000 }
            mainClock.advanceTimeBy(250); save("cost-2-mid")
            mainClock.advanceTimeBy(1_000)
        }) {
            val left = 95_000 - cost
            Column(Modifier.padding(16.dp)) {
                MoneyHero("Left this week", left, moneyTone(left, 200_000)) { BudgetMeter(200_000, parts(cost)) }
            }
        }
        rule.mainClock.autoAdvance = true
    }

    /** A tap or a short hold does nothing but show the hint; two seconds confirm, once. */
    @Test fun holdToConfirm() {
        rule.mainClock.autoAdvance = false
        var confirmed = 0
        rule.shoot("hold-hint", LIGHT, height = 160, before = {
            mainClock.advanceTimeBy(100)
            val button = onNodeWithText("Hold to use my savings")
            button.performTouchInput { down(center) }
            mainClock.advanceTimeBy(1_200)
            save("hold-mid")
            button.performTouchInput { up() }
            mainClock.advanceTimeBy(500)
            assertEquals(0, confirmed)
            onNodeWithText("Keep holding until it fills up.").assertIsDisplayed()
            save("hold-hint-shown")
            button.performTouchInput { down(center) }
            mainClock.advanceTimeBy(2_500)
            button.performTouchInput { up() }
            mainClock.advanceTimeBy(500)
            assertEquals(1, confirmed)
        }) {
            Column(Modifier.padding(16.dp)) {
                HoldToConfirmButton("Hold to use my savings", { confirmed++ }, "This takes $500 out of your savings.")
            }
        }
        rule.mainClock.autoAdvance = true
    }

    /** TalkBack can't hold, so its click asks first. */
    @Test fun holdToConfirmWithTalkBack() {
        var confirmed = 0
        rule.shoot("hold-dialog", DARK, height = 500, wholeScreen = true, before = {
            onNodeWithText("Hold to use my savings").performSemanticsAction(SemanticsActions.OnClick)
            waitForIdle()
            assertEquals(0, confirmed)
            save("hold-dialog-open", wholeScreen = true)
            onNodeWithText("Yes, go ahead").performClick()
            waitForIdle()
            assertEquals(1, confirmed)
        }) {
            Column(Modifier.padding(16.dp)) {
                HoldToConfirmButton("Hold to use my savings", { confirmed++ }, "This takes $500 out of your savings.")
                Text("Screen behind")
            }
        }
    }
}
