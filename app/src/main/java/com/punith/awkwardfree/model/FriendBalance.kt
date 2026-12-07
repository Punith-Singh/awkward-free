package com.punith.awkwardfree.model

import java.math.BigDecimal
import java.util.Locale

internal data class FriendBalance(
    val owedToMe: BigDecimal,
    val iOwe: BigDecimal,
) {
    val net: BigDecimal
        get() = owedToMe - iOwe
}

/** Match both name and normalized phone. Without a phone, identity is not verified. */
internal fun matchingOpenFriendTabs(reference: Due, all: List<Due>): List<Due>? {
    val phone = normalizePhone(reference.phone) ?: return null
    val name = reference.name.trim().lowercase(Locale.ROOT)
    return all.filter { due ->
        !due.settled &&
            normalizePhone(due.phone) == phone &&
            due.name.trim().lowercase(Locale.ROOT) == name
    }
}

internal fun friendBalance(reference: Due, all: List<Due>): FriendBalance? {
    val matching = matchingOpenFriendTabs(reference, all) ?: return null
    return FriendBalance(
        owedToMe = matching.filterNot { it.owedByMe }.sumOf { it.remaining() },
        iOwe = matching.filter { it.owedByMe }.sumOf { it.remaining() },
    )
}
