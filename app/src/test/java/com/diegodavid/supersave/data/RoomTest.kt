package com.diegodavid.supersave.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.DayOfWeek
import java.time.LocalDate

/** Base for tests that run the repository on real in-memory databases, on the PC. */
@RunWith(RobolectricTestRunner::class)
abstract class RoomTest {
    private val open = mutableListOf<SuperSaveDatabase>()

    protected fun newDb(): SuperSaveDatabase =
        Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), SuperSaveDatabase::class.java)
            .build().also { open += it }

    @After fun closeAll() = open.forEach { it.close() }

    protected fun test(block: suspend () -> Unit) = runBlocking { block() }

    /** An app set up on [today] with [spending] to spread over 30 days and [savings] saved. */
    protected suspend fun setUp(
        db: SuperSaveDatabase, today: LocalDate, spending: Long, savings: Long = 0L, goal: Long = 0L,
        incomes: List<RecurringIncome> = emptyList(), payments: List<FixedPayment> = emptyList(),
        choice: ReviewChoice = ReviewChoice.KEEP,
    ): BudgetRepository = BudgetRepository(db).also {
        it.completeSetup(
            SetupData(DayOfWeek.MONDAY, spending + savings, savings, incomes, payments, goal, choice), today,
        )
    }
}
