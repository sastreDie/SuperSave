package com.diegodavid.supersave.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.diegodavid.supersave.R
import com.diegodavid.supersave.ui.components.AnimatedMoney
import com.diegodavid.supersave.ui.components.LightDarkPreview
import com.diegodavid.supersave.ui.components.PickMark
import com.diegodavid.supersave.ui.components.PreviewSurface
import com.diegodavid.supersave.ui.theme.MoneyTone
import com.diegodavid.supersave.ui.theme.MoneyType
import com.diegodavid.supersave.ui.theme.colors

// Small pieces shared by several screens. The bigger ones are in ui/components.

/** A screen title with an explanation under it. */
@Composable
fun ScreenTitle(title: String, body: String? = null) {
    Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
    if (body != null) BodyText(body)
}

/** An explanation: calmer than the content around it. */
@Composable
fun BodyText(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text,
        Modifier.padding(top = 12.dp).semantics { heading() },
        style = MaterialTheme.typography.titleMedium,
    )
}

/**
 * A text field for money: "$" in front, decimal keyboard, thousands commas added on
 * screen only ([value] stays exactly what was typed), and an error if it isn't an amount.
 *
 * [big]: for the screen's main question. The amount is huge and shrinks when it gets long.
 * [errorText]: replaces the default "Type an amount, like 1,250.50".
 */
@Composable
fun MoneyField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    isError: Boolean,
    modifier: Modifier = Modifier,
    big: Boolean = false,
    errorText: String = stringResource(R.string.setup_money_error),
    keyboardOptions: KeyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    if (big) {
        BigMoneyField(value, onValueChange, label, isError, errorText, keyboardOptions, keyboardActions, modifier)
    } else {
        InputField(
            value, onValueChange, label, modifier,
            prefix = "$",
            errorText = errorText.takeIf { isError },
            isError = isError,
            textStyle = MoneyType.body,
            visualTransformation = ThousandsCommas,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
        )
    }
}

/** A one-line text field with the app's look. */
@Composable
fun InputField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    prefix: String? = null,
    isError: Boolean = false,
    errorText: String? = null,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        prefix = prefix?.let { { Text(it, style = textStyle) } },
        isError = isError,
        supportingText = errorText?.let { { Text(it) } },
        textStyle = textStyle,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
private fun BigMoneyField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    isError: Boolean,
    errorText: String,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions,
    modifier: Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val interactions = remember { MutableInteractionSource() }
    val focused by interactions.collectIsFocusedAsState()
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val shape = MaterialTheme.shapes.large
    BoxWithConstraints(modifier.fillMaxWidth()) {
        // Long amounts get smaller instead of scrolling out of view. 36 dp = side padding, 8 = room for the cursor.
        val full = MoneyType.large
        val needed = remember(value, full, density, measurer) {
            measurer.measure("$" + ThousandsCommas.group(value), full, softWrap = false).size.width
        }
        val room = with(density) { (maxWidth - 48.dp).toPx() }
        val size = full.copy(fontSize = full.fontSize * (room / needed).coerceIn(0.4f, 1f))
        val rowHeight = with(density) { full.lineHeight.toDp() }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth().semantics {
                contentDescription = label
                if (isError) error(errorText)
            },
            interactionSource = interactions,
            textStyle = size.copy(color = scheme.onSurface),
            cursorBrush = SolidColor(scheme.primary),
            visualTransformation = ThousandsCommas,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            singleLine = true,
            decorationBox = { input ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(scheme.surfaceContainerLowest)
                        .border(
                            if (focused || isError) 2.dp else 1.dp,
                            when { isError -> scheme.error; focused -> scheme.primary; else -> scheme.outline },
                            shape,
                        )
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                ) {
                    Text(label, style = MaterialTheme.typography.titleSmall, color = scheme.onSurfaceVariant)
                    Row(Modifier.heightIn(min = rowHeight), verticalAlignment = Alignment.CenterVertically) {
                        Text("$", Modifier.padding(end = 4.dp), style = size, color = scheme.onSurfaceVariant)
                        Box(Modifier.weight(1f)) {
                            if (value.isEmpty()) Text("0", style = size, color = scheme.outline)
                            input()
                        }
                    }
                    if (isError) Text(errorText, style = MaterialTheme.typography.bodySmall, color = scheme.error)
                }
            },
        )
    }
}

/** A radio button with its label; the whole row is tappable. */
@Composable
fun RadioRow(label: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .selectable(selected = selected, onClick = onSelect, role = Role.RadioButton)
            .heightIn(min = 48.dp)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PickMark(selected, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary)
        Text(label, Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodyLarge)
    }
}

/**
 * One number on the dashboard: a small label over the amount (D32), which counts when it
 * changes and shrinks instead of being cut off. Put several in a Row with weight(1f).
 *
 * [tone] colors the tile (SAVINGS for the savings bucket). Without one, a negative amount
 * uses the "over" color: informative, not scolding (D6, D25). The minus sign says it too.
 */
@Composable
fun StatTile(
    label: String,
    amount: Long,
    modifier: Modifier = Modifier,
    small: Boolean = false,
    tone: MoneyTone? = null,
) {
    val colors = tone?.colors
    Surface(
        modifier,
        shape = MaterialTheme.shapes.large,
        color = colors?.container ?: MaterialTheme.colorScheme.surfaceContainerLowest,
        contentColor = colors?.content ?: MaterialTheme.colorScheme.onSurface,
    ) {
        Column(
            Modifier.padding(horizontal = 12.dp, vertical = if (small) 8.dp else 12.dp).semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = colors?.content ?: MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AnimatedMoney(
                amount,
                Modifier.fillMaxWidth(),
                style = if (small) MoneyType.body else MoneyType.title,
                color = when {
                    amount < 0 && colors == null -> MoneyTone.OVER.colors.text
                    else -> colors?.content ?: MaterialTheme.colorScheme.onSurface
                },
            )
        }
    }
}

/** "Are you sure?" before something that can't be undone. */
@Composable
fun ConfirmDialog(
    title: String,
    body: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    /** A second, rarer way to go, under the text. */
    other: String? = null,
    onOther: () -> Unit = {},
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(body, style = MaterialTheme.typography.bodyLarge)
                if (other != null) TextButton(onClick = { onOther(); onDismiss() }) { Text(other) }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(); onDismiss() }) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}

@LightDarkPreview
@Composable
private fun ComponentsPreview() = PreviewSurface {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        MoneyField("1234.5", {}, "How much is it?", isError = false, big = true)
        MoneyField("", {}, "How much is it?", isError = false, big = true)
        MoneyField("abc", {}, "Amount", isError = true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile("Left this month", 452_300, Modifier.weight(1f))
            StatTile("Balance", -12_000, Modifier.weight(1f))
            StatTile("Saved", 123_456_789, Modifier.weight(1f), tone = MoneyTone.SAVINGS)
        }
        RadioRow("Monday", true) {}
        RadioRow("Sunday", false) {}
    }
}
