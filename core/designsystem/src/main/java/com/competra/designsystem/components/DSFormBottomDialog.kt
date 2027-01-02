package com.competra.designsystem.components

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.competra.resources.R
import kotlinx.coroutines.launch

/**
 * Нижняя шторка с полями ввода. Если закрыть её свайпом, нажатием мимо или «назад» с несохранёнными
 * правками, спрашивает, что с ними делать; на «Остаться» шторка возвращается с введёнными значениями.
 *
 * @param hasUnsavedChanges Есть ли правки, которые пропадут при закрытии.
 * @param onSave Сохранить и закрыть шторку — как её основная кнопка. Возвращает false, если поля заполнены
 * неверно: шторка вернётся с ошибкой. null — сохранить пока нельзя, кнопки «Сохранить и выйти» нет.
 * @param onDismiss Закрыть шторку без сохранения.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DSFormBottomDialog(
    hasUnsavedChanges: Boolean,
    onSave: (() -> Boolean)?,
    onDismiss: () -> Unit,
    sheetContent: @Composable () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var isConfirmShown by remember { mutableStateOf(false) }
    // К моменту вопроса шторка уже уехала вниз, но её поля живы — достаточно показать её снова.
    val returnToForm = {
        isConfirmShown = false
        scope.launch { sheetState.show() }
        Unit
    }

    DSBottomDialog(
        sheetState = sheetState,
        sheetContent = sheetContent,
        onDismiss = { if (hasUnsavedChanges) isConfirmShown = true else onDismiss() }
    )

    if (isConfirmShown) {
        DSUnsavedChangesDialog(
            title = stringResource(R.string.leave_unsaved_title),
            message = stringResource(R.string.leave_unsaved_message),
            onSaveAndLeave = onSave?.let { save ->
                { if (save()) isConfirmShown = false else returnToForm() }
            },
            onLeave = onDismiss,
            onDismiss = returnToForm
        )
    }
}
