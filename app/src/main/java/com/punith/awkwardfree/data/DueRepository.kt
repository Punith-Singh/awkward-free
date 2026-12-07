package com.punith.awkwardfree.data

import com.punith.awkwardfree.model.Due
import com.punith.awkwardfree.model.materializeMonthly
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** All due reads and writes through this repository are ordered and run off the UI thread. */
internal class DueRepository(private val store: Store) {
    private val mutex = Mutex()

    suspend fun refresh(): List<Due> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val saved = store.read()
            val current = materializeMonthly(saved, LocalDate.now())
            if (saved != current) store.write(current)
            current
        }
    }

    suspend fun save(dues: List<Due>) = withContext(Dispatchers.IO) {
        mutex.withLock { store.write(dues) }
    }

    suspend fun restore(backup: Backup): List<Due>? = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (!store.restore(backup)) null
            else materializeMonthly(backup.dues, LocalDate.now()).also { store.write(it) }
        }
    }
}
