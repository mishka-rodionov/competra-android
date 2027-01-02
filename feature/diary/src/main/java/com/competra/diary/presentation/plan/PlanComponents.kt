package com.competra.diary.presentation.plan

import java.time.LocalDate
import com.competra.designsystem.colors.chartColors
import com.competra.designsystem.components.belowStatusBar
import com.competra.diary.presentation.common.statusText
import com.competra.domain.models.diary.isFromCompetition
import com.competra.domain.models.diary.SkipReason
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import com.competra.designsystem.colors.planComplianceColors
import com.competra.diary.presentation.common.fillColor
import com.competra.diary.presentation.common.percentText
import com.competra.domain.diary.plan.PlanCompliance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.competra.designsystem.theme.Dimens
import com.competra.diary.presentation.common.color
import com.competra.diary.presentation.common.factText
import com.competra.diary.presentation.common.label
import com.competra.diary.presentation.common.rpeLabel
import com.competra.diary.presentation.common.EMPTY_MANUAL_ZONE_INPUTS
import com.competra.diary.presentation.common.ManualZonesInput
import com.competra.diary.presentation.common.manualZoneSecondsOf
import com.competra.domain.diary.zones.validateManualZones
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.competra.diary.presentation.common.targetsText
import com.competra.diary.presentation.common.titleText
import com.competra.domain.diary.plan.PlannedSessionStatus
import com.competra.domain.models.diary.PlannedSession
import com.competra.domain.models.diary.Workout
import com.competra.domain.models.diary.WorkoutType

/**
 * Метка плановой: кружок-контур цвета вида спорта; пропущенная без причины — красным контуром, с причиной — серым
 * (этап 4д, цвета — `PlanComplianceColors`). Старт `RACE` не окрашивается: пропущенный — серым, как раньше.
 */
@Composable
internal fun PlannedMark(
    session: PlannedSession,
    status: PlannedSessionStatus,
    modifier: Modifier = Modifier,
    size: Dp = 12.dp
) {
    val colors = planComplianceColors()
    val color = when {
        status == PlannedSessionStatus.SKIPPED -> colors.skipped
        status == PlannedSessionStatus.MISSED -> if (session.workoutType == WorkoutType.RACE) colors.skipped else colors.missed
        else -> session.sportType.color(chartColors().sports)
    }
    Box(modifier = modifier.size(size).border(width = 2.dp, color = color, shape = CircleShape))
}

/** Что можно сделать с плановой на карточке. */
enum class PlanCardAction {
    /** «Начать» — запись трека (или азимут) с привязкой к плану. */
    START,

    /** «Записать» — ручной ввод с привязкой (вид без трека или прошедший день). */
    RECORD,

    /** «Пропущу…» — причина пропуска (этап 3г). */
    SKIP,

    /** «Отменить пропуск». */
    UNSKIP
}

/** Какую кнопку показать на карточке плановой; `null` — без кнопки. */
internal fun planCardAction(session: PlannedSession, status: PlannedSessionStatus): PlanCardAction? = when (status) {
    PlannedSessionStatus.TODAY -> if (session.sportType.hasDistance) PlanCardAction.START else PlanCardAction.RECORD
    PlannedSessionStatus.MISSED -> PlanCardAction.RECORD
    PlannedSessionStatus.DONE, PlannedSessionStatus.UPCOMING, PlannedSessionStatus.SKIPPED -> null
}

/**
 * Карточка плановой тренировки: тип и задание, цели, статус; выполненная — с фактом рядом с планом
 * («План 60 мин · Z2 → 58 мин · 9,8 км»). Нажатие — план (или выполненная тренировка).
 *
 * [compliance] — выполнение плана (этап 4д): у выполненной с долей — полоса слева цветом шкалы и «98 %» в строке
 * статуса тем же цветом.
 */
@Composable
internal fun PlannedSessionCard(
    session: PlannedSession,
    status: PlannedSessionStatus,
    linked: Workout?,
    onClick: () -> Unit,
    onAction: (PlanCardAction) -> Unit,
    modifier: Modifier = Modifier,
    resultLine: String? = null,
    compliance: PlanCompliance? = null
) {
    val stripe = compliance?.fillColor()
    Card(
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(Dimens.SIZE_BASE.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Row(
            modifier = Modifier
                .drawBehind { stripe?.let { drawRect(
                    color = it,
                    size = Size(COMPLIANCE_STRIPE_WIDTH.toPx(), size.height)
                ) } }
                .padding(Dimens.SIZE_BASE.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlannedMark(session, status, modifier = Modifier.padding(end = Dimens.SIZE_BASE.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.titleText(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                val percent = compliance?.percentText()
                Text(
                    text = buildAnnotatedString {
                        append("${session.sportType.label()}  •  ${session.statusText(status, LocalDate.now())}")
                        if (percent != null && stripe != null) {
                            append("  •  ")
                            withStyle(SpanStyle(color = stripe, fontWeight = FontWeight.Bold)) { append(percent) }
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = when (status) {
                        PlannedSessionStatus.DONE -> MaterialTheme.colorScheme.primary
                        PlannedSessionStatus.MISSED -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                val targets = session.targetsText()
                val fact = linked?.factText().orEmpty()
                when {
                    targets.isNotEmpty() && fact.isNotEmpty() -> PlanLine("План $targets → $fact")
                    targets.isNotEmpty() -> PlanLine("План: $targets")
                    fact.isNotEmpty() -> PlanLine("Сделано: $fact")
                }
                resultLine?.let { PlanLine(it) }
                session.skipNote?.takeIf { status == PlannedSessionStatus.SKIPPED }?.let { PlanLine(it) }
                when (status) {
                    PlannedSessionStatus.SKIPPED -> TextButton(
                        onClick = { onAction(PlanCardAction.UNSKIP) }
                    ) { Text("Отменить пропуск") }
                    PlannedSessionStatus.DONE -> Unit
                    else -> if (!session.isFromCompetition) {
                        TextButton(onClick = { onAction(PlanCardAction.SKIP) }) { Text("Пропущу…") }
                    }
                }
                session.description?.takeIf { it.isNotBlank() && linked == null && resultLine == null }?.let { PlanLine(
                    it,
                    maxLines = 2
                ) }
            }
            when (planCardAction(session, status)) {
                PlanCardAction.START -> Button(onClick = { onAction(PlanCardAction.START) }) { Text("Начать") }
                PlanCardAction.RECORD -> OutlinedButton(
                    onClick = { onAction(PlanCardAction.RECORD) }
                ) { Text("Записать") }
                else -> Unit
            }
        }
    }
}

/** Ширина полосы выполнения слева на карточке плановой. */
private val COMPLIANCE_STRIPE_WIDTH: Dp = 4.dp

@Composable
private fun PlanLine(text: String, maxLines: Int = 1) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = maxLines
    )
}

/** Шкала RPE 1–10: чипы, под ними подпись выбранного значения. [selected] `null` — не поставлен. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RpePicker(selected: Int?, onSelect: (Int?) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            (1..10).forEach { value ->
                FilterChip(
                    selected = selected == value,
                    onClick = { onSelect(if (selected == value) null else value) },
                    label = { Text("$value") }
                )
            }
        }
        Text(
            text = selected?.let { "$it — ${rpeLabel(it)}" } ?: "1 — очень легко · 5 — тяжеловато · 7 — тяжело · 10 — максимум",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Шторка «Как тяжело было?» — RPE 1–10. [zones] — у тренировки без пульса: необязательный блок «Время по зонам» (этап
 * 4е) под кнопкой «Указать время по зонам»; введённые зоны уходят вместе с оценкой ([onSelect]) или при «Пропустить»
 * ([onSkip]), если сумма не больше длительности.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RpeSheet(
    onSelect: (rpe: Int, manualZoneSeconds: List<Int>?) -> Unit,
    onSkip: (manualZoneSeconds: List<Int>?) -> Unit,
    title: String = "Как тяжело было?",
    subtitle: String? = null,
    onLater: (() -> Unit)? = null,
    zones: ManualZonesPromptInfo? = null
) {
    var zonesOpen by remember { mutableStateOf(false) }
    var zoneInputs by remember { mutableStateOf(EMPTY_MANUAL_ZONE_INPUTS) }
    var zonesError by remember { mutableStateOf<String?>(null) }

    /** Введённые зоны после проверки: `Result.failure` — ошибка показана, шторка не закрывается. */
    fun checkedZones(): Result<List<Int>?> {
        val seconds = manualZoneSecondsOf(zoneInputs).takeIf { zones != null } ?: return Result.success(null)
        val error = validateManualZones(seconds, zones?.durationSeconds)
        zonesError = error
        return if (error == null) Result.success(seconds) else Result.failure(IllegalArgumentException(error))
    }

    ModalBottomSheet(
        modifier = Modifier.belowStatusBar(),
        onDismissRequest = onLater ?: { onSkip(null) },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(modifier = Modifier.padding(Dimens.SIZE_BASE.dp).fillMaxWidth().verticalScroll(rememberScrollState())) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
            Text(
                "Оценка 1–10 даёт нагрузку тренировки — и без пульсометра.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(Dimens.SIZE_BASE.dp))
            (1..10).chunked(5).forEach { row ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                ) {
                    row.forEach { value ->
                        FilledTonalButton(
                            onClick = { checkedZones().onSuccess { onSelect(value, it) } },
                            modifier = Modifier.weight(1f).height(56.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) { Text("$value", style = MaterialTheme.typography.titleMedium) }
                    }
                }
            }
            Text(
                "1 — очень легко · 3 — умеренно · 5 — тяжеловато · 7 — тяжело · 10 — максимум",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            zones?.let { info ->
                Spacer(Modifier.height(Dimens.SIZE_HALF.dp))
                if (!zonesOpen) {
                    TextButton(onClick = { zonesOpen = true }) { Text("Указать время по зонам") }
                } else {
                    ManualZonesInput(
                        inputs = zoneInputs,
                        onChange = { zoneInputs = it; zonesError = null },
                        durationSeconds = info.durationSeconds,
                        workoutType = info.workoutType,
                        error = zonesError,
                        modifier = Modifier.fillMaxWidth().padding(top = Dimens.SIZE_HALF.dp)
                    )
                }
            }
            Spacer(Modifier.height(Dimens.SIZE_BASE.dp))
            OutlinedButton(
                modifier = Modifier.fillMaxWidth().height(56.dp),
                onClick = { checkedZones().onSuccess { onSkip(it) } }
            ) { Text(
                if (manualZoneSecondsOf(zoneInputs) != null && zones != null) "Сохранить без оценки" else "Пропустить"
            ) }
            onLater?.let { later ->
                TextButton(modifier = Modifier.fillMaxWidth(), onClick = later) { Text("Позже") }
            }
            Spacer(Modifier.height(Dimens.SIZE_BASE.dp))
        }
    }
}

/** Блок ручных зон в шторке RPE — у тренировки без пульса: длительность для проверки и заготовок, тип — первая заготовка. */
data class ManualZonesPromptInfo(val durationSeconds: Int?, val workoutType: WorkoutType?)

/**
 * Вопрос после сохранения тренировки без плана: одна плановая того же вида на этот день —
 * «Это тренировка по плану «…»?» (Да / Нет); несколько — список.
 */
@Composable
internal fun PlanPromptDialog(
    candidates: List<PlannedSession>,
    onLink: (PlannedSession) -> Unit,
    onDismiss: () -> Unit
) {
    val single = candidates.singleOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(
            if (single != null) "Это тренировка по плану «${single.titleText()}»?" else "Это тренировка по плану?"
        ) },
        text = if (single != null) {
            single.targetsText().takeIf { it.isNotEmpty() }?.let { targets -> { Text("План: $targets") } }
        } else {
            {
                Column {
                    candidates.forEach { session ->
                        TextButton(onClick = { onLink(session) }, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                listOf(
                                    session.titleText(),
                                    session.targetsText()
                                ).filter { it.isNotEmpty() }.joinToString(" · "),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (single != null) TextButton(onClick = { onLink(single) }) { Text("Да") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Нет") } }
    )
}

/** Выбор плановой для «Привязать к плану» (день тренировки ±1 день). */
@Composable
internal fun LinkToPlanDialog(
    candidates: List<PlannedSession>,
    onLink: (PlannedSession) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Привязать к плану") },
        text = {
            if (candidates.isEmpty()) {
                Text("На этот день, день до и после нет свободных плановых тренировок.")
            } else {
                Column {
                    candidates.forEach { session ->
                        TextButton(onClick = { onLink(session) }, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(session.titleText(), fontWeight = FontWeight.Bold)
                                Text(
                                    listOf(
                                        "${session.plannedDate.dayOfMonth}.${"%02d".format(
                                            session.plannedDate.monthValue
                                        )}",
                                        session.sportType.label(),
                                        session.targetsText()
                                    )
                                        .filter { it.isNotEmpty() }.joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

/** Подписи типов тренировки для выпадающего списка. */
internal val WORKOUT_TYPES: List<WorkoutType> = WorkoutType.entries

/** Отступ между полями формы. */
internal val FIELD_GAP: Dp = Dimens.SIZE_BASE.dp

@Composable
internal fun FieldGap() = Spacer(modifier = Modifier.height(FIELD_GAP).width(0.dp))

/** Диалог «Пропущу…»: причина и необязательная заметка (этап 3г). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SkipDialog(session: PlannedSession, onConfirm: (SkipReason, String?) -> Unit, onDismiss: () -> Unit) {
    var reason by remember { mutableStateOf(session.skipReason ?: SkipReason.ILLNESS) }
    var note by remember { mutableStateOf(session.skipNote.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Пропущу «${session.titleText()}»") },
        text = {
            Column {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SkipReason.entries.forEach { r ->
                        FilterChip(
                            selected = reason == r,
                            onClick = { reason = r },
                            label = { Text(r.label().replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
                Spacer(Modifier.height(Dimens.SIZE_HALF.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(500) },
                    label = { Text("Заметка (необязательно)") }
                )
            }
        },
        confirmButton = { TextButton(
            onClick = { onConfirm(reason, note.trim().ifEmpty { null }) }
        ) { Text("Пропущу") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}
