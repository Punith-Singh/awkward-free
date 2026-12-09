package com.punith.awkwardfree.navigation

import com.punith.awkwardfree.model.Due

internal enum class AppRoute {
    HOME, FRIENDS, ADD, SETTINGS, DETAILS, NUDGE, FRIEND_DETAILS, SPLIT, SPLIT_GROUP, DUES, SETTLED;

    companion object {
        fun restored(value: String?): AppRoute = entries.firstOrNull { it.name == value } ?: HOME
    }
}

internal val AppRoute.isDetailOrigin: Boolean
    get() = this in setOf(
        AppRoute.HOME, AppRoute.FRIENDS, AppRoute.FRIEND_DETAILS,
        AppRoute.SPLIT_GROUP, AppRoute.DUES, AppRoute.SETTLED,
    )

internal fun restoredRoute(
    route: AppRoute,
    dues: List<Due>,
    selectedId: String?,
    friendReferenceId: String?,
    splitGroupId: String?,
    editing: Boolean,
    duplicating: Boolean,
): AppRoute {
    val selected = dues.firstOrNull { it.id == selectedId }
    return when (route) {
        AppRoute.DETAILS -> if (selected != null) route else AppRoute.HOME
        AppRoute.NUDGE -> if (selected != null && !selected.settled && !selected.owedByMe) route else AppRoute.HOME
        AppRoute.FRIEND_DETAILS -> if (dues.any { it.id == friendReferenceId }) route else AppRoute.FRIENDS
        AppRoute.SPLIT_GROUP -> if (!splitGroupId.isNullOrBlank() && dues.any { it.splitGroupId == splitGroupId }) route else AppRoute.FRIENDS
        // A duplicate contains a generated ID and potentially sensitive unsaved fields.
        // Restore the source detail rather than inventing a new duplicate.
        AppRoute.ADD, AppRoute.SPLIT -> when {
            duplicating -> if (selected != null) AppRoute.DETAILS else AppRoute.HOME
            editing && selected == null -> AppRoute.HOME
            else -> route
        }
        else -> route
    }
}
