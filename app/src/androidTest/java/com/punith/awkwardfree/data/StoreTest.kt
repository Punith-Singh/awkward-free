package com.punith.awkwardfree.data

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import android.content.Context
import com.punith.awkwardfree.model.Due
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.math.BigDecimal

@RunWith(AndroidJUnit4::class)
class StoreTest {
    private lateinit var context: Context
    private lateinit var store: Store
    @Before fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        DueDatabase.get(context).clearAllTables()
        java.io.File(context.filesDir, "auto_backup").deleteRecursively()
        java.io.File(context.noBackupFilesDir, "app_backup_migrated").delete()
        context.getSharedPreferences("awkward_free", 0).edit().clear().commit()
        store = Store(context)
    }
    @After fun tearDown() { DueDatabase.get(context).clearAllTables(); context.getSharedPreferences("awkward_free", 0).edit().clear().commit(); java.io.File(context.filesDir, "auto_backup").deleteRecursively(); java.io.File(context.noBackupFilesDir, "app_backup_migrated").delete() }
    @Test fun legacyEntriesLoadWithZeroPaid() {
        val legacy = """[{"id":"1","name":"Ananya","amount":"500.00","reason":"Dinner","date":"2026-11-24","phone":"","settled":false,"lastNudged":0}]"""
        context.getSharedPreferences("awkward_free", 0).edit().putString("dues", legacy).commit()
        val due = store.read().single()
        assertEquals(0, due.remaining().compareTo(BigDecimal("500.00")))
    }
    @Test fun backupRoundTripPreservesPartialPaymentsAndSettings() {
        val due = Due(name = "Ananya", amount = "500.00", reason = "Dinner", date = "2026-11-24").recordPayment(BigDecimal("300.00"))
        store.write(listOf(due)); store.upi = "punith@upi"; store.displayName = "Punith"
        val backup = store.exportBackup()
        store.write(emptyList()); store.upi = ""; store.displayName = ""
        assertTrue(store.restore(store.parseBackup(backup)))
        assertEquals("punith@upi", store.upi)
        assertEquals("Punith", store.displayName)
        assertEquals(0, store.read().single().remaining().compareTo(BigDecimal("200.00")))
    }
    @Test fun accountsAndExistingDeviceDataAreIsolated() {
        val guest = Due(name = "Guest", amount = "50.00", reason = "Lunch", date = "2026-11-24")
        val alice = Due(name = "Alice", amount = "500.00", reason = "Dinner", date = "2026-11-24")
        store.write(listOf(guest))
        val first = Store(context, "account-a")
        val second = Store(context, "account-b")
        first.write(listOf(alice))
        assertEquals(guest.id, store.read().single().id)
        assertEquals(alice.id, first.read().single().id)
        assertTrue(second.read().isEmpty())
        context.getSharedPreferences("awkward_free_user_account-a", 0).edit().clear().commit()
    }
    @Test fun debtDirectionSurvivesBackupAndLegacyDefaultsToOwedToMe() {
        val outgoing = Due(name = "Rahul", amount = "200.00", reason = "Lunch", date = "2026-11-24", owedByMe = true)
        store.write(listOf(outgoing))
        val exported = store.exportBackup()
        store.write(emptyList())
        assertTrue(store.restore(store.parseBackup(exported)))
        assertTrue(store.read().single().owedByMe)

        val legacy = """{"version":1,"dues":[{"id":"1","name":"Ananya","amount":"500.00","reason":"Dinner","date":"2026-11-24"}],"upi":"","displayName":""}"""
        assertFalse(store.parseBackup(legacy).dues.single().owedByMe)
    }
    @Test fun reminderHistorySurvivesBackupRestore() {
        val due = Due(name = "Ananya", amount = "500.00", reason = "Dinner", date = "2026-11-24")
            .recordNudgeOpened(100L).recordNudgeOpened(200L)
        store.write(listOf(due))
        val backup = store.parseBackup(store.exportBackup())
        store.write(emptyList())
        assertTrue(store.restore(backup))
        assertEquals(listOf(100L, 200L), store.read().single().nudgeHistory)
    }
    @Test fun monthlyCursorSurvivesBackupRestore() {
        val due = Due(name = "Rahul", amount = "500.00", reason = "Rent", date = "2026-01-31",
            repeatMonthly = true, recurrenceThrough = "2026-02-28")
        store.write(listOf(due))
        val backup = store.parseBackup(store.exportBackup())
        store.write(emptyList())
        assertTrue(store.restore(backup))
        assertTrue(store.read().single().repeatMonthly)
        assertEquals("2026-02-28", store.read().single().recurrenceThrough)
    }
    @Test fun splitGroupSurvivesBackupRestoreAndOldDataDefaultsEmpty() {
        val due = Due(name = "Ananya", amount = "200.00", reason = "Trip", date = "2026-11-24", splitGroupId = "trip-group")
        store.write(listOf(due))
        val backup = store.parseBackup(store.exportBackup())
        store.write(emptyList())
        assertTrue(store.restore(backup))
        assertEquals("trip-group", store.read().single().splitGroupId)
        val legacy = """{"version":4,"dues":[{"id":"1","name":"Ananya","amount":"500.00","reason":"Dinner","date":"2026-11-24"}],"upi":"","displayName":""}"""
        assertEquals("", store.parseBackup(legacy).dues.single().splitGroupId)
    }
    @Test fun restoredSnapshotsAreIsolatedByAccount() {
        val guest = Due(name = "Guest", amount = "50.00", reason = "Lunch", date = "2026-11-24")
        val alice = Due(name = "Alice", amount = "100.00", reason = "Dinner", date = "2026-11-24")
        store.write(listOf(guest)); store.displayName = "Guest"
        val account = Store(context, "restore-test")
        account.write(listOf(alice)); account.upi = "alice@upi"
        context.getSharedPreferences("awkward_free", 0).edit().clear().commit()
        context.getSharedPreferences("awkward_free_user_restore-test", 0).edit().clear().commit()
        assertEquals(guest.id, Store(context).read().single().id)
        val restored = Store(context, "restore-test")
        assertEquals(alice.id, restored.read().single().id)
        assertEquals("alice@upi", restored.upi)
        context.getSharedPreferences("awkward_free_user_restore-test", 0).edit().clear().commit()
    }
    @Test fun invalidDataDoesNotReplaceGoodSnapshot() {
        val due = Due(name = "Ananya", amount = "50.00", reason = "Lunch", date = "2026-11-24")
        store.write(listOf(due))
        context.getSharedPreferences("awkward_free", 0).edit().putString("dues", "broken").commit()
        val repaired = Store(context)
        assertTrue(repaired.automaticSnapshotHealthy)
        assertEquals("broken", repaired.unreadableRaw())
        assertEquals(due.id, repaired.read().single().id)
        context.getSharedPreferences("awkward_free", 0).edit().clear().commit()
        assertEquals(due.id, Store(context).read().single().id)
    }
    @Test fun invalidBackupDoesNotOverwriteCurrentRecords() {
        val due = Due(name = "Ananya", amount = "500.00", reason = "Dinner", date = "2026-11-24")
        store.write(listOf(due))
        try { store.parseBackup("""{"version":999,"dues":[],"upi":"","displayName":""}"""); fail("Invalid version should fail") } catch (_: IllegalArgumentException) { }
        assertEquals(due.id, store.read().single().id)
    }
    @Test fun corruptRecordDoesNotHideReadableRecords() {
        val raw = """[{"id":"a","name":"A","amount":"10.00","reason":"Lunch","date":"2026-12-07"},{"id":"bad"},{"id":"b","name":"B","amount":"20.00","reason":"Dinner","date":"2026-12-08"}]"""
        context.getSharedPreferences("awkward_free", 0).edit().putString("dues", raw).commit()
        assertEquals(listOf("a", "b"), store.read().map { it.id })
        assertTrue(store.hasUnreadableRecords())
        assertEquals(raw, store.unreadableRaw())
        store.write(store.read())
        assertEquals(raw, store.unreadableRaw())
    }

    @Test fun malformedJsonIsPreservedForRecovery() {
        val raw = "[broken"
        context.getSharedPreferences("awkward_free", 0).edit().putString("dues", raw).commit()
        assertTrue(store.read().isEmpty())
        assertTrue(store.hasUnreadableRecords())
        assertEquals(raw, store.unreadableRaw())
    }

    @Test fun legacyOwnerSelectionPreservesSeparateRecords() {
        val owner = "migration-regression-test"
        val selection = context.getSharedPreferences("local_data_selection", 0)
        val originalSelected = localDataSelected(context)
        val originalOwner = localDataOwner(context)
        val guest = Due(name = "Guest", amount = "10.00", reason = "Lunch", date = "2026-12-07")
        val legacy = Due(name = "Legacy", amount = "20.00", reason = "Dinner", date = "2026-12-08")
        try {
            store.write(listOf(guest))
            val oldStore = Store(context, owner)
            oldStore.write(listOf(legacy))
            assertTrue(previousLocalOwners(context).contains(owner))
            assertTrue(chooseLocalData(context, owner))
            assertEquals(owner, localDataOwner(context))
            assertEquals(legacy.id, Store(context, localDataOwner(context)).read().single().id)
            assertTrue(chooseLocalData(context, null))
            assertNull(localDataOwner(context))
            assertEquals(guest.id, Store(context).read().single().id)
            assertEquals(legacy.id, oldStore.read().single().id)
        } finally {
            if (originalSelected) chooseLocalData(context, originalOwner) else selection.edit().clear().commit()
            context.getSharedPreferences("awkward_free_user_$owner", 0).edit().clear().commit()
        }
    }
    @Test fun roomImportsLegacyOnlyOnceAndKeepsExactPaise() {
        val legacy = """[{"id":"once","name":"Friend","amount":"12.34","paidAmount":"0.19","reason":"Dinner","date":"2026-12-07"}]"""
        val prefs = context.getSharedPreferences("awkward_free", 0)
        prefs.edit().putString("dues", legacy).commit()
        assertEquals("12.15", store.read().single().remaining().toPlainString())
        val row = DueDatabase.get(context).dues().read("").single()
        assertEquals(1234L, row.amountPaise)
        assertEquals(19L, row.paidPaise)
        prefs.edit().putString("dues", "[]").commit()
        assertEquals("once", Store(context).read().single().id)
        store.write(emptyList())
        prefs.edit().putString("dues", legacy).commit()
        assertTrue(Store(context).read().isEmpty())
    }

    @Test fun duplicateIdsDoNotOverwriteAnExistingRoomTransaction() {
        val due = Due(name = "Friend", amount = "10.00", reason = "Lunch", date = "2026-12-07")
        store.write(listOf(due))
        try {
            store.write(listOf(due, due))
            fail("Duplicate IDs should fail")
        } catch (_: Exception) { }
        assertEquals(listOf(due.id), store.read().map { it.id })
    }
    @Test fun startupRepairsStaleButValidLegacyMirrorFromRoom() {
        val due = Due(name = "Friend", amount = "12.34", reason = "Lunch", date = "2026-12-07")
        store.write(listOf(due))
        val prefs = context.getSharedPreferences("awkward_free", 0)
        // Simulate a crash after the Room transaction, before updating the legacy copy.
        prefs.edit().putString("dues", "[]").commit()

        val reopened = Store(context)
        assertTrue(reopened.automaticSnapshotHealthy)
        assertEquals(due.id, reopened.read().single().id)
        assertEquals(due.id, reopened.parseBackup(reopened.exportBackup()).dues.single().id)

        // A device restore may have only the encrypted JSON snapshot, not Room.
        DueDatabase.get(context).clearAllTables()
        prefs.edit().clear().commit()
        assertEquals(due.id, Store(context).read().single().id)
    }
}
