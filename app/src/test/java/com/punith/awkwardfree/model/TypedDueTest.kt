package com.punith.awkwardfree.model

import java.math.BigDecimal
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class TypedDueTest {
    private val due = Due(
        name = "Friend", amount = "12.34", paidAmount = "0.19",
        reason = "Lunch", date = "2026-12-07"
    )

    @Test fun exactValuesAndDates() {
        assertEquals(BigDecimal("12.34"), due.totalValue)
        assertEquals(BigDecimal("0.19"), due.paidValue)
        assertEquals(LocalDate.of(2026, 12, 7), due.dueDate)
        assertNull(due.recurrenceDate)
        assertEquals(LocalDate.of(2027, 1, 7), due.copy(recurrenceThrough = "2027-01-07").recurrenceDate)
        assertEquals(BigDecimal("12.15"), due.remaining())
    }

    @Test fun finalPaymentSettlesExactRemainingAmount() {
        val paid = due.recordPayment(BigDecimal("12.15"))
        assertTrue(paid.settled)
        assertEquals(BigDecimal("12.34"), paid.paidValue)
        assertEquals(0, paid.remaining().signum())
    }

    @Test fun invalidPaymentsAreRejected() {
        listOf("0", "-1", "12.16", "0.001").forEach {
            try {
                due.recordPayment(BigDecimal(it))
                fail("Expected rejection for $it")
            } catch (_: IllegalArgumentException) { }
        }
    }

    @Test fun nudgeHistoryIsBoundedAndLegacyTimestampIsKept() {
        val legacy = due.copy(lastNudged = 1L)
        assertEquals(listOf(1L, 2L), legacy.recordNudgeOpened(2L).nudgeHistory)
        val full = due.copy(nudgeHistory = (1L..100L).toList()).recordNudgeOpened(101L)
        assertEquals((2L..101L).toList(), full.nudgeHistory)
    }
}
