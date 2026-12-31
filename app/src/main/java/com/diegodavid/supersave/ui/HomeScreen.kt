package com.diegodavid.supersave.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.diegodavid.supersave.AppClock
import com.diegodavid.supersave.R
import com.diegodavid.supersave.data.ActivityItem
import com.diegodavid.supersave.data.ActivityKind
import com.diegodavid.supersave.data.HomeData
import com.diegodavid.supersave.engine.restOfMonth
import com.diegodavid.supersave.ui.components.AnimatedMoney
import com.diegodavid.supersave.ui.components.BreakdownItem
import com.diegodavid.supersave.ui.components.BreakdownList
import com.diegodavid.supersave.ui.components.BudgetMeter
import com.diegodavid.supersave.ui.components.MessageBanner
import com.diegodavid.supersave.ui.components.MoneyHero
import com.diegodavid.supersave.ui.components.Panel
import com.diegodavid.supersave.ui.components.PartStyle
import com.diegodavid.supersave.ui.components.PrimaryButton
import com.diegodavid.supersave.ui.components.QuietButton
import com.diegodavid.supersave.ui.components.ScreenPadding
import com.diegodavid.supersave.ui.components.SecondaryButton
import com.diegodavid.supersave.ui.components.SuperIcons
import com.diegodavid.supersave.ui.components.toBreakdownItem
import com.diegodavid.supersave.ui.theme.MoneyTone
import com.diegodavid.supersave.ui.theme.MoneyType
import com.diegodavid.supersave.ui.theme.moneyTone
import java.time.LocalDate
import kotlin.math.absoluteValue

/**
 * The main screen (D32, D41): this week's money as the biggest thing, then where it went,
 * savings, the month line by line, the account, and the activity log (D34). Recording a
 * cost is what people come here to do, so its button never scrolls away.
 */
@Composable
fun HomeScreen(
    vm: MainViewModel,
    onExpense: () -> Unit,
    onExtra: () -> Unit,
    onCorrect: () -> Unit,
    onReview: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val data by vm.home.collectAsStateWithLifecycle()
    val activity by vm.activity.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val home = data ?: return
    val today = AppClock.today()

    Column(modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.home_week, formatShortDate(home.week.week.start), formatShortDate(home.week.week.end)),
                    Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                )
                IconButton(onClick = onSettings, Modifier.size(48.dp)) {
                    Icon(SuperIcons.Settings, stringResource(R.string.settings_title))
                }
            }
            PretendDateBanner()
            // D9: a closed month waiting for its review.
            home.pendingReview?.let { review ->
                MessageBanner(stringResource(R.string.review_card, monthName(review.month)), tone = MoneyTone.SAVINGS, onClick = onReview)
            }

            WeekHero(vm, home, today)
            if (home.week.payday) MessageBanner(stringResource(R.string.payday_badge), icon = SuperIcons.Wallet, tone = MoneyTone.HEALTHY)

            WeekPanel(home, activity)
            SavingsPanel(vm, home)
            MonthPanel(home, fullGoal = settings?.monthlySavingsGoal ?: home.goal, lastDay = restOfMonth(today).end == today)
            AccountPanel(home, onExtra, onCorrect)
            ActivityLog(vm)
            DebugTools(vm)
        }
        PrimaryButton(
            stringResource(R.string.expense_button), onExpense,
            Modifier.fillMaxWidth().padding(horizontal = ScreenPadding, vertical = 12.dp),
            icon = SuperIcons.Plus,
        )
    }
}

/** What's left this week (D3), with one sentence that turns it into something to act on. */
@Composable
private fun WeekHero(vm: MainViewModel, home: HomeData, today: LocalDate) {
    val week = home.week
    // The flourish for a budget that grew because last week left money over: once per week (D42).
    val rise = remember(week.week.start) { vm.takeWeekRise(week) }
    // In a split week, today's money only has to last until the end of the month (D20).
    val lastDay = minOf(week.week.end, restOfMonth(today).end)
    val days = lastDay.toEpochDay() - today.toEpochDay() + 1

    MoneyHero(
        stringResource(R.string.left_this_week), week.left, moneyTone(week.left, week.budget),
        supporting = when {
            week.left < 0 -> stringResource(R.string.home_over)
            week.left == 0L -> stringResource(R.string.home_all_used)
            days == 1L && lastDay == restOfMonth(today).end -> stringResource(R.string.home_month_ends)
            days == 1L -> stringResource(R.string.home_last_day)
            else -> stringResource(R.string.home_per_day, formatMoney(Math.floorDiv(week.left, days)), formatShortDate(lastDay))
        },
        rise = rise,
        startFrom = rise?.let { week.left - it.gain },
    ) {
        BudgetMeter(meterBudget(home), weekParts(home))
    }
}

/** This week as a receipt: budget, what it went to, what's left (D41). */
@Composable
private fun WeekPanel(home: HomeData, activity: List<ActivityItem>) {
    val week = home.week
    val expenses = activity.filter { it.kind == ActivityKind.EXPENSE && !it.spread && it.entry.date in week.week }
        .map { it to it.entry.amount.absoluteValue - it.paidFromSavings }
        .filter { (_, amount) -> amount > 0 }
        .map { (item, amount) ->
            BreakdownItem(
                "expense-${item.entry.id}", item.entry.note ?: stringResource(R.string.activity_expense), -amount,
                detail = formatShortDate(item.entry.date),
            )
        }
    val spreads = home.spreadCosts.filter { it.thisWeek > 0 }.map { cost ->
        BreakdownItem(
            "spread-${cost.entryId}", cost.note ?: stringResource(R.string.activity_expense), -cost.thisWeek,
            detail = stringResource(R.string.budget_spread_detail, formatMoney(cost.total), formatShortDate(cost.lastDay)),
        )
    }
    val (spent, spread, changes) = weekParts(home)

    Panel {
        PanelTitle(stringResource(R.string.stat_week_short))
        BreakdownList(
            items = listOfNotNull(
                BreakdownItem(
                    "budget", stringResource(R.string.budget_week), week.budget - week.changes,
                    detail = week.fromLastWeek?.let { change ->
                        when {
                            change > 0 -> stringResource(R.string.budget_from_last_week_up, formatMoney(change))
                            change < 0 -> stringResource(R.string.budget_from_last_week_down, formatMoney(-change))
                            else -> null
                        }
                    },
                    icon = SuperIcons.Wallet,
                ),
                if (week.changes < 0) changes.toBreakdownItem(stringResource(R.string.budget_changes_detail))
                else BreakdownItem(
                    "changes", changes.label, week.changes, stringResource(R.string.budget_changes_detail), icon = SuperIcons.Plus,
                ).takeIf { week.changes > 0 },
                spent.toBreakdownItem(children = expenses),
                spread.toBreakdownItem(children = spreads).takeIf { spread.amount > 0 },
            ),
            total = leftItem(week.left, week.budget),
        )
        if (week.paidFromSavings > 0) BodyText(stringResource(R.string.budget_paid_from_savings, formatMoney(week.paidFromSavings)))
    }
}

/** The savings bucket (D24), counting up with a flourish when it grew since last time. */
@Composable
private fun SavingsPanel(vm: MainViewModel, home: HomeData) {
    val rise = remember(home.saved) { vm.takeSavingsRise(home.saved) }
    MoneyHero(
        stringResource(R.string.stat_saved), home.saved, MoneyTone.SAVINGS,
        supporting = if (home.goal > 0) stringResource(R.string.home_goal_note, formatMoney(home.goal)) else null,
        rise = rise,
        startFrom = rise?.let { home.saved - it.gain },
        numberStyle = MoneyType.large,
    )
}

/** This month's money line by line; the lines always add up to the first one (D41). */
@Composable
private fun MonthPanel(home: HomeData, fullGoal: Long, lastDay: Boolean) {
    val month = home.month
    val monthly = month.monthlyCosts.map { cost ->
        val installment = cost.installment?.let { " · " + stringResource(R.string.installment_of, it.number, it.of) } ?: ""
        BreakdownItem(
            "monthly-${cost.paymentId}-${cost.date}", cost.name, -cost.amount,
            detail = stringResource(if (cost.paid) R.string.month_paid_on else R.string.month_due_on, formatShortDate(cost.date)) + installment,
        )
    }
    val spreads = home.spreadCosts.filter { it.thisMonth > 0 }.map { cost ->
        BreakdownItem(
            "spread-${cost.entryId}", cost.note ?: stringResource(R.string.activity_expense), -cost.thisMonth,
            detail = stringResource(R.string.budget_spread_detail, formatMoney(cost.total), formatShortDate(cost.lastDay)),
        )
    }
    Panel {
        PanelTitle(stringResource(R.string.month_title))
        BreakdownList(
            items = listOfNotNull(
                BreakdownItem("total", stringResource(R.string.month_money), month.total, icon = SuperIcons.Wallet),
                BreakdownItem(
                    "monthly", stringResource(R.string.setup_payments_title), -(month.monthlyCostsPaid + month.monthlyCostsDue),
                    detail = if (month.monthlyCostsDue > 0) stringResource(R.string.month_still_due, formatMoney(month.monthlyCostsDue)) else null,
                    icon = SuperIcons.Repeat, children = monthly,
                ),
                BreakdownItem("goal", stringResource(R.string.month_goal), -month.savingsGoal,
                    // D37: in the month of setup only the days since then count.
                    detail = if (month.savingsGoal < fullGoal) stringResource(R.string.month_goal_partial, formatMoney(fullGoal)) else null,
                    tone = MoneyTone.SAVINGS, icon = SuperIcons.Savings),
                BreakdownItem("spent", stringResource(R.string.budget_spent), -month.spent, style = PartStyle.SOFT),
                BreakdownItem("spread", stringResource(R.string.budget_spread), -month.spreadCosts, style = PartStyle.DOTTED, children = spreads)
                    .takeIf { month.spreadCosts > 0 },
            ),
            total = leftItem(month.left, month.total),
        )
        // D25: how far from the month's plan, informative and never scolding (D6).
        // On the last day there's nothing left to spend less on.
        if (month.left < 0 && !lastDay) BodyText(stringResource(R.string.home_short, formatMoney(-month.left)))
    }
}

@Composable
private fun leftItem(left: Long, budget: Long) = BreakdownItem(
    "left", stringResource(if (left < 0) R.string.meter_over else R.string.meter_left), left,
    tone = moneyTone(left, budget), style = PartStyle.SOLID,
)

/** The account itself (D14): the balance, correcting it, and money that came in. */
@Composable
private fun AccountPanel(home: HomeData, onExtra: () -> Unit, onCorrect: () -> Unit) {
    Panel {
        PanelTitle(stringResource(R.string.account_title))
        AnimatedMoney(home.balance, Modifier.fillMaxWidth(), style = MoneyType.title)
        BodyText(stringResource(R.string.account_body))
        Column(Modifier.fillMaxWidth().padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SecondaryButton(stringResource(R.string.extra_button), onExtra, Modifier.fillMaxWidth(), icon = SuperIcons.Plus)
            QuietButton(stringResource(R.string.correct_title), onCorrect, Modifier.fillMaxWidth())
        }
    }
}

@Composable
fun PanelTitle(text: String) {
    Text(text, Modifier.padding(bottom = 4.dp).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
}

/** TEMPORARY debug tools, until the app is done. */
@Composable
private fun DebugTools(vm: MainViewModel) {
    HorizontalDivider(Modifier.padding(top = 16.dp))
    Row {
        TextButton(onClick = { vm.loadTestData() }) { Text(stringResource(R.string.debug_load)) }
        TextButton(onClick = { vm.clearAll() }) { Text(stringResource(R.string.debug_clear)) }
    }
    PretendDateButton()
}
