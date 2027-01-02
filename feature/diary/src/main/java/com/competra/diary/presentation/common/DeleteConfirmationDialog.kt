package com.competra.diary.presentation.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.competra.designsystem.components.DSConfirmSheet
import com.competra.resources.R

/** Общий bottom sheet подтверждения удаления для экранов дневника. */
@Composable
fun DeleteConfirmationDialog(
    title: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    DSConfirmSheet(
        title = title,
        confirmText = stringResource(R.string.action_delete),
        isDanger = true,
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}
