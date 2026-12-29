package com.mytuin.gardenplanner.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.mytuin.gardenplanner.R

/**
 * Confirmation dialog shown when navigating away from a form with unsaved edits.
 */
@Composable
fun DiscardChangesDialog(
    onConfirmDiscard: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    message: String = stringResource(R.string.form_discard_message),
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        title = { Text(stringResource(R.string.form_discard_title)) },
        text = { Text(message) },
        confirmButton = {
            TextButton(
                onClick = onConfirmDiscard,
                modifier = Modifier.testTag("discard_changes_confirm_button"),
            ) {
                Text(stringResource(R.string.form_discard_confirm))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("discard_changes_cancel_button"),
            ) {
                Text(stringResource(R.string.form_action_cancel))
            }
        },
    )
}
