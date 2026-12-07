package com.punith.awkwardfree.model

import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

internal data class Due(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val amount: String,
    val reason: String,
    val date: String,
    val phone: String = "",
    val settled: Boolean = false,
    val lastNudged: Long = 0L,
    val paidAmount: String = "0.00",
    val owedByMe: Boolean = false,
    val nudgeHistory: List<Long> = emptyList(),
    val repeatMonthly: Boolean = false,
    val recurrenceThrough: String = "",
    val splitGroupId: String = ""
) {
    // Compatibility boundary: UI and backups still use strings. Business logic
    // can use exact decimal amounts and dates without repeating conversions.
    val totalValue: BigDecimal get() = amount.toBigDecimal()
    val paidValue: BigDecimal get() = paidAmount.toBigDecimal()
    val dueDate: LocalDate get() = LocalDate.parse(date)
    val recurrenceDate: LocalDate?
        get() = recurrenceThrough.takeIf(String::isNotEmpty)?.let(LocalDate::parse)

    fun recordNudgeOpened(at: Long): Due {
        require(at > 0 && !settled && !owedByMe)
        val previous = if (nudgeHistory.isEmpty() && lastNudged > 0) {
            listOf(lastNudged)
        } else {
            nudgeHistory
        }
        return copy(
            lastNudged = at,
            nudgeHistory = (previous + at).takeLast(MAX_NUDGE_HISTORY)
        )
    }

    fun recordPayment(value: BigDecimal): Due {
        require(!settled && value > BigDecimal.ZERO && value.scale() <= 2 && value <= remaining())
        val paid = (paidValue + value).setScale(2)
        return copy(
            paidAmount = paid.toPlainString(),
            settled = paid.compareTo(totalValue) >= 0
        )
    }

    fun remaining(): BigDecimal {
        // Keep legacy behavior for incomplete or invalid form drafts.
        val total = amount.toBigDecimalOrNull() ?: BigDecimal.ZERO
        val paid = paidAmount.toBigDecimalOrNull() ?: BigDecimal.ZERO
        return (total - paid).max(BigDecimal.ZERO)
    }

    private companion object {
        const val MAX_NUDGE_HISTORY = 100
    }
}
