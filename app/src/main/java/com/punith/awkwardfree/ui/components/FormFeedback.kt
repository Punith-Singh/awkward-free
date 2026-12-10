package com.punith.awkwardfree.ui.components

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
        title = { Text("Discard changes?") },
        text = { Text("Your unsaved changes will be lost.") },
        confirmButton = { TextButton(onClick = onDiscard) { Text("Discard") } },
        dismissButton = { TextButton(onClick = onKeep) { Text("Keep editing") } },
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
            title = { Text("Saving") },
            text = {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator()
                    Text("Confirming your local records…")
                }
            },
            confirmButton = {},
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        )
    } else if (needsVerification) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Check whether your save succeeded") },
            text = { Text("Storage could not be read after saving. Check again before resubmitting, or discard the draft and reload your dues.") },
            confirmButton = { TextButton(onClick = onVerify) { Text("Check save") } },
            dismissButton = { TextButton(onClick = onLeave) { Text("Discard draft and reload") } },
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        )
    }
}
