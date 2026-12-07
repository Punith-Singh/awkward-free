package com.punith.awkwardfree.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.punith.awkwardfree.ui.components.*
import com.punith.awkwardfree.data.Store
import com.punith.awkwardfree.reminders.scheduleReminders
import com.punith.awkwardfree.ui.theme.*

private val UpiPattern = Regex("[A-Za-z0-9._-]+@[A-Za-z0-9._-]+")
private val SoftLavender = Color(0xFFD2C9FF)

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
    val trimmedUpi = upi.trim()
    val trimmedName = name.trim()
    val upiInvalid = trimmedUpi.isNotEmpty() && !trimmedUpi.matches(UpiPattern)
    val changed = trimmedUpi != currentUpi.trim() || trimmedName != currentName.trim()
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
            .getOrNull().orEmpty()
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(PaddingValues(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 16.dp)),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Settings", color = MaterialTheme.colorScheme.onSurface, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        ProfileCard(
            name = currentName.trim(),
            upi = currentUpi.trim(),
            onEdit = { editingProfile = !editingProfile },
        )

        SectionLabel("APPEARANCE")
        SettingsGroup {
            Column(
                Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("App theme", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                ThemeSelector(themeMode, onThemeMode)
                Text(
                    when (themeMode) {
                        "Light" -> "Always use the light appearance."
                        "Dark" -> "Always use the dark appearance."
                        else -> "Matches your device appearance automatically."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        SectionLabel("PAYMENTS")
        SettingsGroup {
            SettingsRow(
                icon = Icons.Outlined.AccountCircle,
                title = "Payment profile",
                subtitle = if (currentUpi.isBlank()) "Set your name and UPI ID" else currentUpi,
                modifier = Modifier.clickable(role = Role.Button) { editingProfile = !editingProfile },
            ) {
                Icon(
                    if (editingProfile) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (editingProfile) {
                Column(
                    Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Input(name, { name = it }, "Your name (optional)", "How friends see you")
                    Input(upi, { upi = it }, "Your UPI ID", "yourname@upi")
                    Text(
                        if (upiInvalid) "Enter a valid UPI ID, like name@bank."
                        else "Included in your payment links. Check your details before sharing.",
                        color = if (upiInvalid) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Button(
                        onClick = {
                            save(trimmedUpi, trimmedName)
                            editingProfile = false
                        },
                        enabled = changed && !upiInvalid,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text("Save changes")
                    }
                }
            }
            RowDivider()
            val canShareQr = currentName.trim().isNotEmpty() && currentName.trim().length <= 200 &&
                currentUpi.trim().length <= 200 && currentUpi.trim().matches(UpiPattern)
            SettingsRow(
                icon = Icons.Outlined.QrCode,
                title = "My UPI QR",
                subtitle = if (canShareQr) "Show or share your payment QR" else "Save your name and UPI ID first",
                modifier = Modifier.clickable(enabled = canShareQr, role = Role.Button) { showQr = true },
            ) {
                Chevron()
            }
        }

        SectionLabel("NOTIFICATIONS")
        SettingsGroup {
            SettingsRow(
                icon = Icons.Outlined.Notifications,
                title = "Due-date reminders",
                subtitle = if (remindersEnabled) "Daily reminders enabled" else "Upcoming and overdue payments",
                modifier = Modifier.toggleable(
                    value = remindersEnabled, role = Role.Switch, onValueChange = setReminders,
                ),
            ) {
                Switch(checked = remindersEnabled, onCheckedChange = null)
            }
            RowDivider()
            SettingsRow(
                icon = Icons.Outlined.Schedule,
                title = "Reminder preferences",
                subtitle = "%02d:00 · %d day(s) before due".format(reminderHour, leadDays),
                modifier = Modifier.clickable(role = Role.Button) { advancedReminders = !advancedReminders },
            ) {
                Icon(
                    if (advancedReminders) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (advancedReminders) {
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
                        "Android may delay delivery. Overdue payments remain until settled.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        SectionLabel("BACKUP & RESTORE")
        if (reminderStore.hasUnreadableRecords()) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Some records could not be read", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                    Text("Readable dues are still available. Export the preserved original records before attempting recovery.", color = MaterialTheme.colorScheme.onErrorContainer)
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
                            } catch (_: Exception) {
                                android.widget.Toast.makeText(
                                    appContext, "Could not export recovery data", android.widget.Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    }
                    TextButton(onClick = { rawExport.launch("awkward-free-recovery.json") }) { Text("Export original records") }
                }
            }
        }
        if (onChooseLocalData != null) {
            OutlinedButton(onClick = onChooseLocalData, modifier = Modifier.fillMaxWidth()) { Text("Choose previous local data") }
        }
        if (!automaticSnapshotHealthy) Text("Automatic backup snapshot could not be updated. Your last backup may be out of date.", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
        SettingsGroup {
            SettingsRow(
                icon = Icons.Outlined.FileUpload,
                title = "Export backup",
                subtitle = "Save a copy of your dues, name and UPI ID.",
                modifier = Modifier.clickable(role = Role.Button, onClick = exportBackup)
            ) { Chevron() }
            RowDivider()
            SettingsRow(
                icon = Icons.Outlined.FileDownload,
                title = "Restore backup",
                subtitle = "Replace current data with a saved backup file.",
                modifier = Modifier.clickable(role = Role.Button, onClick = importBackup)
            ) { Chevron() }
        }
        if (backupStatus.isNotBlank()) {
            Row(
                Modifier.fillMaxWidth().background(Lavender, RoundedCornerShape(14.dp)).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Outlined.Info, contentDescription = null, tint = Violet, modifier = Modifier.size(18.dp))
                Text(backupStatus, color = Violet, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            }
        }
        Text(
            "Manual backup files contain names, phone numbers, dues and your UPI ID. Keep them private. Android backup is automatic only when enabled and may be delayed.",
            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(start = 4.dp)
        )

        SectionLabel("ABOUT")
        SettingsGroup {
            SettingsRow(
                icon = Icons.Outlined.Lock,
                title = "Your data, your control",
                subtitle = "Dues are stored on this device. Android may back up app data when encrypted device backup is enabled. Confirm payments yourself."
            )
            if (version.isNotBlank()) {
                RowDivider()
                SettingsRow(icon = Icons.Outlined.Info, title = "Version", subtitle = version)
            }
        }
        Spacer(Modifier.height(8.dp))
    }
    if (showQr) UpiQrDialog(currentUpi.trim(), currentName.trim()) { showQr = false }
}

@Composable
private fun ProfileCard(name: String, upi: String, onEdit: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Deep)
            .clickable(role = Role.Button, onClick = onEdit)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(42.dp).background(Lime, CircleShape), contentAlignment = Alignment.Center) {
            Text(
                name.take(1).uppercase().ifEmpty { "A" },
                color = Deep, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp,
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                name.ifEmpty { "Your profile" },
                color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(
                upi.ifEmpty { "Add your payment details" },
                color = SoftLavender, fontSize = 12.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Text("Edit", color = Lime, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ThemeSelector(selectedMode: String, onSelect: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(scheme.surfaceVariant)
            .padding(3.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        listOf("System", "Light", "Dark").forEach { mode ->
            val selected = selectedMode == mode
            val shape = RoundedCornerShape(11.dp)
            Box(
                Modifier.weight(1f).height(48.dp).clip(shape)
                    .background(if (selected) scheme.primary else Color.Transparent)
                    .selectable(selected = selected, role = Role.RadioButton) { onSelect(mode) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    mode,
                    color = if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = .6.sp,
        modifier = Modifier.padding(start = 4.dp, top = 6.dp)
    )
}

@Composable
private fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape)
            .background(scheme.surface)
            .border(1.dp, scheme.outline.copy(alpha = .45f), shape),
        content = content,
    )
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {}
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(Modifier.size(34.dp).background(Lavender, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = Violet, modifier = Modifier.size(18.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, lineHeight = 16.sp)
        }
        trailing()
    }
}

@Composable
private fun Chevron() {
    Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun RowDivider() {
    HorizontalDivider(color = MaterialTheme.colorScheme.outline, modifier = Modifier.padding(start = 56.dp))
}
