package com.diegodavid.supersave.engine

import java.time.LocalDate

// Where this month's money goes (D41). The lines always add up to the total.

/** One monthly cost in this month: already paid, or still due. */
data class MonthlyCostItem(
    val paymentId: Long,
    val name: String,
    val date: LocalDate,
    /** Cents, positive. The amount really paid when it was changed in the activity log (D34). */
    val amount: Long,
    val paid: Boolean,
    /** "3 of 12" in a split, else null. */
    val installment: Installment?,
)

/** A cost spread over 30 days (D39) that counts in this week or this month. Cents, positive. */
data class SpreadCost(
    val entryId: Long,
    val note: String?,
    val date: LocalDate,
    val total: Long,
    /** Its part of this week. These add up to WeekSummary.spreadCosts. */
    val thisWeek: Long,
    /** Its part of this month. These add up to MonthBreakdown.spreadCosts. */
    val thisMonth: Long,
    val lastDay: LocalDate,
    /** False when its 30 days ended earlier this week or month. */
    val running: Boolean,
)

/** This month, line by line. All amounts in cents; costs are positive. */
data class MonthBreakdown(
    val monthlyCostsPaid: Long,
    val monthlyCostsDue: Long,
    val savingsGoal: Long,
    /** Expenses this month, without the spread ones and without what savings paid. */
    val spent: Long,
    /** This month's part of spread costs, its days still to come included. */
    val spreadCosts: Long,
    /** The same number as HomeData.leftThisMonth. Can be negative (D25). */
    val left: Long,
    /** What savings paid this month (D40). Not in the total: it isn't this month's money. */
    val paidFromSavings: Long,
    /** The monthly costs one by one, by date. They add up to the first two lines. */
    val monthlyCosts: List<MonthlyCostItem>,
) {
    /** This month's money. Spending moves it between lines; it doesn't change the total. */
    val total: Long get() = monthlyCostsPaid + monthlyCostsDue + savingsGoal + spent + spreadCosts + left

    /** What the month had to spend once monthly costs and the savings goal are set aside, like the week's budget (D43). */
    val spendable: Long get() = spent + spreadCosts + left
}
