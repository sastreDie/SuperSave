package com.diegodavid.supersave.engine

import com.diegodavid.supersave.data.FixedPayment
import com.diegodavid.supersave.data.Schedule
import com.diegodavid.supersave.data.ScheduleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Monthly costs (D38). Amounts in cents. */
class MonthlyCostsTest {
    private fun d(y: Int, m: Int, day: Int) = LocalDate.of(y, m, day)

    /** $100 over 3 months from Dec 31: 33.33, 33.33, 33.34. */
    private val split = monthlyPayment("Phone", MonthlyPlan.Split(10_000L, 3), d(2026, 12, 31))

    @Test
    fun installments_addUpExactly() {
        for (total in listOf(1L, 2L, 10_000L, 99_999L, 700_001L)) for (n in 1..24) {
            assertEquals(total, (1..n).sumOf { installmentAmount(total, it, n) })
        }
        assertEquals(listOf(3_333L, 3_333L, 3_334L), (1..3).map { installmentAmount(10_000L, it, 3) })
    }

    @Test
    fun split_endsAfterTheLastPayment_andThe31stFallsBack() {
        val all = paymentOccurrences(split, DateRange(d(2026, 1, 1), d(2028, 1, 1)))
        assertEquals(
            listOf(
                PaymentOccurrence(d(2026, 12, 31), 3_333L, Installment(1, 3)),
                PaymentOccurrence(d(2027, 1, 31), 3_333L, Installment(2, 3)),
                PaymentOccurrence(d(2027, 2, 28), 3_334L, Installment(3, 3)),
            ),
            all,
        )
        assertEquals(d(2027, 2, 28), lastPaymentDate(split))
    }

    @Test
    fun split_countsFromTheStart_whateverTheRange() {
        // Asking only about February still knows it's the third payment.
        assertEquals(listOf(3_334L), paymentsDueIn(listOf(split), DateRange(d(2027, 2, 1), d(2027, 2, 28))))
        assertEquals(emptyList<Long>(), paymentsDueIn(listOf(split), DateRange(d(2027, 3, 1), d(2027, 3, 31))))
        assertEquals(emptyList<String>(), paymentNamesDueIn(listOf(split), DateRange(d(2027, 3, 29), d(2027, 4, 4))))
        assertEquals(Installment(2, 3), installmentOn(split, d(2027, 1, 31)))
        assertNull(installmentOn(split, d(2027, 1, 30)))
    }

    @Test
    fun split_progress() {
        assertEquals(SplitProgress(0, 3, 10_000L, d(2027, 2, 28)), splitProgress(split, d(2026, 12, 30)))
        assertEquals(SplitProgress(2, 3, 3_334L, d(2027, 2, 28)), splitProgress(split, d(2027, 2, 1)))
        assertFalse(splitProgress(split, d(2027, 2, 27))!!.finished)
        assertTrue(splitProgress(split, d(2027, 2, 28))!!.finished)
        assertEquals(0L, splitProgress(split, d(2027, 5, 1))!!.remaining)
        assertNull(splitProgress(monthlyPayment("Gym", MonthlyPlan.EveryMonth(100L), d(2026, 12, 1)), d(2027, 1, 1)))
    }

    @Test
    fun cancelledSplit_keepsItsNumbers() {
        val stopped = split.copy(cancelledOn = d(2027, 1, 31))
        assertEquals(1, paymentsDueBy(stopped, d(2028, 1, 1)).size)
        // The payment recorded the day it was stopped is still number 2.
        assertEquals(Installment(2, 3), installmentOn(stopped, d(2027, 1, 31)))
    }

    @Test
    fun monthlyEquivalent_bySchedule() {
        val today = d(2026, 12, 15)
        fun p(type: ScheduleType, n: Int? = null) =
            FixedPayment(name = "x", amount = 10_000L, schedule = Schedule(type, d(2026, 1, 1), everyNDays = n, dayOfMonth = 5))
        assertEquals(10_000L, monthlyEquivalent(p(ScheduleType.START_OF_MONTH), today))
        assertEquals(10_000L, monthlyEquivalent(p(ScheduleType.DAY_OF_MONTH), today))
        assertEquals(20_000L, monthlyEquivalent(p(ScheduleType.BIWEEKLY), today))
        assertEquals(42_857L, monthlyEquivalent(p(ScheduleType.EVERY_N_DAYS, 7), today))
        assertEquals(0L, monthlyEquivalent(p(ScheduleType.BIWEEKLY).copy(cancelledOn = today), today))
        assertEquals(3_333L, monthlyEquivalent(split, today))
        assertEquals(0L, monthlyEquivalent(split, d(2027, 2, 28)))
    }

    @Test
    fun weigh_firstPaymentThisMonth() {
        // Wed Dec 16, week Dec 14-20: 5 of the 16 days left in the month.
        val w = weighMonthlyCost(
            MonthlyPlan.EveryMonth(32_000L), d(2026, 12, 28), leftThisWeek = 50_000L, freeMoneyNow = 200_000L,
            others = listOf(split), segment = DateRange(d(2026, 12, 14), d(2026, 12, 20)), today = d(2026, 12, 16),
        )
        assertEquals(32_000L, w.dueThisMonth)
        assertEquals(40_000L, w.leftThisWeek)     // 320 × 5 ÷ 16 = 100
        assertEquals(168_000L, w.leftThisMonth)
        assertEquals(7_466L, w.lessPerWeek)
        assertEquals(35_333L, w.monthlyTotal)
        assertNull(w.lastPayment)
        assertNull(w.lastDate)
    }

    @Test
    fun weigh_firstPaymentNextMonth_changesNothingNow() {
        val w = weighMonthlyCost(
            MonthlyPlan.Split(10_000L, 3), d(2027, 1, 5), 50_000L, 200_000L,
            emptyList(), DateRange(d(2026, 12, 14), d(2026, 12, 20)), d(2026, 12, 16),
        )
        assertEquals(0L, w.dueThisMonth)
        assertEquals(50_000L, w.leftThisWeek)
        assertEquals(200_000L, w.leftThisMonth)
        assertEquals(3_333L, w.perPayment)
        assertEquals(3_334L, w.lastPayment)
        assertEquals(d(2027, 3, 5), w.lastDate)
    }
}
