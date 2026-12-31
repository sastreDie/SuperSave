package com.diegodavid.supersave.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.diegodavid.supersave.ui.formatMoney
import com.diegodavid.supersave.ui.theme.MoneyTone
import com.diegodavid.supersave.ui.theme.MoneyType
import com.diegodavid.supersave.ui.theme.colors
import kotlinx.coroutines.delay

/** How long typing has to stop before the difference appears. */
const val TYPING_PAUSE_MILLIS = 600

/** How long the difference stays before it fades. */
private const val CHANGE_HOLD_MILLIS = 2_500L

/**
 * What an amount is compared with. The difference shown is always the total since [from],
 * never since the last keystroke. An amount equal to [from] shows nothing.
 * [pauseMillis]: wait until the amount holds still this long ([TYPING_PAUSE_MILLIS]).
 * [stays]: the difference doesn't fade (paying from savings).
 */
@Immutable
data class MoneyChange(val from: Long, val pauseMillis: Int = 0, val stays: Boolean = false)

/** -12000 -> "-$120", 12050 -> "+$120.50". */
fun formatChange(cents: Long): String = (if (cents > 0) "+" else "") + formatMoney(cents).removeSuffix(".00")

/**
 * The name of an amount, with room at its right for how much the amount just changed: a green
 * up arrow with +$120 or a red down arrow with -$120. The room is always there, so nothing
 * moves when it appears; a long difference shrinks to fit.
 */
@Composable
fun ChangeLabel(
    label: String,
    cents: Long,
    change: MoneyChange,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.titleMedium,
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Box(Modifier.weight(1f).padding(start = 6.dp), contentAlignment = Alignment.CenterEnd) {
            ChangeIndicator(label, cents, change)
        }
    }
}

@Composable
private fun ChangeIndicator(label: String, cents: Long, change: MoneyChange) {
    // The last difference shown, saved so turning the phone doesn't replay it.
    var played by rememberSaveable { mutableStateOf<String?>(null) }
    var difference by remember { mutableLongStateOf(0L) }
    var visible by remember { mutableStateOf(false) }
    val alpha = remember { Animatable(0f) }
    var isFirst by remember { mutableStateOf(true) }

    LaunchedEffect(change, cents) {
        val restored = isFirst && played == "${change.from}>$cents"
        isFirst = false
        // Gone at once: an old difference next to a new amount would be wrong.
        visible = false
        alpha.snapTo(0f)
        if (cents == change.from) {
            played = null
            return@LaunchedEffect
        }
        if (restored && !change.stays) return@LaunchedEffect
        if (!restored) delay(change.pauseMillis.toLong())
        difference = cents - change.from
        played = "${change.from}>$cents"
        visible = true
        alpha.animateTo(1f, tween(150))
        if (change.stays) return@LaunchedEffect
        delay(CHANGE_HOLD_MILLIS)
        alpha.animateTo(0f, tween(400))
        visible = false
    }

    val text = formatChange(difference)
    val colors = (if (difference < 0) MoneyTone.OVER else MoneyTone.HEALTHY).colors
    // Always laid out, even when invisible: that's what keeps its room.
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        contentColor = colors.text,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .graphicsLayer { this.alpha = alpha.value }
            .clearAndSetSemantics {
                if (visible) {
                    contentDescription = "$label: $text"
                    liveRegion = LiveRegionMode.Polite
                }
            },
    ) {
        Row(Modifier.padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (difference < 0) SuperIcons.Down else SuperIcons.Up, null, Modifier.padding(end = 2.dp).size(14.dp))
            val style = MoneyType.body.copy(fontSize = 14.sp, lineHeight = 20.sp, color = colors.text)
            Box(contentAlignment = Alignment.Center) {
                // An empty line in the full size, so a shrunken difference is just as tall.
                Text("", style = style)
                BasicText(
                    text, style = style, maxLines = 1, softWrap = false,
                    // Tiny in the worst case, but a cut-off amount would read as a wrong one.
                    autoSize = TextAutoSize.StepBased(minFontSize = 4.sp, maxFontSize = 14.sp, stepSize = 0.5.sp),
                )
            }
        }
    }
}

@LightDarkPreview
@Composable
private fun ChangeLabelPreview() = PreviewSurface {
    Column(Modifier.padding(16.dp)) {
        ChangeLabel("Left this week", 88_000, MoneyChange(from = 100_000, stays = true))
        ChangeLabel("Savings", 112_000, MoneyChange(from = 100_000, stays = true))
    }
}
