package com.diegodavid.supersave.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.diegodavid.supersave.ui.theme.MoneyTone
import com.diegodavid.supersave.ui.theme.colors

/** Wrap [ChoiceCard]s (or RadioRows) in this, so TalkBack reads them as one group. */
@Composable
fun ChoiceGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

/**
 * One option out of a few that deserve an explanation. The picked one fills with its
 * [tone], gets a thicker border and a check mark.
 */
@Composable
fun ChoiceCard(
    title: String,
    selected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
    icon: ImageVector? = null,
    tone: MoneyTone = MoneyTone.NEUTRAL,
) {
    val colors = tone.colors
    val background by animateColorAsState(
        if (selected) colors.container else MaterialTheme.colorScheme.surfaceContainerLowest, label = "choice",
    )
    val content = if (selected) colors.content else MaterialTheme.colorScheme.onSurface
    val shape = MaterialTheme.shapes.large
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(background)
            .border(
                if (selected) BorderStroke(2.dp, colors.accent) else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape,
            )
            .selectable(selected, role = Role.RadioButton, onClick = onSelect)
            .heightIn(min = 60.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.padding(end = 14.dp).size(24.dp), tint = if (selected) colors.content else colors.text)
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = content)
            if (detail != null) {
                Text(
                    detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (selected) content else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        PickMark(selected, colors.content, colors.container, Modifier.padding(start = 12.dp))
    }
}

/** An empty circle, or a filled one with a check. */
@Composable
internal fun PickMark(selected: Boolean, fill: Color, check: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(24.dp)
            .clip(CircleShape)
            .then(
                if (selected) Modifier.background(fill)
                else Modifier.border(2.dp, MaterialTheme.colorScheme.outline, CircleShape)
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Icon(SuperIcons.Check, null, Modifier.size(16.dp), tint = check)
    }
}

/** Two to four short options side by side, e.g. "One time / Monthly". For longer ones use [ChoiceCard]. */
@Composable
fun <T> SegmentedChoice(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(4.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { (value, label) ->
            val on = value == selected
            val fill by animateColorAsState(
                if (on) MaterialTheme.colorScheme.primary else Color.Transparent, label = "segment",
            )
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .heightIn(min = 48.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(fill)
                    .selectable(on, role = Role.RadioButton) { onSelect(value) }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@LightDarkPreview
@Composable
private fun ChoicesPreview() = PreviewSurface {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SegmentedChoice(listOf(0 to "One time", 1 to "Monthly"), 0, {})
        ChoiceGroup {
            ChoiceCard("Save it", true, {}, detail = "It goes straight to your savings.", icon = SuperIcons.Savings, tone = MoneyTone.SAVINGS)
            ChoiceCard("Spend it", false, {}, detail = "Spread over 30 days.", icon = SuperIcons.Wallet)
        }
    }
}
