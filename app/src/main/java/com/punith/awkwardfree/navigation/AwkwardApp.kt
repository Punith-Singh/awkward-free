package com.punith.awkwardfree.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.core.content.ContextCompat
import com.punith.awkwardfree.reminders.scheduleReminders
import com.punith.awkwardfree.reminders.scheduleFollowUp
import com.punith.awkwardfree.reminders.NotificationTarget
import com.punith.awkwardfree.reminders.resolveNotificationTarget
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.scale
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.punith.awkwardfree.data.*
import com.punith.awkwardfree.model.*
import com.punith.awkwardfree.ui.components.*
import com.punith.awkwardfree.ui.screens.*
import com.punith.awkwardfree.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun AwkwardApp(store: Store, localOwner: String, quickAddPending: Boolean = false, onQuickAddHandled: () -> Unit = {}, notificationTarget: NotificationTarget? = null, themeMode: String = "System", onThemeMode: (String) -> Unit = {}, onChooseLocalData: (() -> Unit)? = null, onNotificationHandled: () -> Unit = {}) {
    val model: DuesViewModel = viewModel(key = "dues:$localOwner", factory = remember(store) {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = DuesViewModel(DueRepository(store)) as T
        }
    })
    val dues by model.dues.collectAsState()
    val ready by model.ready.collectAsState()
    val storageError by model.error.collectAsState()
    if (!ready) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (storageError == null) CircularProgressIndicator()
            else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(storageError.orEmpty())
                TextButton(onClick = model::refresh) { Text("Retry") }
            }
        }
        return
    }
    var upi by rememberSaveable { mutableStateOf(store.upi) }
    var name by rememberSaveable { mutableStateOf(store.displayName) }
    var screen by rememberSaveable { mutableStateOf("home") }
    var detailOrigin by rememberSaveable { mutableStateOf("home") }
    var addOrigin by rememberSaveable { mutableStateOf("home") }
    var friendReferenceId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var splitGroupId by rememberSaveable { mutableStateOf<String?>(null) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var duplicateOf by remember { mutableStateOf<Due?>(null) }
    var returnToNudge by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val snackbarHost = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(store) { scheduleReminders(context, store.remindersEnabled) }
    DisposableEffect(lifecycleOwner, store) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                model.refresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var reminderEnabled by rememberSaveable { mutableStateOf(store.remindersEnabled) }
    var quietHoursEnabled by rememberSaveable { mutableStateOf(store.quietHoursEnabled) }
    var backupStatus by rememberSaveable { mutableStateOf("") }
    var pendingBackup by remember { mutableStateOf<Backup?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        reminderEnabled = granted; store.remindersEnabled = granted; scheduleReminders(context, granted)
        backupStatus = if (granted) "Daily reminders enabled." else "Notification permission was not granted."
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) try { context.contentResolver.openOutputStream(uri)?.use { it.write(store.exportBackup().toByteArray(Charsets.UTF_8)) } ?: error("Cannot open file"); backupStatus = "Backup saved." } catch (_: Exception) { backupStatus = "Couldn't save backup. Please try again." }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) try { val data = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { reader -> val chars = CharArray(2_000_001); var size = 0; while (size < chars.size) { val n = reader.read(chars, size, chars.size - size); if (n < 0) break; size += n }; require(size <= 2_000_000); String(chars, 0, size) } ?: error("Cannot open file"); pendingBackup = store.parseBackup(data); backupStatus = "" } catch (_: Exception) { backupStatus = "This backup couldn't be read. Your current data is unchanged." }
    }
    val selected = dues.firstOrNull { it.id == selectedId }
    fun update(items: List<Due>) { model.update(items) }
    fun updateWithUndo(items: List<Due>, label: String) {
        val previous = dues
        val current = materializeMonthly(items, java.time.LocalDate.now())
        val undo = DueUndo.between(previous, current)
        model.update(current)
        if (undo != null) {
            snackbarHost.currentSnackbarData?.dismiss()
            scope.launch {
                val result = snackbarHost.showSnackbar(label, actionLabel = "Undo", duration = SnackbarDuration.Long)
                if (result == SnackbarResult.ActionPerformed) {
                    val restored = undo.restore(dues)
                    if (restored != null) update(restored)
                    else snackbarHost.showSnackbar("Couldn’t undo because a tab changed.")
                }
            }
        }
    }
    fun navigate(target: String) { splitGroupId = null; duplicateOf = null; editing = false; returnToNudge = false; screen = target }
    fun back() { screen = when (screen) { "details" -> detailOrigin; "nudge" -> "details"; "add" -> if (editing && selected != null) "details" else addOrigin; "split" -> "add"; "friendDetails" -> "friends"; "splitGroup" -> "friends"; "settings" -> if (returnToNudge && selected != null) "nudge" else "home"; else -> "home" }; duplicateOf = null; editing = false; returnToNudge = false }
    LaunchedEffect(quickAddPending) {
        if (quickAddPending) {
            navigate("add")
            onQuickAddHandled()
        }
    }
    LaunchedEffect(notificationTarget) {
        val target = notificationTarget
        if (target != null) {
            val resolved = resolveNotificationTarget(target, localOwner, dues)
            if (resolved != null) {
                duplicateOf = null
                editing = false
                returnToNudge = false
                selectedId = resolved.first
                detailOrigin = "home"
                screen = resolved.second
            }
            onNotificationHandled()
        }
    }
    LaunchedEffect(storageError) {
        storageError?.let { snackbarHost.showSnackbar(it) }
    }
    BackHandler(enabled = screen != "home") { back() }
    Scaffold(containerColor = MaterialTheme.colorScheme.background, snackbarHost = { SnackbarHost(snackbarHost) }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val visibleScreen = if (screen == "details" || screen == "nudge") detailOrigin else screen
            Box(Modifier.fillMaxSize().then(
                Modifier
            )) {
            when (visibleScreen) {
                "home" -> DuesDashboard(dues, { navigate("friends") }, { addOrigin = "home"; navigate("add") }, { d -> detailOrigin = "home"; selectedId = d.id; screen = "details" }, { d -> detailOrigin = "home"; selectedId = d.id; screen = "nudge" })
                "friends" -> FriendsScreen(dues, upi, { d -> friendReferenceId = d.id; screen = "friendDetails" }, { d -> detailOrigin = "friends"; selectedId = d.id; screen = "nudge" }, { id -> splitGroupId = id; screen = "splitGroup" }, { reference -> updateWithUndo(offsetFriendTabs(reference, dues), "Tabs offset") }, { ids -> val opened = System.currentTimeMillis(); update(dues.map { if (it.id in ids && !it.settled && !it.owedByMe) it.recordNudgeOpened(opened) else it }) })
                "friendDetails" -> {
                    val reference = dues.firstOrNull { it.id == friendReferenceId }
                    val number = reference?.let { normalizePhone(it.phone) }
                    val friendDues = if (reference == null) emptyList() else dues.filter { due ->
                        !due.settled && if (number == null) due.id == reference.id else normalizePhone(due.phone) == number && due.name.trim().equals(reference.name.trim(), ignoreCase = true)
                    }
                    ListScreen("Friend’s tabs", "Open tabs for this friend.", friendDues, false, { screen = "friends" }, { d -> detailOrigin = "friendDetails"; selectedId = d.id; screen = "details" }, { d -> detailOrigin = "friendDetails"; selectedId = d.id; screen = "nudge" }, upi, { ids -> val opened = System.currentTimeMillis(); update(dues.map { if (it.id in ids && !it.settled && !it.owedByMe) it.recordNudgeOpened(opened) else it }) }, { d -> updateWithUndo(offsetFriendTabs(d, dues), "Tabs offset") })
                }
                "split" -> SplitDueScreen(dues, { back() }) { entries -> update(entries + dues); navigate("home") }
                "splitGroup" -> SplitGroupScreen(dues.filter { it.splitGroupId == splitGroupId }, { splitGroupId = null; screen = "friends" }, { d -> detailOrigin = "splitGroup"; selectedId = d.id; screen = "details" }, { d -> detailOrigin = "splitGroup"; selectedId = d.id; screen = "nudge" })
                "dues" -> DuesScreen(dues.filterNot { it.settled }, { back() }, { d -> selectedId = d.id; screen = "details" }, { d -> selectedId = d.id; screen = "nudge" }, upi, { ids -> val opened = System.currentTimeMillis(); update(dues.map { if (it.id in ids && !it.settled && !it.owedByMe) it.recordNudgeOpened(opened) else it }) }, { reference -> updateWithUndo(offsetFriendTabs(reference, dues), "Tabs offset") })
                "settled" -> SettledScreen(dues.filter { it.settled }, { back() }, { d -> selectedId = d.id; screen = "details" })
                "add" -> AddScreen(if (editing) selected else duplicateOf, { back() }, duplicateOf != null, { screen = "split" }) { due -> update(if (editing) dues.map { if (it.id == due.id) due else it } else listOf(due) + dues); selectedId = due.id; if (!editing) detailOrigin = addOrigin; editing = false; duplicateOf = null; screen = "details" }
                "settings" -> SettingsScreen(upi, name, reminderEnabled, backupStatus, { back() }, { enabled ->
                    if (enabled && Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else { reminderEnabled = enabled; store.remindersEnabled = enabled; scheduleReminders(context, enabled); backupStatus = if (enabled) "Daily reminders enabled." else "Reminders turned off." }
                }, { exportLauncher.launch("awkward-free-backup.json") }, { importLauncher.launch(arrayOf("application/json", "text/plain")) }, store.automaticSnapshotHealthy, quietHoursEnabled, { enabled -> quietHoursEnabled = enabled; store.quietHoursEnabled = enabled }, store, themeMode, onThemeMode, onChooseLocalData) { newUpi, newName -> upi = newUpi; name = newName; store.upi = newUpi; store.displayName = newName; screen = if (returnToNudge && selected != null) "nudge" else "home"; returnToNudge = false }
            }
            }
            if (visibleScreen in listOf("home", "friends", "settings")) BottomBar(visibleScreen,
                onSelect = { navigate(it) },
                onAdd = { addOrigin = if (screen in listOf("home", "friends", "settings")) screen else "home"; navigate("add") },
                modifier = Modifier.align(Alignment.BottomCenter))
        }
    }
    if (screen == "details") {
        ModalBottomSheet(onDismissRequest = { back() }) {
            Box(Modifier.fillMaxWidth()) {
            if (selected != null) DetailScreen(selected, { back() }, { editing = true; screen = "add" }, { selectedId = selected.id; screen = "nudge" }, { val items = dues.map { if (it.id == selected.id) it.copy(settled = !it.settled, paidAmount = if (it.settled && it.remaining().signum() == 0) "0.00" else it.paidAmount) else it }; if (!selected.settled) updateWithUndo(items, "Tab settled") else update(items) }, { updateWithUndo(dues.filterNot { it.id == selected.id }, "Tab deleted"); selectedId = null; screen = "home" }, { payment -> val items = dues.map { if (it.id == selected.id) it.recordPayment(payment) else it }; if (payment.compareTo(selected.remaining()) == 0) updateWithUndo(items, "Tab settled") else update(items) }, { duplicateOf = selected.copy(id = java.util.UUID.randomUUID().toString(), date = java.time.LocalDate.now().toString(), settled = false, lastNudged = 0L, nudgeHistory = emptyList(), paidAmount = "0.00", repeatMonthly = false, recurrenceThrough = "", splitGroupId = ""); editing = false; screen = "add" }, reminderEnabled, {
                scheduleFollowUp(context, localOwner, selected.id, selected.lastNudged)
                scope.launch { snackbarHost.showSnackbar("Follow-up snoozed for 3 days") }
            }) else EmptyFallback { screen = "home" }
            SnackbarHost(snackbarHost, Modifier.align(Alignment.BottomCenter).padding(12.dp))
            }
        }
    }
    if (screen == "nudge") {
        ModalBottomSheet(onDismissRequest = { back() }) {
            if (selected != null && !selected.owedByMe) NudgeScreen(selected, upi, { back() }, { returnToNudge = true; screen = "settings" }, reminderEnabled) { followUp -> val opened = System.currentTimeMillis(); update(dues.map { if (it.id == selected.id) it.recordNudgeOpened(opened) else it }); if (followUp) scheduleFollowUp(context, localOwner, selected.id, opened); screen = "details" } else EmptyFallback { screen = "home" }
        }
    }
    pendingBackup?.let { backup -> AlertDialog(onDismissRequest = { pendingBackup = null }, title = { Text("Restore backup?") }, text = { Text("This replaces your current dues, name and UPI ID with ${backup.dues.size} records from the backup. This cannot be undone unless you save a backup first.") }, confirmButton = { TextButton(onClick = { model.restore(backup) { success -> if (success) { upi = backup.upi; name = backup.displayName; selectedId = null; backupStatus = "Backup restored."; screen = "home" } else backupStatus = "Restore failed. Please try again." }; pendingBackup = null }) { Text("Replace and restore") } }, dismissButton = { TextButton(onClick = { pendingBackup = null }) { Text("Cancel") } }) }
}
@Composable internal fun BottomBar(screen: String, onSelect: (String) -> Unit, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(28.dp)
    val active = when (screen) {
        "friends" -> "friends"
        "settings" -> "settings"
        else -> "home"
    }
    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)
            .shadow(8.dp, shape)
            .background(scheme.surface.copy(alpha = .94f), shape)
            .border(1.dp, scheme.outline.copy(alpha = .65f), shape)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        val destinations = listOf("home" to "Dues", "friends" to "Friends", "add" to "Add", "settings" to "Settings")
        destinations.forEach { (route, label) ->
            val selected = active == route
            val icon = when (route) {
                "home" -> Icons.Outlined.ReceiptLong
                "friends" -> Icons.Outlined.People
                "settings" -> Icons.Outlined.Settings
                else -> Icons.Outlined.Add
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                if (route == "add") {
                    FilledIconButton(onClick = onAdd, modifier = Modifier.size(48.dp)) {
                        Icon(icon, contentDescription = "Add a due")
                    }
                } else {
                    IconButton(onClick = { onSelect(route) }, modifier = Modifier.size(48.dp).semantics { this.selected = selected }) {
                        Box(Modifier.size(40.dp).background(if (selected) scheme.primaryContainer else Color.Transparent, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                            Icon(icon, contentDescription = label, tint = if (selected) scheme.primary else scheme.onSurfaceVariant)
                        }
                    }
                    Text(label, style = MaterialTheme.typography.labelSmall, color = if (selected) scheme.primary else scheme.onSurfaceVariant, maxLines = 1)
                }
            }
        }
    }
}
