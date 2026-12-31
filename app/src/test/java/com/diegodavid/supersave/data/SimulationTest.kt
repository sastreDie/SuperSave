package com.diegodavid.supersave.data

import com.diegodavid.supersave.engine.DateRange
import com.diegodavid.supersave.engine.MoneyIn
import com.diegodavid.supersave.engine.MonthlyPlan
import com.diegodavid.supersave.engine.monthCloseTransfer
import com.diegodavid.supersave.engine.releasedIn
import com.diegodavid.supersave.engine.startOfWeek
import com.diegodavid.supersave.engine.weekSegments
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import kotlin.random.Random

/**
 * Lives 100 days with random costs, incomes, edits and month closes, and after every single
 * action checks that the breakdowns add up (D41) and that no cent appears or disappears
 * between the balance, savings and the budgets. The seeds are fixed, so a failure repeats.
 */
class SimulationTest : RoomTest() {
    @Test fun seed1_keepIt() = live(1, ReviewChoice.KEEP)
    @Test fun seed2_spendIt() = live(2, ReviewChoice.SPEND)
    @Test fun seed3_skippingDays() = live(3, ReviewChoice.KEEP, skipDays = true)
    @Test fun seed4_tightMoney() = live(4, ReviewChoice.SPEND, salary = 250_000L)

    private val HomeData.spendable get() = balance - saved

    private fun live(seed: Int, choice: ReviewChoice, skipDays: Boolean = false, salary: Long = 700_000L) = test {
        val random = Random(seed)
        val db = newDb()
        val start = LocalDate.of(2026, 10, 14)
        val r = setUp(
            db, start, spending = 500_000L, savings = 150_000L, goal = 120_001L, choice = choice,
            incomes = listOf(RecurringIncome(name = "Salary", amount = salary, schedule = Schedule(ScheduleType.BIWEEKLY, start.plusDays(1)))),
            payments = listOf(FixedPayment(name = "Rent", amount = 300_007L, schedule = Schedule(ScheduleType.START_OF_MONTH, start.plusDays(1)))),
        )
        var closes = 0
        val done = mutableSetOf<Int>()
        // The whole ledger, to work out what should have happened without the repository's queries.
        suspend fun rows(until: LocalDate) = db.ledger().activityBetween(start.minusDays(30), until) +
            db.ledger().savingsHalvesBetween(start.minusDays(30), until)

        var home = check(r, db, start)
        var before = start
        var day = start
        repeat(100) {
            day = day.plusDays(1)
            val lastOfMonth = day.dayOfMonth == day.lengthOfMonth()
            // Always open on the last day, to compare it with the close.
            if (skipDays && !lastOfMonth && random.nextInt(3) == 0) return@repeat

            // ----- A new day: only scheduled money moves -----
            val now = check(r, db, day)
            val ledger = rows(day)
            val income = ledger.filter { it.date > before && it.incomeId != null }
            val payments = ledger.filter { it.date > before && it.paymentId != null }
            assertEquals(home.balance + (income + payments).sumOf { it.amount }, now.balance)
            val month = YearMonth.from(day)
            val monthDays = DateRange(month.atDay(1), month.atEndOfMonth())
            fun share(row: LedgerEntry) = releasedIn(MoneyIn(row.date, if (row.type == EntryType.SAVINGS_TRANSFER) -row.amount else row.amount), monthDays)
            if (month == YearMonth.from(before)) {
                assertEquals(home.month.total + income.sumOf(::share), now.month.total)
                assertEquals(home.saved, now.saved)
            } else {
                closes++
                val review = db.monthReviews().get(YearMonth.from(before))!!
                val transfer = monthCloseTransfer(review.savingsGoal, review.surplus, review.kept)
                // What was left on the last evening is what the close worked with.
                assertEquals(home.week.left, review.surplus)
                assertEquals(home.saved + transfer, now.saved)
                // Everything that wasn't saved is still there: last month's money that's left,
                // plus the days of this month in everything that was spread.
                val halves = ledger.mapNotNull { it.linkedEntryId }.toSet()
                val incoming = ledger.filter {
                    it.id !in halves && it.linkedEntryId == null &&
                        (it.type == EntryType.INCOME || it.type == EntryType.STARTING_MONEY ||
                            it.type == EntryType.SAVINGS_TRANSFER && it.amount < 0)
                }
                assertEquals(home.leftThisMonth + review.savingsGoal - transfer + incoming.sumOf(::share), now.month.total)
            }
            // The month's last part gets all of what's left: week and month are the same number.
            val segment = weekSegments(startOfWeek(day, DayOfWeek.MONDAY)).first { day in it }
            val lastPart = segment.end == monthDays.end
            if (lastPart && before < segment.start) assertEquals(now.leftThisMonth, now.week.left)
            home = now

            // ----- What the user does today -----
            repeat(random.nextInt(4)) {
                val old = home
                val kind = random.nextInt(16)
                done += kind
                val amount = random.nextLong(1, 60_000)
                // Earlier days of this month (D35), from the day it was set up.
                val firstDay = maxOf(monthDays.start, start)
                val date = if (random.nextBoolean()) day else firstDay.plusDays(random.nextLong(0, day.toEpochDay() - firstDay.toEpochDay() + 1))
                /** Costs don't change this month's money, only the line it's in. */
                var sameTotal = true
                var balance = 0L
                var touches = day
                when (kind) {
                    0, 1, 2 -> { r.addExpense(date, amount, today = day); balance = -amount; touches = date }
                    3, 4 -> { r.addExpense(date, amount * 5, plan = ExpensePlan.SPREAD, today = day); balance = -amount * 5; touches = date }
                    5, 6 -> {
                        r.addExpense(date, amount * 4, plan = ExpensePlan.FROM_SAVINGS, today = day); balance = -amount * 4; touches = date
                        assertEquals(maxOf(0L, old.saved - amount * 4), r.home(day)!!.saved)
                    }
                    7 -> {
                        val plan = if (random.nextBoolean()) MonthlyPlan.EveryMonth(amount) else MonthlyPlan.Split(amount * 3, random.nextInt(1, 5))
                        val first = day.plusDays(random.nextLong(0, 35))
                        val w = r.weighMonthly(plan, first, day)!!
                        r.addMonthlyCost("Cost $day", plan, first, day)
                        if (first == day) balance = -r.home(day)!!.month.monthlyCosts.last { it.name == "Cost $day" && it.date == day }.amount
                        r.home(day)!!.let { assertEquals(w.leftThisWeek to w.leftThisMonth, it.week.left to it.leftThisMonth) }
                    }
                    8 -> { r.addExtraMoney(amount, null, save = true, today = day); balance = amount }
                    9 -> { r.addExtraMoney(amount, null, save = false, today = day); balance = amount; sameTotal = false }
                    10 -> { balance = amount - 30_000; r.correctBalance(old.balance + balance, day); sameTotal = false }
                    11, 12 -> {
                        // Change or remove one of this month's expenses.
                        val e = rows(day).filter { it.type == EntryType.EXPENSE && it.date >= monthDays.start }.randomOrNull(random) ?: return@repeat
                        touches = e.date
                        if (kind == 11) { r.updateEntry(e.id, amount, null, day); balance = -amount - e.amount }
                        else { r.removeEntry(e.id, day); balance = -e.amount }
                    }
                    13 -> {
                        val review = old.pendingReview ?: return@repeat
                        r.reviewMonth(review.month, random.nextBoolean(), day); sameTotal = false
                    }
                    14 -> {
                        // "It was less this time", or it didn't happen at all.
                        val e = rows(day).filter { it.type == EntryType.FIXED_PAYMENT && it.date >= monthDays.start }.randomOrNull(random) ?: return@repeat
                        val paid = if (random.nextBoolean()) 0L else amount
                        r.updateEntry(e.id, paid, null, day); balance = -paid - e.amount
                    }
                    15 -> {
                        val cost = r.monthlyCosts(day).randomOrNull(random) ?: return@repeat
                        val paid = db.ledger().totalForPayment(cost.payment.id)
                        sameTotal = rows(day).none { it.paymentId == cost.payment.id && it.date < monthDays.start }
                        r.deletePayment(cost.payment.id, day); balance = -paid
                    }
                }
                home = check(r, db, day)
                assertEquals("balance after $kind on $day", old.balance + balance, home.balance)
                if (sameTotal) assertEquals("total after $kind on $day", old.month.total, home.month.total)
                assertTrue("savings after $kind on $day", home.saved >= 0)
                // In the last part, whatever isn't dated before it moves both numbers the same.
                if (lastPart && touches >= segment.start) {
                    assertEquals("last part, $kind on $day", old.leftThisMonth - old.week.left, home.leftThisMonth - home.week.left)
                }
            }
            before = day
        }
        assertEquals(3, closes)
        assertEquals("every kind of action happened", 16, done.size)
    }

    /** The identities that must hold at any moment (D41). */
    private suspend fun check(r: BudgetRepository, db: SuperSaveDatabase, day: LocalDate): HomeData {
        val h = r.home(day)!!
        val w = h.week
        assertEquals("week on $day", w.left, w.budget - w.spent - w.spreadCosts)
        assertEquals("spread costs this week on $day", w.spreadCosts, h.spreadCosts.sumOf { it.thisWeek })
        val m = h.month
        assertEquals("month on $day", m.total, m.monthlyCostsPaid + m.monthlyCostsDue + m.savingsGoal + m.spent + m.spreadCosts + m.left)
        assertEquals(h.leftThisMonth, m.left)
        assertEquals("spread costs this month on $day", m.spreadCosts, h.spreadCosts.sumOf { it.thisMonth })
        assertEquals(m.monthlyCostsPaid, m.monthlyCosts.filter { it.paid }.sumOf { it.amount })
        assertEquals(m.monthlyCostsDue, m.monthlyCosts.filter { !it.paid }.sumOf { it.amount })
        // Reading again changes nothing.
        assertEquals(h, r.home(day))
        // Savings are only what was moved there; the balance is everything else.
        val all = db.ledger().activityBetween(LocalDate.MIN.withYear(2000), day) + db.ledger().savingsHalvesBetween(LocalDate.of(2000, 1, 1), day)
        val (transfers, moves) = all.partition { it.type == EntryType.SAVINGS_TRANSFER }
        assertEquals(h.saved, transfers.sumOf { it.amount })
        assertEquals(h.balance, moves.sumOf { it.amount })
        return h
    }
}
