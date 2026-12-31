package com.diegodavid.supersave.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.diegodavid.supersave.R
import com.diegodavid.supersave.data.HomeData
import com.diegodavid.supersave.ui.components.AnimatedMoney
import com.diegodavid.supersave.ui.components.BudgetMeter
import com.diegodavid.supersave.ui.components.BudgetPart
import com.diegodavid.supersave.ui.components.ChangeLabel
import com.diegodavid.supersave.ui.components.MONEY_MILLIS
import com.diegodavid.supersave.ui.components.MoneyChange
import com.diegodavid.supersave.ui.components.PartStyle
import com.diegodavid.supersave.ui.components.SAVINGS_DOWN_MILLIS
import com.diegodavid.supersave.ui.theme.MoneyTone
import com.diegodavid.supersave.ui.theme.MoneyType
import com.diegodavid.supersave.ui.theme.colors
import com.diegodavid.supersave.ui.theme.moneyTone
import kotlinx.coroutines.delay

// Month left and savings, right below the week (D43).

/** From this text size on, half a screen is too narrow for an amount. */
private const val STACK_FROM_FONT_SCALE = 1.25f

/** How long savings stay red after going down: about as long as the difference shows. */
private const val SAVINGS_RED_MILLIS = 3_000L

/** The two blocks side by side and equally tall, or one above the other with big text. */
@Composable
fun MoneyTiles(month: @Composable (Modifier) -> Unit, savings: @Composable (Modifier) -> Unit, modifier: Modifier = Modifier) {
    val gap = Arrangement.spacedBy(10.dp)
    if (LocalDensity.current.fontScale >= STACK_FROM_FONT_SCALE) {
        Column(modifier.fillMaxWidth(), verticalArrangement = gap) {
            month(Modifier.fillMaxWidth())
            savings(Modifier.fillMaxWidth())
        }
    } else {
        Row(modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = gap) {
            month(Modifier.weight(1f).fillMaxHeight())
            savings(Modifier.weight(1f).fillMaxHeight())
        }
    }
}

/** What's left this month, with the week's bar: full is the money there was to spend. */
@Composable
fun MonthTile(home: HomeData, change: MoneyChange, modifier: Modifier = Modifier) {
    val month = home.month
    MoneyTile(stringResource(R.string.left_month_short), month.left, moneyTone(month.left, month.spendable), change, modifier) {
        BudgetMeter(
            month.spendable,
            listOf(
                BudgetPart("spent", stringResource(R.string.budget_spent), month.spent),
                BudgetPart("spread", stringResource(R.string.budget_spread), month.spreadCosts, style = PartStyle.DOTTED),
            ),
            height = 18.dp,
        )
    }
}

/**
 * The savings bucket (D24). Going down is unlike any other change: the whole block turns red
 * and the number counts slowly. It goes back to blue after a moment, or stays red as long as
 * it's lower when [change] stays.
 */
@Composable
fun SavingsTile(saved: Long, change: MoneyChange, modifier: Modifier = Modifier) {
    val lower = saved < change.from
    var settled by remember(saved, change) { mutableStateOf(false) }
    LaunchedEffect(saved, change) {
        if (lower && !change.stays) {
            delay(SAVINGS_RED_MILLIS)
            settled = true
        }
    }
    MoneyTile(
        stringResource(R.string.savings_short), saved,
        if (lower && !settled) MoneyTone.OVER else MoneyTone.SAVINGS,
        change, modifier, millis = if (lower) SAVINGS_DOWN_MILLIS else MONEY_MILLIS,
    )
}

@Composable
private fun MoneyTile(
    label: String,
    cents: Long,
    tone: MoneyTone,
    change: MoneyChange,
    modifier: Modifier,
    millis: Int = MONEY_MILLIS,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    val container by animateColorAsState(tone.colors.container, label = "tile container")
    val onContainer by animateColorAsState(tone.colors.content, label = "tile content")
    Surface(modifier, shape = MaterialTheme.shapes.large, color = container, contentColor = onContainer) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Column {
                ChangeLabel(label, cents, change, style = MaterialTheme.typography.titleSmall)
                AnimatedMoney(cents, Modifier.fillMaxWidth(), style = MoneyType.medium, startFrom = change.from, millis = millis)
            }
            content()
        }
    }
}
