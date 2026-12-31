package com.diegodavid.supersave.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class BreakdownTest {
    private fun month(spent: Long, spread: Long, left: Long) = MonthBreakdown(
        monthlyCostsPaid = 500_000, monthlyCostsDue = 100_000, savingsGoal = 200_000,
        spent = spent, spreadCosts = spread, left = left, paidFromSavings = 90_000, monthlyCosts = emptyList(),
    )

    /** D43: monthly costs, the goal and what savings paid aren't money to spend. */
    @Test fun spendableIsWhatIsLeftPlusWhatWasSpent() {
        assertEquals(1_000_000, month(spent = 300_000, spread = 100_000, left = 600_000).spendable)
        // Spending moves money between the parts, it doesn't change the whole.
        assertEquals(1_000_000, month(spent = 350_000, spread = 100_000, left = 550_000).spendable)
        assertEquals("over", 1_000_000, month(spent = 1_200_000, spread = 0, left = -200_000).spendable)
    }
}
