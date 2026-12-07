package com.punith.awkwardfree.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class DomainEdgeCasesTest {
    private fun tab(id: String = "root") = Due(
        id = id,
        name = "Friend",
        phone = "9845012345",
        amount = "100.00",
        reason = "Lunch",
        date = "2026-01-31",
    )

    @Test
    fun fullySettledTabsRejectFurtherPayments() {
        val paid = tab().recordPayment(BigDecimal("100.00"))
        assertTrue(paid.settled)
        assertThrows(IllegalArgumentException::class.java) {
            paid.recordPayment(BigDecimal("0.01"))
        }
        assertThrows(IllegalArgumentException::class.java) { tab().recordNudgeOpened(0L) }
    }

    @Test
    fun noChangeProducesNoUndo() {
        val original = listOf(tab())
        assertNull(DueUndo.between(original, original))
    }

    @Test
    fun offsetNeverCombinesSameNumberWithDifferentName() {
        val incoming = tab()
        val outgoing = tab("other").copy(name = "Other", owedByMe = true)
        val original = listOf(incoming, outgoing)
        assertEquals(original, offsetFriendTabs(incoming, original))
        assertEquals(listOf(incoming), matchingOpenFriendTabs(incoming, original))
    }

    @Test
    fun splitValidationRejectsInvalidModeAndSubPaisaShares() {
        assertThrows(IllegalArgumentException::class.java) {
            splitShares(BigDecimal("10.00"), "Unknown", listOf("50", "50"))
        }
        assertThrows(IllegalArgumentException::class.java) {
            splitShares(BigDecimal("0.02"), "Percent", listOf("99", "1"))
        }
        assertThrows(IllegalArgumentException::class.java) {
            splitShares(BigDecimal("10.00"), "Amount", listOf("bad", "5"))
        }
        assertThrows(IllegalArgumentException::class.java) {
            splitEqually(BigDecimal("10.00"), 51)
        }
        assertThrows(IllegalArgumentException::class.java) {
            splitEqually(BigDecimal("10000000.01"), 2)
        }
    }

    @Test
    fun recurrenceSkipsInvalidDatesAndBoundsLargeCatchUp() {
        val invalid = tab().copy(repeatMonthly = true, date = "invalid")
        val today = LocalDate.of(2040, 1, 1)
        assertEquals(listOf(invalid), materializeMonthly(listOf(invalid), today))
        val root = tab().copy(repeatMonthly = true)
        val generated = materializeMonthly(listOf(root), today)
        assertEquals(121, generated.size)
        assertEquals(1, generated.count { it.repeatMonthly })
        assertFalse(generated.first().settled)
        assertEquals("2036-01-31", generated.single { it.repeatMonthly }.recurrenceThrough)
    }

    @Test
    fun recurrenceCursorResetsWhenDateChanges() {
        val root = tab().copy(repeatMonthly = true, recurrenceThrough = "2026-02-28")
        val next = LocalDate.of(2026, 4, 15)
        assertEquals(next.toString(), recurrenceCursorForSave(root, next, true, next))
        assertEquals("", recurrenceCursorForSave(root, next, false, next))
    }
}
