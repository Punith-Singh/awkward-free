package com.punith.awkwardfree.ui.screens

import com.punith.awkwardfree.ui.components.revealOnChange
import androidx.compose.ui.res.stringResource
import com.punith.awkwardfree.R

import com.punith.awkwardfree.util.reportFailure

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.punith.awkwardfree.model.*
import com.punith.awkwardfree.ui.components.*
import com.punith.awkwardfree.ui.theme.*
import com.punith.awkwardfree.util.*
import com.punith.awkwardfree.reminders.suggestedFollowUpTone

@Composable internal fun NudgeScreen(d: Due, upi: String, back: () -> Unit, settings: () -> Unit, remindersEnabled: Boolean, onOpened: (Boolean) -> Unit) {
    val context = LocalContext.current
    val suggestedTone = suggestedFollowUpTone(if (d.nudgeHistory.isEmpty() && d.lastNudged > 0) 1 else d.nudgeHistory.size)
    var followUp by remember(d.id) { mutableStateOf(false) }
    var tone by remember(d.id, upi) { mutableStateOf(suggestedTone) }; var text by remember(d.id, upi) { mutableStateOf(message(d, upi, suggestedTone)) }; var error by remember { mutableStateOf("") }; var confirmTone by remember { mutableStateOf<String?>(null) }
    fun chooseTone(option: String) { tone = option; text = message(d, upi, option) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp), verticalArrangement = Arrangement.spacedBy(15.dp)) {
        BackHeader("Almost there", back)
        Heading("Let’s keep it easy", "A little nudge.", "Choose your vibe and make it yours.")
        Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(19.dp)).padding(14.dp), verticalAlignment = Alignment.CenterVertically) { Avatar(d.name); Spacer(Modifier.width(12.dp)); Column { Text("${d.name} owes you", color = Muted, fontSize = 12.sp); Text("${money(d.remaining().toPlainString())}  ·  ${d.reason}", color = Ink, fontWeight = FontWeight.Bold, fontSize = 15.sp) } }
        Text(stringResource(R.string.loc_nudge_pick_a_tone), color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val colors = MaterialTheme.colorScheme
            listOf("Friendly", "Playful", "Super casual", "Close friend", "Follow-up", "Polite follow-up", "Direct").forEach { option ->
                Pill(
                    option,
                    if (tone == option) colors.primary else colors.surface,
                    if (tone == option) colors.onPrimary else colors.onSurface,
                ) {
                    if (text != message(d, upi, tone)) confirmTone = option else chooseTone(option)
                }
            }
        }
        Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(20.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.loc_nudge_message_preview_tap_to_edit), color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            HorizontalDivider(color = Line)
            BasicTextField(value = text, onValueChange = { text = it }, modifier = Modifier.fillMaxWidth().revealOnChange(tone, 4.dp).heightIn(min = 90.dp), textStyle = TextStyle(fontFamily = Jakarta, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, color = Ink))
            if (upi.isNotBlank()) Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(14.dp)).padding(12.dp)) { Text(stringResource(R.string.loc_nudge_payment_link_included), color = Violet, fontSize = 12.sp, fontWeight = FontWeight.Bold); Text(upi, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold) } else TextButton(onClick = settings) { Text(stringResource(R.string.loc_nudge_add_upi_id_for_a_payment_link)) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = followUp, onCheckedChange = { followUp = it }, enabled = remindersEnabled)
            Column {
                Text(stringResource(R.string.loc_nudge_remind_me_to_follow_up_in_3_days), color = Ink, fontSize = 13.sp)
                if (!remindersEnabled) Text(stringResource(R.string.loc_nudge_enable_reminders_in_settings_first), color = Muted, fontSize = 12.sp)
            }
        }
        Text(stringResource(R.string.loc_nudge_you_ll_review_and_send_it_yourself_in_whatsapp_opening_), color = Muted, fontSize = 12.sp)
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
        PrimaryButton("Continue to WhatsApp", {
            if (text.isBlank()) error = "Write a message first." else try {
                val shareText = if (upi.isBlank()) text else "$text\n\nPay via UPI: ${upiLink(upi, d)}\nUPI ID: $upi"
                val number = normalizePhone(d.phone)
                val url = if (number == null) "https://wa.me/?text=${Uri.encode(shareText)}" else "https://wa.me/$number?text=${Uri.encode(shareText)}"
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                onOpened(followUp && remindersEnabled)
            } catch (failure: Exception) { reportFailure("Open payment reminder", failure); error = "Couldn't open WhatsApp. Check that WhatsApp or a browser is installed." }
        })
    }
    confirmTone?.let { next -> AlertDialog(onDismissRequest = { confirmTone = null }, title = { Text(stringResource(R.string.loc_nudge_change_the_tone)) }, text = { Text(stringResource(R.string.loc_nudge_this_replaces_the_edits_you_made_to_the_message)) }, confirmButton = { TextButton(onClick = { chooseTone(next); confirmTone = null }) { Text(stringResource(R.string.loc_nudge_change_tone)) } }, dismissButton = { TextButton(onClick = { confirmTone = null }) { Text(stringResource(R.string.loc_nudge_keep_message)) } }) }
}
