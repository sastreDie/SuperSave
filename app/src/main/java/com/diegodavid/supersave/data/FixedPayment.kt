package com.diegodavid.supersave.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate

/**
 * Rent, subscriptions, a total split over some months, etc. Auto-deducted on its date (D15).
 * Two versions (D38): open-ended ([installments] null), until it's cancelled; or a split,
 * where [totalAmount] is paid in [installments] payments and then it ends by itself.
 */
@Entity(tableName = "fixed_payments")
data class FixedPayment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    // Each payment. In a split, the regular one: the last also takes the leftover cents.
    val amount: Long,
    @Embedded(prefix = "schedule_") val schedule: Schedule,
    // Optional, e.g. "Paid with the BBVA card".
    val note: String? = null,
    // null = active. A date instead of deleting, so past deductions keep their link.
    val cancelledOn: LocalDate? = null,
    // Database v5 (D38): both set = a split, both null = open-ended. The payments are
    // counted from schedule.anchorDate (engine/MonthlyCosts.kt).
    val totalAmount: Long? = null,
    val installments: Int? = null,
)
