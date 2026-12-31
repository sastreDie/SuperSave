package com.diegodavid.supersave.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.diegodavid.supersave.R
import com.diegodavid.supersave.ui.formatMoney
import com.diegodavid.supersave.ui.theme.MoneyTone
import com.diegodavid.supersave.ui.theme.colors
import com.diegodavid.supersave.ui.theme.moneyTone

/**
 * The pattern of a part, the same in the meter and in the receipt's swatches, so the two
 * can be matched without telling colors apart.
 */
enum class PartStyle {
    /** Full color: what's left, or what's over. */
    SOLID,
    /** Faded: money already gone. */
    SOFT,
    /** Diagonal stripes: not real yet, like the cost being checked. */
    STRIPED,
    /** Dots: set aside little by little, like a cost spread over the month. */
    DOTTED,
}

/** One use of the budget. [key] must stay the same between updates so its width can animate. */
@Immutable
data class BudgetPart(
    val key: String,
    val label: String,
    val amount: Long,
    val tone: MoneyTone = MoneyTone.NEUTRAL,
    val style: PartStyle = PartStyle.SOFT,
)

/**
 * A budget as a fuel gauge. What's left sits at the start and drains as [parts] use it up.
 *
 * Give only the uses (spent, spread, this cost); what's left is budget minus the parts.
 * List them oldest first: the last one is drawn next to what's left, so a new cost
 * visibly eats into it. Keep a part in the list with amount 0 rather than adding and
 * removing it, so it grows instead of popping in.
 *
 * Over the budget, the bar stands for everything used, and the part that didn't fit turns
 * solid red at the start. A zero or negative budget with something spent is all red;
 * with nothing spent it's an empty track.
 */
@Composable
fun BudgetMeter(
    budget: Long,
    parts: List<BudgetPart>,
    modifier: Modifier = Modifier,
    height: Dp = 28.dp,
    leftTone: MoneyTone = moneyTone(budget - parts.sumOf { it.amount.coerceAtLeast(0) }, budget),
) {
    val used = parts.sumOf { it.amount.coerceAtLeast(0) }
    val room = budget.coerceAtLeast(0)
    val left = (room - used).coerceAtLeast(0)
    val over = (used - room).coerceAtLeast(0)
    val whole = maxOf(room, used)
    fun share(amount: Long) = if (whole == 0L) 0f else (amount.toDouble() / whole).toFloat()

    // The red part is cut out of the newest uses: they are what didn't fit.
    var toCut = over
    val visible = parts.reversed().map { part ->
        val amount = part.amount.coerceAtLeast(0)
        val cut = minOf(amount, toCut)
        toCut -= cut
        part to (amount - cut)
    }

    val segments = buildList {
        // Once over, the last bit of "left" drains in amber, so it isn't mistaken for the red part.
        val drainTone = if (leftTone == MoneyTone.OVER) MoneyTone.TIGHT else leftTone
        val leftColor by animateColorAsState(drainTone.colors.accent, label = "left color")
        add(Segment(animatedShare(share(left)), leftColor, PartStyle.SOLID))
        add(Segment(animatedShare(share(over)), MoneyTone.OVER.colors.accent, PartStyle.SOLID))
        visible.forEach { (part, amount) ->
            key(part.key) { add(Segment(animatedShare(share(amount)), part.tone.colors.accent, part.style)) }
        }
    }

    val description = buildList {
        add(stringResource(R.string.meter_budget, formatMoney(budget)))
        parts.filter { it.amount > 0 }.forEach { add("${it.label} ${formatMoney(it.amount)}") }
        if (over > 0) add("${stringResource(R.string.meter_over)} ${formatMoney(over)}")
        else add("${stringResource(R.string.meter_left)} ${formatMoney(left)}")
    }.joinToString(", ")

    val track = LocalContentColor.current.copy(alpha = 0.10f)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(height / 3))
            .semantics { contentDescription = description },
    ) {
        scale(if (rtl) -1f else 1f, 1f) {
            val gap = 2.dp.toPx()
            val minWidth = 4.dp.toPx()
            val shown = segments.filter { it.share.value > 0.0005f }
            if (shown.isEmpty()) {
                drawRect(track)
                return@scale
            }
            // Tiny parts keep a visible sliver; the rest shares what remains.
            val free = size.width - gap * (shown.size - 1)
            val widths = shown.map { (it.share.value * free).coerceAtLeast(minWidth) }
            val shrink = free / widths.sum()
            var x = 0f
            shown.forEachIndexed { i, segment ->
                val w = widths[i] * shrink
                drawPart(Offset(x, 0f), Size(w, size.height), segment.color, segment.style)
                x += w + gap
            }
        }
    }
}

private class Segment(val share: State<Float>, val color: Color, val style: PartStyle)

@Composable
private fun animatedShare(target: Float): State<Float> =
    animateFloatAsState(target, tween(MONEY_MILLIS, easing = FastOutSlowInEasing), label = "meter")

/** Fills a rectangle with a part's color and pattern. */
private fun DrawScope.drawPart(topLeft: Offset, area: Size, color: Color, style: PartStyle, dotStep: Dp = 6.dp) {
    if (style == PartStyle.SOLID) {
        drawRect(color, topLeft, area)
        return
    }
    drawRect(color.copy(alpha = if (style == PartStyle.SOFT) 0.38f else 0.24f), topLeft, area)
    clipRect(topLeft.x, topLeft.y, topLeft.x + area.width, topLeft.y + area.height) {
        when (style) {
            PartStyle.STRIPED -> {
                val step = 6.dp.toPx()
                var x = topLeft.x - area.height
                while (x < topLeft.x + area.width) {
                    drawLine(color, Offset(x, topLeft.y + area.height), Offset(x + area.height, topLeft.y), 2.5.dp.toPx())
                    x += step
                }
            }
            PartStyle.DOTTED -> {
                val step = dotStep.toPx()
                var y = topLeft.y + step / 2
                while (y < topLeft.y + area.height) {
                    var x = topLeft.x + step / 2
                    while (x < topLeft.x + area.width) {
                        drawCircle(color, 1.5.dp.toPx(), Offset(x, y))
                        x += step
                    }
                    y += step
                }
            }
            else -> {}
        }
    }
}

/** The small square next to a receipt row, with the same color and pattern as its part of the meter. */
@Composable
fun PartSwatch(tone: MoneyTone, style: PartStyle, modifier: Modifier = Modifier) {
    val color = tone.colors.accent
    Canvas(modifier.size(18.dp).clip(RoundedCornerShape(6.dp))) {
        drawPart(Offset.Zero, size, color, style, dotStep = 9.dp)
        // An outline, so faded swatches still have a clear edge.
        val line = 1.5.dp.toPx()
        drawRoundRect(
            color, Offset(line / 2, line / 2), Size(size.width - line, size.height - line),
            CornerRadius(5.5.dp.toPx()), style = androidx.compose.ui.graphics.drawscope.Stroke(line),
        )
    }
}

@LightDarkPreview
@Composable
private fun BudgetMeterPreview() = PreviewSurface {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BudgetMeter(200_000, sampleParts(cost = 0))
        BudgetMeter(200_000, sampleParts(cost = 40_000))
        BudgetMeter(200_000, sampleParts(cost = 75_000))
        BudgetMeter(200_000, sampleParts(cost = 150_000))
        BudgetMeter(0, emptyList())
        BudgetMeter(0, sampleParts(cost = 0))
    }
}

internal fun sampleParts(cost: Long) = listOf(
    BudgetPart("spent", "Spent", 80_000),
    BudgetPart("spread", "Spread costs", 25_000, style = PartStyle.DOTTED),
    BudgetPart("cost", "This cost", cost, style = PartStyle.STRIPED),
)
