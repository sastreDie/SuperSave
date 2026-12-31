package com.diegodavid.supersave.engine

import com.diegodavid.supersave.data.FixedPayment
import com.diegodavid.supersave.data.Schedule
import com.diegodavid.supersave.data.ScheduleType
import java.time.LocalDate
import java.time.YearMonth

// Monthly costs (D38): a set amount every month, or a total split over N months.
// Pure functions. Everything that asks "how much is due when?" goes through
// paymentOccurrences, so a split ends, and pays its leftover cents, the same everywhere.

/** The two versions of a monthly cost on the expense screen (D38). Amounts in cents. */
sealed interface MonthlyPlan {
    /** A set amount every month until it's stopped. */
    data class EveryMonth(val amount: Long) : MonthlyPlan {
        init { require(amount > 0) { "a cost must cost something" } }
    }

    /** [total] divided over [months] monthly payments; it ends by itself. */
    data class Split(val total: Long, val months: Int) : MonthlyPlan {
        init {
            require(total > 0) { "a cost must cost something" }
            require(months > 0) { "at least one payment" }
        }
    }
}

/** "Payment [number] of [of]" in a split. */
data class Installment(val number: Int, val of: Int)

/** One time a fixed payment is due. [installment] is null when it's open-ended. */
data class PaymentOccurrence(val date: LocalDate, val amount: Long, val installment: Installment?)

/**
 * Payment [number] (1..[of]) of [total]: total ÷ N rounded down (D26); the last one takes
 * the leftover cents, so they add up exactly. $100 over 3 months: 33.33, 33.33, 33.34.
 */
fun installmentAmount(total: Long, number: Int, of: Int): Long {
    require(number in 1..of)
    val regular = Math.floorDiv(total, of.toLong())
    return if (number < of) regular else total - regular * (of - 1)
}

/** The row to store for [plan], paid on [firstDate]'s day of every month from then on. */
fun monthlyPayment(name: String, plan: MonthlyPlan, firstDate: LocalDate): FixedPayment {
    val schedule = Schedule(ScheduleType.DAY_OF_MONTH, anchorDate = firstDate, dayOfMonth = firstDate.dayOfMonth)
    return when (plan) {
        is MonthlyPlan.EveryMonth -> FixedPayment(name = name, amount = plan.amount, schedule = schedule)
        is MonthlyPlan.Split -> FixedPayment(
            name = name,
            amount = installmentAmount(plan.total, 1, plan.months),
            schedule = schedule,
            totalAmount = plan.total,
            installments = plan.months,
        )
    }
}

/** Every date of [payment] in [range] with its amount, whether or not it was cancelled. */
private fun scheduled(payment: FixedPayment, range: DateRange): List<PaymentOccurrence> {
    val total = payment.totalAmount
    val of = payment.installments
    if (total == null || of == null) {
        return occurrencesIn(payment.schedule, range).map { PaymentOccurrence(it, payment.amount, null) }
    }
    // A split counts its payments from the start of the schedule, wherever [range] begins.
    return occurrencesIn(payment.schedule, DateRange(payment.schedule.anchorDate, range.end))
        .take(of)
        .mapIndexed { i, date -> PaymentOccurrence(date, installmentAmount(total, i + 1, of), Installment(i + 1, of)) }
        .filter { it.date in range }
}

/**
 * Every time [payment] is due in [range]. Nothing from its cancelledOn date on (D15), and
 * nothing after a split's last payment (D38).
 */
fun paymentOccurrences(payment: FixedPayment, range: DateRange): List<PaymentOccurrence> {
    val cancelled = payment.cancelledOn
    return scheduled(payment, range).filter { cancelled == null || it.date < cancelled }
}

/** Everything [payment] should have deducted from its first date up to [today] (D15, D30). */
fun paymentsDueBy(payment: FixedPayment, today: LocalDate): List<PaymentOccurrence> =
    paymentOccurrences(payment, DateRange(payment.schedule.anchorDate, today))

/** Which payment of a split was made on [date], or null. A later cancellation doesn't change it. */
fun installmentOn(payment: FixedPayment, date: LocalDate): Installment? =
    scheduled(payment, DateRange(date, date)).firstOrNull()?.installment

/** The date of a split's last payment. null when it's open-ended. */
fun lastPaymentDate(payment: FixedPayment): LocalDate? {
    val of = payment.installments ?: return null
    val anchor = payment.schedule.anchorDate
    val first = occurrencesIn(payment.schedule, DateRange(anchor, anchor.plusMonths(1))).firstOrNull() ?: return null
    // Splits are paid once a month, so the last one is N − 1 months after the first.
    val month = YearMonth.from(first).plusMonths(of - 1L)
    return occurrencesIn(payment.schedule, DateRange(month.atDay(1), month.atEndOfMonth())).firstOrNull()
}

/** How far along a split is (D38). */
data class SplitProgress(
    val paid: Int,
    val of: Int,
    /** Still to pay after the [paid] ones, as planned (amounts edited in the log don't change it). */
    val remaining: Long,
    val lastDate: LocalDate?,
) {
    /** Paid off: nothing more is expected. */
    val finished: Boolean get() = paid >= of
}

/** null when [payment] is open-ended. */
fun splitProgress(payment: FixedPayment, today: LocalDate): SplitProgress? {
    val total = payment.totalAmount ?: return null
    val of = payment.installments ?: return null
    val made = paymentsDueBy(payment, today)
    return SplitProgress(made.size, of, total - made.sumOf { it.amount }, lastPaymentDate(payment))
}

/**
 * What [payment] costs in a typical month, to add different schedules together: twice for a
 * quincena, amount × 30 ÷ N for "every N days" (rounded down, D26), the amount for the rest.
 * 0 when nothing more is expected after [today]: cancelled, or a split already paid off.
 */
fun monthlyEquivalent(payment: FixedPayment, today: LocalDate): Long {
    if (payment.cancelledOn != null || splitProgress(payment, today)?.finished == true) return 0L
    return when (payment.schedule.type) {
        ScheduleType.BIWEEKLY -> payment.amount * 2
        ScheduleType.EVERY_N_DAYS -> {
            val n = payment.schedule.everyNDays ?: return 0L
            if (n > 0) Math.floorDiv(payment.amount * 30, n.toLong()) else 0L
        }
        else -> payment.amount
    }
}

/** The answer to "what if I take on this monthly cost?" (D38). Nothing is saved. Cents. */
data class MonthlyWeighing(
    val plan: MonthlyPlan,
    val firstDate: LocalDate,
    /** The regular payment. */
    val perPayment: Long,
    /** A split's last payment when the leftover cents make it different, else null. */
    val lastPayment: Long?,
    /** A split's last payment date; null for every month. */
    val lastDate: LocalDate?,
    /** What it takes from this month: 0 when the first payment is next month. */
    val dueThisMonth: Long,
    /** Left this week once it's registered. */
    val leftThisWeek: Long,
    /** Left this month once it's registered. */
    val leftThisMonth: Long,
    /** Roughly how much less each week gets while it lasts: payment × 7 ÷ 30. */
    val lessPerWeek: Long,
    /** All monthly costs together, this one included (see monthlyEquivalent). */
    val monthlyTotal: Long,
)

/** What [payment] takes from [today]'s month, today included. */
fun dueInRestOfMonth(payment: FixedPayment, today: LocalDate): Long =
    paymentOccurrences(payment, restOfMonth(today)).sumOf { it.amount }

/**
 * [leftThisWeek] and [freeMoneyNow] are today's numbers, without the new cost.
 * [segment] is the part of the week today is in, [others] the monthly costs there already are.
 */
fun weighMonthlyCost(
    plan: MonthlyPlan,
    firstDate: LocalDate,
    leftThisWeek: Long,
    freeMoneyNow: Long,
    others: List<FixedPayment>,
    segment: DateRange,
    today: LocalDate,
): MonthlyWeighing {
    val payment = monthlyPayment("", plan, firstDate)
    val due = dueInRestOfMonth(payment, today)
    val last = (plan as? MonthlyPlan.Split)?.let { installmentAmount(it.total, it.months, it.months) }
    return MonthlyWeighing(
        plan = plan,
        firstDate = firstDate,
        perPayment = payment.amount,
        lastPayment = last?.takeIf { it != payment.amount },
        lastDate = lastPaymentDate(payment),
        dueThisMonth = due,
        // The same share addMonthlyCost takes from the frozen budget.
        leftThisWeek = leftThisWeek + changeForSegment(-due, segment, today),
        leftThisMonth = freeMoneyNow - due,
        lessPerWeek = Math.floorDiv(payment.amount * 7, 30L),
        monthlyTotal = others.sumOf { monthlyEquivalent(it, today) } + payment.amount,
    )
}
