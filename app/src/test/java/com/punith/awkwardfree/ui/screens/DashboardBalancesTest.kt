package com.punith.awkwardfree.ui.screens

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardBalancesTest {
    private fun balances(receivable: String, payable: String) =
        DashboardBalances(BigDecimal(receivable), BigDecimal(payable))

    @Test
    fun firstDisplayCountsUpFromZeroToExactTarget() {
        val target = balances("2500.25", "700.10")
        assertEquals(DashboardBalances.Zero, interpolateBalances(DashboardBalances.Zero, target, 0f))
        assertEquals(balances("1250.13", "350.05"), interpolateBalances(DashboardBalances.Zero, target, .5f))
        assertEquals(target, interpolateBalances(DashboardBalances.Zero, target, 1f))
    }

    @Test
    fun paymentCanCountDownAndCrossZero() {
        val before = balances("1000.00", "500.00")
        val after = balances("100.00", "500.00")
        val middle = interpolateBalances(before, after, .5f)
        assertEquals(BigDecimal("50.00"), middle.net)
        assertEquals(BigDecimal("-400.00"), interpolateBalances(before, after, 1f).net)
    }

    @Test
    fun interruptedAnimationContinuesFromItsCurrentDisplayedValues() {
        val first = interpolateBalances(DashboardBalances.Zero, balances("1000.00", "200.00"), .5f)
        val next = balances("900.25", "150.50")
        assertEquals(first, interpolateBalances(first, next, 0f))
        assertEquals(next, interpolateBalances(first, next, 1f))
    }

    @Test
    fun fiveHundredRupeesNeverOvershootsDuringCountUp() {
        val target = balances("500.00", "0.00")
        for (frame in 0..100) {
            val value = interpolateBalances(DashboardBalances.Zero, target, frame / 100f)
            assertTrue(value.net >= BigDecimal.ZERO && value.net <= BigDecimal("500.00"))
        }
        assertEquals(BigDecimal("500.00"), interpolateBalances(DashboardBalances.Zero, target, 1f).net)
    }

    @Test
    fun largeBalancesKeepTheirExactPaiseAtEndpoints() {
        val target = balances("99999999999.99", "50000000000.01")
        assertEquals(target, interpolateBalances(DashboardBalances.Zero, target, 1f))
        assertEquals(BigDecimal("49999999999.98"), target.net)
    }
}
