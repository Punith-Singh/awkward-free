package com.punith.awkwardfree.navigation

import com.punith.awkwardfree.model.Due
import org.junit.Assert.assertEquals
import org.junit.Test

class AppRouteTest {
    private val due = Due(id = "one", name = "Friend", amount = "500.00", reason = "Lunch", date = "2026-12-09")
    private fun restore(route: AppRoute, dues: List<Due> = listOf(due), editing: Boolean = false, duplicating: Boolean = false) =
        restoredRoute(route, dues, due.id, due.id, "group", editing, duplicating)

    @Test
    fun unknownRouteFallsBackToHome() {
        assertEquals(AppRoute.HOME, AppRoute.restored("unknown"))
        assertEquals(AppRoute.FRIENDS, AppRoute.restored("FRIENDS"))
    }

    @Test
    fun invalidDetailsAndNudgesFallBackToHome() {
        assertEquals(AppRoute.DETAILS, restore(AppRoute.DETAILS))
        assertEquals(AppRoute.HOME, restore(AppRoute.DETAILS, emptyList()))
        assertEquals(AppRoute.HOME, restore(AppRoute.NUDGE, listOf(due.copy(owedByMe = true))))
        assertEquals(AppRoute.HOME, restore(AppRoute.NUDGE, listOf(due.copy(settled = true))))
    }

    @Test
    fun missingGroupsAndFriendsFallBackToFriends() {
        assertEquals(AppRoute.FRIENDS, restore(AppRoute.FRIEND_DETAILS, emptyList()))
        assertEquals(AppRoute.FRIENDS, restore(AppRoute.SPLIT_GROUP))
        assertEquals(AppRoute.SPLIT_GROUP, restore(AppRoute.SPLIT_GROUP, listOf(due.copy(splitGroupId = "group"))))
    }

    @Test
    fun duplicateDraftIsNotRecreatedWithoutItsSource() {
        assertEquals(AppRoute.DETAILS, restore(AppRoute.ADD, duplicating = true))
        assertEquals(AppRoute.HOME, restore(AppRoute.ADD, emptyList(), duplicating = true))
        assertEquals(AppRoute.HOME, restore(AppRoute.ADD, emptyList(), editing = true))
        assertEquals(AppRoute.ADD, restore(AppRoute.ADD, emptyList()))
    }
}
