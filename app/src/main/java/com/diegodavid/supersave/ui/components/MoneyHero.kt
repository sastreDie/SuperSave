package com.diegodavid.supersave.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.diegodavid.supersave.ui.theme.MoneyTone
import com.diegodavid.supersave.ui.theme.MoneyType
import com.diegodavid.supersave.ui.theme.colors
import com.diegodavid.supersave.ui.theme.moneyTone

/**
 * The number a screen is about, on a panel in the color of its [tone]. The panel changes
 * color smoothly as the tone does. One per screen: it only works if nothing competes with it.
 *
 * [supporting] says in words what the color says. [rise] plays the going-up flourish.
 * [content] goes under the number, usually a [BudgetMeter]. [startFrom]: see [AnimatedMoney].
 * [change]: also shows the difference with another amount, see [ChangeLabel]. Pass it always
 * or never: it makes room for itself. [compact]: less air, to share the screen with a keyboard.
 */
@Composable
fun MoneyHero(
    label: String,
    cents: Long,
    tone: MoneyTone,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    rise: Rise? = null,
    startFrom: Long? = null,
    numberStyle: TextStyle = MoneyType.hero,
    change: MoneyChange? = null,
    compact: Boolean = false,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    val container by animateColorAsState(tone.colors.container, label = "hero container")
    val onContainer by animateColorAsState(tone.colors.content, label = "hero content")
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge, color = container, contentColor = onContainer) {
        RiseEffect(rise, tone = tone) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = if (compact) 18.dp else 22.dp, vertical = if (compact) 10.dp else 20.dp),
                verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp),
            ) {
                Column {
                    if (change != null) ChangeLabel(label, cents, change)
                    else Text(label, style = MaterialTheme.typography.titleMedium)
                    AnimatedMoney(cents, Modifier.fillMaxWidth(), style = numberStyle, startFrom = startFrom)
                }
                if (supporting != null) Text(supporting, style = MaterialTheme.typography.bodyLarge)
                content()
            }
        }
    }
}

@LightDarkPreview
@Composable
private fun MoneyHeroPreview() = PreviewSurface {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        for (cost in listOf(0L, 75_000L, 150_000L)) {
            val left = 95_000 - cost
            MoneyHero("Left this week", left, moneyTone(left, 200_000)) { BudgetMeter(200_000, sampleParts(cost)) }
        }
        MoneyHero("You saved", 300_000, MoneyTone.SAVINGS, supporting = "You met your savings goal!")
    }
}
