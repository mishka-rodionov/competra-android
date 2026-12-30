package com.competra.diary.presentation.common

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.competra.designsystem.theme.Dimens
import com.competra.designsystem.theme.tabularNumbers
import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.WorkoutLap
import java.util.Locale

/**
 * Таблица кругов тренировки (`workout_laps`): №, время, дистанция, темп (у велосипеда — скорость) и средний пульс.
 * Ручной круг (кнопкой на часах) помечен «•».
 */
@Composable
internal fun LapsTable(laps: List<WorkoutLap>, sportType: SportType, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text("Круги", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(Dimens.SIZE_HALF.dp))
        val paceTitle = if (sportType == SportType.CYCLING) "км/ч" else "Темп"
        LapRow(listOf("№", "Время", "Км", paceTitle, "Пульс"), header = true)
        HorizontalDivider()
        laps.forEach { lap ->
            LapRow(
                listOf(
                    "${lap.lapIndex + 1}${if (lap.isManual) " •" else ""}",
                    formatLapTime(lap.durationSeconds),
                    lap.distanceMeters?.let { "%.2f".format(Locale.forLanguageTag("ru"), it / 1000.0) } ?: "—",
                    lap.avgPaceSecPerKm?.let { pace -> if (sportType == SportType.CYCLING) speedText(pace) else formatLapTime(pace) } ?: "—",
                    lap.avgHeartRate?.toString() ?: "—"
                ),
                header = false
            )
        }
        if (laps.any { it.isManual }) {
            Text(
                "• — круг отмечен кнопкой",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LapRow(cells: List<String>, header: Boolean) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        cells.forEachIndexed { index, cell ->
            Text(
                text = cell,
                modifier = Modifier.weight(if (index == 0) 0.6f else 1f),
                textAlign = if (index == 0) TextAlign.Start else TextAlign.End,
                style = if (header) {
                    MaterialTheme.typography.labelMedium
                } else {
                    MaterialTheme.typography.bodyMedium.tabularNumbers()
                },
                color = if (header) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/** «4:05», «1:02:10». */
internal fun formatLapTime(seconds: Int): String {
    val h = seconds / 3600
    val m = seconds % 3600 / 60
    val s = seconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

private fun speedText(paceSecPerKm: Int): String =
    if (paceSecPerKm <= 0) "—" else "%.1f".format(Locale.forLanguageTag("ru"), 3600.0 / paceSecPerKm)
