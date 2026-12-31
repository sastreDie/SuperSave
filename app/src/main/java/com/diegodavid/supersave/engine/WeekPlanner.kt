package com.diegodavid.supersave.engine

import com.diegodavid.supersave.data.FixedPayment
import com.diegodavid.supersave.data.RecurringIncome
import com.diegodavid.supersave.data.Schedule
import java.time.LocalDate

// Glue between the money formulas and the data. Written by Claude at Diego's request.
// Pure functions (no database), so they're tested in WeekPlannerTest.

/**
 * The budget a segment gets when it freezes at its start (D3, D20).
 * [balanceBefore] and [savedBefore] only include ledger entries dated before
 * segment.start, so money received on or after that day waits for the next segment (D4).
 */
fun freezeSegmentBudget(
    segment: DateRange,
    balanceBefore: Long,
    savedBefore: Long,
    payments: List<FixedPayment>,
    monthlySavingsGoal: Long,
    // D36: the part of money already received that belongs to later days. It's not part
    // of the base; each segment gets its own days' share of it instead (releasedIn).
    pendingBefore: Long = 0L,
): Long {
    val free = freeMoney(
        spendable = balanceBefore - savedBefore - pendingBefore,
        upcomingPayments = paymentsDueIn(payments, restOfMonth(segment.start)),
        savingsGoal = monthlySavingsGoal,
    )
    return segmentBudget(free, segment.days, daysLeftInMonth(segment.start))
}

/**
 * The dates on which a recurring income or fixed payment has come due, from its
 * anchorDate up to [today] included (D15). [stoppedOn] is cancelledOn / endedOn:
 * nothing counts from that day on. The repository writes one ledger row per date.
 * For payments use paymentsDueBy, which also knows when a split ends (D38).
 */
fun dueDates(schedule: Schedule, stoppedOn: LocalDate?, today: LocalDate): List<LocalDate> {
    if (schedule.anchorDate > today) return emptyList()
    return occurrencesIn(schedule, DateRange(schedule.anchorDate, today))
        .filter { stoppedOn == null || it < stoppedOn }
}

/** "Pay day this week!" (D13): an active recurring income falls inside [week]. */
fun paydayIn(incomes: List<RecurringIncome>, week: DateRange): Boolean =
    incomes.any { income ->
        occurrencesIn(income.schedule, week).any { date ->
            val ended = income.endedOn
            ended == null || date < ended
        }
    }

/** Names of the fixed payments due inside [week] (D13), e.g. ["Claude"]. */
fun paymentNamesDueIn(payments: List<FixedPayment>, week: DateRange): List<String> =
    payments.filter { paymentsDueIn(listOf(it), week).isNotEmpty() }.map { it.name }

/** Everything a screen or the widget needs to show this week. budget − spent − spreadCosts = left (D41). */
data class WeekSummary(
    val week: DateRange,
    /**
     * Sum of the segments that have started, before spread costs. A split week grows on
     * the 1st (D20). A part in a month that already closed only counts what was used (D33).
     */
    val budget: Long,
    /**
     * How much [budget] changed since the week started: balance corrections and monthly
     * costs added or changed (D18, D38). Already part of [budget]; negative = it shrank.
     */
    val changes: Long,
    /** Expenses this week, without the spread ones and without what savings paid. */
    val spent: Long,
    /** This week's part of costs spread over 30 days (D39), as a positive number. */
    val spreadCosts: Long,
    val left: Long,
    /** What savings paid of this week's expenses (D40). Not in the sum above. */
    val paidFromSavings: Long,
    /**
     * How much of the budget comes from what last week left over (positive) or overspent
     * (negative), spread over the rest of the month (D5). null when unknown, and in the
     * first week of a month, which starts from zero (D33).
     */
    val fromLastWeek: Long?,
    val payday: Boolean,
    val paymentsDue: List<String>,
)
