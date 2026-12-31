package com.diegodavid.supersave.engine

import com.diegodavid.supersave.data.Schedule
import com.diegodavid.supersave.data.ScheduleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Weigh the payment (D29) and recording what came due (D15). Tests by Claude. Amounts in cents. */
class WeighTest {

    /** Weighs a cost on the first day of a week with [daysAfterThisWeek] days of the month after it. */
    private fun weighPayment(
        amount: Long, leftThisWeek: Long, freeMoneyNow: Long, daysAfterThisWeek: Int,
        weekBudget: Long = 70_000L, saved: Long = 0L,
    ): Weighing {
        val end = LocalDate.of(2026, 12, 31).minusDays(daysAfterThisWeek.toLong())
        val start = maxOf(end.minusDays(6), LocalDate.of(2026, 12, 1))
        return weighPayment(amount, weekBudget, leftThisWeek, freeMoneyNow, saved, start, DateRange(start, end))
    }

    @Test
    fun fitsThisWeek() {
        // $700 left, a $250 dinner. Plenty of free money for the month.
        val w = weighPayment(25_000L, leftThisWeek = 70_000L, freeMoneyNow = 300_000L, daysAfterThisWeek = 15)
        assertTrue(w.fitsThisWeek)
        assertEquals(45_000L, w.leftAfter)
        assertNull(w.perWeekLater)
        assertEquals(0L, w.savingsDip)
    }

    @Test
    fun overspend_isSpreadOverTheRestOfTheMonth() {
        // $700 left, a $1,000 jacket: $300 over. 15 days after this week:
        // 300 × 7 ÷ 15 = 140 per week.
        val w = weighPayment(100_000L, 70_000L, 300_000L, 15)
        assertFalse(w.fitsThisWeek)
        assertEquals(-30_000L, w.leftAfter)
        assertEquals(30_000L, w.overspend)
        assertEquals(14_000L, w.perWeekLater)
        assertEquals(0L, w.savingsDip)
    }

    @Test
    fun perWeekEstimateRoundsDown() {
        // $100 over, 30 days after: 100 × 7 ÷ 30 = 23.333... -> $23.33 (D26).
        assertEquals(2_333L, weighPayment(80_000L, 70_000L, 300_000L, 30).perWeekLater)
    }

    @Test
    fun paymentIsNeverRounded() {
        // An odd amount is taken to the exact cent.
        val w = weighPayment(12_345L, leftThisWeek = 70_000L, freeMoneyNow = 300_000L, daysAfterThisWeek = 15)
        assertEquals(70_000L - 12_345L, w.leftAfter)
    }

    @Test
    fun shortEndOfMonth_isNotMoreThanTheOverspend() {
        // Only 3 days left after this week: the "week" is those 3 days, so it gets all $300.
        assertEquals(30_000L, weighPayment(100_000L, 70_000L, 300_000L, 3).perWeekLater)
    }

    @Test
    fun lastWeekOfMonth_hasNoLaterWeeks() {
        assertNull(weighPayment(100_000L, 70_000L, 300_000L, 0).perWeekLater)
    }

    @Test
    fun moreThanFreeMoney_dipsIntoSavings() {
        // $1,000 free for the rest of the month (bills and goal already set aside), a $1,500 payment.
        assertEquals(50_000L, weighPayment(150_000L, 70_000L, 100_000L, 15).savingsDip)
    }

    @Test
    fun alreadyInTheRed_wholePaymentDipsIntoSavings() {
        // D25: free money is negative, so every peso of it comes out of the goal.
        val w = weighPayment(20_000L, leftThisWeek = -5_000L, freeMoneyNow = -40_000L, daysAfterThisWeek = 10)
        assertEquals(20_000L, w.overspend)
        assertEquals(20_000L, w.savingsDip)
    }

    // ---- FITS, TIGHT, OVER (D39) ----

    @Test
    fun level_tightIsUnder20PercentOfTheBudget() {
        // $700 budget: 20% is $140. Exactly $140 left still fits comfortably.
        assertEquals(WeighLevel.FITS, weighPayment(56_000L, 70_000L, 300_000L, 15).level)
        assertEquals(WeighLevel.TIGHT, weighPayment(56_001L, 70_000L, 300_000L, 15).level)
        // It uses every cent: it still fits. One more doesn't.
        assertEquals(WeighLevel.TIGHT, weighPayment(70_000L, 70_000L, 300_000L, 15).level)
        assertEquals(WeighLevel.OVER, weighPayment(70_001L, 70_000L, 300_000L, 15).level)
    }

    @Test
    fun level_zeroOrNegativeBudget_isAlwaysOver() {
        assertEquals(WeighLevel.OVER, weighPayment(1L, 0L, 300_000L, 15, weekBudget = 0L).level)
        assertEquals(WeighLevel.OVER, weighPayment(1L, -5_000L, 300_000L, 15, weekBudget = -5_000L).level)
    }

    @Test
    fun options_areOfferedOnlyWhenTheyHelp() {
        val fits = weighPayment(10_000L, 70_000L, 300_000L, 15, saved = 500_000L)
        assertNull(fits.spread)
        assertNull(fits.savings)
        val tight = weighPayment(65_000L, 70_000L, 300_000L, 15, saved = 500_000L)
        assertTrue(tight.spread != null)
        assertNull(tight.savings)
        val over = weighPayment(100_000L, 70_000L, 300_000L, 15, saved = 500_000L)
        assertTrue(over.spread != null)
        assertTrue(over.savings != null)
        assertNull(weighPayment(100_000L, 70_000L, 300_000L, 15, saved = 0L).savings)
    }

    @Test
    fun spreadOption_dec25() {
        // $1,500 on Fri Dec 25: $50 a day. 3 days this week, 7 this month, $350 a full week.
        val dec25 = LocalDate.of(2026, 12, 25)
        val week = DateRange(LocalDate.of(2026, 12, 21), LocalDate.of(2026, 12, 27))
        val s = weighPayment(150_000L, 70_000L, 40_000L, 60_000L, 0L, dec25, week).spread!!
        assertEquals(15_000L, s.thisWeek)
        assertEquals(25_000L, s.leftThisWeek)
        assertEquals(60_000L - 35_000L, s.leftThisMonth)
        assertEquals(35_000L, s.perWeek)
        assertEquals(LocalDate.of(2027, 1, 23), s.lastDay)
    }

    @Test
    fun savingsOption_coversAllOrWhatThereIs() {
        val all = weighPayment(100_000L, 70_000L, 300_000L, 15, saved = 250_000L).savings!!
        assertEquals(SavingsOption(100_000L, 0L, 70_000L, 300_000L, 150_000L), all)
        val some = weighPayment(100_000L, 70_000L, 300_000L, 15, saved = 60_000L).savings!!
        assertEquals(SavingsOption(60_000L, 40_000L, 30_000L, 260_000L, 0L), some)
    }

    @Test
    fun coveredAfterEdit_cases() {
        // Fully covered $500, $100 left in savings.
        assertEquals(30_000L, coveredAfterEdit(50_000L, 50_000L, 30_000L, 10_000L))
        assertEquals(55_000L, coveredAfterEdit(50_000L, 50_000L, 55_000L, 10_000L))
        assertEquals(60_000L, coveredAfterEdit(50_000L, 50_000L, 90_000L, 10_000L))
        // Half covered: changing nothing never takes more from savings, cheaper uses the rest first.
        assertEquals(30_000L, coveredAfterEdit(50_000L, 30_000L, 50_000L, 999_999L))
        assertEquals(30_000L, coveredAfterEdit(50_000L, 30_000L, 40_000L, 999_999L))
        assertEquals(20_000L, coveredAfterEdit(50_000L, 30_000L, 20_000L, 0L))
    }

    // ---- dueDates ----

    private fun d(m: Int, day: Int) = LocalDate.of(2026, m, day)

    @Test
    fun dueDates_fromAnchorToToday() {
        val quincena = Schedule(ScheduleType.BIWEEKLY, anchorDate = d(11, 1))
        assertEquals(listOf(d(11, 15)), dueDates(quincena, null, d(11, 22)))
        assertEquals(listOf(d(11, 15), d(11, 30)), dueDates(quincena, null, d(11, 30)))
    }

    @Test
    fun dueDates_nothingBeforeAnchor() {
        val rent = Schedule(ScheduleType.START_OF_MONTH, anchorDate = d(11, 23))
        assertEquals(emptyList<LocalDate>(), dueDates(rent, null, d(11, 22)))
    }

    @Test
    fun dueDates_stopWhenCancelled() {
        val claude = Schedule(ScheduleType.DAY_OF_MONTH, anchorDate = d(10, 1), dayOfMonth = 10)
        // Cancelled on Nov 5: October's counts, November's doesn't.
        assertEquals(listOf(d(10, 10)), dueDates(claude, stoppedOn = d(11, 5), today = d(11, 22)))
    }
}
