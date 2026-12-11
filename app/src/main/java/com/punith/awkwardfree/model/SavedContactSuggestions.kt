package com.punith.awkwardfree.model

import java.util.Locale

internal data class SavedContact(
    val name: String,
    val phone: String,
)

internal fun savedContactSuggestions(
    dues: List<Due>,
    query: String,
    currentPhone: String,
): List<SavedContact> {
    val search = query.trim()
    if (search.isBlank()) return emptyList()
    val normalizedCurrent = normalizePhone(currentPhone)
    return dues
        .asSequence()
        .mapNotNull { due ->
            val phone = normalizePhone(due.phone)
            val name = due.name.trim()
            if (phone == null || name.isBlank()) null else SavedContact(name, phone)
        }.distinctBy { it.name.lowercase(Locale.ROOT) to it.phone }
        .filter { it.name.contains(search, ignoreCase = true) }
        .filterNot { it.name.equals(search, ignoreCase = true) && it.phone == normalizedCurrent }
        .sortedWith(
            compareByDescending<SavedContact> { it.name.startsWith(search, ignoreCase = true) }
                .thenBy { it.name.lowercase(Locale.ROOT) }
                .thenBy { it.phone },
        ).take(3)
        .toList()
}
