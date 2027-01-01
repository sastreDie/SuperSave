package com.diegodavid.supersave.widget

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.diegodavid.supersave.MainActivity
import com.diegodavid.supersave.R
import com.diegodavid.supersave.Screen
import com.diegodavid.supersave.data.BudgetRepository
import com.diegodavid.supersave.data.HomeData
import com.diegodavid.supersave.ui.theme.DarkColors
import com.diegodavid.supersave.ui.theme.DarkMoneyColors
import com.diegodavid.supersave.ui.theme.LightColors
import com.diegodavid.supersave.ui.theme.LightMoneyColors
import com.diegodavid.supersave.ui.theme.MoneyTone
import java.util.Locale
import kotlin.math.absoluteValue

// What the widget is made of (D44).

/** The app's own colors instead of the wallpaper's, in light and dark (D42). */
internal val WidgetColors = ColorProviders(light = LightColors, dark = DarkColors)

internal val MoneyTone.container: ColorProvider
    get() = ColorProvider(LightMoneyColors[this].container, DarkMoneyColors[this].container)
internal val MoneyTone.content: ColorProvider
    get() = ColorProvider(LightMoneyColors[this].content, DarkMoneyColors[this].content)

/** Whole dollars, always rounded down: a widget never shows more than there is. */
internal fun formatWholeMoney(cents: Long): String {
    val dollars = Math.floorDiv(cents, 100L)
    return String.format(Locale.US, "%s$%,d", if (dollars < 0) "-" else "", dollars.absoluteValue)
}

/** An amount on one line, as big as fits in [modifier]'s size. [spoken] is for TalkBack. */
@Composable
internal fun BigNumber(cents: Long, tone: MoneyTone, spoken: String, modifier: GlanceModifier, gravity: Int) {
    val context = LocalContext.current
    val views = RemoteViews(context.packageName, R.layout.widget_number).apply {
        setTextViewText(R.id.widget_number, formatWholeMoney(cents))
        setContentDescription(R.id.widget_number, spoken)
        setInt(R.id.widget_number, "setGravity", gravity)
        val light = LightMoneyColors[tone].content.toArgb()
        val dark = DarkMoneyColors[tone].content.toArgb()
        if (Build.VERSION.SDK_INT >= 31) setColorInt(R.id.widget_number, "setTextColor", light, dark)
        else setTextColor(R.id.widget_number, if (isDark(context)) dark else light)
    }
    AndroidRemoteViews(views, modifier)
}

private fun isDark(context: Context) =
    context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

/** The same plus as on home: goes straight to recording a cost. Size it with [modifier]. */
@Composable
internal fun RecordCostButton(modifier: GlanceModifier, icon: Dp) {
    val context = LocalContext.current
    Box(
        modifier
            .background(GlanceTheme.colors.primary)
            .cornerRadius(18.dp)
            .clickable(actionStartActivity(MainActivity.intentFor(context, Screen.EXPENSE))),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            ImageProvider(R.drawable.ic_widget_plus), context.getString(R.string.expense_button),
            GlanceModifier.size(icon), colorFilter = ColorFilter.tint(GlanceTheme.colors.onPrimary),
        )
    }
}

/** Before setup there is no money to show. Small enough for three lines, with "SuperSave" on one. */
@Composable
internal fun NotSetUp() {
    val context = LocalContext.current
    val size = LocalSize.current
    val dp = minOf(15f, (size.width.value - 16) / 6, (size.height.value - 16) / 3.7f)
    Text(
        context.getString(R.string.widget_no_data),
        style = TextStyle(
            color = MoneyTone.NEUTRAL.content, fontSize = (dp / context.resources.configuration.fontScale).sp,
            fontWeight = FontWeight.Medium, textAlign = TextAlign.Center,
        ),
        maxLines = 4,
    )
}

/**
 * How much of a bar is filled: the share that's left, or when over, the share that
 * didn't fit in [budget], like the meter on home.
 */
internal fun barShare(left: Long, budget: Long): Float {
    val room = budget.coerceAtLeast(0)
    val whole = maxOf(room, budget - left)
    val filled = if (left >= 0) left else budget - left - room
    return if (whole <= 0) 0f else (filled.toDouble() / whole).toFloat().coerceIn(0f, 1f)
}

/** What's left of a budget, drawn. Glance has no weights, so it needs its [width]. */
@Composable
internal fun WidgetBar(share: Float, tone: MoneyTone, width: Dp, height: Dp) {
    val track = ColorProvider(LightMoneyColors[tone].content.copy(alpha = 0.18f), DarkMoneyColors[tone].content.copy(alpha = 0.18f))
    Box(GlanceModifier.fillMaxWidth().height(height).cornerRadius(height / 2).background(track), contentAlignment = Alignment.CenterStart) {
        // At least a dot, so a little money left doesn't look like none.
        if (share > 0) Box(
            // A full bar fills what there is: a width in dp can end a pixel short.
            (if (share >= 1f) GlanceModifier.fillMaxWidth() else GlanceModifier.width((width * share).coerceAtLeast(height))).height(height).cornerRadius(height / 2)
                .background(ColorProvider(LightMoneyColors[tone].accent, DarkMoneyColors[tone].accent)),
        ) {}
    }
}

/**
 * Glance keeps a widget "session" alive for a while after each update, and while it's
 * alive, updateAll() only redraws: provideGlance() doesn't run again. So the data is
 * reloaded in here, every time a table (or the debug date) changes. Starts with [first].
 */
@Composable
internal fun liveHome(repository: BudgetRepository, first: HomeData?): HomeData? {
    val home by produceState(first) {
        repository.observeHome().collect { value = it }
    }
    return home
}
