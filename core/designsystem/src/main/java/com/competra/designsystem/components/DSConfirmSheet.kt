package com.competra.designsystem.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.competra.designsystem.theme.DSPreviewColumn
import com.competra.designsystem.theme.DSPreviews
import com.competra.designsystem.theme.Dimens
import com.competra.resources.R

/**
 * Подтверждение действия нижней шторкой: вопрос, последствия и две крупные кнопки. Закрывает шторку вызывающий
 * код — в [onConfirm] и в [onDismiss].
 *
 * @param title Вопрос: «Удалить соревнование?».
 * @param confirmText Глагол действия: «Удалить», а не «Да».
 * @param onConfirm Подтверждено.
 * @param onDismiss Отмена: кнопкой, жестом или касанием мимо.
 * @param message Последствия или что именно затрагивает действие.
 * @param isDanger Действие необратимо — красная кнопка.
 * @param dismissText Подпись отмены.
 * @param content Дополнительные предупреждения между текстом и кнопками.
 */
@Suppress("LongParameterList") // Обязательны только вопрос, подпись действия и два обработчика.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DSConfirmSheet(
    title: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    message: String? = null,
    isDanger: Boolean = false,
    dismissText: String = stringResource(R.string.action_cancel),
    content: @Composable ColumnScope.() -> Unit = {}
) {
    DSBottomDialog(
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        onDismiss = onDismiss,
        sheetContent = {
            ConfirmSheetContent(title, confirmText, onConfirm, onDismiss, message, isDanger, dismissText, content)
        }
    )
}

@Suppress("LongParameterList") // Отдельно от шторки только ради Preview: сама шторка в нём не рисуется.
@Composable
private fun ConfirmSheetContent(
    title: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    message: String?,
    isDanger: Boolean,
    dismissText: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(Dimens.SIZE_BASE.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (message != null) {
            Spacer(modifier = Modifier.height(Dimens.SIZE_HALF.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        content()
        Spacer(modifier = Modifier.height(Dimens.SIZE_BASE_HALF.dp))
        DSButton(
            text = confirmText,
            modifier = Modifier.fillMaxWidth(),
            style = if (isDanger) DSButtonStyle.DANGER else DSButtonStyle.PRIMARY,
            onClick = onConfirm
        )
        Spacer(modifier = Modifier.height(Dimens.SIZE_HALF.dp))
        DSButton(
            text = dismissText,
            modifier = Modifier.fillMaxWidth(),
            style = DSButtonStyle.SECONDARY,
            onClick = onDismiss
        )
    }
}

@DSPreviews
@Composable
private fun DSConfirmSheetPreview() {
    DSPreviewColumn {
        ConfirmSheetContent(
            title = "Удалить соревнование?",
            confirmText = "Удалить",
            onConfirm = {},
            onDismiss = {},
            message = "Чемпионат города по ориентированию бегом",
            isDanger = true,
            dismissText = "Отмена",
            content = {}
        )
    }
}
