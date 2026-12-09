package com.punith.awkwardfree.navigation

import androidx.lifecycle.viewModelScope
import androidx.lifecycle.SavedStateHandle
import com.punith.awkwardfree.data.Backup
import com.punith.awkwardfree.data.DuePersistence
import com.punith.awkwardfree.model.Due
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DuesViewModelRecoveryTest {
    private val original = Due(id = "original", name = "Friend", amount = "500.00", reason = "Lunch", date = "2026-12-01")
    private val added = original.copy(id = "new", amount = "100.00")

    private class FakePersistence(initial: List<Due>) : DuePersistence {
        var records = initial
        var failNextSave = false
        var failRead = false
        var failAfterCommit = false
        var saves = 0

        override suspend fun refresh(): List<Due> = readPersisted()
        override suspend fun readPersisted(): List<Due> {
            check(!failRead)
            return records
        }

        override suspend fun save(dues: List<Due>) {
            saves++
            if (failNextSave) {
                failNextSave = false
                error("Test write failure")
            }
            records = dues
            if (failAfterCommit) error("Test post-commit failure")
        }

        override suspend fun restore(backup: Backup): List<Due> {
            records = backup.dues
            return records
        }
    }

    @Test
    fun failedSaveReloadsPersistedDataAndDiscardsDependentSnapshots() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val persistence = FakePersistence(listOf(original))
        val model = DuesViewModel(persistence)
        try {
            runCurrent()
            persistence.failNextSave = true
            var confirmations = 0
            assertTrue(model.update(listOf(original, added)) { confirmations++ })
            assertTrue(model.update(listOf(original, added, added.copy(id = "later"))) { confirmations++ })
            runCurrent()
            assertEquals(listOf(original), model.dues.value)
            assertEquals(1, persistence.saves)
            assertEquals(0, confirmations)
            assertNotNull(model.error.value)
            assertTrue(model.ready.value)
            assertTrue(model.update(listOf(original, added)) { confirmations++ })
            runCurrent()
            assertEquals(listOf(original, added), model.dues.value)
            assertEquals(1, confirmations)
            assertNull(model.error.value)
        } finally {
            model.viewModelScope.cancel()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun failureAfterDatabaseCommitShowsAuthoritativeCommittedData() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val persistence = FakePersistence(listOf(original))
        val model = DuesViewModel(persistence)
        try {
            runCurrent()
            persistence.failAfterCommit = true
            model.update(listOf(original, added))
            runCurrent()
            assertEquals(persistence.records, model.dues.value)
            assertNotNull(model.error.value)
        } finally {
            model.viewModelScope.cancel()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun rejectsEditsBeforeLoadAndBlocksEditsUntilRecoveryCanBeVerified() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val persistence = FakePersistence(listOf(original))
        val model = DuesViewModel(persistence)
        try {
            assertFalse(model.update(listOf(added)))
            assertNotNull(model.error.value)
            runCurrent()
            persistence.failNextSave = true
            persistence.failRead = true
            model.update(listOf(added))
            runCurrent()
            assertEquals(listOf(original), model.dues.value)
            assertFalse(model.ready.value)
            assertFalse(model.update(listOf(added)))
            persistence.failRead = false
            model.refresh()
            runCurrent()
            assertTrue(model.ready.value)
            assertEquals(listOf(original), model.dues.value)
        } finally {
            model.viewModelScope.cancel()
            Dispatchers.resetMain()
        }
    }
    @Test
    fun navigationRestoresAfterViewModelRecreation() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val persistence = FakePersistence(listOf(original))
        val handle = SavedStateHandle()
        val first = DuesViewModel(persistence, handle)
        try {
            runCurrent()
            first.detailOrigin = AppRoute.FRIENDS
            first.selectedId = original.id
            first.screen = AppRoute.DETAILS
            val restoredHandle = SavedStateHandle(handle.keys().associateWith { handle.get<Any?>(it) })
            first.viewModelScope.cancel()
            val second = DuesViewModel(persistence, restoredHandle)
            try {
                runCurrent()
                assertEquals(AppRoute.DETAILS, second.screen)
                assertEquals(AppRoute.FRIENDS, second.detailOrigin)
                assertEquals(original.id, second.selectedId)
                assertTrue(second.ready.value)
            } finally {
                second.viewModelScope.cancel()
            }
        } finally {
            first.viewModelScope.cancel()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun missingRestoredRecordFallsBackToHome() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val handle = SavedStateHandle(mapOf("screen" to "DETAILS", "selectedId" to "missing"))
        val model = DuesViewModel(FakePersistence(listOf(original)), handle)
        try {
            runCurrent()
            assertEquals(AppRoute.HOME, model.screen)
        } finally {
            model.viewModelScope.cancel()
            Dispatchers.resetMain()
        }
    }
}
