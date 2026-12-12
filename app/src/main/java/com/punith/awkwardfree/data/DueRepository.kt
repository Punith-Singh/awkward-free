package com.punith.awkwardfree.data

import com.punith.awkwardfree.model.Due
import com.punith.awkwardfree.model.materializeMonthly
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate

internal interface DuePersistence {
    suspend fun refresh(): List<Due>

    suspend fun readPersisted(): List<Due>

    suspend fun save(dues: List<Due>)

    suspend fun restore(backup: Backup): List<Due>?
}

/** All due reads and writes through this repository are ordered and run off the UI thread. */
internal class DueRepository(
    private val store: Store,
) : DuePersistence {
    private val mutex = Mutex()

    override suspend fun refresh(): List<Due> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val saved = store.read()
                val current = materializeMonthly(saved, LocalDate.now())
                if (saved != current) store.write(current)
                current
            }
        }

    override suspend fun readPersisted(): List<Due> =
        withContext(Dispatchers.IO) {
            mutex.withLock { store.read() }
        }

    override suspend fun save(dues: List<Due>) {
        withContext(Dispatchers.IO) {
            mutex.withLock { store.write(dues) }
        }
    }

    override suspend fun restore(backup: Backup): List<Due>? =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                if (!store.restore(backup)) {
                    null
                } else {
                    materializeMonthly(backup.dues, LocalDate.now()).also { store.write(it) }
                }
            }
        }
}
