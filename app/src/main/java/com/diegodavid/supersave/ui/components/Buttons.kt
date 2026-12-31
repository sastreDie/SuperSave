package com.diegodavid.supersave.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.diegodavid.supersave.R
import com.diegodavid.supersave.ui.ConfirmDialog
import com.diegodavid.supersave.ui.theme.MoneyTone
import com.diegodavid.supersave.ui.theme.colors
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val ButtonPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)

/**
 * The main action of a screen; one per screen. Ink colored, because color is for money.
 * [tone] is the exception: SAVINGS when the button itself moves money into savings.
 */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    tone: MoneyTone? = null,
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 56.dp),
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        contentPadding = ButtonPadding,
        colors = if (tone == null) ButtonDefaults.buttonColors()
        else ButtonDefaults.buttonColors(tone.colors.content, tone.colors.container),
    ) { ButtonLabel(text, icon) }
}

/** Any other action that deserves a button. */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 52.dp),
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        contentPadding = ButtonPadding,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = if (enabled) 1f else 0.4f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
    ) { ButtonLabel(text, icon) }
}

/** The quietest action: words only. Good for "Edit", "Remove", or a choice we'd rather not push. */
@Composable
fun QuietButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    TextButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
    ) { ButtonLabel(text, null) }
}

@Composable
private fun ButtonLabel(text: String, icon: ImageVector?) {
    if (icon != null) Icon(icon, null, Modifier.padding(end = 8.dp).size(20.dp))
    Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
}

/**
 * For last resorts, like taking money out of savings: it must be held for [holdMillis]
 * while it fills up, with a tick every quarter. Letting go early cancels, and a short
 * hint explains what to do. The effort is the point: use it rarely.
 *
 * TalkBack, switch access and keyboards can't hold, so for them a normal click opens a
 * confirm dialog with [dialogTitle] and [dialogBody]. Say there what is being given up.
 */
@Composable
fun HoldToConfirmButton(
    text: String,
    onConfirm: () -> Unit,
    dialogBody: String,
    modifier: Modifier = Modifier,
    dialogTitle: String = stringResource(R.string.hold_dialog_title),
    enabled: Boolean = true,
    tone: MoneyTone = MoneyTone.OVER,
    holdMillis: Long = 2_000,
) {
    val colors = tone.colors
    val haptics = LocalHapticFeedback.current
    val reduced = rememberReducedMotion()
    val scope = rememberCoroutineScope()
    val confirm by rememberUpdatedState(onConfirm)
    val progress = remember { Animatable(0f) }
    var showHint by remember { mutableStateOf(false) }
    var asking by remember { mutableStateOf(false) }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (enabled) 1f else 0.45f)
                .clip(MaterialTheme.shapes.medium)
                .drawBehind {
                    drawRect(colors.container.copy(alpha = 0.45f))
                    // With animations off it fills in four steps instead of moving.
                    val p = if (reduced) (progress.value * 4).toInt() / 4f else progress.value
                    drawRect(colors.accent.copy(alpha = 0.38f), size = Size(size.width * p, size.height))
                }
                .border(1.5.dp, colors.accent, MaterialTheme.shapes.medium)
                .semantics(mergeDescendants = true) {
                    role = Role.Button
                    if (enabled) onClick { asking = true; true } else disabled()
                }
                .onKeyEvent {
                    val press = it.key == Key.Enter || it.key == Key.NumPadEnter || it.key == Key.DirectionCenter || it.key == Key.Spacebar
                    if (enabled && press && it.type == KeyEventType.KeyUp) { asking = true; true } else false
                }
                .focusable(enabled)
                .pointerInput(enabled, holdMillis) {
                    if (!enabled) return@pointerInput
                    detectTapGestures(onPress = {
                        var done = false
                        // Real time, not an animation: with animations off, an animation would
                        // finish at once and a simple tap would confirm.
                        val filling: Job = scope.launch {
                            var quarter = 0
                            val start = withFrameMillis { it }
                            while (progress.value < 1f) {
                                val p = withFrameMillis { (it - start).toFloat() / holdMillis }.coerceIn(0f, 1f)
                                progress.snapTo(p)
                                if (p < 1f && (p * 4).toInt() > quarter) {
                                    quarter = (p * 4).toInt()
                                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                }
                            }
                            done = true
                            showHint = false
                            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                            confirm()
                        }
                        tryAwaitRelease()
                        filling.cancel()
                        if (!done) showHint = true
                        scope.launch { progress.animateTo(0f, tween(250)) }
                    })
                }
                .heightIn(min = 56.dp)
                .padding(ButtonPadding),
        ) {
            Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
        }
        if (showHint) {
            Text(
                stringResource(R.string.hold_hint),
                Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }

    if (asking) {
        ConfirmDialog(
            title = dialogTitle,
            body = dialogBody,
            confirm = stringResource(R.string.hold_dialog_confirm),
            onConfirm = onConfirm,
            onDismiss = { asking = false },
        )
    }
}

@LightDarkPreview
@Composable
private fun ButtonsPreview() = PreviewSurface {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PrimaryButton("Record expense", {}, Modifier.fillMaxWidth(), icon = SuperIcons.Check)
        PrimaryButton("Record expense", {}, Modifier.fillMaxWidth(), enabled = false)
        PrimaryButton("Save it", {}, Modifier.fillMaxWidth(), tone = MoneyTone.SAVINGS)
        SecondaryButton("Extra money", {}, icon = SuperIcons.Plus)
        QuietButton("Edit", {})
        HoldToConfirmButton("Hold to use my savings", {}, dialogBody = "This takes $500 out of your savings.")
    }
}
