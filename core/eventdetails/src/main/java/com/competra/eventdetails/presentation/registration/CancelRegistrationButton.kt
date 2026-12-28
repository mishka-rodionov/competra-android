package com.competra.eventdetails.presentation.registration

import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.competra.resources.R

/**
 * Кнопка «Отменить регистрацию» с подтверждением: отмена необратима, если регистрация уже закрывается.
 * Одна на экран события и экран группы.
 *
 * @param isInProgress Запрос отправлен — вместо текста индикатор, кнопка неактивна.
 * @param onConfirm Пользователь подтвердил отмену.
 */
@Composable
internal fun CancelRegistrationButton(
    isInProgress: Boolean,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isConfirmShown by rememberSaveable { mutableStateOf(false) }
    if (isConfirmShown) {
        CancelRegistrationDialog(
            onConfirm = {
                isConfirmShown = false
                onConfirm()
            },
            onDismiss = { isConfirmShown = false }
        )
    }

    Button(
        onClick = { isConfirmShown = true },
        modifier = modifier,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer
        ),
        enabled = !isInProgress
    ) {
        if (isInProgress) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
        } else {
            Text(stringResource(R.string.cancel_registration_confirm))
        }
    }
}

@Composable
private fun CancelRegistrationDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.cancel_registration_title)) },
        text = { Text(stringResource(R.string.cancel_registration_message)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = stringResource(R.string.cancel_registration_confirm),
                    color = MaterialTheme.colorScheme.error
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel_registration_dismiss)) }
        }
    )
}
