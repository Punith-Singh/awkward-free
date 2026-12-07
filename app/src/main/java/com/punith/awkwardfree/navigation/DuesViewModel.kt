package com.punith.awkwardfree.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.punith.awkwardfree.data.Backup
import com.punith.awkwardfree.data.DueRepository
import com.punith.awkwardfree.model.Due
import com.punith.awkwardfree.model.materializeMonthly
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

internal class DuesViewModel(private val repository: DueRepository) : ViewModel() {
    private val _dues = MutableStateFlow<List<Due>>(emptyList())
    val dues = _dues.asStateFlow()
    private val _ready = MutableStateFlow(false)
    val ready = _ready.asStateFlow()
    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()
    private val commands = Channel<suspend () -> Unit>(Channel.UNLIMITED)
    var screen by mutableStateOf("home")
    var detailOrigin by mutableStateOf("home")
    var addOrigin by mutableStateOf("home")
    var friendReferenceId by mutableStateOf<String?>(null)
    var selectedId by mutableStateOf<String?>(null)
    var splitGroupId by mutableStateOf<String?>(null)
    var editing by mutableStateOf(false)
    var duplicateOf by mutableStateOf<Due?>(null)
    var returnToNudge by mutableStateOf(false)
    var pendingBackup by mutableStateOf<Backup?>(null)
    var backupStatus by mutableStateOf("")
    fun enqueueIO(action: suspend () -> Unit) {
        commands.trySend { action() }
    }
    private var revision = 0L

    init {
        viewModelScope.launch {
            for (command in commands) {
                try { command() }
                catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (_: Exception) { _error.value = "Could not access local records. Please retry." }
            }
        }
        refresh()
    }

    fun refresh() {
        val requested = revision
        commands.trySend {
            val records = repository.refresh()
            if (requested == revision) _dues.value = records
            _ready.value = true
            _error.value = null
        }
    }

    fun update(items: List<Due>) {
        if (!_ready.value) return
        val current = materializeMonthly(items, LocalDate.now())
        revision++
        _dues.value = current
        commands.trySend { repository.save(current); _error.value = null }
    }

    fun restore(backup: Backup, onResult: (Boolean) -> Unit) {
        if (!_ready.value) return
        val requested = ++revision
        commands.trySend {
            try {
                val restored = repository.restore(backup)
                if (restored != null && requested == revision) _dues.value = restored
                onResult(restored != null)
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { onResult(false) }
        }
    }
}
