package com.diegodavid.supersave.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.diegodavid.supersave.AppClock
import com.diegodavid.supersave.R
import com.diegodavid.supersave.data.ExpensePlan
import com.diegodavid.supersave.data.HomeData
import com.diegodavid.supersave.engine.MonthlyPlan
import com.diegodavid.supersave.engine.MonthlyWeighing
import com.diegodavid.supersave.engine.SavingsOption
import com.diegodavid.supersave.engine.WeighLevel
import com.diegodavid.supersave.engine.Weighing
import com.diegodavid.supersave.engine.leftThisMonthAfterPastCost
import com.diegodavid.supersave.ui.components.BreakdownItem
import com.diegodavid.supersave.ui.components.BreakdownList
import com.diegodavid.supersave.ui.components.BudgetMeter
import com.diegodavid.supersave.ui.components.BudgetPart
import com.diegodavid.supersave.ui.components.ChoiceCard
import com.diegodavid.supersave.ui.components.ChoiceGroup
import com.diegodavid.supersave.ui.components.HoldToConfirmButton
import com.diegodavid.supersave.ui.components.MessageBanner
import com.diegodavid.supersave.ui.components.MoneyChange
import com.diegodavid.supersave.ui.components.MoneyHero
import com.diegodavid.supersave.ui.components.Panel
import com.diegodavid.supersave.ui.components.PartStyle
import com.diegodavid.supersave.ui.components.PrimaryButton
import com.diegodavid.supersave.ui.components.QuietButton
import com.diegodavid.supersave.ui.components.ScreenScaffold
import com.diegodavid.supersave.ui.components.SecondaryButton
import com.diegodavid.supersave.ui.components.SegmentedChoice
import com.diegodavid.supersave.ui.components.SuperIcons
import com.diegodavid.supersave.ui.components.TYPING_PAUSE_MILLIS
import com.diegodavid.supersave.ui.theme.MoneyTone
import com.diegodavid.supersave.ui.theme.MoneyType
import com.diegodavid.supersave.ui.theme.moneyTone
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** The three versions of a cost (D38). ONCE is the default, so it takes no extra steps. */
private enum class CostKind { ONCE, MONTHLY, SPLIT }

/** From this text size on, the numbers scroll with the rest of the screen. */
private const val UNPIN_FROM_FONT_SCALE = 1.4f

/** The three numbers as they would be after paying. Cents. */
private data class NumbersAfter(val week: Long, val month: Long, val saved: Long)

/** More months than this is surely a typo (10 years). */
private const val MAX_MONTHS = 120

/**
 * "Check & record a cost" (D29, D38-D40): type what something costs, watch what it does
 * to this week, then record it or go back. Nothing is saved until the button is pressed.
 */
@Composable
fun WeighScreen(vm: MainViewModel, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val data by vm.home.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val home = data ?: return
    val today = remember { AppClock.today() }
    val focus = LocalFocusManager.current

    var amountText by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf(CostKind.ONCE) }
    // Two dates, because their rules differ: a one-time cost can be earlier this month
    // (D35), a monthly one starts today or later (D38).
    var paidOn by rememberSaveable { mutableStateOf(today) }
    var firstOn by rememberSaveable { mutableStateOf(today) }
    var monthsText by rememberSaveable { mutableStateOf("") }
    var wantsSpread by rememberSaveable { mutableStateOf(false) }
    var emergency by rememberSaveable { mutableStateOf(false) }

    val amount = parseMoney(amountText)?.takeIf { it > 0 }
    val months = monthsText.toIntOrNull()?.takeIf { it in 2..MAX_MONTHS }
    val plan: MonthlyPlan? = when (kind) {
        CostKind.ONCE -> null
        CostKind.MONTHLY -> amount?.let { MonthlyPlan.EveryMonth(it) }
        CostKind.SPLIT -> if (amount != null && months != null) MonthlyPlan.Split(amount, months) else null
    }

    // Recalculated as the user types. They keep the last answer while the next one loads.
    val weighing by produceState<Weighing?>(null, amount, kind, paidOn, home) {
        value = if (kind == CostKind.ONCE) amount?.let { vm.weigh(it, paidOn) } else null
    }
    val monthly by produceState<MonthlyWeighing?>(null, plan, firstOn, home) {
        value = plan?.let { vm.weighMonthly(it, firstOn) }
    }

    val savings = weighing?.savings
    val fromSavings = emergency && savings != null && amount != null
    val spread = weighing?.spread?.takeIf { offersSpread(weighing!!, home) }
    val spreading = wantsSpread && spread != null
    val pastWeek = kind == CostKind.ONCE && paidOn < home.week.week.start

    // What the three numbers would be, whichever way it's paid. null while it's calculated.
    val now = NumbersAfter(home.week.left, home.leftThisMonth, home.saved)
    val after = when {
        amount == null || (kind != CostKind.ONCE && plan == null) -> now
        fromSavings -> NumbersAfter(savings!!.leftThisWeek, savings.leftThisMonth, savings.savedAfter)
        kind != CostKind.ONCE -> monthly?.let { now.copy(week = it.leftThisWeek, month = it.leftThisMonth) }
        pastWeek -> now.copy(month = leftThisMonthAfterPastCost(amount, home.leftThisMonth))
        spreading -> now.copy(week = spread!!.leftThisWeek, month = spread.leftThisMonth)
        else -> weighing?.let { now.copy(week = it.leftAfter, month = it.leftThisMonthAfter) }
    }
    // The last answer stays while the next one loads, so the numbers don't jump back in between.
    var lastAnswer by remember { mutableStateOf(now) }
    if (after != null) SideEffect { lastAnswer = after }

    BackHandler(enabled = fromSavings) { emergency = false }
    // With very big text the numbers would fill the screen, so they scroll with the rest.
    val pinned = LocalDensity.current.fontScale < UNPIN_FROM_FONT_SCALE
    // While typing, the keyboard covers the ways to pay, so the gentle one comes up here (D39).
    val typing = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    ScreenScaffold(
        stringResource(if (fromSavings) R.string.savings_title else R.string.weigh_title),
        onBack = { if (fromSavings) emergency = false else onDone() },
        modifier = modifier,
        top = {
            CostNumbers(
                home, after ?: lastAnswer,
                // Costs that last longer than this week are about the month.
                aboutMonth = !fromSavings && (kind != CostKind.ONCE || spreading),
                fromSavings = fromSavings,
                stacked = !pinned,
            )
        },
        pinTop = pinned,
        page = fromSavings,
        actions = {
            if (fromSavings) {
                SavingsActions(
                    savings!!,
                    onSpread = { wantsSpread = true; emergency = false }.takeIf { weighing?.spread != null },
                    onConfirm = { vm.addExpense(amount!!, note.trim().ifBlank { null }, paidOn, ExpensePlan.FROM_SAVINGS); onDone() },
                )
                return@ScreenScaffold
            }
            val label = when {
                kind == CostKind.MONTHLY -> R.string.cost_add_monthly
                kind == CostKind.SPLIT && amount != null && months == null -> R.string.cost_pick_months
                kind == CostKind.SPLIT -> R.string.cost_add_split
                spreading -> R.string.cost_record_spread
                else -> R.string.weigh_register
            }
            if (typing && spread != null && !spreading) {
                SecondaryButton(
                    stringResource(R.string.cost_spread_title), { wantsSpread = true; focus.clearFocus() },
                    Modifier.fillMaxWidth(), icon = SuperIcons.Spread,
                )
            }
            val monthlyName = stringResource(R.string.cost_unnamed_monthly)
            PrimaryButton(
                stringResource(label),
                onClick = {
                    val text = note.trim()
                    if (kind == CostKind.ONCE) {
                        vm.addExpense(
                            amount!!, text.ifBlank { null }, paidOn,
                            if (spreading) ExpensePlan.SPREAD else ExpensePlan.THIS_WEEK,
                        )
                    } else {
                        vm.addMonthlyCost(text.ifBlank { monthlyName }, plan!!, firstOn)
                    }
                    onDone()
                },
                Modifier.fillMaxWidth(),
                enabled = if (kind == CostKind.ONCE) amount != null else plan != null,
            )
        },
    ) {
        if (fromSavings) {
            SavingsDetails(home, amount!!, savings!!, monthlyGoal = settings?.monthlySavingsGoal ?: 0L)
            return@ScreenScaffold
        }
        // The keyboard opens by itself: typing the amount is always the first step.
        val field = remember { FocusRequester() }
        LaunchedEffect(Unit) { if (amountText.isEmpty()) field.requestFocus() }
        MoneyField(
            amountText, { amountText = it },
            stringResource(if (kind == CostKind.SPLIT) R.string.cost_total_label else R.string.weigh_amount),
            isError = amountText.isNotBlank() && amount == null,
            modifier = Modifier.focusRequester(field),
            big = true,
        )
        SegmentedChoice(
            listOf(
                CostKind.ONCE to stringResource(R.string.cost_once),
                CostKind.MONTHLY to stringResource(R.string.cost_monthly),
                CostKind.SPLIT to stringResource(R.string.cost_split),
            ),
            selected = kind,
            onSelect = { kind = it },
        )
        AnimatedVisibility(kind == CostKind.SPLIT) { MonthsPicker(monthsText) { monthsText = it } }

        if (kind == CostKind.ONCE) {
            if (pastWeek) {
                // The weighing compares with this week, so for an earlier week it would mislead.
                MessageBanner(stringResource(R.string.weigh_past_week))
            } else if (amount != null) {
                weighing?.let { w ->
                    OneTimeAnswer(
                        home, w, spread, spreading,
                        onSpread = { wantsSpread = it; focus.clearFocus() },
                        onEmergency = { focus.clearFocus(); emergency = true },
                    )
                }
            }
        } else {
            monthly?.let { MonthlyAnswer(it) }
        }

        InputField(
            note, { note = it },
            stringResource(if (kind == CostKind.ONCE) R.string.weigh_note else R.string.cost_name),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
        if (kind == CostKind.ONCE) {
            CostDateButton(
                if (paidOn == today) stringResource(R.string.weigh_date_today) else stringResource(R.string.weigh_date, formatDate(paidOn)),
                // Earlier months are closed and their savings already moved (D33).
                paidOn, today.withDayOfMonth(1), today,
            ) { paidOn = it }
        } else {
            CostDateButton(
                if (firstOn == today) stringResource(R.string.cost_first_today) else stringResource(R.string.cost_first_on, formatDate(firstOn)),
                firstOn, today, today.plusYears(1),
            ) { firstOn = it }
        }
    }
}

/**
 * The same three blocks as home (D43), as they would be [after] this cost, each with its
 * total difference. The number the cost is about gets an outline.
 */
@Composable
private fun CostNumbers(home: HomeData, after: NumbersAfter, aboutMonth: Boolean, fromSavings: Boolean, stacked: Boolean) {
    val week = home.week
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MoneyHero(
            stringResource(R.string.left_this_week), after.week, moneyTone(after.week, week.budget),
            numberStyle = MoneyType.large,
            change = MoneyChange(week.left, TYPING_PAUSE_MILLIS),
            compact = true,
        ) {
            BudgetMeter(
                meterBudget(home),
                weekParts(home) + BudgetPart("cost", stringResource(R.string.cost_this), week.left - after.week, style = PartStyle.STRIPED),
                height = 18.dp,
            )
        }
        MoneyTiles(
            month = {
                MonthTile(
                    home, MoneyChange(home.leftThisMonth, TYPING_PAUSE_MILLIS), it,
                    left = after.month, highlighted = aboutMonth, compact = true,
                )
            },
            savings = { SavingsTile(after.saved, MoneyChange(home.saved, stays = true), it, highlighted = fromSavings, compact = true) },
            stacked = stacked,
        )
    }
}

/**
 * Spreading is offered when a cost doesn't fit, or takes a real bite of a week that's
 * getting tight. Without the second rule, near the end of a tight week every coffee
 * would come with a payment plan (D39).
 */
private fun offersSpread(w: Weighing, home: HomeData): Boolean =
    w.level == WeighLevel.OVER || (w.level == WeighLevel.TIGHT && w.amount * 10 >= home.week.budget)

/** The answer for a one-time cost: words first, then the ways to pay it if it's too much. */
@Composable
private fun OneTimeAnswer(
    home: HomeData,
    w: Weighing,
    spread: com.diegodavid.supersave.engine.SpreadOption?,
    spreading: Boolean,
    onSpread: (Boolean) -> Unit,
    onEmergency: () -> Unit,
) {
    when {
        spreading && spread!!.leftThisWeek >= 0 -> MessageBanner(
            stringResource(R.string.weigh_fits), tone = moneyTone(spread.leftThisWeek, home.week.budget),
        )
        w.level == WeighLevel.FITS -> MessageBanner(stringResource(R.string.weigh_fits), tone = MoneyTone.HEALTHY)
        w.level == WeighLevel.TIGHT -> MessageBanner(stringResource(R.string.cost_tight), tone = MoneyTone.TIGHT)
        else -> MessageBanner(stringResource(R.string.weigh_over, formatMoney(w.overspend)), tone = MoneyTone.OVER)
    }
    if (spread != null) {
        SectionTitle(stringResource(R.string.cost_how_to_pay))
        ChoiceGroup {
            ChoiceCard(
                stringResource(R.string.cost_spread_title), spreading, { onSpread(true) },
                detail = stringResource(R.string.cost_spread_detail, formatMoney(spread.perWeek), formatShortDate(spread.lastDay)),
                icon = SuperIcons.Spread,
                tone = moneyTone(spread.leftThisWeek, home.week.budget),
            )
            val perWeek = w.perWeekLater
            ChoiceCard(
                stringResource(R.string.cost_this_week_title), !spreading, { onSpread(false) },
                detail = when {
                    w.level != WeighLevel.OVER -> stringResource(R.string.cost_this_week_fits)
                    perWeek != null -> stringResource(R.string.cost_this_week_over, formatMoney(perWeek))
                    else -> stringResource(R.string.weigh_last_week)
                },
                icon = SuperIcons.Wallet,
                tone = moneyTone(w.leftAfter, home.week.budget),
            )
        }
    }
    // Spreading only changes the budget: the whole amount leaves the account today. If
    // there isn't enough outside savings, say so before it happens.
    val outsideSavings = (home.balance - home.saved).coerceAtLeast(0L)
    if (w.amount > outsideSavings) {
        MessageBanner(stringResource(R.string.cost_not_enough_cash, formatMoney(outsideSavings)), tone = MoneyTone.SAVINGS)
    } else if (!spreading && minOf(w.savingsDip, home.goal) > 0) {
        // Never more than the goal itself; the rest is next month's money.
        MessageBanner(stringResource(R.string.weigh_savings_dip, formatMoney(minOf(w.savingsDip, home.goal))), tone = MoneyTone.SAVINGS)
    }
    // Last resort (D40): on purpose the quietest thing here, with two more steps behind it.
    if (w.savings != null) QuietButton(stringResource(R.string.cost_emergency_link), onEmergency)
}

/** What a monthly cost does, line by line (D38). */
@Composable
private fun MonthlyAnswer(w: MonthlyWeighing) {
    val split = w.plan is MonthlyPlan.Split
    Panel {
        BreakdownList(
            items = listOfNotNull(
                BreakdownItem(
                    "payment", stringResource(R.string.cost_each_month), w.perPayment,
                    detail = w.lastDate?.let { last ->
                        val extra = w.lastPayment
                        if (extra == null) stringResource(R.string.cost_until, formatDate(last))
                        else stringResource(R.string.cost_until_last, formatDate(last), formatMoney(extra))
                    } ?: stringResource(R.string.cost_until_stopped),
                    icon = if (split) SuperIcons.Calendar else SuperIcons.Repeat,
                ),
                BreakdownItem(
                    "week", stringResource(R.string.cost_less_per_week), w.lessPerWeek,
                    detail = stringResource(R.string.cost_less_per_week_detail), icon = SuperIcons.Gauge,
                ),
            ),
            total = null,
        )
    }
    BodyText(stringResource(R.string.cost_all_monthly, formatMoney(w.monthlyTotal)))
    if (w.dueThisMonth == 0L) BodyText(stringResource(R.string.cost_starts_next_month))
}

/** "How many months?": the usual ones in one tap, or any other number typed. */
@Composable
private fun MonthsPicker(text: String, onChange: (String) -> Unit) {
    val wrong = text.isNotEmpty() && text.toInt() !in 2..MAX_MONTHS
    val usual = listOf("3", "6", "12", "18")
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.cost_how_many_months), style = androidx.compose.material3.MaterialTheme.typography.titleSmall)
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            SegmentedChoice(usual.map { it to it }, text, onChange, Modifier.weight(1.8f))
            InputField(
                if (text in usual) "" else text,
                { typed -> onChange(typed.filter(Char::isDigit).take(3)) },
                stringResource(R.string.cost_other_months),
                Modifier.weight(1f).fillMaxHeight(),
                isError = wrong,
                errorText = if (wrong) "2–$MAX_MONTHS" else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        }
    }
}

/** The last resort (D40): the gentler way out comes first, and confirming takes a 2 s hold. */
@Composable
private fun SavingsActions(option: SavingsOption, onSpread: (() -> Unit)?, onConfirm: () -> Unit) {
    val covered = formatMoney(option.covered)
    if (onSpread != null) PrimaryButton(stringResource(R.string.savings_spread_instead), onSpread, Modifier.fillMaxWidth(), icon = SuperIcons.Spread)
    HoldToConfirmButton(
        stringResource(R.string.savings_hold, covered), onConfirm,
        dialogBody = stringResource(R.string.savings_dialog, covered, formatMoney(option.savedAfter)),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** What paying from savings means in words: what there is now and how long it takes to save it again. */
@Composable
private fun SavingsDetails(home: HomeData, amount: Long, option: SavingsOption, monthlyGoal: Long) {
    // The full goal: this month's can be smaller if the app was set up halfway (D37).
    val goal = monthlyGoal
    // Rounded up: a started month is a month.
    val monthsToRefill = if (goal > 0) ((option.covered + goal - 1) / goal).toInt() else null
    val refill = monthsToRefill?.let { pluralStringResource(R.plurals.savings_refill, it, formatMoney(goal), it) }

    Text(stringResource(R.string.savings_now, formatMoney(home.saved)), Modifier.padding(top = 6.dp), style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
    if (refill != null) MessageBanner(refill, icon = SuperIcons.Calendar)
    if (option.uncovered > 0) {
        MessageBanner(
            stringResource(R.string.savings_not_enough, formatMoney(option.covered), formatMoney(amount), formatMoney(option.uncovered)),
            tone = MoneyTone.TIGHT,
        )
    }
    BodyText(stringResource(R.string.savings_body))
}

/** What this week's budget already went to, for the meter. The same parts on home and here. */
@Composable
fun weekParts(home: HomeData): List<BudgetPart> = listOf(
    BudgetPart("spent", stringResource(R.string.budget_spent), home.week.spent),
    BudgetPart("spread", stringResource(R.string.budget_spread), home.week.spreadCosts, style = PartStyle.DOTTED),
    // Only when they shrank it: money added is just a bigger budget.
    BudgetPart("changes", stringResource(R.string.budget_changes), (-home.week.changes).coerceAtLeast(0L)),
)

/** The whole of the week's meter: the budget before anything in [weekParts] was taken from it. */
fun meterBudget(home: HomeData): Long = home.week.budget - minOf(home.week.changes, 0L)

/** A button with a date that opens a date picker for the days between [first] and [last]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CostDateButton(label: String, date: LocalDate, first: LocalDate, last: LocalDate, onPick: (LocalDate) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    SecondaryButton(label, { picking = true }, icon = SuperIcons.Calendar)
    if (!picking) return

    // The date picker works in UTC milliseconds.
    fun LocalDate.millis() = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val days = first.millis()..last.millis()
    val state = rememberDatePickerState(
        initialSelectedDateMillis = date.millis(),
        yearRange = first.year..last.year,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis in days
        },
    )
    DatePickerDialog(
        onDismissRequest = { picking = false },
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                picking = false
            }) { Text(stringResource(android.R.string.ok)) }
        },
        dismissButton = { TextButton(onClick = { picking = false }) { Text(stringResource(android.R.string.cancel)) } },
    ) { DatePicker(state) }
}
