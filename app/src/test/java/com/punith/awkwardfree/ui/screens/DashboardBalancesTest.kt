package com.punith.awkwardfree.ui.screens

import com.punith.awkwardfree.model.Due
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class DashboardBalancesTest {
    private fun balances(
        receivable: String,
        payable: String,
    ) = DashboardBalances(BigDecimal(receivable), BigDecimal(payable))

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

    @Test
    fun proportionMatchesIncomingAndOutgoingAmounts() {
        assertEquals(0f, receivableFraction(DashboardBalances.Zero), .0001f)
        assertEquals(1f, receivableFraction(balances("2350", "0")), .0001f)
        assertEquals(4250f / 4550f, receivableFraction(balances("4250", "300")), .0001f)
        assertEquals(600f / 2050f, receivableFraction(balances("600", "1450")), .0001f)
        assertEquals(.5f, receivableFraction(balances("500", "500")), .0001f)
        assertEquals(0f, receivableFraction(balances("0", "850")), .0001f)
    }

    @Test
    fun barRevealsAndClearsUsingTheSameAnimationFraction() {
        assertEquals(0f, interpolateBarFill(0f, 1f, 0f), .0001f)
        assertEquals(.25f, interpolateBarFill(0f, 1f, .25f), .0001f)
        assertEquals(1f, interpolateBarFill(0f, 1f, 1f), .0001f)
        assertEquals(.25f, interpolateBarFill(1f, 0f, .75f), .0001f)
        assertEquals(0f, interpolateBarFill(1f, 0f, 1f), .0001f)
        assertEquals(1f, interpolateBarFill(1f, 1f, .5f), .0001f)
    }

    @Test
    fun summaryUsesDistinctPeopleAndRelevantDueDates() {
        val today = LocalDate.of(2026, 12, 9)
        val alice = Due(name = "Alice", amount = "500.00", reason = "Lunch", date = "2026-12-08")
        val another = alice.copy(id = "another", date = "2026-12-30")
        val bob = Due(name = "Bob", amount = "200.00", reason = "Travel", date = "2026-12-30")
        val payable = Due(
            name = "Carol",
            amount = "1450.00",
            reason = "Dinner",
            date = "2026-12-10",
            owedByMe = true,
        )
        assertEquals("2 people owe you · 1 overdue", balanceSummary(listOf(alice, another, bob), balances("1200", "0"), today))
        assertEquals("You owe 1 person · 1 due this week", balanceSummary(listOf(alice, payable), balances("500", "1450"), today))
        assertEquals("1 to receive · 1 to pay", balanceSummary(listOf(alice, payable), balances("500", "500"), today))
        assertEquals("No active payments", balanceSummary(emptyList(), DashboardBalances.Zero, today))
        assertEquals("No active payments", balanceSummary(listOf(alice.copy(settled = true)), DashboardBalances.Zero, today))
    }

    @Test
    fun projectionKeepsAccountingAndFiltersConsistent() {
        val today = LocalDate.of(2026, 12, 9)
        val incoming = Due(
            id = "incoming",
            name = "Alice",
            amount = "500.00",
            reason = "Lunch",
            date = "2026-12-08",
            paidAmount = "100.00",
        )
        val outgoing = incoming.copy(
            id = "outgoing",
            name = "Bob",
            amount = "300.00",
            reason = "Travel",
            date = "2026-12-10",
            paidAmount = "0.00",
            owedByMe = true,
        )
        val settled = incoming.copy(id = "settled", settled = true)
        val projection = projectDashboard(listOf(outgoing, settled, incoming), today)
        assertEquals(balances("400.00", "300.00"), projection.balances)
        assertEquals(BigDecimal("400.00"), projection.overdueTotal)
        assertEquals(listOf(incoming, outgoing), projection.visible("", "Open"))
        assertEquals(listOf(incoming), projection.visible(" lunch ", "Overdue"))
        assertEquals(listOf(outgoing), projection.visible("BOB", "Open"))
        assertEquals(listOf(settled), projection.visible("", "Settled"))
    }

    @Test
    fun searchMatchesOriginalAmountRemainingAmountAndFormattedPhoneWithinFilter() {
        val tab = Due(
            id = "open",
            name = "Sam",
            phone = "919845012345",
            amount = "1240.50",
            paidAmount = "240.50",
            reason = "Rent",
            date = "2026-12-17",
        )
        val closed = tab.copy(id = "closed", settled = true)
        val dashboard = projectDashboard(listOf(tab, closed), LocalDate.of(2026, 12, 16))
        assertEquals(listOf(tab), dashboard.visible("₹1,240.50", "Open"))
        assertEquals(listOf(tab), dashboard.visible("1000", "Open"))
        assertEquals(listOf(closed), dashboard.visible("+91 98450 12345", "Settled"))
        assertTrue(dashboard.visible("12345", "Overdue").isEmpty())
        assertTrue(dashboard.visible("240.50", "Open").isEmpty())
    }

    @Test
    fun malformedDatesSortLastAndDoNotCountAsOverdue() {
        val today = LocalDate.of(2026, 12, 9)
        val first = Due(
            id = "a",
            name = "Alice",
            amount = "100.00",
            reason = "Lunch",
            date = "2026-12-08",
        )
        val sameDate = first.copy(id = "b")
        val invalid = first.copy(id = "c", date = "not a date")
        val projection = projectDashboard(listOf(invalid, sameDate, first), today)
        assertEquals(listOf(first, sameDate, invalid), projection.visible("", "Open"))
        assertEquals(listOf(first, sameDate), projection.visible("", "Overdue"))
        assertEquals(balances("300.00", "0"), projection.balances)
    }
}
