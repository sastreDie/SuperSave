package com.diegodavid.supersave.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** The debug data looks right whatever day it's loaded. */
class TestDataTest : RoomTest() {
    @Test
    fun believableOnAnyDay() = test {
        val db = newDb()
        val r = BudgetRepository(db)
        for (today in listOf("2026-12-31", "2027-01-01", "2027-01-05", "2027-02-14", "2027-03-01", "2027-03-31", "2027-05-20").map(LocalDate::parse)) {
            TestData.load(db, today)
            val h = r.home(today)!!
            println("$today week ${h.week.budget} - ${h.week.spent} - ${h.week.spreadCosts} = ${h.week.left}, from last week ${h.week.fromLastWeek}, " +
                "month left ${h.leftThisMonth}, balance ${h.balance}, saved ${h.saved}, review ${h.pendingReview?.month}")
            assertTrue("$today", h.week.budget > 0 && h.week.left > 0 && h.leftThisMonth > 0)
            assertTrue("$today", h.balance > h.saved && h.saved > 0)
            assertTrue("$today", h.spreadCosts.any { it.running && it.thisWeek > 0 })
            val costs = r.monthlyCosts(today)
            assertEquals(5, costs.size)
            assertTrue(costs.mapNotNull { it.split }.any { it.paid in 1 until it.of })
            assertTrue(r.activity(today, 31).any { it.paidFromSavings > 0 })
        }
    }
}
