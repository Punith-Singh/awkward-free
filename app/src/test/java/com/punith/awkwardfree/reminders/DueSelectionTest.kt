package com.punith.awkwardfree.reminders

import com.punith.awkwardfree.model.Due
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class DueSelectionTest {
    private val today = LocalDate.of(2026, 12, 7)
    private fun due(id: String, offset: Long, payable: Boolean = false, settled: Boolean = false) =
        Due(id = id, name = "Friend", amount = "100.00", reason = "Dinner",
            date = today.plusDays(offset).toString(), owedByMe = payable, settled = settled)

    private val records = listOf(due("overdue", -1), due("today", 0, true),
        due("tomorrow", 1), due("later", 3), due("settled", 0, settled = true))

    @Test fun leadDaysIncludeOverdueAndUpcomingOnly() {
        assertEquals(listOf("overdue", "today"), selectDueReminders(records, today, 0, true, true).map { it.id })
        assertEquals(listOf("overdue", "today", "tomorrow"), selectDueReminders(records, today, 1, true, true).map { it.id })
    }
    @Test fun directionFiltersAreIndependent() {
        assertEquals(listOf("today"), selectDueReminders(records, today, 7, true, false).map { it.id })
        assertEquals(listOf("overdue", "tomorrow", "later"), selectDueReminders(records, today, 7, false, true).map { it.id })
        assertEquals(emptyList<String>(), selectDueReminders(records, today, 7, false, false).map { it.id })
    }
}
