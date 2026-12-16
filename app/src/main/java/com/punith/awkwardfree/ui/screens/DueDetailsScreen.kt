package com.punith.awkwardfree.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.punith.awkwardfree.R

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import java.math.BigDecimal
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.punith.awkwardfree.model.*
import com.punith.awkwardfree.ui.components.*
import com.punith.awkwardfree.ui.theme.*
import com.punith.awkwardfree.util.*

@Composable
internal fun DetailScreen(
    d: Due,
    back: () -> Unit,
    edit: () -> Unit,
    nudge: () -> Unit,
    toggle: () -> Unit,
    delete: () -> Unit,
    recordPayment: (BigDecimal) -> Unit,
    duplicate: () -> Unit,
    remindersEnabled: Boolean,
    snooze: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val total = d.amount.toBigDecimalOrNull() ?: BigDecimal.ZERO
    val paid = (d.paidAmount.toBigDecimalOrNull() ?: BigDecimal.ZERO).coerceAtLeast(BigDecimal.ZERO)
    val progress = if (d.settled) 1f else if (total.signum() > 0) {
        paid.divide(total, 4, java.math.RoundingMode.HALF_UP).toFloat().coerceIn(0f, 1f)
    } else 0f
    val paidFraction = animateFloatAsState(progress, tween(320), label = "Payment progress")
    var showCelebration by remember(d.id) { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showPayment by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var payment by remember { mutableStateOf("") }
    var paymentError by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        BackHeader(if (d.settled) "Settled" else "Open tab", back)
        Text(d.name, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        Text(d.reason, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
        Column(
            Modifier.fillMaxWidth().background(
                Brush.linearGradient(listOf(Deep, Color(0xFF4B3BB5))),
                RoundedCornerShape(20.dp),
            ).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(if (d.settled) "SETTLED TAB" else "REMAINING BALANCE", color = Color(0xFFE4DFFF), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(
                money(if (d.settled) d.amount else d.remaining().toPlainString()),
                modifier = Modifier.revealOnChange(progress, 4.dp),
                color = Color.White,
                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
            )
            Text(if (d.owedByMe) "You owe" else "Owed to you", color = Color(0xFFE4DFFF), fontSize = 13.sp)
            LinearProgressIndicator(
                progress = { paidFraction.value },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                color = Lime,
                trackColor = Color.White.copy(alpha = .16f),
            )
            Text(if (d.settled) "Marked settled" else "Paid ${money(paid.toPlainString())} of ${money(d.amount)}", color = Color(0xFFE4DFFF), fontSize = 12.sp)
            Text(stringResource(R.string.detail_due_date, dateLabel(d.date)), color = Color(0xFFE4DFFF), fontSize = 12.sp)
            if (d.repeatMonthly) Text(stringResource(R.string.loc_detail_repeats_monthly_edit_this_tab_to_stop), color = Color(0xFFE4DFFF), fontSize = 12.sp)
        }
        Column(
            Modifier.fillMaxWidth().softCard(RoundedCornerShape(16.dp)).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(stringResource(R.string.loc_detail_payment_summary), modifier = Modifier.semantics { heading() }, color = scheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            PaymentSummaryRow("Original amount", money(d.amount))
            PaymentSummaryRow("Recorded payments", money(paid.toPlainString()))
            HorizontalDivider(color = scheme.outline.copy(alpha = .35f))
            PaymentSummaryRow("Remaining", money(if (d.settled) "0" else d.remaining().toPlainString()), emphasized = true)
            if (d.settled && paid < total) {
                Text(stringResource(R.string.loc_detail_marked_settled_manually_no_additional_payment_was_recor), color = scheme.onSurfaceVariant, fontSize = 12.sp)
            }
        }
        if (!d.owedByMe && d.lastNudged == 0L) {
            Row(
                Modifier.fillMaxWidth().softCard(RoundedCornerShape(16.dp)).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(Modifier.size(40.dp).background(scheme.primaryContainer, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Schedule, null, tint = scheme.onPrimaryContainer)
                }
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.loc_detail_no_nudges_yet), color = scheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text(stringResource(R.string.loc_detail_reminders_will_appear_here_after_opening_whatsapp), color = scheme.onSurfaceVariant, fontSize = 12.sp)
                }
            }
        }
        if (!d.owedByMe && d.lastNudged > 0) {
            val history = if (d.nudgeHistory.isEmpty()) listOf(d.lastNudged) else d.nudgeHistory
            Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(20.dp)).padding(17.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.loc_detail_reminder_activity), modifier = Modifier.semantics { heading() }, color = scheme.onSurfaceVariant, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text("WhatsApp opened ${history.size} ${if (history.size == 1) "time" else "times"} (up to the last 100).", color = scheme.onSurface, fontSize = 13.sp)
                history.asReversed().take(5).forEach { Text(nudgeLabel(it), color = Muted, fontSize = 12.sp) }
                if (!d.settled) {
                    val followUp = java.time.Instant.ofEpochMilli(d.lastNudged).atZone(java.time.ZoneId.systemDefault()).toLocalDate().plusDays(3)
                    Text(if (java.time.LocalDate.now().isBefore(followUp)) "Suggested follow-up: ${dateLabel(followUp.toString())}" else "You could follow up now.", color = scheme.primary, fontSize = 12.sp)
                }
                Text(stringResource(R.string.loc_detail_opening_whatsapp_does_not_confirm_a_message_was_sent), color = Muted, fontSize = 12.sp)
            }
        }
        if (!d.settled && !d.owedByMe) PrimaryButton("Send a nudge", nudge)
        if (!d.settled && !d.owedByMe && d.lastNudged > 0 && remindersEnabled) {
            OutlinedButton(onClick = snooze, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.loc_detail_snooze_follow_up_for_3_days)) }
        }
        if (!d.settled) OutlinedButton(onClick = { showPayment = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(17.dp)) { Text(stringResource(R.string.loc_detail_record_a_payment), fontWeight = FontWeight.Bold) }
        OutlinedButton(onClick = { if (d.settled && d.remaining().signum() == 0) confirmReset = true else { val wasOpen = !d.settled; toggle(); if (wasOpen) showCelebration = true } }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(17.dp), colors = ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.surface, contentColor = scheme.onSurface), border = null) { Text(if (d.settled) "Reopen tab" else "✓   Mark as settled", fontWeight = FontWeight.Bold) }
        OutlinedButton(onClick = duplicate, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(17.dp)) { Text(stringResource(R.string.loc_detail_duplicate_this_tab), fontWeight = FontWeight.Bold) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { TextButton(onClick = edit) { Text(stringResource(R.string.loc_detail_edit_details)) }; TextButton(onClick = { confirmDelete = true }) { Text(stringResource(R.string.loc_detail_delete_tab), color = Muted) } }
        Text(if (d.owedByMe) "Record payments you have made and mark the tab settled when paid." else "Once you’ve confirmed the payment, mark this tab as settled.", color = Muted, fontSize = 12.sp)
    }
    if (showCelebration) SettlementCelebration(d.name) { showCelebration = false }
    if (showPayment) AlertDialog(onDismissRequest = { showPayment = false }, title = { Text(stringResource(R.string.loc_detail_record_a_payment)) }, text = { Column { Text(stringResource(R.string.detail_remaining, money(d.remaining().toPlainString()))); Spacer(Modifier.height(12.dp)); Input(payment, { payment = it; paymentError = "" }, if (d.owedByMe) "Amount paid (₹)" else "Amount received (₹)", "0", KeyboardType.Decimal); if (paymentError.isNotEmpty()) Text(paymentError, color = MaterialTheme.colorScheme.error) } }, confirmButton = { TextButton(onClick = { val value = payment.toBigDecimalOrNull(); if (value == null || value <= BigDecimal.ZERO || value.scale() > 2 || value > d.remaining()) paymentError = "Enter an amount up to the remaining balance, with at most 2 decimals." else { val settles = value.compareTo(d.remaining()) == 0; recordPayment(value); showPayment = false; payment = ""; if (settles) showCelebration = true } }) { Text(stringResource(R.string.loc_detail_record)) } }, dismissButton = { TextButton(onClick = { showPayment = false }) { Text(stringResource(R.string.loc_detail_cancel)) } })
    if (confirmReset) AlertDialog(onDismissRequest = { confirmReset = false }, title = { Text(stringResource(R.string.loc_detail_reopen_this_tab)) }, text = { Text(stringResource(R.string.loc_detail_this_resets_the_recorded_payment_total_to_zero_so_the_f)) }, confirmButton = { TextButton(onClick = { confirmReset = false; toggle() }) { Text(stringResource(R.string.loc_detail_reopen_and_reset)) } }, dismissButton = { TextButton(onClick = { confirmReset = false }) { Text(stringResource(R.string.loc_detail_cancel)) } })
    if (confirmDelete) AlertDialog(onDismissRequest = { confirmDelete = false }, title = { Text(stringResource(R.string.loc_detail_delete_this_tab)) }, text = { Text("This removes ${d.name}'s ${money(d.amount)} entry from this device.") }, confirmButton = { TextButton(onClick = { confirmDelete = false; delete() }) { Text(stringResource(R.string.loc_detail_delete)) } }, dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.loc_detail_cancel)) } })
}

@Composable
private fun PaymentSummaryRow(label: String, amount: String, emphasized: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f), color = scheme.onSurfaceVariant, fontSize = 13.sp)
        Text(
            amount,
            color = if (emphasized) scheme.primary else scheme.onSurface,
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum", fontWeight = if (emphasized) FontWeight.SemiBold else FontWeight.Medium),
        )
    }
}
