package com.competra.eventdetails.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.competra.designsystem.components.belowStatusBar
import com.competra.designsystem.theme.tabularNumbers
import com.competra.domain.models.orienteering.withRaceStart
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.competra.designsystem.components.DSSplitRow
import com.competra.designsystem.components.DSSplitsTable
import com.competra.designsystem.theme.Dimens
import com.competra.domain.models.ResultStatus
import com.competra.domain.models.orienteering.OrienteeringResult
import com.competra.domain.models.orienteering.ParticipantWithResult
import com.competra.domain.models.orienteering.SplitTime
import com.competra.domain.models.orienteering.punchesAfterStart
import com.competra.ui.labels.labelRes
import com.competra.utils.orienteering.toRaceTime
import com.competra.utils.orienteering.toSplitTime

/**
 * Форматирует время прохождения участника (или код статуса DSQ/DNF/DNS). Для BY_CHOICE (score-О)
 * тоже возвращает время — приоритет в определении победителя там у баллов ([formatResultScore]),
 * но время финиша всё равно показывается рядом.
 */
@Composable
internal fun formatResultTime(result: OrienteeringResult?): String {
    if (result == null) return "—"
    return when (result.status) {
        ResultStatus.FINISHED -> result.totalTime?.toRaceTime() ?: "—"
        else -> stringResource(result.status.labelRes())
    }
}

/**
 * Форматирует сумму баллов участника для формата "по выбору" (BY_CHOICE), со штрафом за
 * опоздание в скобках, если он есть.
 */
internal fun formatResultScore(result: OrienteeringResult?): String {
    if (result == null) return "—"
    val score = result.totalScore ?: 0
    return if (result.scorePenalty > 0) "$score очков (-${result.scorePenalty})" else "$score очков"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SplitsBottomSheet(
    participantWithResult: ParticipantWithResult,
    onDismiss: () -> Unit,
    /** Блок под именем участника — например, привязка результата к аккаунту (экран результатов). */
    footer: (@Composable () -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val participant = participantWithResult.participant
    val result = participantWithResult.result

    ModalBottomSheet(
        modifier = Modifier.belowStatusBar(),
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                // Длинная дистанция не помещается на экран.
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.SIZE_BASE.dp)
                .padding(bottom = 32.dp)
        ) {
            Text(
                text = "${participant.lastName} ${participant.firstName}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = participant.groupName,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 2.dp, bottom = Dimens.SIZE_BASE.dp)
            )

            footer?.let {
                it()
                Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))
            }

            if (result != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = Dimens.SIZE_BASE.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Статус",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatResultTime(result),
                            style = MaterialTheme.typography.titleMedium.tabularNumbers(),
                            fontWeight = FontWeight.Bold
                        )
                    }
                    val rank = result.rank
                    if (rank != null && rank > 0) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Место",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = rank.toString(),
                                style = MaterialTheme.typography.titleMedium.tabularNumbers(),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Отметки до старта (например, финишной станции в стартовом городке) в сплиты не входят.
                // Сплиты — от фактического старта из результата (при старте по станции его нет в карточке).
                val raceParticipant = participant.withRaceStart(result)
                val splits = result.splits?.let { punchesAfterStart(it, raceParticipant.startTime) }
                if (!splits.isNullOrEmpty()) {
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(Dimens.SIZE_HALF.dp))
                    Text(
                        text = "Сплиты",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(bottom = Dimens.SIZE_HALF.dp)
                    )
                    DSSplitsTable(rows = shortSplitRows(splits, raceParticipant.startTime))
                } else {
                    Text(
                        text = "Сплиты отсутствуют",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = Dimens.SIZE_HALF.dp)
                    )
                }
            } else {
                Text(
                    text = "Результат пока не зафиксирован",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Сплиты для участника: КП, время перегона и время от старта ([startTime]). */
private fun shortSplitRows(splits: List<SplitTime>, startTime: Long): List<DSSplitRow> =
    splits.mapIndexed { index, split ->
        val previous = splits.getOrNull(index - 1)?.timestamp ?: startTime
        DSSplitRow(
            controlPoint = split.controlPoint.toString(),
            leg = (split.timestamp - previous).toSplitTime(),
            total = (split.timestamp - startTime).toSplitTime()
        )
    }
