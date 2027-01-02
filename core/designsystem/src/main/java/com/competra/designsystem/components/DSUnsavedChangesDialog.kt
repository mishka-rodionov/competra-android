package com.competra.designsystem.components

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.competra.resources.R

/**
 * Предупреждает о несохранённых правках при «назад» — и по стрелке в шапке, и по системной кнопке.
 * Ставится один раз на экран-редактор; выход без сохранения делает сам.
 *
 * @param hasUnsavedChanges Есть ли правки, которые пропадут при выходе. Без них «назад» работает как обычно.
 * @param onSaveAndLeave Сохранить и закрыть экран. Если сохранить не удалось, экран остаётся с ошибкой.
 * null — сохранить пока нельзя, кнопки «Сохранить и выйти» нет.
 */
@Composable
fun DSUnsavedChangesGuard(hasUnsavedChanges: Boolean, onSaveAndLeave: (() -> Unit)?) {
    var isConfirmShown by rememberSaveable { mutableStateOf(false) }
    var isLeaving by remember { mutableStateOf(false) }
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher

    BackHandler(enabled = hasUnsavedChanges && !isLeaving) { isConfirmShown = true }
    // Повторное «назад» — только после того, как обработчик выше выключен.
    LaunchedEffect(isLeaving) {
        if (isLeaving) backDispatcher?.onBackPressed()
    }

    if (isConfirmShown && hasUnsavedChanges) {
        DSUnsavedChangesDialog(
            title = stringResource(R.string.leave_unsaved_title),
            message = stringResource(R.string.leave_unsaved_message),
            onSaveAndLeave = onSaveAndLeave?.let { saveAndLeave ->
                {
                    isConfirmShown = false
                    saveAndLeave()
                }
            },
            onLeave = {
                isConfirmShown = false
                isLeaving = true
            },
            onDismiss = { isConfirmShown = false }
        )
    }
}

/**
 * Предупреждение при выходе с экрана, когда изменения ещё не сохранены. Экранам-редакторам хватает
 * [DSUnsavedChangesGuard]; сам диалог нужен там, где текст или порядок выхода свои (считывание и выдача чипов).
 *
 * @param title Что не сохранено.
 * @param message Что будет потеряно при выходе.
 * @param onSaveAndLeave Сохранить и выйти; null — сохранить нельзя, кнопки нет.
 */
@Composable
fun DSUnsavedChangesDialog(
    title: String,
    message: String,
    onSaveAndLeave: (() -> Unit)?,
    onLeave: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                if (onSaveAndLeave != null) {
                    TextButton(onClick = onSaveAndLeave) {
                        Text(stringResource(R.string.leave_unsaved_save_action), fontWeight = FontWeight.Bold)
                    }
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
