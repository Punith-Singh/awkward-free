package com.punith.awkwardfree.navigation

import com.punith.awkwardfree.ui.components.revealOnChange
import com.punith.awkwardfree.ui.components.pressFeedback
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.LocalIndication
import androidx.compose.ui.res.stringResource
import com.punith.awkwardfree.R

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
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.core.content.ContextCompat
import com.punith.awkwardfree.reminders.scheduleReminders
import com.punith.awkwardfree.reminders.scheduleFollowUp
import com.punith.awkwardfree.reminders.NotificationTarget
import com.punith.awkwardfree.reminders.resolveNotificationTarget
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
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
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.scale
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.punith.awkwardfree.data.*
import com.punith.awkwardfree.model.*
import com.punith.awkwardfree.ui.components.*
import com.punith.awkwardfree.ui.screens.*
import com.punith.awkwardfree.ui.theme.*
import com.punith.awkwardfree.util.reportFailure

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun AwkwardApp(store: Store, localOwner: String, quickAddPending: Boolean = false, onQuickAddHandled: () -> Unit = {}, notificationTarget: NotificationTarget? = null, themeMode: String = "System", onThemeMode: (String) -> Unit = {}, onChooseLocalData: (() -> Unit)? = null, onNotificationHandled: () -> Unit = {}) {
    val model: DuesViewModel = viewModel(key = "dues:$localOwner", factory = remember(store) {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
                require(modelClass == DuesViewModel::class.java)
                return DuesViewModel(DueRepository(store), extras.createSavedStateHandle()) as T
            }
        }
    })
    val dues by model.dues.collectAsState()
    val ready by model.ready.collectAsState()
    val storageError by model.error.collectAsState()
    val formStateHolder = rememberSaveableStateHolder()
    LaunchedEffect(model.screen) {
        if (model.screen != AppRoute.ADD) formStateHolder.removeState("add-form")
        if (model.screen != AppRoute.SPLIT) formStateHolder.removeState("split-form")
    }
    if (!ready) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (storageError == null) CircularProgressIndicator()
            else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(storageError.orEmpty())
                TextButton(onClick = model::refresh) { Text(stringResource(R.string.common_retry)) }
            }
        }
        return
    }
    var upi by rememberSaveable { mutableStateOf(store.upi) }
    var name by rememberSaveable { mutableStateOf(store.displayName) }
    val context = LocalContext.current
    val appContext = context.applicationContext
    val snackbarHost = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(store) { scheduleReminders(appContext, store.remindersEnabled) }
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
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        reminderEnabled = granted; model.enqueueIO { withContext(Dispatchers.IO) { store.remindersEnabled = granted; scheduleReminders(appContext, granted) } }
        model.backupStatus = if (granted) "Daily reminders enabled." else "Notification permission was not granted."
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) model.enqueueIO {
            try {
                withContext(Dispatchers.IO) {
                    appContext.contentResolver.openOutputStream(uri)?.use { it.write(store.exportBackup().toByteArray(Charsets.UTF_8)) } ?: error("Cannot open file")
                }
                model.backupStatus = "Backup saved."
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (failure: Exception) { reportFailure("Export backup", failure); model.backupStatus = "Couldn't save backup. Please try again." }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) model.enqueueIO {
            try {
                model.pendingBackup = withContext(Dispatchers.IO) {
                    val data = appContext.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { reader ->
                        val chars = CharArray(2_000_001)
                        var size = 0
                        while (size < chars.size) {
                            val n = reader.read(chars, size, chars.size - size)
                            if (n < 0) break
                            size += n
                        }
                        require(size <= 2_000_000)
                        String(chars, 0, size)
                    } ?: error("Cannot open file")
                    store.parseBackup(data)
                }
                model.backupStatus = ""
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (failure: Exception) { reportFailure("Import backup", failure); model.backupStatus = "This backup couldn't be read. Your current data is unchanged." }
        }
    }
    val selected = dues.firstOrNull { it.id == model.selectedId }
    fun update(items: List<Due>) { model.update(items) }
    fun updateWithUndo(items: List<Due>, label: String) {
        val previous = dues
        val current = materializeMonthly(items, java.time.LocalDate.now())
        val undo = DueUndo.between(previous, current)
        model.update(current) {
            if (undo != null) {
                snackbarHost.currentSnackbarData?.dismiss()
                scope.launch {
                    val result = snackbarHost.showSnackbar(label, actionLabel = "Undo", duration = SnackbarDuration.Long)
                    if (result == SnackbarResult.ActionPerformed) {
                        val restored = undo.restore(model.dues.value)
                        if (restored != null) update(restored)
                        else snackbarHost.showSnackbar("Couldn’t undo because a tab changed.")
                    }
                }
            }
        }
    }
    fun navigate(target: AppRoute) {
        if (model.formBusy) {
            return
        }
        model.clearFormFeedback()
        model.splitGroupId = null
        model.duplicateOf = null
        model.editing = false
        model.returnToNudge = false
        model.screen = target
    }
    fun back() {
        if (model.formBusy) return
        model.clearFormFeedback()
        if (model.screen == AppRoute.SPLIT) {
            model.screen = AppRoute.ADD
            return
        }
        model.screen = when (model.screen) {
            AppRoute.DETAILS -> model.detailOrigin
            AppRoute.NUDGE -> AppRoute.DETAILS
            AppRoute.ADD -> if ((model.editing || model.duplicateOf != null) && selected != null) AppRoute.DETAILS else model.addOrigin
            AppRoute.FRIEND_DETAILS, AppRoute.SPLIT_GROUP -> AppRoute.FRIENDS
            AppRoute.SETTINGS -> if (model.returnToNudge && selected != null) AppRoute.NUDGE else AppRoute.HOME
            else -> AppRoute.HOME
        }
        model.duplicateOf = null
        model.editing = false
        model.returnToNudge = false
    }
    val inForm = model.screen == AppRoute.ADD || model.screen == AppRoute.SPLIT
    LaunchedEffect(quickAddPending, inForm, model.formBusy) {
        if (quickAddPending && !inForm && !model.formBusy) {
            model.addOrigin = AppRoute.HOME
            navigate(AppRoute.ADD)
            onQuickAddHandled()
        }
    }
    LaunchedEffect(notificationTarget, inForm, model.formBusy) {
        val target = notificationTarget
        if (target != null && !inForm && !model.formBusy) {
            val resolved = resolveNotificationTarget(target, localOwner, dues)
            if (resolved != null) {
                model.duplicateOf = null
                model.editing = false
                model.returnToNudge = false
                model.selectedId = resolved.first
                model.detailOrigin = AppRoute.HOME
                model.screen = resolved.second
            }
            onNotificationHandled()
        }
    }
    LaunchedEffect(storageError) {
        storageError?.let {
            snackbarHost.currentSnackbarData?.dismiss()
            snackbarHost.showSnackbar(it, duration = SnackbarDuration.Long)
        }
    }
    LaunchedEffect(model.formNotice) {
        val notice = model.formNotice
        val id = model.formNoticeId
        if (notice != null) {
            snackbarHost.currentSnackbarData?.dismiss()
            val result = snackbarHost.showSnackbar(
                notice, actionLabel = if (id == null) null else "Open tab", duration = SnackbarDuration.Short,
            )
            model.consumeFormNotice()
            if (result == SnackbarResult.ActionPerformed && id != null && model.screen == AppRoute.HOME) {
                model.selectedId = id
                model.detailOrigin = AppRoute.HOME
                model.screen = AppRoute.DETAILS
            }
        }
    }
    BackHandler(enabled = model.screen != AppRoute.HOME) { back() }
    val visibleScreen = if (model.screen == AppRoute.DETAILS || model.screen == AppRoute.NUDGE) model.detailOrigin else model.screen
    val showBottomBar = visibleScreen in listOf(AppRoute.HOME, AppRoute.FRIENDS, AppRoute.SETTINGS)
    val layoutDirection = LocalLayoutDirection.current
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHost) },
        bottomBar = {
            if (showBottomBar) {
                BottomBar(
                    screen = visibleScreen,
                    onSelect = { navigate(it) },
                    onAdd = {
                        model.addOrigin = visibleScreen
                        navigate(AppRoute.ADD)
                    }
                )
            }
        }
    ) { padding ->
        // Let the tab content scroll behind the translucent bar, with room to scroll clear of it.
        val barClearance = if (showBottomBar) padding.calculateBottomPadding() else 0.dp
        val screenPadding = PaddingValues(
            start = padding.calculateStartPadding(layoutDirection),
            top = padding.calculateTopPadding(),
            end = padding.calculateEndPadding(layoutDirection),
            bottom = if (showBottomBar) 0.dp else padding.calculateBottomPadding(),
        )
        Box(Modifier.fillMaxSize().padding(screenPadding).revealOnChange(visibleScreen)) {
            when (visibleScreen) {
                AppRoute.HOME -> DuesDashboard(
                    dues = dues,
                    friends = { navigate(AppRoute.FRIENDS) },
                    add = {
                        model.addOrigin = AppRoute.HOME
                        navigate(AppRoute.ADD)
                    },
                    details = { due ->
                        model.detailOrigin = AppRoute.HOME
                        model.selectedId = due.id
                        model.screen = AppRoute.DETAILS
                    },
                    nudge = { due ->
                        model.detailOrigin = AppRoute.HOME
                        model.selectedId = due.id
                        model.screen = AppRoute.NUDGE
                    },
                    animateBalances = model.screen == AppRoute.HOME,
                    barClearance = barClearance,
                )
                AppRoute.FRIENDS -> FriendsScreen(dues, upi, { d -> model.friendReferenceId = d.id; model.screen = AppRoute.FRIEND_DETAILS }, { d -> model.detailOrigin = AppRoute.FRIENDS; model.selectedId = d.id; model.screen = AppRoute.NUDGE }, { id -> model.splitGroupId = id; model.screen = AppRoute.SPLIT_GROUP }, { reference -> updateWithUndo(offsetFriendTabs(reference, dues), "Tabs offset") }, { ids -> val opened = System.currentTimeMillis(); update(dues.map { if (it.id in ids && !it.settled && !it.owedByMe) it.recordNudgeOpened(opened) else it }) }, barClearance = barClearance)
                AppRoute.FRIEND_DETAILS -> {
                    val reference = dues.firstOrNull { it.id == model.friendReferenceId }
                    val number = reference?.let { normalizePhone(it.phone) }
                    val friendDues = if (reference == null) emptyList() else dues.filter { due ->
                        !due.settled && if (number == null) due.id == reference.id else normalizePhone(due.phone) == number && due.name.trim().equals(reference.name.trim(), ignoreCase = true)
                    }
                    ListScreen("Friend’s tabs", "Open tabs for this friend.", friendDues, false, { model.screen = AppRoute.FRIENDS }, { d -> model.detailOrigin = AppRoute.FRIEND_DETAILS; model.selectedId = d.id; model.screen = AppRoute.DETAILS }, { d -> model.detailOrigin = AppRoute.FRIEND_DETAILS; model.selectedId = d.id; model.screen = AppRoute.NUDGE }, upi, { ids -> val opened = System.currentTimeMillis(); update(dues.map { if (it.id in ids && !it.settled && !it.owedByMe) it.recordNudgeOpened(opened) else it }) }, { d -> updateWithUndo(offsetFriendTabs(d, dues), "Tabs offset") })
                }
                AppRoute.SPLIT -> formStateHolder.SaveableStateProvider("split-form") {
                    SplitDueScreen(
                        dues, { back() }, saving = model.formBusy, saveError = model.formError,
                    ) { entries -> model.submitForm(entries) }
                }
                AppRoute.SPLIT_GROUP -> SplitGroupScreen(dues.filter { it.splitGroupId == model.splitGroupId }, { model.splitGroupId = null; model.screen = AppRoute.FRIENDS }, { d -> model.detailOrigin = AppRoute.SPLIT_GROUP; model.selectedId = d.id; model.screen = AppRoute.DETAILS }, { d -> model.detailOrigin = AppRoute.SPLIT_GROUP; model.selectedId = d.id; model.screen = AppRoute.NUDGE })
                AppRoute.DUES -> DuesScreen(dues.filterNot { it.settled }, { back() }, { d -> model.detailOrigin = AppRoute.DUES; model.selectedId = d.id; model.screen = AppRoute.DETAILS }, { d -> model.detailOrigin = AppRoute.DUES; model.selectedId = d.id; model.screen = AppRoute.NUDGE }, upi, { ids -> val opened = System.currentTimeMillis(); update(dues.map { if (it.id in ids && !it.settled && !it.owedByMe) it.recordNudgeOpened(opened) else it }) }, { reference -> updateWithUndo(offsetFriendTabs(reference, dues), "Tabs offset") })
                AppRoute.SETTLED -> SettledScreen(dues.filter { it.settled }, { back() }, { d -> model.detailOrigin = AppRoute.SETTLED; model.selectedId = d.id; model.screen = AppRoute.DETAILS })
                AppRoute.ADD -> formStateHolder.SaveableStateProvider("add-form") {
                    AddScreen(
                        if (model.editing) selected else model.duplicateOf,
                        { back() }, model.duplicateOf != null,
                        { model.clearFormFeedback(); model.screen = AppRoute.SPLIT },
                        saving = model.formBusy, saveError = model.formError, existingDues = dues,
                    ) { due -> model.submitForm(listOf(due), model.editing) }
                }
                AppRoute.SETTINGS -> SettingsScreen(upi, name, reminderEnabled, model.backupStatus, { back() }, { enabled ->
                    if (enabled && Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else { reminderEnabled = enabled; model.enqueueIO { withContext(Dispatchers.IO) { store.remindersEnabled = enabled; scheduleReminders(appContext, enabled) } }; model.backupStatus = if (enabled) "Daily reminders enabled." else "Reminders turned off." }
                }, { exportLauncher.launch("awkward-free-backup.json") }, { importLauncher.launch(arrayOf("application/json", "text/plain")) }, store.automaticSnapshotHealthy, quietHoursEnabled, { enabled -> quietHoursEnabled = enabled; model.enqueueIO { withContext(Dispatchers.IO) { store.quietHoursEnabled = enabled } } }, store, themeMode, onThemeMode, onChooseLocalData, model::enqueueIO, barClearance = barClearance) { newUpi, newName -> upi = newUpi; name = newName; model.enqueueIO { withContext(Dispatchers.IO) { store.upi = newUpi; store.displayName = newName } }; model.screen = if (model.returnToNudge && selected != null) AppRoute.NUDGE else AppRoute.SETTINGS; model.returnToNudge = false }
                AppRoute.DETAILS, AppRoute.NUDGE -> EmptyFallback { navigate(AppRoute.HOME) }
            }
        }
    }
    if (model.screen == AppRoute.DETAILS) {
        ModalBottomSheet(
            onDismissRequest = { back() },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Box(Modifier.fillMaxWidth()) {
            if (selected != null) DetailScreen(selected, { back() }, { model.editing = true; model.screen = AppRoute.ADD }, { model.selectedId = selected.id; model.screen = AppRoute.NUDGE }, { val items = dues.map { if (it.id == selected.id) it.copy(settled = !it.settled, paidAmount = if (it.settled && it.remaining().signum() == 0) "0.00" else it.paidAmount) else it }; if (!selected.settled) updateWithUndo(items, "Tab settled") else update(items) }, { updateWithUndo(dues.filterNot { it.id == selected.id }, "Tab deleted"); model.selectedId = null; model.screen = AppRoute.HOME }, { payment -> val items = dues.map { if (it.id == selected.id) it.recordPayment(payment) else it }; if (payment.compareTo(selected.remaining()) == 0) updateWithUndo(items, "Tab settled") else update(items) }, { model.duplicateOf = selected.copy(id = java.util.UUID.randomUUID().toString(), date = java.time.LocalDate.now().toString(), settled = false, lastNudged = 0L, nudgeHistory = emptyList(), paidAmount = "0.00", repeatMonthly = false, recurrenceThrough = "", splitGroupId = ""); model.editing = false; model.screen = AppRoute.ADD }, reminderEnabled, {
                scheduleFollowUp(context, localOwner, selected.id, selected.lastNudged)
                scope.launch { snackbarHost.showSnackbar("Follow-up snoozed for 3 days") }
            }) else EmptyFallback { model.screen = AppRoute.HOME }
            SnackbarHost(snackbarHost, Modifier.align(Alignment.BottomCenter).padding(12.dp))
            }
        }
    }
    if (model.screen == AppRoute.NUDGE) {
        ModalBottomSheet(onDismissRequest = { back() }) {
            if (selected != null && !selected.owedByMe) {
                NudgeScreen(
                    selected, upi, { back() },
                    { model.returnToNudge = true; model.screen = AppRoute.SETTINGS },
                    reminderEnabled
                ) { followUp ->
                    val opened = System.currentTimeMillis()
                    update(dues.map { if (it.id == selected.id) it.recordNudgeOpened(opened) else it })
                    if (followUp) {
                        scheduleFollowUp(context, localOwner, selected.id, opened)
                    }
                    model.screen = AppRoute.DETAILS
                }
            } else {
                EmptyFallback { model.screen = AppRoute.HOME }
            }
        }
    }
    FormPersistenceDialog(
        saving = model.formSaving,
        needsVerification = model.formNeedsVerification,
        onVerify = model::retryFormVerification,
        onLeave = model::leaveUnverifiedForm,
    )
    model.pendingBackup?.let { backup -> AlertDialog(onDismissRequest = { model.pendingBackup = null }, title = { Text(stringResource(R.string.restore_backup_title)) }, text = { Text(stringResource(R.string.restore_backup_body, backup.dues.size)) }, confirmButton = { TextButton(onClick = { model.restore(backup) { success -> if (success) { upi = backup.upi; name = backup.displayName; model.selectedId = null; model.backupStatus = "Backup restored."; model.screen = AppRoute.HOME } else model.backupStatus = "Restore failed. Please try again." }; model.pendingBackup = null }) { Text(stringResource(R.string.restore_backup_confirm)) } }, dismissButton = { TextButton(onClick = { model.pendingBackup = null }) { Text(stringResource(R.string.common_cancel)) } }) }
}
@Composable
internal fun BottomBar(
    screen: AppRoute,
    onSelect: (AppRoute) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(26.dp)
    val haptic = LocalHapticFeedback.current
    val addDueLabel = stringResource(R.string.nav_add_due)
    val largeText = LocalDensity.current.fontScale >= 1.3f
    val glassFill = Brush.verticalGradient(
        listOf(
            scheme.surface.copy(alpha = .96f),
            scheme.surfaceContainerHigh.copy(alpha = .92f),
        ),
    )
    val glassEdge = Brush.verticalGradient(
        listOf(
            scheme.onSurface.copy(alpha = .18f),
            scheme.outline.copy(alpha = .30f),
        ),
    )
    Box(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.widthIn(max = 420.dp).fillMaxWidth()
                .heightIn(min = if (largeText) 70.dp else 60.dp)
                .shadow(4.dp, shape, clip = false)
                .clip(shape)
                .background(glassFill)
                .border(1.dp, glassEdge, shape)
                .padding(horizontal = 4.dp, vertical = 4.dp)
                .selectableGroup(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            listOf(
                AppRoute.HOME to stringResource(R.string.nav_dues),
                AppRoute.FRIENDS to stringResource(R.string.nav_friends),
                AppRoute.ADD to stringResource(R.string.nav_add),
                AppRoute.SETTINGS to stringResource(R.string.nav_settings),
            ).forEach { (route, label) ->
                val icon = when (route) {
                    AppRoute.HOME -> Icons.Outlined.ReceiptLong
                    AppRoute.FRIENDS -> Icons.Outlined.People
                    AppRoute.SETTINGS -> Icons.Outlined.Settings
                    else -> Icons.Outlined.Add
                }
                if (route == AppRoute.ADD) {
                    val presses = remember { MutableInteractionSource() }
                    Box(
                        Modifier
                            .weight(1f)
                            .height(48.dp)
                            .pressFeedback(presses)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(
                                interactionSource = presses,
                                indication = LocalIndication.current,
                                role = Role.Button,
                            ) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onAdd()
                            }
                            .semantics { contentDescription = addDueLabel },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier.size(36.dp).background(scheme.primary, RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(icon, null, tint = scheme.onPrimary, modifier = Modifier.size(22.dp))
                        }
                    }
                } else {
                    val selected = screen == route
                    val color by animateColorAsState(
                        if (selected) scheme.primary else scheme.onSurfaceVariant,
                        label = "navigation tint",
                    )
                    val indicator by animateColorAsState(
                        if (selected) scheme.primaryContainer else Color.Transparent,
                        label = "navigation indicator",
                    )
                    val iconScale by animateFloatAsState(
                        if (selected) 1.06f else 1f,
                        animationSpec = spring(),
                        label = "navigation icon scale",
                    )
                    Column(
                        Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
                            .selectable(selected = selected, role = Role.Tab, onClick = {
                                if (!selected) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                                onSelect(route)
                            }).padding(vertical = 3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            Modifier.size(width = 38.dp, height = 26.dp).background(indicator, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp).scale(iconScale))
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            label, color = color, fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = if (largeText) 2 else 1,
                        )
                    }
                }
            }
        }
    }
}
