package com.punith.awkwardfree.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.punith.awkwardfree.ui.components.pressFeedback
import com.punith.awkwardfree.ui.components.revealOnChange
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.punith.awkwardfree.R

import com.punith.awkwardfree.util.reportFailure

import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import com.punith.awkwardfree.ui.theme.Deep
import com.punith.awkwardfree.ui.theme.HeroEnd
import android.app.Activity
import android.app.DatePickerDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.ContactsContract
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.punith.awkwardfree.model.*
import com.punith.awkwardfree.ui.components.DiscardChangesDialog
import com.punith.awkwardfree.ui.components.Avatar
import java.util.UUID
import com.punith.awkwardfree.util.*
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch

@Composable
internal fun AddScreen(
    existing: Due?,
    back: () -> Unit,
    duplicating: Boolean = false,
    split: () -> Unit = {},
    saving: Boolean = false,
    saveError: String? = null,
    existingDues: List<Due> = emptyList(),
    save: (Due) -> Unit,
) {
    val draftId = rememberSaveable(existing?.id) { existing?.id ?: UUID.randomUUID().toString() }
    val initialDate = rememberSaveable(existing?.id) { existing?.date ?: LocalDate.now().toString() }
    var name by rememberSaveable(existing?.id) { mutableStateOf(existing?.name.orEmpty()) }
    var amount by rememberSaveable(existing?.id) { mutableStateOf(existing?.amount.orEmpty()) }
    var reason by rememberSaveable(existing?.id) { mutableStateOf(existing?.reason.orEmpty()) }
    var date by rememberSaveable(existing?.id) {
        mutableStateOf(initialDate)
    }
    var phone by rememberSaveable(existing?.id) { mutableStateOf(existing?.phone.orEmpty()) }
    var owedByMe by rememberSaveable(existing?.id) { mutableStateOf(existing?.owedByMe ?: false) }
    var repeatMonthly by rememberSaveable(existing?.id) { mutableStateOf(existing?.repeatMonthly ?: false) }
    var showMore by rememberSaveable(existing?.id) { mutableStateOf(false) }
    var submitted by rememberSaveable(existing?.id) { mutableStateOf(false) }
    var voiceMessage by rememberSaveable { mutableStateOf("") }
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scheme = MaterialTheme.colorScheme

    var contactMessage by rememberSaveable { mutableStateOf("") }
    fun changePerson(value: String) {
        if (name.trim() != value.trim() && contactMessage.isNotBlank()) {
            phone = ""
            contactMessage = ""
        }
        name = value
    }

    fun fillFromSpeech(transcript: String) {
        val details = parseVoiceDue(transcript)
        details.name?.let { changePerson(it) }
        details.amount?.let { amount = it }
        details.reason?.let { reason = it }
        voiceMessage = "Heard: $transcript\nReview all fields and choose a due date before saving."
    }
    val contactLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data
        if (result.resultCode == Activity.RESULT_OK && uri != null) {
            try {
                val columns = arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER)
                context.contentResolver.query(uri, columns, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val selectedName = cursor.getString(0).orEmpty().trim()
                        val rawNumber = cursor.getString(1).orEmpty()
                        var digits = rawNumber.filter { it.isDigit() }
                        if (digits.startsWith("00")) digits = digits.drop(2)
                        if (!rawNumber.trim().startsWith("+") && digits.length == 10 && digits.firstOrNull() in listOf('6', '7', '8', '9')) {
                            digits = "91" + digits
                        }
                        if (selectedName.isNotEmpty()) name = selectedName
                        if (digits.matches(Regex("[1-9][0-9]{7,14}"))) {
                            phone = digits
                            contactMessage = "+$digits"
                        } else {
                            phone = ""
                            contactMessage = "Couldn't use this number. Enter a WhatsApp number with its country code."
                        }
                    }
                } ?: run { contactMessage = "Couldn't read this contact. Enter the details manually." }
            } catch (failure: Exception) { reportFailure("Read contact", failure);
                contactMessage = "Couldn't read this contact. Enter the details manually."
            }
        }
    }
    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val transcript = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (transcript.isNullOrBlank()) {
                voiceMessage = "No speech was recognized. Please try again."
            } else {
                fillFromSpeech(transcript)
            }
        } else {
            voiceMessage = "Voice entry cancelled. You can still enter the details below."
        }
    }

    val amountValue = amount.trim().takeIf { raw ->
        raw.length <= 32 && raw.none { it == 'e' || it == 'E' }
    }?.toBigDecimalOrNull()
    val amountProblem = validateTabAmount(amountValue, existing)
    val nameProblem = when {
        name.isBlank() -> stringResource(R.string.add_name_required)
        name.trim().length > 500 -> stringResource(R.string.add_name_limit)
        else -> null
    }
    val reasonProblem = when {
        reason.isBlank() -> stringResource(R.string.add_reason_required)
        reason.trim().length > 1000 -> stringResource(R.string.add_reason_limit)
        else -> null
    }
    val phoneProblem = if (phone.isNotBlank() && normalizePhone(phone) == null) {
        stringResource(R.string.add_phone_invalid)
    } else {
        null
    }
    val selectedDate = remember(date) { parseDueDateOrNull(date) }
    val dateProblem = if (selectedDate == null) stringResource(R.string.add_date_invalid) else null
    val valid = listOf(amountProblem, nameProblem, reasonProblem, phoneProblem, dateProblem).all { it == null }
    val isNew = existing == null && !duplicating
    val title = when {
        duplicating -> stringResource(R.string.add_title_duplicate)
        isNew -> stringResource(R.string.add_title_new)
        else -> stringResource(R.string.add_title_edit)
    }

    val initial = TabFormSnapshot(
        existing?.name.orEmpty(), existing?.amount.orEmpty(), existing?.reason.orEmpty(),
        initialDate, existing?.phone.orEmpty(), existing?.owedByMe ?: false, existing?.repeatMonthly ?: false,
    )
    val current = TabFormSnapshot(name, amount, reason, date, phone, owedByMe, repeatMonthly)
    val dirty = current != initial
    var discardTarget by rememberSaveable(existing?.id) { mutableStateOf<String?>(null) }
    fun requestExit(toSplit: Boolean = false) {
        if (saving) return
        if (dirty) discardTarget = if (toSplit) "split" else "back"
        else if (toSplit) split() else back()
    }
    BackHandler { requestExit() }
    discardTarget?.let { target ->
        DiscardChangesDialog(
            onKeep = { discardTarget = null },
            onDiscard = {
                discardTarget = null
                if (target == "split") split() else back()
            },
        )
    }

    Column(Modifier.fillMaxSize().background(scheme.background).imePadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { requestExit() }, enabled = !saving, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.loc_add_go_back))
            }
            Text(title, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).semantics { heading() })
            if (isNew) {
                FilledTonalButton(
                    onClick = { requestExit(toSplit = true) },
                    enabled = !saving,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier.widthIn(max = 174.dp).heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Outlined.Group, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.loc_add_split_expense), fontWeight = FontWeight.Medium)
                }
            }
        }
        val today = LocalDate.now()
        val displayDate = selectedDate?.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()))
        val scroll = rememberScrollState()
        val scope = rememberCoroutineScope()
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scroll)
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            DirectionSelector(owedByMe) { owedByMe = it }
            Column(
                Modifier.fillMaxWidth()
                    .background(Brush.linearGradient(listOf(Deep, HeroEnd)), RoundedCornerShape(24.dp))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            ) {
                Text(
                    stringResource(if (owedByMe) R.string.add_pay_hint else R.string.add_collect_hint),
                    modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp),
                    color = Color.White.copy(alpha = .85f), style = MaterialTheme.typography.labelLarge,
                )
                val amountLabel = stringResource(R.string.loc_add_amount)
                TextField(
                    value = amount,
                    onValueChange = { amount = it },
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = amountLabel },
                    prefix = { Text("₹ ", fontSize = 26.sp, color = Color.White) },
                    placeholder = { Text("0.00", fontSize = 34.sp, fontWeight = FontWeight.Bold) },
                    textStyle = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                    singleLine = true,
                    isError = submitted && amountProblem != null,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        errorContainerColor = Color.Transparent,
                        cursorColor = Color.White,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        errorTextColor = Color.White,
                        focusedLabelColor = Color.White,
                        unfocusedLabelColor = Color.White,
                        errorLabelColor = Color.White,
                        focusedPlaceholderColor = Color.White.copy(alpha = .7f),
                        unfocusedPlaceholderColor = Color.White.copy(alpha = .7f),
                        errorPlaceholderColor = Color.White.copy(alpha = .7f),
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        errorIndicatorColor = Color.Transparent,
                    ),
                    trailingIcon = {
                        AnimatedVisibility(visible = amountProblem == null) {
                            Icon(
                                Icons.Outlined.CheckCircle,
                                stringResource(R.string.loc_add_valid_amount),
                                tint = Color.White,
                            )
                        }
                    },
                )
            }
            if (submitted && amountProblem != null) Text(amountProblem, color = scheme.error, style = MaterialTheme.typography.bodySmall)

            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = scheme.surface,
                        unfocusedContainerColor = scheme.surface,
                unfocusedBorderColor = scheme.outline,
            )
            OutlinedTextField(
                value = name,
                onValueChange = ::changePerson,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(if (owedByMe) stringResource(R.string.add_pay_to) else stringResource(R.string.add_receive_from)) },
                placeholder = { Text(stringResource(R.string.loc_add_friend_s_name)) },
                trailingIcon = {
                    IconButton(onClick = {
                        try {
                            contactLauncher.launch(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI))
                        } catch (failure: ActivityNotFoundException) { reportFailure("Launch contact picker", failure);
                            contactMessage = "Contact picker is unavailable. Enter the details manually."
                        }
                    }) {
                        Icon(Icons.Outlined.Contacts, contentDescription = stringResource(R.string.loc_add_choose_from_contacts))
                    }
                },
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors,
                leadingIcon = { Icon(Icons.Outlined.PersonOutline, null) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                singleLine = true,
                isError = submitted && nameProblem != null,
                supportingText = if (submitted && nameProblem != null) {
                    { Text(nameProblem) }
                } else {
                    null
                },
            )
            if (isNew && name.isNotBlank() && phone.isBlank()) {
                val suggestions = remember(existingDues, name, phone) { savedContactSuggestions(existingDues, name, phone) }
                if (suggestions.isNotEmpty()) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .background(scheme.surfaceVariant.copy(alpha = .5f), RoundedCornerShape(14.dp))
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            stringResource(R.string.loc_add_saved_contacts),
                            modifier = Modifier.padding(horizontal = 6.dp).semantics { heading() },
                            color = scheme.onSurfaceVariant,
                            fontSize = 12.sp,
                        )
                        suggestions.forEach { saved ->
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(enabled = !saving) {
                                    name = saved.name
                                    phone = saved.phone
                                    contactMessage = "+${saved.phone}"
                                }.heightIn(min = 48.dp).padding(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Avatar(saved.name)
                                Column(Modifier.weight(1f)) {
                                    Text(saved.name, fontWeight = FontWeight.Medium)
                                    Text("+${saved.phone}", color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                                }
                                Icon(Icons.Outlined.ChevronRight, null, tint = scheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            if (contactMessage.isNotBlank() && phone.isBlank()) {
                Text(contactMessage, color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }

            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.loc_add_what_for)) },
                placeholder = { Text(stringResource(R.string.loc_add_e_g_dinner_rent_travel)) },
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors,
                leadingIcon = { Icon(Icons.Outlined.ReceiptLong, null) },
                singleLine = true,
                isError = submitted && reasonProblem != null,
                supportingText = if (submitted && reasonProblem != null) {
                    { Text(reasonProblem) }
                } else {
                    null
                },
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    stringResource(R.string.loc_add_due_date),
                    modifier = Modifier.semantics { heading() },
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                )
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0L to "Today", 1L to "Tomorrow", 7L to "In a week").forEach { (days, label) ->
                        val choice = today.plusDays(days)
                        FilterChip(
                            selected = choice == selectedDate,
                            onClick = { focusManager.clearFocus(); date = choice.toString() },
                            label = { Text(label) },
                            shape = RoundedCornerShape(50),
                            border = null,
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = scheme.surface, selectedContainerColor = scheme.primaryContainer,
                                selectedLabelColor = scheme.onPrimaryContainer,
                            ),
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        focusManager.clearFocus()
                        val initial = selectedDate ?: today
                        DatePickerDialog(
                            context,
                            { _, year, month, day -> date = LocalDate.of(year, month + 1, day).toString() },
                            initial.year, initial.monthValue - 1, initial.dayOfMonth,
                        ).show()
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = scheme.onSurface),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(
                        displayDate ?: "Choose a date",
                        modifier = Modifier.weight(1f),
                        fontWeight = FontWeight.Medium,
                    )
                    Icon(Icons.Outlined.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                if (submitted && dateProblem != null) {
                    Text(dateProblem, color = scheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }

            HorizontalDivider(color = scheme.outline.copy(alpha = .35f))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button) { showMore = !showMore }
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(stringResource(R.string.loc_add_more_options), fontWeight = FontWeight.Medium, fontSize = 14.sp)
                    val summary = buildList {
                        if (phone.isNotBlank()) add(normalizePhone(phone)?.let { "+$it" } ?: phone)
                        if (repeatMonthly) add("Repeats monthly")
                    }
                    Text(
                        summary.ifEmpty { listOf("WhatsApp, recurring payments" + if (isNew) ", voice" else "") }.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                val angle = animateFloatAsState(if (showMore) 180f else 0f, tween(180), label = "Options")
                Icon(
                    Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.graphicsLayer { rotationZ = angle.value },
                )
            }
            AnimatedVisibility(
                visible = showMore,
                enter = expandVertically(tween(190), expandFrom = Alignment.Top),
                exit = shrinkVertically(tween(150), shrinkTowards = Alignment.Top),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = phone,
                        onValueChange = {
                            phone = it
                            contactMessage = ""
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.loc_add_whatsapp_number_optional)) },
                        placeholder = { Text("+91 98765 43210") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true,
                        isError = submitted && phoneProblem != null,
                        supportingText = {
                            Text(if (submitted && phoneProblem != null) phoneProblem else "Indian mobile numbers default to +91.")
                        },
                    )
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.loc_add_repeat_monthly), fontWeight = FontWeight.Medium, fontSize = 14.sp)
                            Text(
                                stringResource(R.string.loc_add_create_a_new_tab_each_month),
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = repeatMonthly, onCheckedChange = { repeatMonthly = it })
                    }
                    if (isNew) {
                        Text(
                            stringResource(R.string.loc_add_voice_recognition_may_send_audio_to_your_device_s_speec),
                            style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant,
                        )
                        VoiceCaptureButton(onText = ::fillFromSpeech, fallback = {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                putExtra(RecognizerIntent.EXTRA_PROMPT, "Say: Rahul borrowed 500 rupees for lunch")
                            }
                            try {
                                voiceLauncher.launch(intent)
                            } catch (failure: ActivityNotFoundException) { reportFailure("Launch voice entry", failure);
                                voiceMessage = "Speech recognition isn't available. Enter details manually."
                            }
                        })
                    }
                }
            }
            if (voiceMessage.isNotBlank()) {
                Text(voiceMessage, color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }

        HorizontalDivider(color = scheme.outline.copy(alpha = .35f))
        Column(
            Modifier.fillMaxWidth().background(scheme.surface).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (valid && amountValue != null) {
                val person = name.trim().replace('\n', ' ')
                val total = money(amountValue.setScale(2).toPlainString())
                Text(
                    if (owedByMe) "You owe $person $total" else "$person owes you $total",
                    modifier = Modifier.revealOnChange(owedByMe, 4.dp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (submitted && !valid) {
                Text(
                    stringResource(R.string.loc_add_check_the_highlighted_fields_before_saving),
                    color = scheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (saveError != null) Text(saveError, color = scheme.error, style = MaterialTheme.typography.bodySmall)
            val presses = remember { MutableInteractionSource() }
            Button(
                interactionSource = presses,
                enabled = !saving,
                onClick = {
                    if (saving) return@Button
                    submitted = true
                    if (!valid) {
                        focusManager.clearFocus()
                        if (phoneProblem != null) showMore = true
                        scope.launch {
                            withFrameNanos { }
                            scroll.animateScrollTo(if (amountProblem != null || nameProblem != null) 0 else scroll.maxValue)
                        }
                    }
                    if (valid && amountValue != null && selectedDate != null) {
                        focusManager.clearFocus()
                        val source = existing ?: Due(id = draftId, name = "", amount = "", reason = "", date = date)
                        save(
                            source.copy(
                                name = name.trim(),
                                amount = amountValue.setScale(2).toPlainString(),
                                reason = reason.trim(),
                                date = date,
                                phone = normalizePhone(phone).orEmpty(),
                                owedByMe = owedByMe,
                                repeatMonthly = repeatMonthly,
                                recurrenceThrough = recurrenceCursorForSave(existing, selectedDate, repeatMonthly, LocalDate.now()),
                            ),
                        )
                    }
                },
                modifier = Modifier.pressFeedback(presses).fillMaxWidth().heightIn(min = 52.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text(
                    if (saving) stringResource(R.string.add_saving) else if (isNew || duplicating) stringResource(R.string.add_create) else stringResource(R.string.add_save),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                )
            }
        }
    }
}

@Composable
private fun DirectionSelector(owedByMe: Boolean, onSelect: (Boolean) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(scheme.surfaceVariant.copy(alpha = .6f))
            .padding(4.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        listOf(false to stringResource(R.string.add_they_owe), true to stringResource(R.string.add_i_owe)).forEach { (direction, label) ->
            val selected = owedByMe == direction
            val fill by animateColorAsState(if (selected) scheme.primary else Color.Transparent, tween(160), label = "Direction")
            val ink by animateColorAsState(if (selected) scheme.onPrimary else scheme.onSurfaceVariant, tween(160), label = "Label")
            Box(
                Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(9.dp))
                    .background(fill)
                    .selectable(selected = selected, role = Role.RadioButton) { onSelect(direction) }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    color = ink,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    fontSize = 14.sp,
                )
            }
        }
    }
}

internal fun validateTabAmount(value: BigDecimal?, existing: Due?): String? {
    if (value == null || value <= BigDecimal.ZERO || value.scale() > 2 || value > BigDecimal("10000000")) {
        return "Enter an amount above zero, up to ₹1 crore, with at most 2 decimals."
    }
    if (existing != null) {
        val paid = existing.paidAmount.toBigDecimalOrNull() ?: BigDecimal.ZERO
        if (value < paid) return "Amount cannot be less than payments already recorded."
        if (value.compareTo(paid) == 0 && !existing.settled) {
            return "Amount must exceed payments already recorded."
        }
    }
    return null
}
