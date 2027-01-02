package com.competra.app.presentation.main

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.competra.designsystem.components.belowStatusBar
import com.competra.resources.R

/**
 * BottomSheet для отображения сетевой ошибки пользователю.
 *
 * @param message Текст сообщения об ошибке.
 * @param onDismiss Коллбек при закрытии диалога.
 * @param onLogin Переход на экран входа; null — вход не поможет, кнопки «Войти» нет.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NetworkErrorBottomSheet(
    message: String,
    onDismiss: () -> Unit,
    onLogin: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        modifier = Modifier.belowStatusBar(),
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
        ) {
            Text(
                text = stringResource(R.string.network_error_title),
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))
            if (onLogin == null) {
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onDismiss
                ) {
                    Text(text = stringResource(R.string.network_error_close))
                }
            } else {
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onLogin
                ) {
                    Text(text = stringResource(R.string.network_error_login))
                }
                TextButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onDismiss
                ) {
                    Text(text = stringResource(R.string.network_error_close))
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
