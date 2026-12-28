package com.competra.center.presentation.common

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.competra.resources.R

/**
 * Предупреждение при выходе с экрана, когда изменения ещё не сохранены (считывание и выдача чипов).
 *
 * @param title Что не сохранено.
 * @param message Что будет потеряно при выходе.
 */
@Composable
internal fun LeaveWithPendingSaveDialog(
    title: String,
    message: String,
    onSaveAndLeave: () -> Unit,
    onLeave: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                TextButton(onClick = onSaveAndLeave) {
                    Text(stringResource(R.string.leave_unsaved_save_action), fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = onLeave) {
                    Text(
                        text = stringResource(R.string.leave_unsaved_leave_action),
                        color = MaterialTheme.colorScheme.error
                    )
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.leave_unsaved_stay_action)) }
            }
        }
    )
}
