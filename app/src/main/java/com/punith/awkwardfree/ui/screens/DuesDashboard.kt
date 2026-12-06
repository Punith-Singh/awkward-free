package com.punith.awkwardfree.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.punith.awkwardfree.model.Due
import com.punith.awkwardfree.ui.components.*
import com.punith.awkwardfree.ui.theme.*
import com.punith.awkwardfree.util.money
import java.math.BigDecimal
import java.time.LocalDate

@Composable internal fun DuesDashboard(
    dues: List<Due>, friends: () -> Unit, add: () -> Unit, details: (Due) -> Unit, nudge: (Due) -> Unit
) {
    var filter by rememberSaveable { mutableStateOf("Open") }
    var query by rememberSaveable { mutableStateOf("") }
    val today = LocalDate.now()
    val open = dues.filterNot { it.settled }
    val late = open.filter { runCatching { LocalDate.parse(it.date).isBefore(today) }.getOrDefault(false) }
    val overdue = late.size
    val overdueTotal = late.fold(BigDecimal.ZERO) { sum, due -> sum + due.remaining() }
    val receivable = open.filterNot { it.owedByMe }.fold(BigDecimal.ZERO) { sum, due -> sum + due.remaining() }
    val payable = open.filter { it.owedByMe }.fold(BigDecimal.ZERO) { sum, due -> sum + due.remaining() }
    val visible = dues.filter { due ->
        val matches = query.isBlank() || due.name.contains(query.trim(), true) || due.reason.contains(query.trim(), true)
        matches && when (filter) {
            "Settled" -> due.settled
            "Overdue" -> !due.settled && runCatching { LocalDate.parse(due.date).isBefore(today) }.getOrDefault(false)
            else -> !due.settled
        }
    }.sortedWith(compareBy<Due> { runCatching { LocalDate.parse(it.date) }.getOrDefault(LocalDate.MAX) }.thenBy { it.id })

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 112.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Dues", color = MaterialTheme.colorScheme.onSurface, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    Text("Keep track, stay friends.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                }
                Box(Modifier.size(42.dp).background(Lavender, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.ReceiptLong, contentDescription = null, tint = Violet, modifier = Modifier.size(21.dp))
                }
            }
        }
        item {
            val net = receivable - payable
            Column(Modifier.fillMaxWidth().background(Deep, RoundedCornerShape(24.dp)).padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Net balance", color = Color(0xFFD6D0F2), fontSize = 13.sp)
                Text((if (net.signum() > 0) "+" else if (net.signum() < 0) "−" else "") + money(net.abs().toPlainString()), color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 36.sp)
                Text(if (net.signum() > 0) "More to receive" else if (net.signum() < 0) "More to pay" else "Balanced", color = Color(0xFFD6D0F2), fontSize = 12.sp)
                HorizontalDivider(color = Color.White.copy(alpha = .16f))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("You’re owed", color = Color(0xFFD6D0F2), fontSize = 12.sp)
                        Text(money(receivable.toPlainString()), color = Lime, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("You owe", color = Color(0xFFD6D0F2), fontSize = 12.sp)
                        Text(money(payable.toPlainString()), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        if (overdue > 0) item {
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(14.dp)).padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("$overdue overdue · ${money(overdueTotal.toPlainString())}", color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.weight(1f), fontSize = 12.sp)
                TextButton(onClick = { filter = "Overdue" }) { Text("Review") }
            }
        }
        if (dues.isNotEmpty() || query.isNotBlank()) item {
            OutlinedTextField(value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                placeholder = { Text("Search name or reason", color = MaterialTheme.colorScheme.onSurfaceVariant) }, label = { Text("Search tabs") },
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = MaterialTheme.colorScheme.surface, focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline, focusedBorderColor = MaterialTheme.colorScheme.primary))
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("Open", "Overdue", "Settled").forEach { option ->
                    FilterChip(selected = filter == option, onClick = { filter = option }, modifier = Modifier.heightIn(min = 40.dp),
                        label = { Text("$option  ${when (option) { "Open" -> open.size; "Overdue" -> overdue; else -> dues.count { it.settled } }}", fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                        shape = RoundedCornerShape(50), border = null,
                        colors = FilterChipDefaults.filterChipColors(containerColor = MaterialTheme.colorScheme.surface, labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            selectedContainerColor = MaterialTheme.colorScheme.primary, selectedLabelColor = MaterialTheme.colorScheme.onPrimary))
                }
                AssistChip(onClick = friends, label = { Text("By friend", fontSize = 12.sp) })
            }
        }
        item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text(if (filter == "Open") "Open dues" else "$filter dues", color = MaterialTheme.colorScheme.onSurface, fontSize = 18.sp, fontWeight = FontWeight.SemiBold); Text("${visible.size} items", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp) } }
        if (visible.isEmpty()) item {
            Column(Modifier.fillMaxWidth().softCard(RoundedCornerShape(24.dp), 2.dp).padding(horizontal = 22.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(58.dp).background(Lavender, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.ReceiptLong, contentDescription = null, tint = Violet, modifier = Modifier.size(26.dp))
                }
                val emptyTitle = when {
                    dues.isEmpty() -> "Good friends. Clear tabs."
                    query.isNotBlank() -> "No matching tabs"
                    filter == "Overdue" -> "Nothing overdue"
                    filter == "Settled" -> "No settled tabs yet"
                    else -> "You’re all caught up"
                }
                val emptyText = if (dues.isEmpty()) "Add your first tab and keep the little things easy." else "Try another filter or search."
                Text(emptyTitle, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(emptyText, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                if (dues.isEmpty()) TextButton(onClick = add) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp)); Text("Add your first tab")
                }
            }
        }
        items(visible, key = { it.id }) { due -> DueCard(due, { details(due) }, { nudge(due) }) }
    }
}
