package com.diegodavid.supersave.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

// DAOs ("Data Access Objects"): the SQL queries, written by Claude (Nivel 2 plumbing).
// You write an interface with the SQL in @Query; Room generates the code that runs it.
// `suspend` = Room runs the query on a background thread, so the screen never freezes.
// :name in the SQL = the function parameter with that name.
// Dates are stored as ISO text ("2026-11-22"), so < and BETWEEN compare them correctly.

@Dao
interface LedgerDao {
    @Insert
    suspend fun insert(entry: LedgerEntry): Long

    @Insert
    suspend fun insertAll(entries: List<LedgerEntry>)

    /** Account balance from everything dated before [date] (D4: today's money counts next week). */
    @Query("SELECT COALESCE(SUM(amount), 0) FROM ledger WHERE type != 'SAVINGS_TRANSFER' AND date < :date")
    suspend fun balanceBefore(date: LocalDate): Long

    /** Savings bucket before [date] (D24). */
    @Query("SELECT COALESCE(SUM(amount), 0) FROM ledger WHERE type = 'SAVINGS_TRANSFER' AND date < :date")
    suspend fun savedBefore(date: LocalDate): Long

    /**
     * What expenses between two dates (both included) took from the budget, as a positive
     * number. Spread costs aren't here: the budget feels them day by day (D39). The part of
     * an expense that savings paid (its negative linked row, D40) is subtracted.
     */
    @Query(
        "SELECT COALESCE(SUM(CASE WHEN type = 'EXPENSE' THEN -amount ELSE amount END), 0) FROM ledger " +
            "WHERE date BETWEEN :start AND :end AND (" +
            "(type = 'EXPENSE' AND spreadDays IS NULL) " +
            "OR (type = 'SAVINGS_TRANSFER' AND amount < 0 AND linkedEntryId IS NOT NULL))"
    )
    suspend fun spentBetween(start: LocalDate, end: LocalDate): Long

    /** The part of expenses between two dates that savings paid (D40), as a positive number. */
    @Query(
        "SELECT COALESCE(-SUM(amount), 0) FROM ledger " +
            "WHERE type = 'SAVINGS_TRANSFER' AND amount < 0 AND linkedEntryId IS NOT NULL AND date BETWEEN :start AND :end"
    )
    suspend fun paidFromSavingsBetween(start: LocalDate, end: LocalDate): Long

    /** Expenses spread over 30 days (D39), dated between two days. */
    @Query("SELECT * FROM ledger WHERE type = 'EXPENSE' AND spreadDays IS NOT NULL AND date BETWEEN :start AND :end ORDER BY date, id")
    suspend fun spreadCostsBetween(start: LocalDate, end: LocalDate): List<LedgerEntry>

    /** Fixed payments already deducted between two dates, oldest first. */
    @Query("SELECT * FROM ledger WHERE type = 'FIXED_PAYMENT' AND date BETWEEN :start AND :end ORDER BY date, id")
    suspend fun paymentsBetween(start: LocalDate, end: LocalDate): List<LedgerEntry>

    /**
     * The activity log on home: every row between two dates, newest first, except the
     * savings halves of extra money and expenses (they're shown as part of their row).
     */
    @Query("SELECT * FROM ledger WHERE date BETWEEN :start AND :end AND linkedEntryId IS NULL ORDER BY date DESC, id DESC")
    suspend fun activityBetween(start: LocalDate, end: LocalDate): List<LedgerEntry>

    /**
     * The savings halves of other rows: positive for extra money that was saved (D31),
     * negative for the part of an expense that savings paid (D40).
     */
    @Query("SELECT * FROM ledger WHERE linkedEntryId IS NOT NULL AND date BETWEEN :start AND :end")
    suspend fun savingsHalvesBetween(start: LocalDate, end: LocalDate): List<LedgerEntry>

    /** The savings half of row [id], or null. */
    @Query("SELECT * FROM ledger WHERE linkedEntryId = :id LIMIT 1")
    suspend fun savingsHalfOf(id: Long): LedgerEntry?

    @Query("SELECT * FROM ledger WHERE id = :id")
    suspend fun get(id: Long): LedgerEntry?

    @Update
    suspend fun update(entry: LedgerEntry)

    /** Removes a row and its linked savings half, if it has one. */
    @Query("DELETE FROM ledger WHERE id = :id OR linkedEntryId = :id")
    suspend fun deleteWithLinked(id: Long)

    /**
     * Money coming in that's spread over 30 days (D36), dated between two days:
     * incomes that weren't saved, starting money, and money taken back out of savings
     * (negative SAVINGS_TRANSFER rows that aren't the halves of another row).
     */
    @Query(
        "SELECT * FROM ledger WHERE date BETWEEN :start AND :end AND (" +
            "(type IN ('INCOME', 'STARTING_MONEY') " +
            "AND id NOT IN (SELECT linkedEntryId FROM ledger WHERE linkedEntryId IS NOT NULL)) " +
            "OR (type = 'SAVINGS_TRANSFER' AND amount < 0 AND linkedEntryId IS NULL))"
    )
    suspend fun moneyInBetween(start: LocalDate, end: LocalDate): List<LedgerEntry>

    /** Dates a fixed payment was already deducted, so it's never deducted twice. */
    @Query("SELECT date FROM ledger WHERE paymentId = :paymentId")
    suspend fun datesForPayment(paymentId: Long): List<LocalDate>

    /** Everything a fixed payment has deducted so far, as a negative number. */
    @Query("SELECT COALESCE(SUM(amount), 0) FROM ledger WHERE paymentId = :paymentId")
    suspend fun totalForPayment(paymentId: Long): Long

    @Query("DELETE FROM ledger WHERE paymentId = :paymentId")
    suspend fun deleteForPayment(paymentId: Long)

    /** Dates a recurring income was already added. */
    @Query("SELECT date FROM ledger WHERE incomeId = :incomeId")
    suspend fun datesForIncome(incomeId: Long): List<LocalDate>
}

@Dao
interface FixedPaymentDao {
    @Insert
    suspend fun insert(payment: FixedPayment): Long

    @Update
    suspend fun update(payment: FixedPayment)

    /** All of them, cancelled ones too: the engine needs them for past dates. */
    @Query("SELECT * FROM fixed_payments")
    suspend fun all(): List<FixedPayment>

    /** The ones still expected, for the settings screen. */
    @Query("SELECT * FROM fixed_payments WHERE cancelledOn IS NULL ORDER BY name")
    fun observeActive(): Flow<List<FixedPayment>>

    /** D15: stop expecting it from [date] on. The row stays so past deductions keep their link. */
    @Query("UPDATE fixed_payments SET cancelledOn = :date WHERE id = :id")
    suspend fun cancel(id: Long, date: LocalDate)

    /** Only for one added by mistake; [cancel] is the usual way to end one. */
    @Query("DELETE FROM fixed_payments WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface RecurringIncomeDao {
    @Insert
    suspend fun insert(income: RecurringIncome): Long

    @Update
    suspend fun update(income: RecurringIncome)

    @Query("SELECT * FROM recurring_incomes")
    suspend fun all(): List<RecurringIncome>

    @Query("SELECT * FROM recurring_incomes WHERE endedOn IS NULL ORDER BY name")
    fun observeActive(): Flow<List<RecurringIncome>>

    @Query("UPDATE recurring_incomes SET endedOn = :date WHERE id = :id")
    suspend fun end(id: Long, date: LocalDate)
}

@Dao
interface SegmentDao {
    /** IGNORE: a frozen segment is never overwritten by accident (D3). */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(segment: Segment)

    @Query("SELECT * FROM segments WHERE start = :start")
    suspend fun get(start: LocalDate): Segment?

    /** The first week the app ever calculated: month close starts from its month. */
    @Query("SELECT MIN(start) FROM segments")
    suspend fun earliestStart(): LocalDate?

    /** The segment that ends on a day, to see what it left for the next one (D41). */
    @Query("SELECT * FROM segments WHERE `end` = :end ORDER BY start DESC LIMIT 1")
    suspend fun endingOn(end: LocalDate): Segment?

    /** D18: the one way a frozen budget changes: a balance correction, or a new monthly cost (D38). */
    @Query("UPDATE segments SET budget = budget + :delta, changes = changes + :delta WHERE start = :start")
    suspend fun addToBudget(start: LocalDate, delta: Long)
}

@Dao
interface MonthReviewDao {
    /** IGNORE: a month is closed only once. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(review: MonthReview)

    @Query("SELECT * FROM month_reviews WHERE month = :month")
    suspend fun get(month: java.time.YearMonth): MonthReview?

    /** The newest closed month the user hasn't reviewed yet (D9), or null. */
    @Query("SELECT * FROM month_reviews WHERE reviewed = 0 ORDER BY month DESC LIMIT 1")
    suspend fun latestUnreviewed(): MonthReview?

    @Update
    suspend fun update(review: MonthReview)

    /** After reviewing a month, older unreviewed ones keep their automatic choice. */
    @Query("UPDATE month_reviews SET reviewed = 1 WHERE month < :month")
    suspend fun markReviewedBefore(month: java.time.YearMonth)
}

@Dao
interface SettingsDao {
    /** null = the app hasn't been set up yet. */
    @Query("SELECT * FROM settings WHERE id = 1")
    suspend fun get(): Settings?

    /** Same as get(), but emits again whenever the row changes (setup done, data cleared). */
    @Query("SELECT * FROM settings WHERE id = 1")
    fun observe(): Flow<Settings?>

    /** Upsert = INSERT, or UPDATE if the row already exists. */
    @Upsert
    suspend fun save(settings: Settings)
}
