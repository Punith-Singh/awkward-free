package com.punith.awkwardfree.ui.screens

import com.punith.awkwardfree.model.Due
import java.math.BigDecimal
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AddTabValidationTest {
    @Test
    fun acceptsPositiveAmountsWithAtMostTwoDecimalPlaces() {
        listOf("0.01", "500", "1250.50", "10000000.00").forEach { amount ->
            assertNull(validateTabAmount(BigDecimal(amount), null))
        }
    }

    @Test
    fun rejectsMissingInvalidAndOutOfRangeAmounts() {
        assertNotNull(validateTabAmount(null, null))
        listOf("0", "-10", "1.001", "10000000.01").forEach { amount ->
            assertNotNull(validateTabAmount(BigDecimal(amount), null))
        }
    }

    @Test
    fun cannotReduceOpenTabToOrBelowPaymentsAlreadyRecorded() {
        val due = Due(
            name = "Friend",
            reason = "Lunch",
            amount = "500.00",
            date = "2026-12-07",
            paidAmount = "300.00",
        )
        assertNotNull(validateTabAmount(BigDecimal("299.99"), due))
        assertNotNull(validateTabAmount(BigDecimal("300.00"), due))
        assertNull(validateTabAmount(BigDecimal("300.01"), due))
    }

    @Test
    fun settledTabCanKeepItsFullyPaidTotal() {
        val due = Due(
            name = "Friend",
            reason = "Lunch",
            amount = "500.00",
            date = "2026-12-07",
            paidAmount = "500.00",
            settled = true,
        )
        assertNull(validateTabAmount(BigDecimal("500.00"), due))
    }
}
