package com.diegodavid.supersave.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.diegodavid.supersave.ui.formatMoney
import com.diegodavid.supersave.ui.theme.MoneyType
import kotlin.math.floor
import kotlin.math.roundToInt

/** The smallest an amount shrinks to, as a share of its style's size. */
private const val MIN_SCALE = 0.35f

/** Holds the count from one amount to the next. A new target starts from what's showing now. */
private class MoneyCounter(initial: Long) {
    var from by mutableLongStateOf(initial)
        private set
    var to by mutableLongStateOf(initial)
        private set
    private val progress = Animatable(1f)

    val shown: Long
        get() {
            val p = progress.value
            return if (p >= 1f) to else from + ((to - from) * p.toDouble()).toLong()
        }

    suspend fun countTo(target: Long, millis: Int) {
        if (target == to && progress.value >= 1f) return
        val now = shown
        progress.snapTo(0f)
        from = now
        to = target
        progress.animateTo(1f, tween(millis, easing = FastOutSlowInEasing))
    }
}

/**
 * An amount that counts up or down to its new value whenever [cents] changes (half a
 * second, and it can change again mid-count, e.g. while typing).
 *
 * It's one line, and shrinks to fit the width it's given instead of being cut off.
 * Its height never changes, so nothing around it moves. TalkBack and tests only see
 * the final amount.
 *
 * [startFrom]: count from this amount the first time it appears (e.g. 0 on the month review).
 * [showPlus]: "+$120.00" for money coming in.
 * [align]: which side the number sticks to while its width changes.
 * [millis]: how long the count takes.
 */
@Composable
fun AnimatedMoney(
    cents: Long,
    modifier: Modifier = Modifier,
    style: TextStyle = MoneyType.title,
    color: Color = Color.Unspecified,
    align: Alignment.Horizontal = Alignment.Start,
    showPlus: Boolean = false,
    startFrom: Long? = null,
    millis: Int = MONEY_MILLIS,
) {
    // Saved, so turning the phone doesn't replay the count.
    var started by rememberSaveable { mutableStateOf(startFrom == null) }
    val counter = remember { MoneyCounter(if (started) cents else startFrom ?: cents) }
    LaunchedEffect(cents) {
        started = true
        counter.countTo(cents, millis)
    }

    fun format(value: Long) = (if (showPlus && value > 0) "+" else "") + formatMoney(value)
    // Every digit is as wide as a 0 (tabular figures), so one measurement fits the whole count.
    fun widthOf(value: Long) = format(value).replace(Regex("\\d"), "0")

    val textColor = color.takeOrElse { style.color.takeOrElse { LocalContentColor.current } }
    val base = style.copy(color = textColor, fontFeatureSettings = "tnum")
    val measurer = rememberTextMeasurer()
    var scale by remember { mutableFloatStateOf(1f) }
    fun scaled(s: Float) = if (s == 1f) base else base.copy(fontSize = base.fontSize * s)

    Layout(
        content = {},
        modifier = modifier
            .semantics { text = AnnotatedString(format(cents)) }
            .drawBehind {
                val line = measurer.measure(format(counter.shown), scaled(scale), softWrap = false, maxLines = 1)
                val x = align.align(line.size.width, size.width.roundToInt(), layoutDirection)
                // Centered in the full-size line, so a smaller number stays in the middle.
                drawText(line, topLeft = Offset(x.toFloat(), (size.height - line.size.height) / 2f))
            },
    ) { _, constraints ->
        // Room for the wider of the two amounts, so the size holds still during the count.
        val widest = listOf(widthOf(counter.from), widthOf(counter.to))
            .map { measurer.measure(it, base, softWrap = false, maxLines = 1) }
            .maxBy { it.size.width }
        val room = if (constraints.maxWidth == Constraints.Infinity) Int.MAX_VALUE else constraints.maxWidth
        val s = if (widest.size.width <= room) 1f
        else (floor(room * 100f / widest.size.width - 1f) / 100f).coerceIn(MIN_SCALE, 1f)
        scale = s
        val width = (widest.size.width * s).roundToInt().coerceIn(constraints.minWidth, constraints.maxWidth)
        val height = widest.size.height.coerceIn(constraints.minHeight, constraints.maxHeight)
        val baseline = widest.firstBaseline.roundToInt()
        layout(width, height, mapOf(FirstBaseline to baseline, LastBaseline to baseline)) {}
    }
}

@LightDarkPreview
@Composable
private fun AnimatedMoneyPreview() = PreviewSurface {
    Column(Modifier.padding(16.dp)) {
        AnimatedMoney(147_046, style = MoneyType.hero)
        AnimatedMoney(123_456_789, Modifier.width(180.dp), style = MoneyType.hero)
        AnimatedMoney(12_000, showPlus = true)
    }
}
