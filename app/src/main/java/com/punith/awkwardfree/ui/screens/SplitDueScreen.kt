package com.punith.awkwardfree.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import com.punith.awkwardfree.ui.components.revealOnChange
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.punith.awkwardfree.R

import com.punith.awkwardfree.util.reportFailure

import android.app.DatePickerDialog
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.punith.awkwardfree.model.Due
import com.punith.awkwardfree.model.splitShares
import com.punith.awkwardfree.model.savedContactSuggestions
import com.punith.awkwardfree.ui.components.Avatar
import com.punith.awkwardfree.model.SplitFormSnapshot
import com.punith.awkwardfree.model.splitEntryId
import com.punith.awkwardfree.ui.components.DiscardChangesDialog
import java.util.UUID
import com.punith.awkwardfree.model.normalizePhone
import java.util.Locale
import com.punith.awkwardfree.ui.components.BackHeader
import com.punith.awkwardfree.util.dateLabel
import com.punith.awkwardfree.util.money
import java.math.BigDecimal
import java.time.LocalDate

private data class SplitPerson(val name: String = "", val phone: String = "", val share: String = "")

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun SplitDueScreen(existingDues: List<Due>, back: () -> Unit, saving: Boolean = false, saveError: String? = null, save: (List<Due>) -> Unit) {
    val context = LocalContext.current
    val draftGroupId = rememberSaveable { UUID.randomUUID().toString() }
    val initialDate = rememberSaveable { LocalDate.now().toString() }
    val people = rememberSaveable(saver = listSaver<SnapshotStateList<SplitPerson>, String>(
        save = { list -> list.flatMap { listOf(it.name, it.phone, it.share) } },
        restore = { values -> mutableStateListOf<SplitPerson>().apply {
            addAll(values.chunked(3).map { SplitPerson(it[0], it[1], it[2]) })
        } }
    )) { mutableStateListOf(SplitPerson(), SplitPerson()) }
    var amount by rememberSaveable { mutableStateOf("") }
    var mode by rememberSaveable { mutableStateOf("Equal") }
    var includeMe by rememberSaveable { mutableStateOf(false) }
    var myShare by rememberSaveable { mutableStateOf("") }
    var paidByMe by rememberSaveable { mutableStateOf(true) }
    var payerIndex by rememberSaveable { mutableIntStateOf(0) }
    var contactIndex by rememberSaveable { mutableIntStateOf(-1) }
    var reason by rememberSaveable { mutableStateOf("") }
    var dueDateText by rememberSaveable { mutableStateOf(initialDate) }
    val dueDate = LocalDate.parse(dueDateText)
    var error by rememberSaveable { mutableStateOf("") }
    var preview by remember { mutableStateOf<List<Due>?>(null) }
    val contactLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data
        val index = contactIndex
        if (result.resultCode == Activity.RESULT_OK && uri != null && index in people.indices) {
            try {
                val columns = arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER)
                context.contentResolver.query(uri, columns, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val raw = cursor.getString(1).orEmpty()
                        people[index] = people[index].copy(name = cursor.getString(0).orEmpty().trim(), phone = normalizePhone(raw) ?: raw)
                    }
                }
            } catch (failure: Exception) { reportFailure("Read split contact", failure); error = "Could not read contact. Enter their details manually." }
        }
    }
    val scheme = MaterialTheme.colorScheme
    var step by rememberSaveable { mutableIntStateOf(0) }
    var phoneEditor by rememberSaveable { mutableIntStateOf(-1) }
    val total = amount.toBigDecimalOrNull()
    val shareInputs = (if (includeMe) listOf(myShare) else emptyList()) + people.map { it.share }
    val exactShares = remember(total, mode, shareInputs) {
        if (total == null || total.signum() <= 0 || total.scale() > 2 || total > BigDecimal("10000000") || shareInputs.isEmpty()) {
            null
        } else {
            runCatching { splitShares(total, mode, shareInputs) }.getOrNull()
        }
    }
    val myExactShare = if (includeMe) exactShares?.firstOrNull() else null
    val friendExactShares = if (includeMe) exactShares?.drop(1) else exactShares
    val initial = SplitFormSnapshot("", "", initialDate, "Equal", false, "", true, 0, List(2) { Triple("", "", "") })
    val current = SplitFormSnapshot(
        amount, reason, dueDateText, mode, includeMe, myShare, paidByMe, payerIndex,
        people.map { Triple(it.name, it.phone, it.share) },
    )
    val dirty = current != initial
    var discard by rememberSaveable { mutableStateOf(false) }
    fun requestBack() {
        if (saving) return
        if (preview != null) {
            preview = null
        } else if (step > 0) {
            step = 0
            error = ""
        } else if (dirty) {
            discard = true
        } else {
            back()
        }
    }
    androidx.activity.compose.BackHandler { requestBack() }
    if (discard) {
        DiscardChangesDialog(onKeep = { discard = false }, onDiscard = { discard = false; back() })
    }
    Column(Modifier.fillMaxSize().background(scheme.surface).imePadding()) {
        Box(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
            BackHeader(stringResource(R.string.split_expense)) { requestBack() }
        }
        HorizontalDivider(color = scheme.outline.copy(alpha = .35f))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(stringResource(R.string.split_expense_step), stringResource(R.string.split_people_step)).forEachIndexed { index, label ->
                val track by animateColorAsState(
                    if (index <= step) scheme.primary else scheme.surfaceVariant,
                    tween(200),
                    label = "Step progress",
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(
                        Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(3.dp))
                            .background(track),
                    )
                    Text(
                        "${index + 1}. $label",
                        fontSize = 12.sp,
                        fontWeight = if (step == index) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (step == index) scheme.primary else scheme.onSurfaceVariant,
                    )
                }
            }
        }
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .revealOnChange(step)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (step == 0) {
                Text(stringResource(R.string.loc_split_expense_details), modifier = Modifier.semantics { heading() }, fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.loc_split_who_paid), fontSize = 13.sp, color = scheme.onSurfaceVariant)
                SplitChoice(listOf("I paid", "A friend paid"), if (paidByMe) "I paid" else "A friend paid") {
                    paidByMe = it == "I paid"
                    if (!paidByMe) includeMe = true
                    error = ""
                }
                if (!paidByMe) {
                    Text(stringResource(R.string.loc_split_only_your_share_owed_to_the_payer_will_be_recorded), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it; error = "" },
                    label = { Text(stringResource(R.string.loc_split_bill_total)) },
                    prefix = { Text("₹ ") },
                    textStyle = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = reason, onValueChange = { reason = it; error = "" },
                    label = { Text(stringResource(R.string.loc_split_what_for)) }, placeholder = { Text(stringResource(R.string.loc_split_e_g_weekend_trip)) },
                    shape = RoundedCornerShape(14.dp), singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(
                    onClick = {
                        DatePickerDialog(context, { _, year, month, day ->
                            dueDateText = LocalDate.of(year, month + 1, day).toString()
                        }, dueDate.year, dueDate.monthValue - 1, dueDate.dayOfMonth).show()
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = scheme.onSurface),
                ) {
                    Icon(Icons.Outlined.CalendarToday, null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Due ${dateLabel(dueDateText)}", modifier = Modifier.weight(1f))
                    Icon(Icons.Outlined.ChevronRight, null)
                }
            } else {
                Text(stringResource(R.string.loc_split_people_shares), modifier = Modifier.semantics { heading() }, fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    Modifier.fillMaxWidth().background(scheme.surfaceVariant.copy(alpha = .45f), RoundedCornerShape(12.dp)).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.loc_split_bill_total), color = scheme.onSurfaceVariant, fontSize = 12.sp)
                        Text(money(amount), fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                        Text(stringResource(if (paidByMe) R.string.split_to_collect else R.string.common_you_owe), color = scheme.onSurfaceVariant, fontSize = 12.sp)
                        val recorded = if (paidByMe) friendExactShares?.fold(BigDecimal.ZERO, BigDecimal::add) else myExactShare
                        Text(recorded?.let { money(it.toPlainString()) } ?: "—", color = if (paidByMe) scheme.primary else scheme.error, fontWeight = FontWeight.SemiBold)
                    }
                }
                Text(stringResource(R.string.loc_split_split_method), fontSize = 13.sp, color = scheme.onSurfaceVariant)
                SplitChoice(listOf("Equal", "Amount", "Percent"), mode) { mode = it; error = "" }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = includeMe, onCheckedChange = { includeMe = it; error = "" }, enabled = paidByMe)
                    Text(stringResource(R.string.loc_split_include_my_share), modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
                }
                if (includeMe && myExactShare != null) {
                    Text("Your share · " + money(myExactShare.toPlainString()), color = scheme.primary, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                }
                if (includeMe && mode != "Equal") {
                    OutlinedTextField(
                        value = myShare, onValueChange = { myShare = it; error = "" },
                        label = { Text(if (mode == "Percent") "My share (%)" else "My share (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp),
                    )
                }
                Text(stringResource(R.string.split_friends_count, people.size), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                people.forEachIndexed { index, person ->
                    key(index) {
                        Column(
                            modifier = Modifier.revealOnChange(index, 5.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(
                                    value = person.name, onValueChange = { people[index] = person.copy(name = it); error = "" },
                                    label = { Text(stringResource(R.string.split_friend_index, index + 1)) },
                                    singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp),
                                    trailingIcon = {
                                        IconButton(onClick = {
                                            contactIndex = index
                                            try {
                                                contactLauncher.launch(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI))
                                            } catch (failure: ActivityNotFoundException) { reportFailure("Launch split contact picker", failure);
                                                error = "Contact picker unavailable. Enter the details manually."
                                            }
                                        }) { Icon(Icons.Outlined.Contacts, stringResource(R.string.loc_split_choose_contact)) }
                                    },
                                )
                                if (people.size > if (includeMe) 1 else 2) {
                                    IconButton(onClick = {
                                        people.removeAt(index)
                                        payerIndex = 0
                                        phoneEditor = -1
                                    }) { Icon(Icons.Outlined.Close, stringResource(R.string.loc_split_remove_friend)) }
                                }
                            }
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TextButton(onClick = { phoneEditor = if (phoneEditor == index) -1 else index }) {
                                    Text(if (person.phone.isBlank()) "Add WhatsApp number" else "Edit WhatsApp number")
                                }
                                if (!paidByMe) {
                                    RadioButton(selected = payerIndex == index, onClick = { payerIndex = index })
                                    Text(stringResource(R.string.loc_split_payer), fontSize = 13.sp)
                                }
                            }
                            if (phoneEditor == index) {
                                OutlinedTextField(
                                    value = person.phone, onValueChange = { people[index] = person.copy(phone = it); error = "" },
                                    label = { Text(stringResource(R.string.loc_split_whatsapp_number_optional)) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp),
                                )
                                Text(stringResource(R.string.loc_split_indian_mobiles_default_to_91), style = MaterialTheme.typography.bodySmall)
                            }
                            savedContactSuggestions(existingDues, person.name, person.phone).forEach { saved ->
                                TextButton(onClick = { people[index] = person.copy(name = saved.name, phone = saved.phone) }) {
                                    Text("Use ${saved.name} · +${saved.phone}")
                                }
                            }
                            friendExactShares?.getOrNull(index)?.let { share ->
                                Row(
                                    Modifier.fillMaxWidth().background(scheme.primaryContainer.copy(alpha = .45f), RoundedCornerShape(10.dp)).padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(stringResource(R.string.loc_split_exact_share), color = scheme.onSurfaceVariant, fontSize = 12.sp)
                                    Text(money(share.toPlainString()), color = scheme.onSurface, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            if (mode != "Equal") {
                                OutlinedTextField(
                                    value = person.share, onValueChange = { people[index] = person.copy(share = it); error = "" },
                                    label = { Text(if (mode == "Percent") "Share (%)" else "Share (₹)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp),
                                )
                            }
                            HorizontalDivider(color = scheme.outline.copy(alpha = .3f))
                        }
                    }
                }
                if (people.size < 50) {
                    TextButton(onClick = { people.add(SplitPerson()) }) {
                        Icon(Icons.Outlined.Add, null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.loc_split_add_friend))
                    }
                }
            }
        }
        HorizontalDivider(color = scheme.outline.copy(alpha = .35f))
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (error.isNotEmpty()) Text(error, color = scheme.error, style = MaterialTheme.typography.bodySmall)
            if (saveError != null) Text(saveError, color = scheme.error, style = MaterialTheme.typography.bodySmall)
            Button(
                onClick = {
                    if (step == 0) {
                        error = when {
                            total == null || total <= BigDecimal.ZERO || total.scale() > 2 || total > BigDecimal("10000000") -> "Enter a valid bill total."
                            reason.isBlank() || reason.length > 1000 -> "Enter what the expense was for."
                            else -> ""
                        }
                        if (error.isEmpty()) step = 1
                    } else {
                        val participants = people.map { it.copy(name = it.name.trim()) }
                        val total = amount.toBigDecimalOrNull()
                        error = when {
                            participants.size !in (if (includeMe) 1 else 2)..50 -> "Add at least one friend and include your share, or add two friends."
                            participants.any { it.name.isBlank() || it.name.length > 500 } -> "Enter a valid name for each friend."
                            participants.map { it.name.lowercase(Locale.ROOT) to (normalizePhone(it.phone) ?: "") }.toSet().size != participants.size -> "Each friend must have a distinct name and number."
                            participants.any { it.phone.isNotBlank() && normalizePhone(it.phone) == null } -> "Enter a valid phone number for each friend, or leave it blank."
                            reason.isBlank() || reason.length > 1000 -> "Enter a reason."
                            total == null || total <= BigDecimal.ZERO || total.scale() > 2 || total > BigDecimal("10000000") -> "Enter a valid total with up to two decimal places."
                            else -> ""
                        }
                        if (error.isEmpty() && total != null) {
                            val inputs = (if (includeMe) listOf(myShare) else emptyList()) + participants.map { it.share }
                            val result = runCatching { splitShares(total, mode, inputs) }
                            val shares = result.getOrNull()
                            if (shares == null) error = result.exceptionOrNull()?.message ?: "Check the shares and total."
                            else {
                                val groupId = draftGroupId
                                val friendShares = if (includeMe) shares.drop(1) else shares
                                preview = if (paidByMe) participants.zip(friendShares).mapIndexed { index, (person, share) -> Due(id = splitEntryId(groupId, index), name = person.name, phone = normalizePhone(person.phone) ?: "", amount = share.toPlainString(), reason = reason.trim(), date = dueDate.toString(), splitGroupId = groupId) }
                                else {
                                    val payer = participants[payerIndex.coerceIn(participants.indices)]
                                    listOf(Due(id = splitEntryId(groupId, 0), name = payer.name, phone = normalizePhone(payer.phone) ?: "", amount = shares.first().toPlainString(), reason = reason.trim(), date = dueDate.toString(), splitGroupId = groupId, owedByMe = true))
                                }
                            }
                        }
            
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text(stringResource(if (step == 0) R.string.split_continue else R.string.split_review_shares), fontWeight = FontWeight.SemiBold)
            }
        }
    }
    preview?.let { entries ->
        ModalBottomSheet(
            onDismissRequest = { if (!saving) preview = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = scheme.surface,
        ) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(R.string.loc_split_review_split), modifier = Modifier.semantics { heading() }, fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    if (paidByMe) "A separate tab will be created for each friend." else "One tab will record your share owed to the payer.",
                    color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
                )
                val recordedTotal = entries.fold(BigDecimal.ZERO) { sum, entry -> sum + entry.totalValue }
                Column(
                    Modifier.fillMaxWidth().background(scheme.primaryContainer, RoundedCornerShape(14.dp)).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(stringResource(if (paidByMe) R.string.split_total_to_collect else R.string.common_you_owe), color = scheme.onPrimaryContainer, fontSize = 12.sp)
                    Text(money(recordedTotal.toPlainString()), color = scheme.onPrimaryContainer, fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
                    Text("${entries.size} ${if (entries.size == 1) "tab" else "tabs"} · Bill total ${money(amount)}", color = scheme.onPrimaryContainer, fontSize = 12.sp)
                    if (myExactShare != null) Text("Your share: ${money(myExactShare.toPlainString())}", color = scheme.onPrimaryContainer, fontSize = 12.sp)
                }
                Column(Modifier.weight(1f, fill = false).heightIn(max = 280.dp).verticalScroll(rememberScrollState())) {
                    entries.forEach { entry ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Avatar(entry.name)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(entry.name, fontWeight = FontWeight.Medium)
                                Text(if (entry.owedByMe) "You owe" else "Owes you", color = scheme.onSurfaceVariant, fontSize = 12.sp)
                            }
                            Text(money(entry.amount), color = if (entry.owedByMe) scheme.error else scheme.primary, fontWeight = FontWeight.SemiBold)
                        }
                        HorizontalDivider(color = scheme.outline.copy(alpha = .35f))
                    }
                }
                Button(
                    enabled = !saving,
                    onClick = { if (!saving) save(entries) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = RoundedCornerShape(14.dp),
                ) { Text(stringResource(if (saving) R.string.add_saving else R.string.split_create)) }
                if (saveError != null) Text(saveError, color = scheme.error, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun SplitChoice(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(scheme.surfaceVariant.copy(alpha = .6f))
            .padding(4.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { option ->
            val active = option == selected
            val fill by animateColorAsState(
                if (active) scheme.surface else scheme.surfaceVariant.copy(alpha = 0f),
                tween(160),
                label = "Split choice",
            )
            Box(
                Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(9.dp))
                    .background(fill)
                    .selectable(selected = active, role = Role.RadioButton) { onSelect(option) }
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(when (option) {
                    "I paid" -> R.string.split_i_paid
                    "A friend paid" -> R.string.split_friend_paid
                    "Amount" -> R.string.split_amount
                    "Percent" -> R.string.split_percent
                    else -> R.string.split_equal
                }), color = if (active) scheme.primary else scheme.onSurfaceVariant, fontWeight = FontWeight.Medium, fontSize = 13.sp)
            }
        }
    }
}
