package com.diegodavid.supersave.widget

import android.content.Context
import android.view.Gravity
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.diegodavid.supersave.AppClock
import com.diegodavid.supersave.MainActivity
import com.diegodavid.supersave.R
import com.diegodavid.supersave.Screen
import com.diegodavid.supersave.data.BudgetRepository
import com.diegodavid.supersave.data.SuperSaveDatabase
import com.diegodavid.supersave.ui.meterBudget
import com.diegodavid.supersave.ui.theme.MoneyTone
import com.diegodavid.supersave.ui.theme.moneyTone

/** The numbers on the widget, in cents. */
internal data class WidgetMoney(
    val week: Long,
    /** Decides the color, like on home. */
    val weekBudget: Long,
    /** The whole bar: the budget before money taken away by corrections. */
    val weekMeter: Long,
    val month: Long,
    val monthBudget: Long,
    val saved: Long,
)

/**
 * The widget (D44): home's money, as much as fits. At 1×1, what's left this week and a plus;
 * at 2×1, a thick bar too; from two rows, also the month and savings. Tapping opens home; the
 * plus, recording a cost.
 */
class SuperSaveWidget : GlanceAppWidget() {

    // Exact: the layout follows the real size, not the nearest of a few.
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repository = BudgetRepository(SuperSaveDatabase.get(context))
        val first = repository.home(AppClock.today())

        provideContent {
            WidgetContent(liveHome(repository, first)?.let {
                WidgetMoney(it.week.left, it.week.budget, meterBudget(it), it.leftThisMonth, it.month.spendable, it.saved)
            })
        }
    }
}

private val GAP = 8.dp
/** Narrower than this (one cell) there's only room for the number and the plus. */
private val ONE_CELL = 140.dp
/** Lower than this (one row) there's only room for the week. */
private val TWO_ROWS = 160.dp

/** [money] is null before setup. */
@Composable
internal fun WidgetContent(money: WidgetMoney?) = GlanceTheme(WidgetColors) {
    val size = LocalSize.current
    val root = GlanceModifier
        .fillMaxSize()
        .appWidgetBackground()
        .clickable(actionStartActivity(MainActivity.intentFor(LocalContext.current, Screen.HOME)))

    if (money == null) {
        Box(root.background(MoneyTone.NEUTRAL.container).cornerRadius(28.dp).padding(8.dp), contentAlignment = Alignment.Center) { NotSetUp() }
        return@GlanceTheme
    }
    if (size.width < ONE_CELL) {
        OneCell(money, root)
        return@GlanceTheme
    }
    val tiles = if (size.height < TWO_ROWS) 0.dp else (size.height * 0.36f).coerceIn(70.dp, 110.dp)
    Column(root) {
        WeekBlock(money, if (tiles > 0.dp) size.height - tiles - GAP else size.height, GlanceModifier.fillMaxWidth().defaultWeight())
        if (tiles > 0.dp) {
            Spacer(GlanceModifier.height(GAP))
            Row(GlanceModifier.fillMaxWidth().height(tiles)) {
                val width = (size.width - GAP) / 2
                val tone = moneyTone(money.month, money.monthBudget)
                Tile(R.string.widget_month, money.month, tone, width, barShare(money.month, money.monthBudget), GlanceModifier.defaultWeight())
                Spacer(GlanceModifier.width(GAP))
                Tile(R.string.savings_short, money.saved, MoneyTone.SAVINGS, width, null, GlanceModifier.defaultWeight())
            }
        }
    }
}

/** Just what's left this week and the plus: below the number, or beside it if the cell is low. */
@Composable
private fun OneCell(money: WidgetMoney, root: GlanceModifier) {
    val size = LocalSize.current
    val tone = moneyTone(money.week, money.weekBudget)
    val block = root.background(tone.container).cornerRadius(28.dp)
    if (size.height >= size.width * 0.75f) {
        // The number always keeps some room.
        val button = ((size.height - 20.dp) * 0.6f).coerceIn(0.dp, 56.dp)
        Column(block.padding(8.dp)) {
            WeekNumber(money.week, tone, GlanceModifier.fillMaxWidth().defaultWeight().padding(horizontal = 4.dp), Gravity.CENTER)
            Spacer(GlanceModifier.height(4.dp))
            RecordCostButton(GlanceModifier.fillMaxWidth().height(button), icon = minOf(28.dp, button * 0.7f))
        }
    } else {
        Row(block.padding(start = 10.dp, top = 6.dp, end = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            WeekNumber(money.week, tone, GlanceModifier.defaultWeight().fillMaxHeight(), Gravity.CENTER)
            Spacer(GlanceModifier.width(4.dp))
            RecordCostButton(GlanceModifier.fillMaxHeight().width(38.dp), icon = 22.dp)
        }
    }
}

@Composable
private fun WeekNumber(cents: Long, tone: MoneyTone, modifier: GlanceModifier, gravity: Int) =
    BigNumber(cents, tone, LocalContext.current.getString(R.string.widget_week_left, formatWholeMoney(cents)), modifier, gravity)

/** What's left this week, the plus, and a thick bar. */
@Composable
private fun WeekBlock(money: WidgetMoney, height: Dp, modifier: GlanceModifier) {
    val width = LocalSize.current.width
    val tone = moneyTone(money.week, money.weekBudget)
    val padding = if (height < 100.dp || width < 220.dp) 12.dp else 14.dp
    val bar = (height * 0.17f).coerceIn(10.dp, 28.dp)
    val gap = if (height < 140.dp) 4.dp else 8.dp
    val row = height - padding * 2 - bar - gap
    val button = minOf(row, if (width < 220.dp) 48.dp else 56.dp).coerceAtLeast(0.dp)
    Column(modifier.background(tone.container).cornerRadius(28.dp).padding(padding)) {
        Row(GlanceModifier.fillMaxWidth().defaultWeight(), verticalAlignment = Alignment.CenterVertically) {
            WeekNumber(money.week, tone, GlanceModifier.defaultWeight().fillMaxHeight(), Gravity.START or Gravity.CENTER_VERTICAL)
            Spacer(GlanceModifier.width(if (width < 220.dp) 8.dp else 14.dp))
            RecordCostButton(GlanceModifier.width(button).height(button), icon = button * 0.5f)
        }
        Spacer(GlanceModifier.height(gap))
        WidgetBar(barShare(money.week, money.weekMeter), tone, width - padding * 2, bar)
    }
}

/** The month, or savings when there's no bar to draw ([share] is null). */
@Composable
private fun Tile(label: Int, cents: Long, tone: MoneyTone, width: Dp, share: Float?, modifier: GlanceModifier) {
    val name = LocalContext.current.getString(label)
    val side = if (width < 110.dp) 10.dp else 14.dp
    // 28 dp is what launchers round a widget's own corners to, so all four look the same.
    Column(modifier.fillMaxHeight().background(tone.container).cornerRadius(28.dp).padding(horizontal = side, vertical = 7.dp)) {
        Text(name, style = TextStyle(color = tone.content, fontSize = 12.sp, fontWeight = FontWeight.Medium), maxLines = 1)
        BigNumber(
            cents, tone, "$name ${formatWholeMoney(cents)}",
            GlanceModifier.fillMaxWidth().defaultWeight(), Gravity.START or Gravity.CENTER_VERTICAL,
        )
        // Savings keeps the bar's room, so both numbers line up.
        Spacer(GlanceModifier.height(2.dp))
        if (share != null) WidgetBar(share, tone, width - side * 2, 7.dp) else Spacer(GlanceModifier.height(7.dp))
    }
}

/**
 * Starts the widget again when no session is running (SuperSaveApp calls this after
 * every data change). While a session is running, liveHome() already picks up the change.
 */
suspend fun refreshWidget(context: Context) = SuperSaveWidget().updateAll(context)
