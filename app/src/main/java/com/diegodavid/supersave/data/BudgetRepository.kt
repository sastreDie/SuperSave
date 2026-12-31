package com.diegodavid.supersave.data

import androidx.room.withTransaction
import com.diegodavid.supersave.AppClock
import com.diegodavid.supersave.engine.DateRange
import com.diegodavid.supersave.engine.Installment
import com.diegodavid.supersave.engine.MoneyIn
import com.diegodavid.supersave.engine.MonthBreakdown
import com.diegodavid.supersave.engine.MonthlyCostItem
import com.diegodavid.supersave.engine.MonthlyPlan
import com.diegodavid.supersave.engine.MonthlyWeighing
import com.diegodavid.supersave.engine.SPREAD_DAYS
import com.diegodavid.supersave.engine.SplitProgress
import com.diegodavid.supersave.engine.SpreadCost
import com.diegodavid.supersave.engine.WeekSummary
import com.diegodavid.supersave.engine.Weighing
import com.diegodavid.supersave.engine.changeForSegment
import com.diegodavid.supersave.engine.coveredAfterEdit
import com.diegodavid.supersave.engine.coveredBySavings
import com.diegodavid.supersave.engine.daysLeftInMonth
import com.diegodavid.supersave.engine.dueDates
import com.diegodavid.supersave.engine.dueInRestOfMonth
import com.diegodavid.supersave.engine.freeMoney
import com.diegodavid.supersave.engine.freezeSegmentBudget
import com.diegodavid.supersave.engine.goalForMonth
import com.diegodavid.supersave.engine.installmentOn
import com.diegodavid.supersave.engine.lastSpreadDay
import com.diegodavid.supersave.engine.leftThisWeek
import com.diegodavid.supersave.engine.monthCloseTransfer
import com.diegodavid.supersave.engine.monthlyPayment
import com.diegodavid.supersave.engine.paydayIn
import com.diegodavid.supersave.engine.paymentNamesDueIn
import com.diegodavid.supersave.engine.paymentOccurrences
import com.diegodavid.supersave.engine.paymentsDueBy
import com.diegodavid.supersave.engine.paymentsDueIn
import com.diegodavid.supersave.engine.pendingAfter
import com.diegodavid.supersave.engine.releasedIn
import com.diegodavid.supersave.engine.segmentBudget
import com.diegodavid.supersave.engine.splitProgress
import com.diegodavid.supersave.engine.startOfWeek
import com.diegodavid.supersave.engine.weekBudget
import com.diegodavid.supersave.engine.weekSegments
import com.diegodavid.supersave.engine.weighMonthlyCost
import com.diegodavid.supersave.engine.weighPayment
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/** What the setup screens collect (D2, D7, D8, D14, D21). Amounts in cents. */
data class SetupData(
    val weekStart: DayOfWeek,
    val startingBalance: Long,
    /** The part of the balance that's savings, not for spending (D36). */
    val startingSavings: Long = 0L,
    val incomes: List<RecurringIncome>,
    val payments: List<FixedPayment>,
    val monthlySavingsGoal: Long,
    val defaultReviewChoice: ReviewChoice,
)

/** Everything the home screen and the summary widget show (D32). Amounts in cents. */
data class HomeData(
    val week: WeekSummary,
    /** What SuperSave thinks is in the account today (D14). */
    val balance: Long,
    /**
     * Free money for the rest of the month: spendable money minus payments still due
     * and the savings goal. It includes what's left this week. Can be negative (D25).
     */
    val leftThisMonth: Long,
    /** The savings bucket (D24): money set aside, inside the balance. */
    val saved: Long,
    /** This month's savings goal, already set aside from leftThisMonth. */
    val goal: Long,
    /** A closed month waiting for the user's review (D9), or null. */
    val pendingReview: MonthReview?,
    /** Where this month's money goes, line by line (D41). month.left is leftThisMonth. */
    val month: MonthBreakdown,
    /** Costs spread over 30 days that count in this week or this month, oldest first (D39). */
    val spreadCosts: List<SpreadCost>,
)

/** How a one-time cost is paid. */
enum class ExpensePlan {
    /** It all counts in the week it's dated. */
    THIS_WEEK,
    /** The budget feels it over 30 days (D39). */
    SPREAD,
    /** Savings pay as much as they can; the rest counts in the week it's dated (D40). */
    FROM_SAVINGS,
}

/** A monthly cost for the settings list, with how far along it is if it's a split (D38). */
data class MonthlyCost(val payment: FixedPayment, val split: SplitProgress?) {
    /** A split that's paid off: nothing more to stop or expect. */
    val finished: Boolean get() = split?.finished == true
}

/** What kind of row an activity log line is, which decides its label and what can be changed. */
enum class ActivityKind { EXPENSE, EXTRA_MONEY, INCOME, FIXED_PAYMENT, CORRECTION, TO_SAVINGS, STARTING_MONEY }

/** One line of the activity log on home. */
data class ActivityItem(
    val entry: LedgerEntry,
    val kind: ActivityKind,
    /** The recurring income or fixed payment's name, e.g. "Salary". */
    val name: String?,
    /** Extra money that went to savings (D31), or the savings typed at setup (D36). */
    val saved: Boolean,
    /** An expense spread over 30 days (D39). */
    val spread: Boolean = false,
    /** The part of an expense that savings paid (D40), in cents; 0 if none. */
    val paidFromSavings: Long = 0L,
    /** "3 of 12" for a payment of a split (D38). */
    val installment: Installment? = null,
) {
    /** Expenses, extra money, incomes and payments can be adjusted (D34). */
    val editable: Boolean get() = kind in setOf(ActivityKind.EXPENSE, ActivityKind.EXTRA_MONEY, ActivityKind.INCOME, ActivityKind.FIXED_PAYMENT)
    /**
     * Only rows the user typed can be removed. A recurring income or payment would be
     * recorded again (D30), so it's set to $0 instead.
     */
    val removable: Boolean get() = kind == ActivityKind.EXPENSE || kind == ActivityKind.EXTRA_MONEY
}

/**
 * The one place the app and the widget ask "how is this week going?".
 * Loads data with the DAOs and hands it to the engine.
 */
class BudgetRepository(private val db: SuperSaveDatabase) {

    // ---------- Reading ----------

    /**
     * Emits again every time a table that affects the numbers changes, or the date
     * changes (the debug "pretend today", AppClock).
     */
    private fun <T> whenDataChanges(load: suspend (today: LocalDate) -> T): Flow<T> =
        combine(
            // month_reviews too: finishing a review without changing the choice only writes there.
            db.invalidationTracker.createFlow("ledger", "settings", "fixed_payments", "recurring_incomes", "month_reviews"),
            AppClock.pretend,
        ) { _, _ -> }.map { load(AppClock.today()) }

    fun observeWeek(): Flow<WeekSummary?> = whenDataChanges { currentWeek(it) }

    fun observeHome(): Flow<HomeData?> = whenDataChanges { home(it) }

    /** The activity log: everything from the last [days] days, newest first (D34). */
    fun observeActivity(days: Long): Flow<List<ActivityItem>> = whenDataChanges { activity(it, days) }

    suspend fun activity(today: LocalDate, days: Long): List<ActivityItem> = db.withTransaction {
        // Make sure today's payments and incomes are recorded before listing them.
        currentWeek(today)
        val start = today.minusDays(days - 1)
        val incomeNames = db.recurringIncomes().all().associate { it.id to it.name }
        val payments = db.fixedPayments().all().associateBy { it.id }
        val savingsHalves = db.ledger().savingsHalvesBetween(start, today).associate { it.linkedEntryId to it.amount }
        db.ledger().activityBetween(start, today).map { e ->
            val kind = when (e.type) {
                EntryType.EXPENSE -> ActivityKind.EXPENSE
                EntryType.INCOME -> if (e.incomeId == null) ActivityKind.EXTRA_MONEY else ActivityKind.INCOME
                EntryType.FIXED_PAYMENT -> ActivityKind.FIXED_PAYMENT
                // The savings typed at setup are stored as a correction with its savings half.
                EntryType.BALANCE_CORRECTION -> if (e.id in savingsHalves) ActivityKind.STARTING_MONEY else ActivityKind.CORRECTION
                EntryType.SAVINGS_TRANSFER -> ActivityKind.TO_SAVINGS
                EntryType.STARTING_MONEY -> ActivityKind.STARTING_MONEY
            }
            val payment = e.paymentId?.let(payments::get)
            ActivityItem(
                entry = e,
                kind = kind,
                name = e.incomeId?.let(incomeNames::get) ?: payment?.name,
                saved = kind in setOf(ActivityKind.EXTRA_MONEY, ActivityKind.STARTING_MONEY) && e.id in savingsHalves,
                spread = e.spreadDays != null,
                paidFromSavings = if (kind == ActivityKind.EXPENSE) -(savingsHalves[e.id] ?: 0L) else 0L,
                installment = payment?.let { installmentOn(it, e.date) },
            )
        }
    }

    fun observeSettings(): Flow<Settings?> = db.settings().observe()
    fun observeIncomes(): Flow<List<RecurringIncome>> = db.recurringIncomes().observeActive()
    fun observePayments(): Flow<List<FixedPayment>> = db.fixedPayments().observeActive()

    /** Monthly costs that weren't stopped, paid-off splits included, by name (D38). */
    fun observeMonthlyCosts(): Flow<List<MonthlyCost>> = whenDataChanges { monthlyCosts(it) }

    suspend fun monthlyCosts(today: LocalDate): List<MonthlyCost> =
        db.fixedPayments().all().filter { it.cancelledOn == null }.sortedBy { it.name }
            .map { MonthlyCost(it, splitProgress(it, today)) }

    suspend fun home(today: LocalDate): HomeData? = db.withTransaction {
        val settings = db.settings().get() ?: return@withTransaction null
        val week = currentWeek(today) ?: return@withTransaction null
        val month = monthBreakdown(today, settings)
        HomeData(
            week = week,
            balance = balanceOn(today),
            leftThisMonth = month.left,
            saved = savedOn(today),
            goal = goalFor(YearMonth.from(today), settings),
            pendingReview = db.monthReviews().latestUnreviewed(),
            month = month,
            spreadCosts = spreadCosts(today, settings),
        )
    }

    /** This month's money, line by line (D41). */
    private suspend fun monthBreakdown(today: LocalDate, settings: Settings): MonthBreakdown {
        val month = monthOf(today)
        val payments = db.fixedPayments().all()
        val byId = payments.associateBy { it.id }
        val paid = db.ledger().paymentsBetween(month.start, today).mapNotNull { row ->
            val payment = byId[row.paymentId] ?: return@mapNotNull null
            MonthlyCostItem(payment.id, payment.name, row.date, -row.amount, paid = true, installmentOn(payment, row.date))
        }
        // Today's payments are already recorded (recordWhatCameDue), so only later ones are due.
        val due = if (today == month.end) emptyList() else payments.flatMap { payment ->
            paymentOccurrences(payment, DateRange(today.plusDays(1), month.end)).map {
                MonthlyCostItem(payment.id, payment.name, it.date, it.amount, paid = false, it.installment)
            }
        }
        val goal = goalFor(YearMonth.from(today), settings)
        val stillDue = due.sumOf { it.amount }
        return MonthBreakdown(
            monthlyCostsPaid = paid.sumOf { it.amount },
            monthlyCostsDue = stillDue,
            savingsGoal = goal,
            spent = db.ledger().spentBetween(month.start, today),
            spreadCosts = spreadCostsIn(month, today),
            left = freeMoneyNow(today, settings),
            paidFromSavings = db.ledger().paidFromSavingsBetween(month.start, today),
            monthlyCosts = paid + due.sortedBy { it.date },
        )
    }

    /** The spread costs behind the "spread costs" lines of this week and this month (D39, D41). */
    private suspend fun spreadCosts(today: LocalDate, settings: Settings): List<SpreadCost> {
        val week = startedSegments(today, settings)
        val month = monthOf(today)
        val from = minOf(week.first().start, month.start)
        return db.ledger().spreadCostsBetween(from.minusDays(SPREAD_DAYS - 1L), today).map { e ->
            val cost = MoneyIn(e.date, e.amount)
            SpreadCost(
                entryId = e.id,
                note = e.note,
                date = e.date,
                total = -e.amount,
                thisWeek = -week.sumOf { releasedIn(cost, it) },
                thisMonth = -releasedIn(cost, month),
                lastDay = lastSpreadDay(e.date),
                running = lastSpreadDay(e.date) >= today,
            )
        }
    }

    /** This week's numbers, or null if the app hasn't been set up yet. */
    suspend fun currentWeek(today: LocalDate): WeekSummary? = db.withTransaction {
        val settings = db.settings().get() ?: return@withTransaction null
        recordWhatCameDue(today)
        // Before freezing this week: a new month must first close the old one, so the
        // savings it moves aren't counted as this month's spending money (D24).
        closeFinishedMonths(today, settings)

        val weekStart = startOfWeek(today, settings.weekStartDayOfWeek)
        val week = DateRange(weekStart, weekStart.plusDays(6))
        val payments = db.fixedPayments().all()

        // Freeze every segment of this week that has started and isn't stored yet (D3, D20).
        // A segment that starts later in the week (the 1st) adds nothing until that day.
        // On top of the frozen base, each part gets its days' share of the money that has
        // come in so far (D36), so a payday shows up the moment it's recorded. Spread costs
        // (D39) work the same way but are shown on their own line (D41).
        val segments = startedSegments(today, settings)
        var spreadCosts = 0L
        var changes = 0L
        val budgets = segments.map { segment ->
            val stored = db.segments().get(segment.start)
            val frozen = stored?.budget ?: freeze(segment, payments, settings)
            val costs = spreadCostsIn(segment, today)
            spreadCosts += costs
            // A part of the week in a month that has already closed (Nov 30 seen on Dec 1):
            // its unspent budget went to savings at month close (D33), so it can't count
            // as "left this week" too. It only counts what was actually used in it.
            if (YearMonth.from(segment.start) < YearMonth.from(today)) {
                db.ledger().spentBetween(segment.start, segment.end) + costs
            } else {
                changes += stored?.changes ?: 0L
                // spreadIn already took the spread costs; they have their own line.
                frozen + spreadIn(segment, today) + costs
            }
        }

        val budget = weekBudget(budgets)
        val spent = db.ledger().spentBetween(week.start, week.end)

        WeekSummary(
            week = week,
            budget = budget,
            changes = changes,
            spent = spent,
            spreadCosts = spreadCosts,
            left = leftThisWeek(budget, spent + spreadCosts),
            paidFromSavings = db.ledger().paidFromSavingsBetween(week.start, week.end),
            fromLastWeek = db.segments().get(segments.last().start)?.fromPrevious,
            payday = paydayIn(db.recurringIncomes().all(), week),
            paymentsDue = paymentNamesDueIn(payments, week),
        )
    }

    /** The parts of [today]'s week that have started: two after the 1st in a split week (D20). */
    private fun startedSegments(today: LocalDate, settings: Settings): List<DateRange> =
        weekSegments(startOfWeek(today, settings.weekStartDayOfWeek)).filter { it.start <= today }

    private suspend fun freeze(segment: DateRange, payments: List<FixedPayment>, settings: Settings): Long {
        val budget = freezeSegmentBudget(
            segment = segment,
            balanceBefore = db.ledger().balanceBefore(segment.start),
            savedBefore = db.ledger().savedBefore(segment.start),
            payments = payments,
            monthlySavingsGoal = goalFor(YearMonth.from(segment.start), settings),
            pendingBefore = pendingAt(segment.start),
        )
        db.segments().insert(Segment(segment.start, segment.end, budget, fromPrevious(segment)))
        return budget
    }

    /**
     * How much of [segment]'s base is there because of what the part before it left over or
     * overspent (D5, D41). null in the first part of a month, or if the one before it was
     * never calculated (the app wasn't used).
     */
    private suspend fun fromPrevious(segment: DateRange): Long? {
        val before = segment.start.minusDays(1)
        if (YearMonth.from(before) != YearMonth.from(segment.start)) return null
        val previous = db.segments().endingOn(before) ?: return null
        val leftover = leftoverOf(DateRange(previous.start, previous.end), previous.budget)
        // It's in the free money the segment froze with, so it gets the same share of it.
        return segmentBudget(leftover, segment.days, daysLeftInMonth(segment.start))
    }

    /** What was left of [segment] once it ended: base + money that came in − spread costs − spent. */
    private suspend fun leftoverOf(segment: DateRange, frozen: Long): Long =
        frozen + spreadIn(segment, segment.end) - db.ledger().spentBetween(segment.start, segment.end)

    /**
     * D15 without a background job: every time the app or the widget calculates, any
     * fixed payment or recurring income that came due up to today and isn't in the
     * ledger yet gets its row, dated the day it was due. So nothing is missed even
     * if the phone was off. See D30.
     */
    private suspend fun recordWhatCameDue(today: LocalDate) {
        val rows = mutableListOf<LedgerEntry>()
        for (p in db.fixedPayments().all()) {
            val done = db.ledger().datesForPayment(p.id).toSet()
            paymentsDueBy(p, today).filter { it.date !in done }.forEach {
                rows += LedgerEntry(date = it.date, amount = -it.amount, type = EntryType.FIXED_PAYMENT, paymentId = p.id)
            }
        }
        for (i in db.recurringIncomes().all()) {
            val done = db.ledger().datesForIncome(i.id).toSet()
            dueDates(i.schedule, i.endedOn, today).filter { it !in done }.forEach {
                rows += LedgerEntry(date = it, amount = i.amount, type = EntryType.INCOME, incomeId = i.id)
            }
        }
        if (rows.isNotEmpty()) db.ledger().insertAll(rows)
    }

    /**
     * Month close (D9, D21, D24, D33). Every month before [today]'s month that has no
     * MonthReview yet is closed with the default choice from Settings, oldest first
     * (each close changes the money the next month starts with).
     */
    private suspend fun closeFinishedMonths(today: LocalDate, settings: Settings) {
        // Months start counting from the first week the app ever calculated, but not before
        // setup: a week that began last month (set up on Tue Dec 1) doesn't make November
        // a month to close or review.
        val first = db.segments().earliestStart() ?: return
        var month = YearMonth.from(maxOf(first, settings.startedOn ?: first))
        val current = YearMonth.from(today)
        while (month < current) {
            if (db.monthReviews().get(month) == null) closeMonth(month, settings)
            month = month.plusMonths(1)
        }
    }

    /**
     * Moves the month's savings into the savings bucket with a SAVINGS_TRANSFER dated
     * its last day: the goal, plus the surplus when the choice is Keep it.
     * The surplus is what's left of the month's LAST segment budget, including its days'
     * share of money that came in (D36). The share of a late payday that belongs to next
     * month's days stays spendable for next month. In the same way, next month's days of a
     * spread cost (D39) don't lower this month's savings: next month pays them.
     */
    private suspend fun closeMonth(month: YearMonth, settings: Settings) {
        val lastDay = month.atEndOfMonth()
        val last = segmentOf(lastDay, settings)
        // If the app wasn't opened during that segment, freeze it now, as it would have been.
        val frozen = db.segments().get(last.start)?.budget ?: freeze(last, db.fixedPayments().all(), settings)
        // Only this month's days of money that came in (D36). The part of a late payday
        // that belongs to next month's days stays spendable and isn't swept into savings.
        val leftover = leftoverOf(last, frozen)
        val keep = settings.defaultReviewChoice == ReviewChoice.KEEP
        val goal = goalFor(month, settings)
        val toSavings = monthCloseTransfer(goal, leftover, keep)

        db.monthReviews().insert(
            MonthReview(
                month,
                savingsGoal = goal,
                surplus = leftover,
                // The default was applied; the review screen can change it (D21).
                choice = if (keep) ReviewChoice.KEEP else ReviewChoice.SPEND,
            )
        )
        if (toSavings > 0) {
            db.ledger().insert(LedgerEntry(date = lastDay, amount = toSavings, type = EntryType.SAVINGS_TRANSFER))
        }
    }

    /** Everything in the account at the end of [today] (savings included, D24). */
    private suspend fun balanceOn(today: LocalDate): Long = db.ledger().balanceBefore(today.plusDays(1))

    /** The savings bucket at the end of [today] (D24). */
    private suspend fun savedOn(today: LocalDate): Long = db.ledger().savedBefore(today.plusDays(1))

    /**
     * Free money right now, for the rest of the month (D25 formula, as of today).
     * Today's payments are already in the balance (recordWhatCameDue), so only later ones count.
     * Money that came in but belongs to next month's days (D36) isn't this month's.
     */
    private suspend fun freeMoneyNow(today: LocalDate, settings: Settings): Long {
        val monthEnd = monthOf(today).end
        val stillDue = if (today < monthEnd) {
            paymentsDueIn(db.fixedPayments().all(), DateRange(today.plusDays(1), monthEnd))
        } else emptyList()
        val nextMonths = pendingAfter(moneyIn(monthEnd.minusDays(SPREAD_DAYS - 1L), today), monthEnd)
        return freeMoney(balanceOn(today) - savedOn(today) - nextMonths, stillDue, goalFor(YearMonth.from(today), settings))
    }

    // ---------- Money coming in (D36) and spread costs (D39), over 30 days ----------

    /**
     * What was spread over 30 days between [from] and [to]: incomes (not saved extra
     * money), starting money, money taken back out of savings by a month review, and, as
     * negative amounts, costs the user chose to spread (D39).
     */
    private suspend fun moneyIn(from: LocalDate, to: LocalDate): List<MoneyIn> =
        if (to < from) emptyList() else db.ledger().moneyInBetween(from, to).map {
            // A negative savings move is money coming OUT of savings into spending.
            MoneyIn(it.date, if (it.type == EntryType.SAVINGS_TRANSFER) -it.amount else it.amount)
        } + spreadCostRows(from, to)

    /** Spread costs dated between two days, as negative money coming in. */
    private suspend fun spreadCostRows(from: LocalDate, to: LocalDate): List<MoneyIn> =
        db.ledger().spreadCostsBetween(from, to).map { MoneyIn(it.date, it.amount) }

    /** The share of [range]'s days in the spread costs paid up to [upTo], as a positive number. */
    private suspend fun spreadCostsIn(range: DateRange, upTo: LocalDate): Long =
        -releasedIn(spreadCostRows(range.start.minusDays(SPREAD_DAYS - 1L), minOf(range.end, upTo)), range)

    /** The share of [range]'s days in the money that has come in up to [upTo], minus spread costs. */
    private suspend fun spreadIn(range: DateRange, upTo: LocalDate): Long =
        releasedIn(moneyIn(range.start.minusDays(SPREAD_DAYS - 1L), minOf(range.end, upTo)), range)

    /** Money that came in before [day] but belongs to [day] or later: not in a base budget. */
    private suspend fun pendingAt(day: LocalDate): Long =
        pendingAfter(moneyIn(day.minusDays(SPREAD_DAYS.toLong()), day.minusDays(1)), day.minusDays(1))

    /** This month's savings goal; smaller in the month the app was set up (D37). */
    private fun goalFor(month: YearMonth, settings: Settings): Long =
        goalForMonth(settings.monthlySavingsGoal, month, settings.startedOn)

    /** The whole month [today] is in. */
    private fun monthOf(today: LocalDate) = YearMonth.from(today).let { DateRange(it.atDay(1), it.atEndOfMonth()) }

    /** The part of the week that contains [today] (D17). */
    private fun segmentOf(today: LocalDate, settings: Settings): DateRange =
        weekSegments(startOfWeek(today, settings.weekStartDayOfWeek)).first { today in it }

    // ---------- Weigh the payment (D29) ----------

    /**
     * "What if I pay [amount]?" Nothing is saved. [date]: today, or an earlier day this
     * week. null for a day before the current part of the week: that cost doesn't touch
     * this week's money, so there's nothing to weigh it against (D35).
     */
    suspend fun weigh(amount: Long, today: LocalDate, date: LocalDate = today): Weighing? = db.withTransaction {
        val settings = db.settings().get() ?: return@withTransaction null
        val week = currentWeek(today) ?: return@withTransaction null
        val segment = segmentOf(today, settings)
        if (date !in segment) return@withTransaction null
        weighPayment(amount, week.budget, week.left, freeMoneyNow(today, settings), savedOn(today), date, segment)
    }

    /** "What if I take on this monthly cost?" (D38). Nothing is saved. */
    suspend fun weighMonthly(plan: MonthlyPlan, firstDate: LocalDate, today: LocalDate): MonthlyWeighing? = db.withTransaction {
        val settings = db.settings().get() ?: return@withTransaction null
        val week = currentWeek(today) ?: return@withTransaction null
        weighMonthlyCost(
            plan, maxOf(firstDate, today), week.left, freeMoneyNow(today, settings),
            db.fixedPayments().all(), segmentOf(today, settings), today,
        )
    }

    // ---------- Writing ----------

    /**
     * Saves everything from the setup screens in one go. Settings are written last,
     * and the app switches to the home screen as soon as the settings row exists.
     *
     * The balance is split in two (D36):
     * - savings: already-saved money, dated before this week and moved into the savings
     *   bucket at once (D24), so it's never budgeted;
     * - the rest is STARTING_MONEY dated today, spread over the next 30 days like a payday.
     *   If it's zero or negative (in the red), it's an ordinary correction instead (D25).
     */
    suspend fun completeSetup(setup: SetupData, today: LocalDate) = db.withTransaction {
        val weekStart = startOfWeek(today, setup.weekStart)
        val before = weekSegments(weekStart).first { today in it }.start.minusDays(1)
        val savings = setup.startingSavings.coerceIn(0L, setup.startingBalance.coerceAtLeast(0L))
        if (savings > 0) {
            // Linked, so the activity log shows them as one line.
            val id = db.ledger().insert(LedgerEntry(date = before, amount = savings, type = EntryType.BALANCE_CORRECTION))
            db.ledger().insert(LedgerEntry(date = before, amount = savings, type = EntryType.SAVINGS_TRANSFER, linkedEntryId = id))
        }
        val forSpending = setup.startingBalance - savings
        db.ledger().insert(
            if (forSpending > 0) LedgerEntry(date = today, amount = forSpending, type = EntryType.STARTING_MONEY)
            else LedgerEntry(date = before, amount = forSpending, type = EntryType.BALANCE_CORRECTION)
        )
        setup.incomes.forEach { db.recurringIncomes().insert(it) }
        setup.payments.forEach { db.fixedPayments().insert(it) }
        db.settings().save(
            Settings(
                weekStartDayOfWeek = setup.weekStart,
                monthlySavingsGoal = setup.monthlySavingsGoal,
                startedOn = today,
                defaultReviewChoice = setup.defaultReviewChoice,
            )
        )
    }

    /**
     * A one-time cost dated [date]: today, or an earlier day of this month (D35).
     * - SPREAD (D39): the 30 days start on [date]. The shares of days that already passed
     *   come out of the rest of the month, like any backdated expense.
     * - FROM_SAVINGS (D40): savings pay what they can, up to what's in the bucket [today];
     *   the rest counts in the week of [date]. With an empty bucket it's a normal expense.
     */
    suspend fun addExpense(
        date: LocalDate,
        amount: Long,
        note: String? = null,
        plan: ExpensePlan = ExpensePlan.THIS_WEEK,
        today: LocalDate = AppClock.today(),
    ) = db.withTransaction {
        // Stored negative: money out.
        val expense = LedgerEntry(
            date = date, amount = -amount, type = EntryType.EXPENSE, note = note,
            spreadDays = if (plan == ExpensePlan.SPREAD) SPREAD_DAYS else null,
        )
        if (plan == ExpensePlan.FROM_SAVINGS) {
            currentWeek(today)   // a month that just ended moves its savings first (D33)
            setCovered(db.ledger().insert(expense), expense, coveredBySavings(amount, savedOn(today)))
        } else {
            db.ledger().insert(expense)
        }
    }

    /** Makes savings pay [covered] of an expense (D40): a negative transfer linked to it. */
    private suspend fun setCovered(expenseId: Long, expense: LedgerEntry, covered: Long) {
        val half = db.ledger().savingsHalfOf(expenseId)
        when {
            half != null -> db.ledger().update(half.copy(amount = -covered))
            covered > 0 -> db.ledger().insert(
                LedgerEntry(date = expense.date, amount = -covered, type = EntryType.SAVINGS_TRANSFER, linkedEntryId = expenseId)
            )
        }
    }

    /**
     * Registers a monthly cost from the expense screen (D38), paid for the first time on
     * [firstDate] (today or later) and then on that day of every month. What's due this
     * month counts right away, like a correction (D18): this week loses its share now, and
     * the next weeks lose theirs when they freeze, because by then it's either paid or
     * still due.
     */
    suspend fun addMonthlyCost(name: String, plan: MonthlyPlan, firstDate: LocalDate, today: LocalDate) = db.withTransaction {
        // Freeze today's segment first, so the cost is taken from it, not baked in twice.
        currentWeek(today)
        val payment = monthlyPayment(name, plan, maxOf(firstDate, today))
        db.fixedPayments().insert(payment)
        db.settings().get()?.let { changeThisWeek(-dueInRestOfMonth(payment, today), today, it) }
        recordWhatCameDue(today)
    }

    /**
     * Money found or lost [today] counts right away (D18): the current segment, already
     * frozen, gets its share. Later segments pick up the rest when they freeze.
     */
    private suspend fun changeThisWeek(difference: Long, today: LocalDate, settings: Settings) {
        val segment = segmentOf(today, settings)
        db.segments().addToBudget(segment.start, changeForSegment(difference, segment, today))
    }

    /**
     * Undoes taking [amount] with [changeThisWeek], to the cent: it rounds the way taking
     * it did, so adding a cost and deleting it the same day leaves the week as it was.
     */
    private suspend fun giveBackThisWeek(amount: Long, today: LocalDate, settings: Settings) {
        val segment = segmentOf(today, settings)
        db.segments().addToBudget(segment.start, -changeForSegment(-amount, segment, today))
    }

    /**
     * Adjusts a row from the activity log (D34). [amount] is positive; the sign comes
     * from the row's type. Extra money that was saved changes its savings half too, and an
     * expense paid from savings changes what savings paid (coveredAfterEdit).
     * Changing a recurring income or payment only changes that one time; the next
     * ones use the amount in Settings. A payment was already taken out of this week's frozen
     * budget, so the difference goes back into it (or out of it) right away, like a correction (D18).
     */
    suspend fun updateEntry(id: Long, amount: Long, note: String?, today: LocalDate = AppClock.today()) = db.withTransaction {
        val e = db.ledger().get(id) ?: return@withTransaction
        val signed = when (e.type) {
            EntryType.EXPENSE, EntryType.FIXED_PAYMENT -> -amount
            EntryType.INCOME -> amount
            else -> return@withTransaction   // corrections and savings moves stay as they are
        }
        currentWeek(today)
        val half = db.ledger().savingsHalfOf(id)
        db.ledger().update(e.copy(amount = signed, note = note))
        if (e.type == EntryType.FIXED_PAYMENT) {
            db.settings().get()?.let { giveBackThisWeek(signed - e.amount, today, it) }
        }
        if (half == null) return@withTransaction
        if (e.type == EntryType.EXPENSE) {
            setCovered(id, e, coveredAfterEdit(-e.amount, -half.amount, amount, savedOn(today)))
        } else {
            db.ledger().update(half.copy(amount = amount))
            refillSavings(today)
        }
    }

    /**
     * Removes an expense (savings get back what they paid) or extra money (and its savings
     * half). Other rows can't be removed.
     */
    suspend fun removeEntry(id: Long, today: LocalDate = AppClock.today()) = db.withTransaction {
        val e = db.ledger().get(id) ?: return@withTransaction
        val typedByUser = e.type == EntryType.EXPENSE || (e.type == EntryType.INCOME && e.incomeId == null)
        if (!typedByUser) return@withTransaction
        currentWeek(today)
        val saved = db.ledger().savingsHalfOf(id) != null
        db.ledger().deleteWithLinked(id)
        if (saved && e.type == EntryType.INCOME) refillSavings(today)
    }

    /**
     * Saved extra money that's removed or lowered after savings were already used (D40)
     * would leave the bucket below zero. Spending money fills the hole instead, right away
     * (D18), the same as moving money into savings.
     */
    private suspend fun refillSavings(today: LocalDate) {
        val missing = -savedOn(today)
        if (missing <= 0) return
        val settings = db.settings().get() ?: return
        db.ledger().insert(LedgerEntry(date = today, amount = missing, type = EntryType.SAVINGS_TRANSFER))
        changeThisWeek(-missing, today, settings)
    }

    /**
     * Extra money (D7, D31): a one-off INCOME row with no incomeId.
     * [save] = true: the same amount also goes into the savings bucket (D24), so it's
     * in the balance but not in spendable money, and the budget doesn't change.
     * [save] = false: it becomes spendable money right away, spread over the next
     * 30 days like any money coming in (D36).
     */
    suspend fun addExtraMoney(amount: Long, note: String?, save: Boolean, today: LocalDate) = db.withTransaction {
        val incomeId = db.ledger().insert(LedgerEntry(date = today, amount = amount, type = EntryType.INCOME, note = note))
        if (save) {
            // Linked, so editing or removing the extra money changes its savings half too (D34).
            db.ledger().insert(
                LedgerEntry(date = today, amount = amount, type = EntryType.SAVINGS_TRANSFER, note = note, linkedEntryId = incomeId)
            )
        }
    }

    /**
     * "Correct my balance" (D14, D18). Writes the difference as a BALANCE_CORRECTION
     * dated today and gives the current segment its share right away. Later segments
     * pick up the rest when they freeze, because it's in the balance by then.
     */
    suspend fun correctBalance(realBalance: Long, today: LocalDate) = db.withTransaction {
        val settings = db.settings().get() ?: return@withTransaction
        // Freeze today's segment first, so the correction is added to it, not baked in twice.
        currentWeek(today)
        val difference = realBalance - balanceOn(today)
        if (difference == 0L) return@withTransaction
        db.ledger().insert(LedgerEntry(date = today, amount = difference, type = EntryType.BALANCE_CORRECTION))
        changeThisWeek(difference, today, settings)
    }

    /**
     * The month review (D9, D21). [keep] is the user's choice for the surplus. If it
     * differs from what the automatic close did, the surplus moves into or out of
     * savings today. Into savings: like a correction (D18), this week loses its share
     * right away. Out of savings: it's money coming in, spread over 30 days (D36), and
     * never more than the bucket still has (an emergency may have used it, D40).
     * Older months that were never reviewed keep their automatic choice.
     */
    suspend fun reviewMonth(month: YearMonth, keep: Boolean, today: LocalDate) = db.withTransaction {
        val settings = db.settings().get() ?: return@withTransaction
        val review = db.monthReviews().get(month) ?: return@withTransaction
        val surplus = review.surplus.coerceAtLeast(0)
        if (keep != review.kept && surplus > 0) {
            currentWeek(today)   // freeze today's segment first, as in correctBalance
            // Positive = into savings (Keep it now), negative = back out (Spend it now).
            val toSavings = if (keep) surplus else -coveredBySavings(surplus, savedOn(today))
            if (toSavings != 0L) {
                db.ledger().insert(LedgerEntry(date = today, amount = toSavings, type = EntryType.SAVINGS_TRANSFER))
            }
            if (keep) changeThisWeek(-toSavings, today, settings)
        }
        db.monthReviews().update(
            review.copy(choice = if (keep) ReviewChoice.KEEP else ReviewChoice.SPEND, reviewed = true)
        )
        db.monthReviews().markReviewedBefore(month)
    }

    // Settings. Frozen segments don't change (D3): edits count from the next segment.

    suspend fun saveSettings(settings: Settings) = db.settings().save(settings)

    suspend fun addIncome(income: RecurringIncome) = db.recurringIncomes().insert(income)
    suspend fun updateIncome(income: RecurringIncome) = db.recurringIncomes().update(income)
    suspend fun endIncome(id: Long, today: LocalDate) = db.recurringIncomes().end(id, today)

    suspend fun addPayment(payment: FixedPayment) = db.fixedPayments().insert(payment)

    /**
     * A split's terms can't change halfway (D38): what's already paid wouldn't add up to
     * the total any more, and restarting its schedule would charge all N payments again.
     * Only its name and note change; for other terms, stop it and add a new one.
     */
    suspend fun updatePayment(payment: FixedPayment) = db.withTransaction {
        val old = db.fixedPayments().all().firstOrNull { it.id == payment.id }
        db.fixedPayments().update(
            if (old?.installments != null) old.copy(name = payment.name, note = payment.note) else payment
        )
    }

    suspend fun cancelPayment(id: Long, today: LocalDate) = db.fixedPayments().cancel(id, today)

    /**
     * For a monthly cost added by mistake: it disappears with everything it deducted, as if
     * it had never been there. That money, and what was set aside for the rest of the
     * month, counts right away, the way adding it did (D38).
     */
    suspend fun deletePayment(id: Long, today: LocalDate) = db.withTransaction {
        val settings = db.settings().get() ?: return@withTransaction
        currentWeek(today)   // freeze and record what's due first, so nothing is missed
        val payment = db.fixedPayments().all().firstOrNull { it.id == id } ?: return@withTransaction
        val monthEnd = monthOf(today).end
        val stillDue = if (today == monthEnd) 0L
            else paymentOccurrences(payment, DateRange(today.plusDays(1), monthEnd)).sumOf { it.amount }
        val back = stillDue - db.ledger().totalForPayment(id)
        db.ledger().deleteForPayment(id)
        db.fixedPayments().delete(id)
        giveBackThisWeek(back, today, settings)
    }
}
