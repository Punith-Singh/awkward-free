package com.punith.awkwardfree.ui.components

import androidx.compose.ui.res.stringResource
import com.punith.awkwardfree.R

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

@Composable
internal fun DiscardChangesDialog(onKeep: () -> Unit, onDiscard: () -> Unit) {
    AlertDialog(
        onDismissRequest = onKeep,
        title = { Text(stringResource(R.string.loc_form_feedback_discard_changes)) },
        text = { Text(stringResource(R.string.loc_form_feedback_your_unsaved_changes_will_be_lost)) },
        confirmButton = { TextButton(onClick = onDiscard) { Text(stringResource(R.string.loc_form_feedback_discard)) } },
        dismissButton = { TextButton(onClick = onKeep) { Text(stringResource(R.string.loc_form_feedback_keep_editing)) } },
    )
}

@Composable
internal fun FormPersistenceDialog(
    saving: Boolean,
    needsVerification: Boolean,
    onVerify: () -> Unit,
    onLeave: () -> Unit,
) {
    if (saving) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.loc_form_feedback_saving)) },
            text = {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator()
                    Text(stringResource(R.string.loc_form_feedback_confirming_your_local_records))
                }
            },
            confirmButton = {},
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        )
    } else if (needsVerification) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.loc_form_feedback_check_whether_your_save_succeeded)) },
            text = { Text(stringResource(R.string.loc_form_feedback_storage_could_not_be_read_after_saving_check_again_befo)) },
            confirmButton = { TextButton(onClick = onVerify) { Text(stringResource(R.string.loc_form_feedback_check_save)) } },
            dismissButton = { TextButton(onClick = onLeave) { Text(stringResource(R.string.loc_form_feedback_discard_draft_and_reload)) } },
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        )
    }
}
