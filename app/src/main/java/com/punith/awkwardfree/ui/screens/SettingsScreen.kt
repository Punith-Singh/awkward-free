package com.punith.awkwardfree.ui.screens

import com.punith.awkwardfree.ui.components.revealOnChange
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.punith.awkwardfree.R

import com.punith.awkwardfree.util.reportFailure

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.punith.awkwardfree.ui.components.*
import com.punith.awkwardfree.data.Store
import com.punith.awkwardfree.reminders.scheduleReminders

private val UpiPattern = Regex("[A-Za-z0-9._-]+@[A-Za-z0-9._-]+")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsScreen(
    currentUpi: String,
    currentName: String,
    remindersEnabled: Boolean,
    backupStatus: String,
    back: () -> Unit,
    setReminders: (Boolean) -> Unit,
    exportBackup: () -> Unit,
    importBackup: () -> Unit,
    automaticSnapshotHealthy: Boolean,
    quietHoursEnabled: Boolean,
    setQuietHours: (Boolean) -> Unit,
    reminderStore: Store,
    themeMode: String = "System",
    onThemeMode: (String) -> Unit = {},
    onChooseLocalData: (() -> Unit)? = null,
    enqueueIO: (suspend () -> Unit) -> Unit,
    barClearance: Dp = 0.dp,
    save: (String, String) -> Unit
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    var reminderHour by remember(reminderStore) { mutableStateOf(reminderStore.reminderHour) }
    var leadDays by remember(reminderStore) { mutableStateOf(reminderStore.reminderLeadDays) }
    var payables by remember(reminderStore) { mutableStateOf(reminderStore.remindPayables) }
    var receivables by remember(reminderStore) { mutableStateOf(reminderStore.remindReceivables) }
    var upi by rememberSaveable(currentUpi) { mutableStateOf(currentUpi) }
    var name by rememberSaveable(currentName) { mutableStateOf(currentName) }
    var showQr by remember { mutableStateOf(false) }
    var editingProfile by rememberSaveable { mutableStateOf(false) }
    var advancedReminders by rememberSaveable { mutableStateOf(false) }
    var chooseTheme by rememberSaveable { mutableStateOf(false) }
    var showPrivacy by rememberSaveable { mutableStateOf(false) }
    val trimmedUpi = upi.trim()
    val trimmedName = name.trim()
    val upiInvalid = trimmedUpi.isNotEmpty() && !trimmedUpi.matches(UpiPattern)
    val changed = trimmedUpi != currentUpi.trim() || trimmedName != currentName.trim()
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
            .getOrNull().orEmpty()
    }

    val scheme = MaterialTheme.colorScheme
    val canShareQr = currentName.trim().isNotEmpty() && currentName.trim().length <= 200 &&
        currentUpi.trim().length <= 200 && currentUpi.trim().matches(UpiPattern)

    Column(
        Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState()).padding(bottom = 16.dp + barClearance),
    ) {
        Text(
            stringResource(R.string.loc_settings_settings),
            modifier = Modifier.padding(start = 24.dp, top = 24.dp, end = 24.dp, bottom = 10.dp),
            color = scheme.onSurface,
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
        )
        ProfileRow(currentName.trim(), currentUpi.trim()) {
            name = currentName
            upi = currentUpi
            editingProfile = true
        }

        SectionLabel("Preferences")
        SettingsRow(
            icon = Icons.Outlined.Palette,
            title = "Appearance",
            subtitle = null,
            modifier = Modifier.clickable(role = Role.Button) { chooseTheme = true },
        ) {
            Text(themeMode, color = scheme.onSurfaceVariant, fontSize = 13.sp)
            Chevron()
        }
        RowDivider()
        SettingsRow(
            icon = Icons.Outlined.Notifications,
            title = "Notifications",
            subtitle = if (remindersEnabled) "On" else "Off",
            modifier = Modifier.clickable(role = Role.Button) { advancedReminders = true },
        ) { Chevron() }

        SectionLabel("Payments")
        SettingsRow(
            icon = Icons.Outlined.QrCode,
            title = "My UPI QR",
            subtitle = if (canShareQr) "Receive payments" else "Set up payment details first",
            modifier = Modifier.clickable(role = Role.Button) {
                if (canShareQr) {
                    showQr = true
                } else {
                    name = currentName
                    upi = currentUpi
                    editingProfile = true
                }
            },
        ) { Chevron() }

        SectionLabel("Data & privacy")
        if (reminderStore.hasUnreadableRecords()) {
            Card(modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.loc_settings_some_records_could_not_be_read), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                    Text(stringResource(R.string.loc_settings_readable_dues_are_still_available_export_the_preserved_), color = MaterialTheme.colorScheme.onErrorContainer)
                    val rawExport = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
                        if (uri != null) enqueueIO {
                            try {
                                withContext(Dispatchers.IO) {
                                    val raw = reminderStore.unreadableRaw() ?: error("No recovery data")
                                    appContext.contentResolver.openOutputStream(uri)?.use {
                                        it.write(raw.toByteArray(Charsets.UTF_8))
                                    } ?: error("Cannot open file")
                                }
                            } catch (error: kotlinx.coroutines.CancellationException) {
                                throw error
                            } catch (failure: Exception) { reportFailure("Export recovery data", failure);
                                android.widget.Toast.makeText(
                                    appContext, "Could not export recovery data", android.widget.Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    }
                    TextButton(onClick = { rawExport.launch("awkward-free-recovery.json") }) { Text(stringResource(R.string.loc_settings_export_original_records)) }
                }
            }
        }
        if (onChooseLocalData != null) {
            SettingsRow(
                icon = Icons.Outlined.FolderOpen,
                title = "Choose previous data",
                subtitle = "Switch local data source",
                modifier = Modifier.clickable(role = Role.Button, onClick = onChooseLocalData),
            ) { Chevron() }
            RowDivider()
        }
        if (!automaticSnapshotHealthy) {
            Text(
                stringResource(R.string.loc_settings_automatic_backup_may_be_out_of_date_export_a_new_backup),
                color = scheme.error, fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
        }
        SettingsRow(
            icon = Icons.Outlined.FileUpload,
            title = "Export backup",
            subtitle = null,
            modifier = Modifier.clickable(role = Role.Button, onClick = exportBackup),
        ) { Chevron() }
        RowDivider()
        SettingsRow(
            icon = Icons.Outlined.FileDownload,
            title = "Restore backup",
            subtitle = null,
            modifier = Modifier.clickable(role = Role.Button, onClick = importBackup),
        ) { Chevron() }
        RowDivider()
        SettingsRow(
            icon = Icons.Outlined.Lock,
            title = "Privacy & storage",
            subtitle = null,
            modifier = Modifier.clickable(role = Role.Button) { showPrivacy = true },
        ) { Chevron() }
        if (backupStatus.isNotBlank()) {
            Text(
                backupStatus,
                color = scheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.revealOnChange(backupStatus).padding(horizontal = 24.dp, vertical = 8.dp),
            )
        }

        Column(
            Modifier.fillMaxWidth().padding(top = 26.dp, bottom = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(stringResource(R.string.loc_settings_awkward_free), color = scheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            if (version.isNotBlank()) {
                Text(stringResource(R.string.settings_version, version), color = scheme.onSurfaceVariant, fontSize = 12.sp)
            }
            Text(stringResource(R.string.loc_settings_made_for_friends), color = scheme.onSurfaceVariant, fontSize = 12.sp)
        }
    }

    if (chooseTheme) {
        AlertDialog(
            onDismissRequest = { chooseTheme = false },
            title = { Text(stringResource(R.string.loc_settings_appearance)) },
            text = {
                Column(Modifier.selectableGroup()) {
                    listOf("System", "Light", "Dark").forEach { mode ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 52.dp)
                                .selectable(
                                    selected = themeMode == mode,
                                    role = Role.RadioButton,
                                    onClick = {
                                        onThemeMode(mode)
                                        chooseTheme = false
                                    },
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            RadioButton(selected = themeMode == mode, onClick = null)
                            Column(Modifier.weight(1f)) {
                                Text(mode, fontWeight = FontWeight.Medium)
                                if (mode == "System") {
                                    Text(stringResource(R.string.loc_settings_follow_device_appearance), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { chooseTheme = false }) { Text(stringResource(R.string.loc_settings_cancel)) } },
        )
    }
    if (editingProfile) {
        SettingsSheet("Payment profile", { editingProfile = false }) {
            Text(
                stringResource(R.string.loc_settings_your_name_and_upi_id_appear_in_payment_links_and_remind),
                color = scheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            Input(name, { name = it }, "Your name (optional)", "How friends see you")
            Input(upi, { upi = it }, "Your UPI ID", "yourname@upi")
            if (upiInvalid) {
                Text(stringResource(R.string.loc_settings_enter_a_valid_upi_id_like_name_bank), color = scheme.error, fontSize = 13.sp)
            }
            Button(
                onClick = {
                    save(trimmedUpi, trimmedName)
                    editingProfile = false
                },
                enabled = changed && !upiInvalid,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp),
            ) { Text(stringResource(R.string.loc_settings_save_changes)) }
        }
    }
    if (advancedReminders) {
        SettingsSheet("Notifications", { advancedReminders = false }) {
            SettingsRow(
                icon = Icons.Outlined.Notifications,
                title = "Due-date reminders",
                subtitle = "Upcoming and overdue payments",
                modifier = Modifier.toggleable(
                    value = remindersEnabled, role = Role.Switch, onValueChange = setReminders,
                ),
            ) { Switch(checked = remindersEnabled, onCheckedChange = null) }
            RowDivider()
            SettingsRow(
                icon = Icons.Outlined.Bedtime,
                title = "Quiet hours",
                subtitle = "Pause reminders from 10 PM to 8 AM",
                modifier = Modifier.toggleable(
                    value = quietHoursEnabled, role = Role.Switch, onValueChange = setQuietHours,
                ),
            ) {
                Switch(checked = quietHoursEnabled, onCheckedChange = null)
            }
            RowDivider()
            SettingsRow(
                icon = Icons.Outlined.Notifications,
                title = "Payments to make",
                subtitle = "Money you owe",
                modifier = Modifier.toggleable(payables, role = Role.Switch) { value ->
                    payables = value
                    enqueueIO { withContext(Dispatchers.IO) { reminderStore.remindPayables = value } }
                },
            ) {
                Switch(payables, null)
            }
            RowDivider()
            SettingsRow(
                icon = Icons.Outlined.Notifications,
                title = "Payments to collect",
                subtitle = "Money owed to you",
                modifier = Modifier.toggleable(receivables, role = Role.Switch) { value ->
                    receivables = value
                    enqueueIO { withContext(Dispatchers.IO) { reminderStore.remindReceivables = value } }
                },
            ) {
                Switch(receivables, null)
            }
            RowDivider()
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Daily reminder time · %02d:00".format(reminderHour))
                Slider(
                    value = reminderHour.toFloat(),
                    onValueChange = { reminderHour = it.toInt() },
                    onValueChangeFinished = {
                        val value = reminderHour
                        enqueueIO {
                            withContext(Dispatchers.IO) {
                                reminderStore.reminderHour = value
                                scheduleReminders(appContext, reminderStore.remindersEnabled, replace = true)
                            }
                        }
                    },
                    valueRange = 8f..21f, steps = 12,
                )
                Text("Remind $leadDays day(s) before the due date")
                Slider(
                    value = leadDays.toFloat(),
                    onValueChange = { leadDays = it.toInt() },
                    onValueChangeFinished = {
                        val value = leadDays
                        enqueueIO { withContext(Dispatchers.IO) { reminderStore.reminderLeadDays = value } }
                    },
                    valueRange = 0f..7f, steps = 6,
                )
                Text(
                    stringResource(R.string.loc_settings_android_may_delay_delivery_overdue_payments_remain_unti),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    if (showPrivacy) {
        AlertDialog(
            onDismissRequest = { showPrivacy = false },
            title = { Text(stringResource(R.string.loc_settings_privacy_storage)) },
            text = {
                Text(
                    stringResource(R.string.loc_settings_dues_are_stored_on_this_device_no_account_is_required_a),
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(onClick = { showPrivacy = false }) {
                    Text(stringResource(R.string.loc_settings_done))
                }
            },
        )
    }
    if (showQr) UpiQrDialog(currentUpi.trim(), currentName.trim()) { showQr = false }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSheet(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .imePadding().padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(title, modifier = Modifier.semantics { heading() }, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun ProfileRow(name: String, upi: String, onEdit: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onEdit)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier.size(48.dp).background(scheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (name.isBlank()) {
                Icon(Icons.Outlined.Person, null, tint = scheme.onPrimaryContainer)
            } else {
                Text(
                    name.take(1).uppercase(), color = scheme.onPrimaryContainer,
                    fontWeight = FontWeight.Bold, fontSize = 19.sp,
                )
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                name.ifEmpty { "Your profile" }, color = scheme.onSurface,
                fontWeight = FontWeight.SemiBold, fontSize = 17.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(
                upi.ifEmpty { "Set up your payment profile" },
                color = scheme.onSurfaceVariant, fontSize = 13.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Text(stringResource(R.string.loc_settings_edit), color = scheme.primary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 24.dp, top = 22.dp, end = 24.dp, bottom = 4.dp),
    )
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 24.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = scheme.onSurface, fontWeight = FontWeight.Medium, fontSize = 15.sp)
            if (subtitle != null) {
                Text(
                    subtitle,
                    modifier = Modifier.revealOnChange(subtitle, 3.dp),
                    color = scheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )
            }
        }
        trailing()
    }
}

@Composable
private fun Chevron() {
    Icon(
        Icons.Outlined.ChevronRight, contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(18.dp),
    )
}

@Composable
private fun RowDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outline.copy(alpha = .45f),
        modifier = Modifier.padding(start = 58.dp, end = 24.dp),
    )
}
