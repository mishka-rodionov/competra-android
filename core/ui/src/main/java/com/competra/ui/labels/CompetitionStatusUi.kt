package com.competra.ui.labels

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.competra.designsystem.colors.semanticColors
import com.competra.designsystem.components.DSStatusChip
import com.competra.designsystem.components.DSStatusChipStyle
import com.competra.designsystem.theme.DSPreviewTheme
import com.competra.designsystem.theme.DSPreviews
import com.competra.designsystem.theme.Dimens
import com.competra.domain.models.orienteering.CompetitionStatus
import com.competra.resources.R

/**
 * Чип статуса соревнования. Статусы, на которые участник может откликнуться сейчас (регистрация открыта, идёт),
 * залиты сплошным цветом, остальные — приглушённые. Для неизвестного статуса ничего не рисует.
 */
@Composable
fun CompetitionStatusChip(status: CompetitionStatus, modifier: Modifier = Modifier) {
    val label = status.labelRes() ?: return
    val isEmphasized = status == CompetitionStatus.REGISTRATION_OPEN || status == CompetitionStatus.IN_PROGRESS
    DSStatusChip(
        text = stringResource(label),
        color = competitionStatusColor(status),
        modifier = modifier,
        style = if (isEmphasized) DSStatusChipStyle.SOLID else DSStatusChipStyle.TONAL
    )
}

/** Семантический цвет статуса соревнования (таблица — в DESIGN.md). */
@Composable
fun competitionStatusColor(status: CompetitionStatus): Color = when (status) {
    CompetitionStatus.REGISTRATION_OPEN -> MaterialTheme.colorScheme.primary
    CompetitionStatus.IN_PROGRESS -> MaterialTheme.colorScheme.secondary
    CompetitionStatus.REGISTRATION_CLOSED -> MaterialTheme.colorScheme.tertiary
    CompetitionStatus.FINISHED, CompetitionStatus.ARCHIVED -> semanticColors().finishedStatus
    else -> MaterialTheme.colorScheme.onSurfaceVariant // DRAFT, CREATED, UNKNOWN
}

/** Подпись статуса соревнования; null — статус неизвестен, показывать нечего. */
@StringRes
fun CompetitionStatus.labelRes(): Int? = when (this) {
    CompetitionStatus.DRAFT -> R.string.status_draft
    CompetitionStatus.CREATED -> R.string.status_created
    CompetitionStatus.REGISTRATION_OPEN -> R.string.status_registration_open
    CompetitionStatus.REGISTRATION_CLOSED -> R.string.status_registration_closed
    CompetitionStatus.IN_PROGRESS -> R.string.status_in_progress
    CompetitionStatus.FINISHED -> R.string.status_finished
    CompetitionStatus.ARCHIVED -> R.string.status_archived
    CompetitionStatus.UNKNOWN -> null
}

@DSPreviews
@Composable
private fun CompetitionStatusChipPreview() {
    DSPreviewTheme {
        Column(
            modifier = Modifier.padding(Dimens.SIZE_BASE.dp),
            verticalArrangement = Arrangement.spacedBy(Dimens.SIZE_HALF.dp)
        ) {
            CompetitionStatus.entries.forEach { CompetitionStatusChip(it) }
        }
    }
}
