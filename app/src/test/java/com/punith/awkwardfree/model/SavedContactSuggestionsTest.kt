package com.punith.awkwardfree.model

import org.junit.Assert.*
import org.junit.Test

class SavedContactSuggestionsTest {
    private fun due(id: String, name: String, phone: String, settled: Boolean = false) =
        Due(id = id, name = name, amount = "100.00", reason = "Lunch", date = "2026-12-10", phone = phone, settled = settled)

    @Test
    fun repeatedContactsAreDeduplicatedAndSettledRecordsCanBeReused() {
        val dues = listOf(
            due("1", "Ananya", "9876543210"),
            due("2", " ananya ", "+91 98765 43210", settled = true),
            due("3", "Ananya", "9123456789", settled = true),
            due("4", "Ananya", "not a phone"),
        )
        val suggestions = savedContactSuggestions(dues, "Ana", "")
        assertEquals(2, suggestions.size)
        assertEquals(setOf("919876543210", "919123456789"), suggestions.map { it.phone }.toSet())
    }

    @Test
    fun suggestionsRequireQueryAndExcludeAlreadySelectedContact() {
        val dues = listOf(due("1", "Ananya", "9876543210"), due("2", "Ananya", "9123456789"))
        assertTrue(savedContactSuggestions(dues, "", "").isEmpty())
        assertTrue(savedContactSuggestions(dues, "Someone else", "").isEmpty())
        assertEquals(listOf("919123456789"), savedContactSuggestions(dues, "ananya", "9876543210").map { it.phone })
    }

    @Test
    fun prefixMatchesComeFirstAndSuggestionsAreLimited() {
        val dues = listOf(
            due("1", "Zara Anu", "9876543210"),
            due("2", "Anu", "9123456789"),
            due("3", "Anushka", "9345678901"),
            due("4", "Anurag", "9567890123"),
            due("5", "Anup", "9789012345"),
        )
        val suggestions = savedContactSuggestions(dues, "anu", "")
        assertEquals(3, suggestions.size)
        assertEquals("Anu", suggestions.first().name)
        assertTrue(suggestions.all { it.name.startsWith("Anu") })
    }
}
