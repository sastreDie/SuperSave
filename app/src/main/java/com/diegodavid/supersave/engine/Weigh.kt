package com.diegodavid.supersave.engine

import java.time.LocalDate

// Weigh the payment (D29, D39, D40).
// "What happens if I pay this?", computed without saving anything.

/**
 * How a cost fits this week. TIGHT (D39): it fits, but less than 20% of the week's budget
 * would be left. A budget of zero or less has nothing left to spend, so any cost is OVER.
 */
enum class WeighLevel { FITS, TIGHT, OVER }

/** What happens if the cost is spread over 30 days instead (D39). Cents. */
data class SpreadOption(
    /** This week's part of the cost. */
    val thisWeek: Long,
    val leftThisWeek: Long,
    /** Left this month: only this month's days of the cost are taken from it. */
    val leftThisMonth: Long,
    /** About how much each full week pays, rounded down (D26). */
    val perWeek: Long,
    /** The last of the 30 days. */
    val lastDay: LocalDate,
)

/** What happens if savings pay for it, the last resort (D40). Cents. */
data class SavingsOption(
    /** What savings pay: the whole cost, or everything there is. */
    val covered: Long,
    /** The rest, which counts in this week. */
    val uncovered: Long,
    val leftThisWeek: Long,
    val leftThisMonth: Long,
    val savedAfter: Long,
)

/** The answer to "what if I pay [amount] now?". All amounts in cents. */
data class Weighing(
    val amount: Long,
    /** Left this week after paying. Negative if it doesn't fit. */
    val leftAfter: Long,
    /** Left this month after paying. */
    val leftThisMonthAfter: Long,
    /** The part that doesn't fit in this week's budget (0 if it fits). */
    val overspend: Long,
    /**
     * How much lower each later week of the month gets, because the overspend is
     * spread over them (D5). null when there are no days left in the month after this week.
     */
    val perWeekLater: Long?,
    /** How much of this month's savings goal it would use (0 if none). D25. */
    val savingsDip: Long,
    val level: WeighLevel,
    /** Offered when it's TIGHT or OVER, else null. */
    val spread: SpreadOption?,
    /** Offered only when it's OVER and there are savings, else null. */
    val savings: SavingsOption?,
) {
    val fitsThisWeek: Boolean get() = overspend == 0L
}

/** Savings pay the whole cost if they can, never more than the bucket has (D40). */
fun coveredBySavings(amount: Long, saved: Long): Long = minOf(amount, saved.coerceAtLeast(0L))

/**
 * What savings pay after the cost is changed from [oldAmount] to [newAmount] (D34, D40).
 * A cheaper cost gives money back to savings only once the rest is covered; a more
 * expensive one takes the difference from [saved], the bucket now, as far as it goes.
 */
fun coveredAfterEdit(oldAmount: Long, oldCovered: Long, newAmount: Long, saved: Long): Long =
    if (newAmount <= oldAmount) minOf(newAmount, oldCovered)
    else oldCovered + coveredBySavings(newAmount - oldAmount, saved)

/**
 * [weekBudget] and [leftThisWeek]: the numbers on the home screen right now.
 * [freeMoneyNow]: spendable money minus payments still due this month (after today)
 *   minus the savings goal. It already contains what's left this week.
 * [saved]: the savings bucket.
 * [date]: the day of the cost, in [segment], the current part of the week (D17).
 *
 * The payment itself is never rounded: it's taken to the exact cent. The per-week
 * estimates round DOWN like every other division in the app (D26).
 */
fun weighPayment(
    amount: Long,
    weekBudget: Long,
    leftThisWeek: Long,
    freeMoneyNow: Long,
    saved: Long,
    date: LocalDate,
    segment: DateRange,
): Weighing {
    require(amount > 0) { "a payment must cost something" }
    require(date in segment) { "only a cost in the current part of the week can be weighed" }
    val monthEnd = restOfMonth(segment.start).end
    val daysAfterThisWeek = monthEnd.dayOfMonth - segment.end.dayOfMonth

    val leftAfter = leftThisWeek - amount
    val overspend = (amount - leftThisWeek.coerceAtLeast(0)).coerceAtLeast(0)
    val perWeekLater = if (overspend > 0 && daysAfterThisWeek > 0) {
        // Spread over the days left; a "week" is 7 days, or fewer if the month ends sooner.
        Math.floorDiv(overspend * minOf(7, daysAfterThisWeek), daysAfterThisWeek.toLong())
    } else null
    // Free money is what's left once bills and the goal are set aside. Paying more than
    // that has to come out of the goal. If free money is already negative, all of it does.
    val savingsDip = (amount - freeMoneyNow.coerceAtLeast(0)).coerceAtLeast(0)

    val level = when {
        overspend > 0 -> WeighLevel.OVER
        leftAfter * 5 < weekBudget -> WeighLevel.TIGHT   // under 20%, without dividing
        else -> WeighLevel.FITS
    }
    val spread = if (level == WeighLevel.FITS) null else {
        val cost = MoneyIn(date, -amount)
        val thisWeek = -releasedIn(cost, segment)
        SpreadOption(
            thisWeek = thisWeek,
            leftThisWeek = leftThisWeek - thisWeek,
            leftThisMonth = freeMoneyNow + releasedIn(cost, DateRange(date, monthEnd)),
            perWeek = Math.floorDiv(amount * 7, SPREAD_DAYS.toLong()),
            lastDay = lastSpreadDay(date),
        )
    }
    val savings = if (level != WeighLevel.OVER || saved <= 0) null else {
        val covered = coveredBySavings(amount, saved)
        val uncovered = amount - covered
        SavingsOption(covered, uncovered, leftThisWeek - uncovered, freeMoneyNow - uncovered, saved - covered)
    }
    return Weighing(
        amount, leftAfter, freeMoneyNow - amount, overspend, perWeekLater, savingsDip, level, spread, savings,
    )
}

/**
 * Left this month after paying [amount] on a day of this month before the current part of
 * the week. That week is over, so only the month feels it (D35).
 */
fun leftThisMonthAfterPastCost(amount: Long, freeMoneyNow: Long): Long {
    require(amount > 0) { "a payment must cost something" }
    return freeMoneyNow - amount
}
