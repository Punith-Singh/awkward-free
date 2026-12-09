package com.punith.awkwardfree.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.SavedStateHandle
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty
import androidx.lifecycle.viewModelScope
import com.punith.awkwardfree.data.Backup
import com.punith.awkwardfree.data.DuePersistence
import com.punith.awkwardfree.model.Due
import com.punith.awkwardfree.model.materializeMonthly
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.logging.Logger
import kotlinx.coroutines.CancellationException

internal class DuesViewModel(
    private val repository: DuePersistence,
    private val savedState: SavedStateHandle = SavedStateHandle(),
) : ViewModel() {
    private val _dues = MutableStateFlow<List<Due>>(emptyList())
    val dues = _dues.asStateFlow()
    private val _ready = MutableStateFlow(false)
    val ready = _ready.asStateFlow()
    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()
    private val commands = Channel<suspend () -> Unit>(Channel.UNLIMITED)
    private fun <T> savedValue(key: String, initial: T): ReadWriteProperty<Any?, T> {
        var value by mutableStateOf(savedState.get<T>(key) ?: initial)
        return object : ReadWriteProperty<Any?, T> {
            override fun getValue(thisRef: Any?, property: KProperty<*>): T = value
            override fun setValue(thisRef: Any?, property: KProperty<*>, newValue: T) {
                savedState[key] = newValue
                value = newValue
            }
        }
    }

    private fun savedRoute(key: String): ReadWriteProperty<Any?, AppRoute> {
        var value by mutableStateOf(AppRoute.restored(savedState.get<String>(key)))
        return object : ReadWriteProperty<Any?, AppRoute> {
            override fun getValue(thisRef: Any?, property: KProperty<*>): AppRoute = value
            override fun setValue(thisRef: Any?, property: KProperty<*>, newValue: AppRoute) {
                savedState[key] = newValue.name
                value = newValue
            }
        }
    }

    var screen by savedRoute("screen")
    var detailOrigin by savedRoute("detailOrigin")
    var addOrigin by savedRoute("addOrigin")
    var friendReferenceId by savedValue<String?>("friendReferenceId", null)
    var selectedId by savedValue<String?>("selectedId", null)
    var splitGroupId by savedValue<String?>("splitGroupId", null)
    var editing by savedValue("editing", false)
    var returnToNudge by savedValue("returnToNudge", false)
    private var duplicatePending by savedValue("duplicatePending", false)
    private var duplicateDraft by mutableStateOf<Due?>(null)
    var duplicateOf: Due?
        get() = duplicateDraft
        set(value) {
            duplicateDraft = value
            duplicatePending = value != null
        }
    // Never persist complete backup contents or financial drafts in saved instance state.
    var pendingBackup by mutableStateOf<Backup?>(null)
    var backupStatus by mutableStateOf("")
    private var navigationRestored = false

    private fun restoreNavigation(records: List<Due>) {
        if (navigationRestored) return
        navigationRestored = true
        if (!detailOrigin.isDetailOrigin) detailOrigin = AppRoute.HOME
        detailOrigin = restoredRoute(detailOrigin, records, selectedId, friendReferenceId, splitGroupId, false, false)
        if (addOrigin !in setOf(AppRoute.HOME, AppRoute.FRIENDS, AppRoute.SETTINGS)) addOrigin = AppRoute.HOME
        screen = restoredRoute(screen, records, selectedId, friendReferenceId, splitGroupId, editing, duplicatePending)
        if (screen != AppRoute.ADD) editing = false
        if (screen != AppRoute.SETTINGS || records.none { it.id == selectedId && !it.settled && !it.owedByMe }) {
            returnToNudge = false
        }
        duplicateOf = null
    }
    private val logger = Logger.getLogger("AwkwardFree.Dues")
    private var revision = 0L
    private var generation = 0L
    private var restoring = false
    private var confirmedRecords: List<Due> = emptyList()

    fun enqueueIO(action: suspend () -> Unit) {
        if (commands.trySend { action() }.isFailure) {
            _error.value = "Could not queue the operation. Please retry."
        }
    }

    init {
        viewModelScope.launch {
            for (command in commands) {
                try {
                    command()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    reportFailure("Local operation", failure)
                    _error.value = "Could not access local records. Please retry."
                }
            }
        }
        refresh()
    }

    private fun reportFailure(operation: String, failure: Exception) {
        // Do not log names, phone numbers, amounts, or exception messages containing records.
        logger.warning("$operation failed (${failure.javaClass.simpleName})")
    }

    fun refresh() {
        val requested = revision
        val requestedGeneration = generation
        commands.trySend {
            if (requestedGeneration != generation) return@trySend
            try {
                val records = repository.refresh()
                confirmedRecords = records
                if (requested == revision) _dues.value = records
                restoreNavigation(records)
                _ready.value = true
                _error.value = null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                reportFailure("Refresh", failure)
                _error.value = "Could not load local records. Please retry."
            }
        }
    }

    // Each optimistic snapshot depends on preceding edits. On a failed write, invalidate
    // the rest of that generation so a queued snapshot cannot resurrect unsaved records.
    private suspend fun recoverAfterFailure(message: String) {
        generation++
        revision++
        _ready.value = false
        _dues.value = confirmedRecords
        _error.value = message
        try {
            val records = repository.readPersisted()
            confirmedRecords = records
            _dues.value = records
            _ready.value = true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            reportFailure("Recovery read", failure)
            _error.value = "Changes could not be verified. Retry loading before editing."
        }
    }

    fun update(items: List<Due>, onSaved: () -> Unit = {}): Boolean {
        if (!_ready.value || restoring) {
            _error.value = "Records are not ready. Please retry when loading finishes."
            return false
        }
        val current = materializeMonthly(items, LocalDate.now())
        val requestedGeneration = generation
        revision++
        _dues.value = current
        val queued = commands.trySend {
            if (requestedGeneration != generation) return@trySend
            try {
                repository.save(current)
                confirmedRecords = current
                _error.value = null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                reportFailure("Save", failure)
                recoverAfterFailure("Could not save changes. Records reloaded from storage; please review and retry.")
                return@trySend
            }
            onSaved()
        }
        if (queued.isFailure) {
            _dues.value = confirmedRecords
            _error.value = "Could not queue changes. Please retry."
            return false
        }
        return true
    }

    fun restore(backup: Backup, onResult: (Boolean) -> Unit) {
        if (!_ready.value || restoring) {
            _error.value = "Records are not ready. Please retry when loading finishes."
            onResult(false)
            return
        }
        restoring = true
        revision++
        val requestedGeneration = generation
        val queued = commands.trySend {
            try {
                if (requestedGeneration != generation) {
                    onResult(false)
                    return@trySend
                }
                val restored = repository.restore(backup)
                if (restored == null) {
                    recoverAfterFailure("Restore could not finish. Records reloaded from storage; please review.")
                    onResult(false)
                } else {
                    confirmedRecords = restored
                    _dues.value = restored
                    _error.value = null
                    onResult(true)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                reportFailure("Restore", failure)
                recoverAfterFailure("Restore could not finish. Records reloaded from storage; please review.")
                onResult(false)
            } finally {
                restoring = false
            }
        }
        if (queued.isFailure) {
            restoring = false
            _error.value = "Could not queue the restore. Please retry."
            onResult(false)
        }
    }
}
