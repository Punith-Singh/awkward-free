package com.punith.awkwardfree.ui.screens

import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import com.punith.awkwardfree.R

import com.punith.awkwardfree.util.reportFailure

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.punith.awkwardfree.util.createFriendStatement
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.punith.awkwardfree.model.*
import com.punith.awkwardfree.ui.components.*
import com.punith.awkwardfree.ui.theme.*
import com.punith.awkwardfree.util.money
import com.punith.awkwardfree.util.upiLink
import java.math.BigDecimal
import java.util.Locale

@Composable internal fun FriendsScreen(
    dues: List<Due>, upi: String, details: (Due) -> Unit, nudge: (Due) -> Unit,
    openSplit: (String) -> Unit, onOffset: (Due) -> Unit, onGroupOpened: (Set<String>) -> Unit,
    barClearance: Dp = 0.dp,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    var query by rememberSaveable { mutableStateOf("") }
    var pendingReminder by remember { mutableStateOf<List<Due>?>(null) }
    var message by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var pendingOffset by remember { mutableStateOf<Due?>(null) }
    val groups = remember(dues) {
        dues
            .filterNot { it.settled }
            .groupBy { due ->
                normalizePhone(due.phone)?.let { "${due.name.trim().lowercase(Locale.ROOT)}:$it" } ?: "entry:${due.id}"
            }.values
            .sortedBy { it.first().name.lowercase(Locale.ROOT) }
    }
    val search = query.trim()
    val phoneQuery = remember(search) {
        if (search.all { it.isDigit() || it in "+ ()-" }) search.filter(Char::isDigit) else ""
    }
    fun matchesPerson(due: Due): Boolean =
        due.name.contains(search, ignoreCase = true) ||
            (phoneQuery.isNotEmpty() && due.phone.filter(Char::isDigit).contains(phoneQuery))

    val visibleGroups = remember(groups, search) {
        groups.filter { group -> matchesPerson(group.first()) }
    }
    val activeSplits = remember(dues) {
        dues
            .filter { it.splitGroupId.isNotBlank() }
            .groupBy { it.splitGroupId }
            .values
            .filter { group -> group.any { !it.settled } }
    }

    val splits = remember(activeSplits, search) {
        activeSplits.filter { group ->
            group.any { matchesPerson(it) || it.reason.contains(search, ignoreCase = true) }
        }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 16.dp + barClearance), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.nav_friends), modifier = Modifier.semantics { heading() }, color = MaterialTheme.colorScheme.onSurface, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.loc_friends_all_your_tabs_together_person_by_person), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (groups.isNotEmpty()) item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                leadingIcon = { Icon(Icons.Outlined.Search, null) },
                trailingIcon = if (query.isNotBlank()) {
                    { IconButton(onClick = { query = "" }) { Icon(Icons.Outlined.Close, stringResource(R.string.loc_friends_clear_search)) } }
                } else null,
                placeholder = { Text("Name, phone or split title") },
                label = { Text(stringResource(R.string.loc_friends_search_friends)) },
                shape = RoundedCornerShape(16.dp),
            )
            Spacer(Modifier.height(8.dp))
            Text(pluralStringResource(R.plurals.friend_people_count, visibleGroups.size, visibleGroups.size),
                color = scheme.onSurfaceVariant, fontSize = 12.sp)
        }
        if (groups.isEmpty()) item { EmptyCard("Your people, all in one place", "Add a tab and your friends’ balances will appear here.") }
        else if (visibleGroups.isEmpty() && splits.isEmpty()) item { EmptyCard("No matches", "Try a name, phone number or split title.") }
        items(visibleGroups, key = { it.first().id }) { group ->
            val first = group.first()
            val incoming = remember(group) { group.filterNot { it.owedByMe } }
            val receivable = remember(incoming) { incoming.fold(BigDecimal.ZERO) { sum, due -> sum + due.remaining() } }
            val payable = remember(group) {
                group.filter { it.owedByMe }.fold(BigDecimal.ZERO) { sum, due -> sum + due.remaining() }
            }
            val net = receivable - payable
            val canOffset = receivable.signum() > 0 && payable.signum() > 0 && normalizePhone(first.phone) != null
            var menuOpen by remember { mutableStateOf(false) }
            fun remind() {
                if (incoming.size == 1) {
                    nudge(incoming.first())
                } else if (incoming.isNotEmpty()) {
                    val lines = incoming.joinToString("\n") { "• ${it.reason}: ${money(it.remaining().toPlainString())}" }
                    val payment = if (upi.isNotBlank()) {
                        val aggregate = incoming.first().copy(amount = receivable.toPlainString(), paidAmount = "0.00", reason = "Shared tabs")
                        "\n\nPay via UPI: ${upiLink(upi, aggregate)}\nUPI ID: $upi"
                    } else ""
                    message = "Hi ${first.name}, just a friendly reminder about these tabs:\n$lines\nTotal: ${money(receivable.toPlainString())}$payment"
                    error = ""
                    pendingReminder = incoming
                }
            }
            fun shareStatement() {
                val snapshot = group.toList()
                scope.launch {
                    try {
                        val uri = withContext(Dispatchers.IO) { createFriendStatement(context, snapshot) }
                        val send = Intent(Intent.ACTION_SEND).setType("application/pdf")
                            .putExtra(Intent.EXTRA_STREAM, uri)
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        context.startActivity(Intent.createChooser(send, "Share statement"))
                    } catch (failure: Exception) {
                        reportFailure("Share friend statement", failure)
                        Toast.makeText(context, "Couldn’t create or share the statement.", Toast.LENGTH_LONG).show()
                    }
                }
            }
            Column(
                Modifier.animateItem().fillMaxWidth().softCard(RoundedCornerShape(18.dp)).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).heightIn(min = 48.dp).clickable(role = Role.Button) { details(first) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Avatar(first.name)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(first.name, color = scheme.onSurface, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(pluralStringResource(R.plurals.friend_open_tab_count, group.size, group.size), color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                    Column(Modifier.weight(.8f), horizontalAlignment = Alignment.End) {
                        Text(
                            if (net.signum() > 0) "+${money(net.toPlainString())}" else if (net.signum() < 0) "−${money(net.abs().toPlainString())}" else money("0"),
                            color = if (net.signum() < 0) scheme.error else if (net.signum() > 0) scheme.primary else scheme.onSurfaceVariant,
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum", fontWeight = FontWeight.SemiBold),
                        )
                        Text(if (net.signum() > 0) "Owes you" else if (net.signum() < 0) "You owe" else "Balanced",
                            color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                    }
                    Icon(Icons.Outlined.ChevronRight, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
                if (receivable.signum() > 0 && payable.signum() > 0) {
                    Row(
                        Modifier.fillMaxWidth().background(scheme.surfaceVariant.copy(alpha = .5f), RoundedCornerShape(12.dp)).padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.loc_friends_owed_to_you), color = scheme.onSurfaceVariant, fontSize = 11.sp)
                            Text(money(receivable.toPlainString()), color = scheme.primary, fontWeight = FontWeight.Medium)
                        }
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                            Text(stringResource(R.string.loc_friends_you_owe), color = scheme.onSurfaceVariant, fontSize = 11.sp)
                            Text(money(payable.toPlainString()), color = scheme.error, fontWeight = FontWeight.Medium)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (incoming.isNotEmpty()) {
                        FilledTonalButton(onClick = ::remind, modifier = Modifier.weight(1f).heightIn(min = 48.dp), shape = RoundedCornerShape(12.dp)) {
                            Icon(Icons.Outlined.ChatBubbleOutline, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (incoming.size > 1) "Remind all" else "Remind")
                        }
                    } else {
                        FilledTonalButton(onClick = { details(first) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp), shape = RoundedCornerShape(12.dp)) {
                            Text(stringResource(R.string.loc_friends_details))
                        }
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Outlined.MoreHoriz, stringResource(R.string.friend_more_actions, first.name))
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(text = { Text(stringResource(R.string.loc_friends_details)) }, onClick = { menuOpen = false; details(first) })
                            if (canOffset) DropdownMenuItem(text = { Text(stringResource(R.string.loc_friends_offset)) }, onClick = { menuOpen = false; pendingOffset = first })
                            DropdownMenuItem(text = { Text(stringResource(R.string.loc_friends_share_pdf_statement)) }, onClick = { menuOpen = false; shareStatement() })
                        }
                    }
                }
            }
        }
        if (splits.isNotEmpty()) item {
            Text(stringResource(R.string.loc_friends_split_expenses), modifier = Modifier.semantics { heading() }, color = scheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        }
        items(splits, key = { "split:" + it.first().splitGroupId }) { group ->
            val total = group.fold(BigDecimal.ZERO) { sum, due -> sum + if (due.settled) BigDecimal.ZERO else due.remaining() }
            val settled = group.count { it.settled }
            val shape = RoundedCornerShape(16.dp)
            Column(
                Modifier
                    .animateItem()
                    .fillMaxWidth()
                    .softCard(shape)
                    .clip(shape)
                    .clickable(role = Role.Button) { openSplit(group.first().splitGroupId) }
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(38.dp).background(scheme.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Group, null, tint = scheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(group.first().reason, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(stringResource(R.string.friend_settled_count, settled, group.size), color = scheme.onSurfaceVariant, fontSize = 12.sp)
                    }
                    Column(Modifier.weight(.8f), horizontalAlignment = Alignment.End) {
                        Text(money(total.toPlainString()), fontWeight = FontWeight.SemiBold)
                        Text(stringResource(R.string.loc_friends_remaining), color = scheme.onSurfaceVariant, fontSize = 11.sp)
                    }
                    Icon(Icons.Outlined.ChevronRight, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
                LinearProgressIndicator(progress = { settled.toFloat() / group.size }, modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape))
            }
        }
    }
    pendingOffset?.let { due ->
        friendBalance(due, dues)?.let { balance ->
            AlertDialog(onDismissRequest = { pendingOffset = null }, title = { Text("Offset tabs with ${due.name}?") },
                text = { Text("Record ${money(balance.owedToMe.min(balance.iOwe).toPlainString())} against tabs in each direction, oldest first. This does not transfer money. Confirm only if you both agreed.") },
                confirmButton = { TextButton(onClick = { onOffset(due); pendingOffset = null }) { Text(stringResource(R.string.loc_friends_record_offset)) } },
                dismissButton = { TextButton(onClick = { pendingOffset = null }) { Text(stringResource(R.string.loc_friends_cancel)) } })
        }
    }
    pendingReminder?.let { group ->
        AlertDialog(onDismissRequest = { pendingReminder = null }, title = { Text(stringResource(R.string.loc_friends_review_reminder)) },
            text = { Column {
                Text(stringResource(R.string.loc_friends_review_and_edit_before_opening_whatsapp))
                OutlinedTextField(value = message, onValueChange = { message = it }, modifier = Modifier.fillMaxWidth(), minLines = 4, label = { Text(stringResource(R.string.loc_friends_message)) })
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            } },
            confirmButton = { TextButton(onClick = {
                val phone = normalizePhone(group.first().phone)
                if (message.isBlank()) error = "Write a message first."
                else if (phone == null) error = "Add a valid phone number first."
                else try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$phone?text=${Uri.encode(message)}")))
                    onGroupOpened(group.map { it.id }.toSet())
                    pendingReminder = null
                } catch (failure: Exception) { reportFailure("Open group reminder", failure); error = "Couldn’t open WhatsApp." }
            }) { Text(stringResource(R.string.loc_friends_open_whatsapp)) } },
            dismissButton = { TextButton(onClick = { pendingReminder = null }) { Text(stringResource(R.string.loc_friends_cancel)) } })
    }
}
