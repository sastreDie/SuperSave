package com.diegodavid.supersave.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.diegodavid.supersave.ui.theme.MoneyTone
import com.diegodavid.supersave.ui.theme.MoneyType
import com.diegodavid.supersave.ui.theme.colors

/**
 * One line of a receipt. [amount] is shown as given: use a negative one for money taken away.
 * Set [style] to show a swatch matching the meter, or [icon] for a picture, or neither.
 * [children] makes the row expandable (e.g. every fixed payment behind "Fixed payments").
 */
@Immutable
data class BreakdownItem(
    val key: String,
    val label: String,
    val amount: Long,
    val detail: String? = null,
    val tone: MoneyTone = MoneyTone.NEUTRAL,
    val style: PartStyle? = null,
    val icon: ImageVector? = null,
    val children: List<BreakdownItem> = emptyList(),
)

/** The receipt line for a part of the meter: same swatch, amount taken away. */
fun BudgetPart.toBreakdownItem(detail: String? = null, children: List<BreakdownItem> = emptyList()) =
    BreakdownItem(key, label, -amount, detail, tone, style, children = children)

/**
 * A budget as a receipt: what it started with, what was taken away, and a line with the
 * total. Amounts count when they change and rows slide in and out with [items].
 */
@Composable
fun BreakdownList(items: List<BreakdownItem>, total: BreakdownItem?, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        items.forEach { item -> key(item.key) { BreakdownRow(item) } }
        if (total != null) {
            HorizontalDivider(
                Modifier.padding(vertical = 6.dp),
                thickness = 2.dp,
                color = MaterialTheme.colorScheme.onSurface,
            )
            BreakdownRow(total, isTotal = true)
        }
    }
}

/** One line of the receipt. Use [BreakdownList] for a whole one. */
@Composable
fun BreakdownRow(item: BreakdownItem, modifier: Modifier = Modifier, isTotal: Boolean = false) {
    val expandable = item.children.isNotEmpty()
    var expanded by rememberSaveable { mutableStateOf(false) }

    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .then(
                    if (!expandable) Modifier.semantics(mergeDescendants = true) {}
                    else Modifier
                        .clip(MaterialTheme.shapes.small)
                        .clickable { expanded = !expanded }
                        // TalkBack says "expanded" / "collapsed" in the phone's language.
                        .semantics {
                            if (expanded) collapse { expanded = false; true } else expand { expanded = true; true }
                        }
                )
                .heightIn(min = if (expandable) 48.dp else 40.dp)
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Marker(item)
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        item.label,
                        Modifier.weight(1f, fill = false),
                        style = if (isTotal) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                    )
                    if (expandable) {
                        val turn by animateFloatAsState(if (expanded) 180f else 0f, label = "chevron")
                        Icon(
                            SuperIcons.ChevronDown, null,
                            Modifier.padding(start = 4.dp).size(20.dp).graphicsLayer { rotationZ = turn },
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (item.detail != null) {
                    Text(
                        item.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            AnimatedMoney(
                item.amount,
                Modifier.padding(start = 12.dp),
                style = if (isTotal) MoneyType.title else MoneyType.body,
                color = if (isTotal && item.tone != MoneyTone.NEUTRAL) item.tone.colors.text else MaterialTheme.colorScheme.onSurface,
                align = Alignment.End,
            )
        }
        if (expandable) {
            AnimatedVisibility(expanded) {
                Column(Modifier.padding(start = 30.dp, bottom = 6.dp)) {
                    item.children.forEach { child ->
                        key(child.key) {
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 4.dp).semantics(mergeDescendants = true) {},
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(child.label, style = MaterialTheme.typography.bodyMedium)
                                    if (child.detail != null) {
                                        Text(
                                            child.detail,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                AnimatedMoney(
                                    child.amount,
                                    Modifier.padding(start = 12.dp),
                                    style = MoneyType.body.copy(fontSize = MaterialTheme.typography.bodyMedium.fontSize),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    align = Alignment.End,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Marker(item: BreakdownItem) {
    if (item.icon == null && item.style == null) return
    Box(Modifier.width(30.dp)) {
        when {
            item.style != null -> PartSwatch(item.tone, item.style)
            item.icon != null -> Icon(item.icon, null, Modifier.size(20.dp), tint = item.tone.colors.text)
        }
    }
}

@LightDarkPreview
@Composable
private fun BreakdownPreview() = PreviewSurface {
    val parts = sampleParts(cost = 40_000)
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BudgetMeter(200_000, parts)
        BreakdownList(
            items = listOf(BreakdownItem("budget", "This week's budget", 200_000, icon = SuperIcons.Wallet)) +
                parts.map { it.toBreakdownItem(children = listOf(BreakdownItem("a", "Tacos", -8_000))) },
            total = BreakdownItem("left", "Left", 55_000, tone = MoneyTone.HEALTHY, style = PartStyle.SOLID),
        )
    }
}
