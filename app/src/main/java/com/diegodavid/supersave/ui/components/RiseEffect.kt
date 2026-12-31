package com.diegodavid.supersave.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.diegodavid.supersave.ui.formatMoney
import com.diegodavid.supersave.ui.theme.MoneyTone
import com.diegodavid.supersave.ui.theme.MoneyType
import com.diegodavid.supersave.ui.theme.colors
import kotlin.math.PI
import kotlin.math.sin

/** Something worth celebrating: [gain] more cents. A new [id] plays it again; the same one never does. */
@Immutable
data class Rise(val id: String, val gain: Long)

private const val RISE_MILLIS = 1_400

/**
 * Money going up: "+$120" floats up over the top right corner of [content] while a soft
 * level rises behind it. Pair it with an [AnimatedMoney] inside, which counts up at the
 * same time.
 *
 * Plays once per [rise] id, also after turning the phone. It's only remembered while the
 * screen exists: for "once per week", let the ViewModel hand over null after the first time.
 * Pure decoration: hidden from TalkBack and skipped when animations are off, so the gain
 * must also be readable somewhere in words. The parent should clip to its shape ([MoneyHero] does).
 */
@Composable
fun RiseEffect(
    rise: Rise?,
    modifier: Modifier = Modifier,
    tone: MoneyTone = MoneyTone.SAVINGS,
    content: @Composable () -> Unit,
) {
    val reduced = rememberReducedMotion()
    var lastPlayed by rememberSaveable { mutableStateOf<String?>(null) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(rise?.id) {
        if (rise == null || rise.gain <= 0 || rise.id == lastPlayed) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        lastPlayed = rise.id
        if (reduced) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(1f, tween(RISE_MILLIS, easing = LinearEasing))
    }

    val accent = tone.colors.accent
    Box(
        modifier.drawBehind {
            val p = progress.value
            if (p >= 1f) return@drawBehind
            val level = size.height * FastOutSlowInEasing.transform((p / 0.6f).coerceAtMost(1f))
            val fade = 1f - ((p - 0.5f) / 0.5f).coerceIn(0f, 1f)
            drawRect(accent.copy(alpha = 0.22f * fade), Offset(0f, size.height - level), Size(size.width, level))
            drawRect(accent.copy(alpha = 0.7f * fade), Offset(0f, size.height - level), Size(size.width, 3.dp.toPx()))
        },
    ) {
        content()
        if (rise != null && progress.value < 1f) {
            Surface(
                color = tone.colors.content,
                contentColor = tone.colors.container,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    // Clear of the rounded corner.
                    .padding(top = 14.dp, end = 16.dp)
                    .graphicsLayer {
                        val p = progress.value
                        translationY = (44.dp * (1f - FastOutSlowInEasing.transform((p / 0.7f).coerceAtMost(1f)))).toPx()
                        alpha = when {
                            p < 0.12f -> p / 0.12f
                            p > 0.75f -> (1f - p) / 0.25f
                            else -> 1f
                        }
                        // A small pop as it appears.
                        val pop = 1f + 0.08f * sin((p / 0.4f).coerceAtMost(1f) * PI.toFloat())
                        scaleX = pop
                        scaleY = pop
                    }
                    .clearAndSetSemantics {},
            ) {
                Row(Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(SuperIcons.Up, null, Modifier.padding(end = 4.dp).size(16.dp))
                    Text("+" + formatMoney(rise.gain).removeSuffix(".00"), style = MoneyType.body, maxLines = 1)
                }
            }
        }
    }
}
