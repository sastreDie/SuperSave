package com.diegodavid.supersave.data

import androidx.room.withTransaction
import com.diegodavid.supersave.AppClock
import com.diegodavid.supersave.engine.MonthlyPlan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/**
 * TEMPORARY: fake data for the debug buttons. It lives the last two or three months one day
 * at a time through BudgetRepository, as a person would, so budgets, month closes and
 * savings are what the app itself would have calculated, whatever day today is.
 */
object TestData {
    /** Wipes every table. Blocking call, so it runs on a background (IO) thread. */
    suspend fun clear(db: SuperSaveDatabase) = withContext(Dispatchers.IO) { db.clearAllTables() }

    suspend fun load(db: SuperSaveDatabase, today: LocalDate = AppClock.today()) {
        clear(db)
        // One transaction: screens and widgets see it all at once, when it's done.
        db.withTransaction { live(BudgetRepository(db), today) }
    }

    /** $20,000 a month in two paychecks, about $6,800 in monthly costs and a $2,000 goal. */
    private suspend fun live(repository: BudgetRepository, today: LocalDate) {
        val start = YearMonth.from(today).minusMonths(2).atDay(1)
        fun monthly(day: Int) = Schedule(ScheduleType.DAY_OF_MONTH, start, dayOfMonth = day)
        repository.completeSetup(
            SetupData(
                weekStart = DayOfWeek.MONDAY,
                startingBalance = 1_300_000L,
                startingSavings = 400_000L,
                incomes = listOf(RecurringIncome(name = "Salary", amount = 1_000_000L, schedule = Schedule(ScheduleType.BIWEEKLY, start))),
                payments = listOf(
                    FixedPayment(name = "Rent", amount = 450_000L, schedule = Schedule(ScheduleType.START_OF_MONTH, start)),
                    FixedPayment(name = "Internet", amount = 50_000L, schedule = monthly(28)),
                ),
                monthlySavingsGoal = 200_000L,
                defaultReviewChoice = ReviewChoice.KEEP,
            ),
            start,
        )

        val spreadOn = today.minusDays(9)
        val emergencyOn = today.minusDays(16)
        var day = start
        while (day <= today) {
            repository.currentWeek(day)
            when (day) {
                start.plusDays(1) -> {
                    repository.addMonthlyCost("Claude", MonthlyPlan.EveryMonth(39_900L), start.withDayOfMonth(10), day)
                    // 12 payments of $583.33, the last one $583.37.
                    repository.addMonthlyCost("New phone", MonthlyPlan.Split(700_000L, 12), start.withDayOfMonth(5), day)
                    repository.addMonthlyCost("Laptop", MonthlyPlan.Split(500_000L, 6), start.withDayOfMonth(20), day)
                }
                spreadOn -> repository.addExpense(day, 120_000L, "Car repair", ExpensePlan.SPREAD, day)
                emergencyOn -> repository.addExpense(day, 90_000L, "Dentist", ExpensePlan.FROM_SAVINGS, day)
            }
            if (day.dayOfMonth == 6 && day > start.plusMonths(1)) {
                repository.reviewMonth(YearMonth.from(day).minusMonths(1), keep = true, today = day)
            }
            spendingOn(day)?.let { (amount, note) -> repository.addExpense(day, amount, note, today = day) }
            day = day.plusDays(1)
        }
    }

    /** An ordinary week: about $1,500, with groceries on Saturday. */
    private fun spendingOn(day: LocalDate): Pair<Long, String>? = when (day.dayOfWeek) {
        DayOfWeek.MONDAY -> 9_500L to "Coffee"
        DayOfWeek.TUESDAY -> 14_000L to "Uber"
        DayOfWeek.WEDNESDAY -> null
        DayOfWeek.THURSDAY -> 21_000L to "Tacos"
        DayOfWeek.FRIDAY -> 32_000L to "Movies"
        DayOfWeek.SATURDAY -> 58_000L to "Groceries"
        DayOfWeek.SUNDAY -> 15_500L to "Lunch"
    }
}
