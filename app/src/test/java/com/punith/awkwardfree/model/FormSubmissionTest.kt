package com.punith.awkwardfree.model

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class FormSubmissionTest {
    private val today = LocalDate.of(2026, 12, 10)
    private val entry = Due(id = "draft", name = "Friend", amount = "500.00", reason = "Lunch", date = today.toString())

    @Test
    fun repeatedIdenticalIdIsIdempotentButSeparateExpensesAreAllowed() {
        assertEquals(FormSavePlan.AlreadySaved, planFormSave(listOf(entry), listOf(entry), false, today))
        val other = entry.copy(id = "second")
        assertEquals(FormSavePlan.Write(listOf(other, entry)), planFormSave(listOf(entry), listOf(other), false, today))
        assertEquals(FormSavePlan.Conflict, planFormSave(listOf(entry), listOf(entry.copy(amount = "600.00")), false, today))
    }

    @Test
    fun splitIdsAreStableAndPartialOrDuplicateSubmissionIsRejected() {
        val group = "draft-group"
        val first = entry.copy(id = splitEntryId(group, 0), splitGroupId = group)
        val second = entry.copy(id = splitEntryId(group, 1), splitGroupId = group)
        assertNotEquals(first.id, second.id)
        assertEquals(first.id, splitEntryId(group, 0))
        assertEquals(FormSavePlan.Write(listOf(first, second)), planFormSave(emptyList(), listOf(first, second), false, today))
        assertEquals(FormSavePlan.AlreadySaved, planFormSave(listOf(first, second), listOf(first, second), false, today))
        assertEquals(FormSavePlan.Conflict, planFormSave(listOf(first), listOf(first, second), false, today))
        assertEquals(FormSavePlan.Conflict, planFormSave(emptyList(), listOf(first, first), false, today))
    }

    @Test
    fun editsPreserveRecordedPaymentsAndNudges() {
        val persisted = entry.copy(paidAmount = "100.00", lastNudged = 20, nudgeHistory = listOf(20L))
        val draft = entry.copy(reason = "Dinner")
        val expected = persisted.copy(reason = "Dinner")
        assertEquals(FormSavePlan.Write(listOf(expected)), planFormSave(listOf(persisted), listOf(draft), true, today))
        assertEquals(FormSavePlan.Conflict, planFormSave(listOf(persisted), listOf(draft.copy(amount = "50.00")), true, today))
        assertEquals(FormSavePlan.Conflict, planFormSave(emptyList(), listOf(draft), true, today))
    }
}
