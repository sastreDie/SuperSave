package com.diegodavid.supersave.data

import com.diegodavid.supersave.AppClock
import com.diegodavid.supersave.engine.leftThisMonthAfterPastCost
import com.diegodavid.supersave.engine.Installment
import com.diegodavid.supersave.engine.MonthlyPlan
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/**
 * Monthly, spread and savings-covered costs through the repository (D38-D41). Set up on
 * Tue Dec 1, 2026 with $3,000: $100 a day. Weeks: Dec 1-6, 7-13, 14-20, 21-27, 28-31.
 */
class RepositoryTest : RoomTest() {
    private fun dec(day: Int) = LocalDate.of(2026, 12, day)
    private fun jan(day: Int) = LocalDate.of(2027, 1, day)
    private val spending = 300_000L

    private suspend fun BudgetRepository.at(day: LocalDate) = home(day)!!

    // ---- Spread costs (D39) ----

    @Test
    fun spread_acrossMonthEnd_eachMonthPaysItsDays() = test {
        // Two identical lives, one with a $1,500 cost on Dec 25 ($50 a day).
        val plain = setUp(newDb(), dec(1), spending, goal = 50_000L)
        val withCost = setUp(newDb(), dec(1), spending, goal = 50_000L)
        for (day in listOf(1, 7, 14, 21, 25)) { plain.at(dec(day)); withCost.at(dec(day)) }
        val option = withCost.weigh(150_000L, dec(25))!!.spread!!
        withCost.addExpense(dec(25), 150_000L, "Bike", ExpensePlan.SPREAD, dec(25))

        val now = withCost.at(dec(25))
        assertEquals(15_000L, now.week.spreadCosts)
        assertEquals(0L, now.week.spent)
        assertEquals(option.leftThisWeek, now.week.left)
        assertEquals(option.leftThisMonth, now.leftThisMonth)
        assertEquals(plain.at(dec(25)).leftThisMonth - 35_000L, now.leftThisMonth)
        assertEquals(plain.at(dec(25)).balance - 150_000L, now.balance)   // the money leaves at once

        for (day in listOf(28, 31)) { plain.at(dec(day)); withCost.at(dec(day)) }
        // December closes: only its 7 days ($350) are missing from savings, not the $1,500.
        assertEquals(plain.at(jan(1)).saved - 35_000L, withCost.at(jan(1)).saved)
        // January pays the other 23 days, once.
        val january = withCost.at(jan(1))
        assertEquals(115_000L, january.month.spreadCosts)
        assertEquals(plain.at(jan(1)).leftThisMonth - 115_000L, january.leftThisMonth)
        assertEquals(jan(23), january.spreadCosts.single().lastDay)

        for (day in listOf(4, 11, 18, 25, 31)) { plain.at(jan(day)); withCost.at(jan(day)) }
        assertTrue(withCost.at(jan(31)).spreadCosts.single().run { !running && thisMonth == 115_000L && thisWeek == 0L })
        assertEquals(plain.at(jan(31)).leftThisMonth - 115_000L, withCost.at(jan(31)).leftThisMonth)
        val feb = LocalDate.of(2027, 2, 1)
        assertTrue(withCost.at(feb).spreadCosts.isEmpty())
        assertEquals(plain.at(feb).balance - 150_000L, withCost.at(feb).balance)
    }

    /** The month left shown before recording a cost from an earlier week is what it becomes (D43). */
    @Test
    fun pastWeekCost_onlyTheMonthFeelsIt() = test {
        val r = setUp(newDb(), dec(1), spending)
        for (day in listOf(1, 7)) r.at(dec(day))
        val before = r.at(dec(15))
        assertEquals(null, r.weigh(40_000L, dec(15), dec(8)))
        r.addExpense(dec(8), 40_000L, "Shoes", ExpensePlan.THIS_WEEK, dec(15))
        val after = r.at(dec(15))
        assertEquals(before.week.left, after.week.left)
        assertEquals(leftThisMonthAfterPastCost(40_000L, before.leftThisMonth), after.leftThisMonth)
        assertEquals(before.saved, after.saved)
    }

    @Test
    fun spread_editedAndRemoved() = test {
        val db = newDb()
        val r = setUp(db, dec(1), spending)
        val before = r.at(dec(7))
        r.addExpense(dec(7), 90_000L, "Bike", ExpensePlan.SPREAD, dec(7))
        val item = r.activity(dec(7), 31).first { it.kind == ActivityKind.EXPENSE }
        assertTrue(item.spread)
        assertEquals(before.week.left - 21_000L, r.at(dec(7)).week.left)
        r.updateEntry(item.entry.id, 60_000L, "Used bike", dec(7))
        assertEquals(before.week.left - 14_000L, r.at(dec(7)).week.left)
        r.removeEntry(item.entry.id, dec(7))
        assertEquals(before, r.at(dec(7)))
    }

    @Test
    fun spread_backdated_startsOnItsDate() = test {
        val r = setUp(newDb(), dec(1), spending)
        r.at(dec(1)); r.at(dec(7))
        val before = r.at(dec(14))
        // $1,500 dated Dec 4, recorded on Dec 14: this week pays its 7 days, and the 10 days
        // that passed come out of the rest of the month.
        assertNull(r.weigh(150_000L, dec(14), dec(4)))
        r.addExpense(dec(4), 150_000L, null, ExpensePlan.SPREAD, dec(14))
        val after = r.at(dec(14))
        assertEquals(before.week.left - 35_000L, after.week.left)
        assertEquals(before.leftThisMonth - 28 * 5_000L, after.leftThisMonth)
        assertEquals(before.month.total, after.month.total)
    }

    // ---- Paid from savings (D40) ----

    @Test
    fun savings_coverEditRemove() = test {
        val r = setUp(newDb(), dec(1), spending, savings = 100_000L)
        val before = r.at(dec(2))
        val option = r.weigh(80_000L, dec(2))!!.savings!!
        r.addExpense(dec(2), 80_000L, "Dentist", ExpensePlan.FROM_SAVINGS, dec(2))
        var h = r.at(dec(2))
        assertEquals(option.savedAfter, h.saved)
        assertEquals(before.week.left, h.week.left)
        assertEquals(before.leftThisMonth, h.leftThisMonth)
        assertEquals(before.balance - 80_000L, h.balance)
        assertEquals(80_000L, h.week.paidFromSavings)
        assertEquals(0L, h.week.spent)

        val item = r.activity(dec(2), 31).first { it.kind == ActivityKind.EXPENSE }
        assertEquals(80_000L, item.paidFromSavings)
        assertFalse(item.saved)

        // More than savings can cover: they give everything, the rest counts this week.
        r.updateEntry(item.entry.id, 130_000L, "Dentist", dec(2))
        h = r.at(dec(2))
        assertEquals(0L, h.saved)
        assertEquals(30_000L, h.week.spent)
        assertEquals(before.week.left - 30_000L, h.week.left)
        assertEquals(before.leftThisMonth - 30_000L, h.leftThisMonth)
        assertEquals(before.month.total, h.month.total)

        r.updateEntry(item.entry.id, 40_000L, "Dentist", dec(2))
        assertEquals(60_000L, r.at(dec(2)).saved)
        assertEquals(before.week.left, r.at(dec(2)).week.left)

        r.removeEntry(item.entry.id, dec(2))
        assertEquals(before, r.at(dec(2)))
    }

    @Test
    fun savings_backdated_andEmptyBucket() = test {
        val r = setUp(newDb(), dec(1), spending, savings = 20_000L)
        r.at(dec(1))
        val before = r.at(dec(9))
        r.addExpense(dec(3), 50_000L, null, ExpensePlan.FROM_SAVINGS, dec(9))
        var h = r.at(dec(9))
        assertEquals(0L, h.saved)
        assertEquals(before.week.left, h.week.left)            // another week's cost (D35)
        assertEquals(before.leftThisMonth - 30_000L, h.leftThisMonth)
        // Nothing left: a normal expense.
        assertNull(r.weigh(500_000L, dec(9))!!.savings)
        r.addExpense(dec(9), 10_000L, null, ExpensePlan.FROM_SAVINGS, dec(9))
        h = r.at(dec(9))
        assertEquals(0L, h.saved)
        assertEquals(before.week.left - 10_000L, h.week.left)
        assertEquals(0L, r.activity(dec(9), 5).first().paidFromSavings)
    }

    @Test
    fun savedExtraMoney_removedAfterItWasUsed_neverLeavesSavingsNegative() = test {
        val r = setUp(newDb(), dec(1), spending)
        r.at(dec(28))   // the last week: everything left this month is this week's
        r.addExtraMoney(50_000L, "Gift", save = true, dec(28))
        r.addExpense(dec(28), 50_000L, "Doctor", ExpensePlan.FROM_SAVINGS, dec(28))
        val before = r.at(dec(28))
        val gift = r.activity(dec(28), 31).first { it.kind == ActivityKind.EXTRA_MONEY }
        assertTrue(gift.saved)
        r.removeEntry(gift.entry.id, dec(28))
        val h = r.at(dec(28))
        assertEquals(0L, h.saved)
        assertEquals(before.leftThisMonth - 50_000L, h.leftThisMonth)
        assertEquals(h.leftThisMonth, h.week.left)
    }

    // ---- Monthly costs (D38) ----

    @Test
    fun monthlyCost_doesExactlyWhatWasWeighed_andIsNeverCountedTwice() = test {
        // First payment today, later this week, after this week, and next month.
        for (first in listOf(dec(16), dec(18), dec(30), jan(10))) {
            val plain = setUp(newDb(), dec(1), spending)
            val r = setUp(newDb(), dec(1), spending)
            for (day in listOf(1, 7, 16)) { plain.at(dec(day)); r.at(dec(day)) }
            val before = r.at(dec(16))
            val w = r.weighMonthly(MonthlyPlan.EveryMonth(32_000L), first, dec(16))!!
            r.addMonthlyCost("Gym", MonthlyPlan.EveryMonth(32_000L), first, dec(16))
            val h = r.at(dec(16))
            val due = if (first < jan(1)) 32_000L else 0L
            assertEquals(due, w.dueThisMonth)
            assertEquals(w.leftThisWeek, h.week.left)
            assertEquals(w.leftThisMonth, h.leftThisMonth)
            assertEquals(before.week.left - due * 5 / 16, h.week.left)
            assertEquals(before.month.total, h.month.total)
            assertEquals(due, h.month.monthlyCostsPaid + h.month.monthlyCostsDue)

            // Spending exactly what each week allows, the month ends at zero.
            for ((day, last) in listOf(16 to 20, 21 to 27, 28 to 31)) {
                val left = r.at(dec(day)).week.left
                r.addExpense(dec(day), left, today = dec(day))
                assertEquals(0L, r.at(dec(last)).week.left)
            }
            assertEquals(0L, r.at(dec(31)).leftThisMonth)
            assertEquals(plain.at(dec(31)).month.total, r.at(dec(31)).month.total)
        }
    }

    @Test
    fun split_finishesWithTheLeftoverCents() = test {
        val db = newDb()
        val r = setUp(db, dec(1), spending)
        r.addMonthlyCost("Phone", MonthlyPlan.Split(10_000L, 3), dec(1), dec(1))
        assertEquals(1, r.monthlyCosts(dec(1)).single().split!!.paid)
        for (m in 0L..5L) r.at(dec(1).plusMonths(m))
        val paid = db.ledger().paymentsBetween(dec(1), LocalDate.of(2027, 12, 31))
        assertEquals(listOf(-3_333L, -3_333L, -3_334L), paid.map { it.amount })
        val today = LocalDate.of(2027, 5, 1)
        assertTrue(r.monthlyCosts(today).single().finished)
        assertTrue(r.at(today).month.monthlyCosts.isEmpty())
        assertEquals(
            listOf(Installment(3, 3), Installment(2, 3), Installment(1, 3)),
            r.activity(today, 365).filter { it.kind == ActivityKind.FIXED_PAYMENT }.map { it.installment },
        )
    }

    @Test
    fun split_editingFromSettings_keepsItsTerms() = test {
        val db = newDb()
        val r = setUp(db, dec(1), spending)
        r.addMonthlyCost("Phone", MonthlyPlan.Split(10_000L, 3), dec(1), dec(1))
        val old = db.fixedPayments().all().single()
        // What the settings form sends: a new amount and a schedule restarted today.
        r.updatePayment(old.copy(name = "Pixel", amount = 1L, schedule = old.schedule.copy(anchorDate = jan(15))))
        assertEquals(old.copy(name = "Pixel"), db.fixedPayments().all().single())
    }

    @Test
    fun monthlyCosts_itemized() = test {
        val r = setUp(newDb(), dec(1), spending)
        r.addMonthlyCost("Phone", MonthlyPlan.Split(120_000L, 12), dec(5), dec(1))
        r.addMonthlyCost("Claude", MonthlyPlan.EveryMonth(39_900L), dec(20), dec(1))
        val items = r.at(dec(10)).month.monthlyCosts
        assertEquals(listOf("Phone" to true, "Claude" to false), items.map { it.name to it.paid })
        assertEquals(listOf(Installment(1, 12), null), items.map { it.installment })
        assertEquals(listOf(dec(5), dec(20)), items.map { it.date })
    }

    // ---- From last week (D5, D41) ----

    @Test
    fun fromLastWeek_leftoverOverspendAndUnknown() = test {
        val r = setUp(newDb(), dec(1), spending)
        val first = r.at(dec(1))
        assertNull(first.week.fromLastWeek)          // first week of the month
        // $600 budget, $100 spent: $500 left × 7 ÷ 25 days = $140.
        r.addExpense(dec(2), 10_000L, today = dec(2))
        val second = r.at(dec(7)).week
        assertEquals(14_000L, second.fromLastWeek)
        assertEquals(84_000L, second.budget)         // $700 of its own + $140
        // An expense dated last week, recorded now, doesn't change a frozen week (D3).
        r.addExpense(dec(3), 5_000L, today = dec(8))
        assertEquals(second, r.at(dec(8)).week)
        r.addExpense(dec(8), 84_000L + 18_000L, today = dec(8))
        // $180 over × 7 ÷ 18 = $70.
        assertEquals(-7_000L, r.at(dec(14)).week.fromLastWeek)
        assertNull(r.at(dec(28)).week.fromLastWeek)  // the week before was never opened
    }

    // ---- Month review ----

    @Test
    fun setupMidWeek_doesNotCloseTheMonthBefore() = test {
        // Tue Dec 1: the week started on Mon Nov 30, but there was no November to review.
        val r = setUp(newDb(), dec(1), spending, goal = 100_000L)
        r.at(dec(1))
        assertNull(r.at(dec(2)).pendingReview)
        assertEquals(0L, r.at(dec(2)).saved)
    }

    @Test
    fun review_spendIt_neverTakesMoreThanSavingsHave() = test {
        val r = setUp(newDb(), dec(1), spending)
        r.at(dec(28))
        val saved = r.at(jan(1)).saved
        assertTrue(saved > 0)
        r.addExpense(jan(1), saved - 1_000L, "Hospital", ExpensePlan.FROM_SAVINGS, jan(1))
        r.reviewMonth(YearMonth.of(2026, 12), keep = false, today = jan(1))
        assertEquals(0L, r.at(jan(1)).saved)
    }

    @Test
    fun review_withoutChangingTheChoice_stillUpdatesHome() = test {
        val today = AppClock.today()
        val month = YearMonth.from(today).minusMonths(1)
        val r = setUp(newDb(), month.atDay(1), spending)
        r.at(month.atDay(1))
        val home = r.observeHome()
        withTimeout(10_000) {
            var reviewed = false
            home.first { h ->
                if (!reviewed && h?.pendingReview != null) {
                    reviewed = true
                    r.reviewMonth(month, keep = true, today = today)
                    false
                } else reviewed && h?.pendingReview == null
            }
        }
    }

    // ---- Undoing a monthly cost ----

    @Test
    fun monthlyCost_paymentSetToZero_givesTheWeekItsMoneyBack() = test {
        val r = setUp(newDb(), dec(1), spending)
        val before = r.at(dec(31))
        r.addMonthlyCost("Gym", MonthlyPlan.EveryMonth(20_000L), dec(31), dec(31))
        assertEquals(before.week.left - 20_000L, r.at(dec(31)).week.left)
        assertEquals(-20_000L, r.at(dec(31)).week.changes)
        val row = r.activity(dec(31), 31).first { it.kind == ActivityKind.FIXED_PAYMENT }
        r.updateEntry(row.entry.id, 0L, null, dec(31))
        assertEquals(before.week, r.at(dec(31)).week.copy(paymentsDue = before.week.paymentsDue))
        assertEquals(before.leftThisMonth, r.at(dec(31)).leftThisMonth)
    }

    @Test
    fun monthlyCost_deleted_leavesNoTrace() = test {
        for ((first, plan) in listOf(
            dec(16) to MonthlyPlan.EveryMonth(32_000L),   // already paid
            dec(28) to MonthlyPlan.Split(100_000L, 7),    // still due this month
            jan(5) to MonthlyPlan.EveryMonth(32_000L),    // nothing this month
        )) {
            val r = setUp(newDb(), dec(1), spending)
            val before = r.at(dec(16))
            r.addMonthlyCost("Gym", plan, first, dec(16))
            r.deletePayment(r.monthlyCosts(dec(16)).single().payment.id, dec(16))
            assertEquals(before, r.at(dec(16)))
            assertTrue(r.activity(dec(16), 31).none { it.kind == ActivityKind.FIXED_PAYMENT })
        }
    }

    @Test
    fun setup_savingsAreOneLineInTheLog() = test {
        val r = setUp(newDb(), dec(3), spending, savings = 50_000L)
        val rows = r.activity(dec(3), 31)
        assertEquals(listOf(ActivityKind.STARTING_MONEY, ActivityKind.STARTING_MONEY), rows.map { it.kind })
        assertEquals(50_000L, rows.single { it.saved }.entry.amount)
    }
}
