package com.punith.awkwardfree.model

import java.math.BigDecimal

/** Offsets equal amounts in both directions, oldest due first. This does not transfer money. */
internal fun offsetFriendTabs(reference: Due, dues: List<Due>): List<Due> {
    val matching = matchingOpenFriendTabs(reference, dues) ?: return dues
    val receivable = matching.filterNot { it.owedByMe }.sumOf { it.remaining() }
    val payable = matching.filter { it.owedByMe }.sumOf { it.remaining() }
    val offset = receivable.min(payable)
    if (offset <= BigDecimal.ZERO) return dues

    val changed = mutableMapOf<String, Due>()
    for (direction in listOf(false, true)) {
        val ordered = matching.filter { it.owedByMe == direction }
            .sortedWith(compareBy<Due> { it.date }.thenBy { it.id })
        applyOffset(ordered, offset, changed)
    }
    return dues.map { changed[it.id] ?: it }
}

private fun applyOffset(
    ordered: List<Due>,
    offset: BigDecimal,
    changed: MutableMap<String, Due>,
) {
    var left = offset
    for (due in ordered) {
        if (left <= BigDecimal.ZERO) break
        val amount = left.min(due.remaining())
        if (amount > BigDecimal.ZERO) {
            changed[due.id] = due.recordPayment(amount)
            left -= amount
        }
    }
}
