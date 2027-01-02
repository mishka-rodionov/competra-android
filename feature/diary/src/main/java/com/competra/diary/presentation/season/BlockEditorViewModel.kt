package com.competra.diary.presentation.season

import com.competra.diary.data.interactors.PlanTemplateInteractor
import com.competra.diary.data.interactors.PlannedSessionInteractor
import com.competra.diary.data.interactors.WorkoutInteractor
import com.competra.domain.diary.plan.WeekCopyMode
import com.competra.domain.diary.plan.WeekPlanChange
import com.competra.domain.diary.plan.copyableSessions
import com.competra.domain.diary.plan.linkedWorkouts
import com.competra.domain.diary.plan.scaleFor
import com.competra.domain.diary.plan.sessionsFromTemplate
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import androidx.lifecycle.viewModelScope
import com.competra.analytics.AnalyticsEvent
import com.competra.analytics.AnalyticsTracker
import com.competra.data.navigation.Navigation
import com.competra.diary.data.interactors.SeasonInteractor
import com.competra.diary.data.season.BlockEditorAction
import com.competra.diary.data.season.BlockEditorState
import com.competra.diary.presentation.common.ZoneSharePreset
import com.competra.domain.diary.season.BLOCK_WEEKS_RANGE
import com.competra.domain.diary.season.mondayOf
import com.competra.domain.diary.season.overlapsWith
import com.competra.domain.diary.season.weeksCount
import com.competra.domain.models.diary.TrainingBlock
import com.competra.ui.BaseAction
import com.competra.ui.viewmodel.BaseViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/** ViewModel редактора блока плана (этап 3а). Пересечения с другими блоками — предупреждение, не запрет. */
class BlockEditorViewModel(
    private val interactor: SeasonInteractor,
    private val templateInteractor: PlanTemplateInteractor,
    private val planInteractor: PlannedSessionInteractor,
    private val workoutInteractor: WorkoutInteractor,
    private val navigation: Navigation,
    private val analytics: AnalyticsTracker
) : BaseViewModel<BlockEditorState>(BlockEditorState()) {

    private var existing: TrainingBlock? = null
    private var others: List<TrainingBlock> = emptyList()

    /** Форма уже загружена: поворот экрана не должен стереть правки повторной загрузкой. */
    private var isLoadStarted = false

    init {
        templateInteractor.observeActive()
            .onEach { templates -> updateState { copy(templates = templates) } }
            .launchIn(viewModelScope)
    }

    /** Загружает блок [blockId] или открывает новый в сезоне [seasonId] с недели [startDate]. */
    fun load(blockId: Long?, seasonId: Long?, startDate: String?) {
        if (isLoadStarted) return
        isLoadStarted = true
        viewModelScope.launch(Dispatchers.IO) {
            val seasons = interactor.observeSeasons().first()
            others = interactor.getActiveBlocks().filter { it.id != blockId }
            val block = blockId?.let { interactor.getBlock(it) }
            existing = block
            if (block != null) {
                updateState {
                    copy(
                        blockId = block.id,
                        seasonId = block.seasonId,
                        seasons = seasons,
                        startMonday = block.startDate,
                        weeksCount = block.weeksCount().coerceIn(BLOCK_WEEKS_RANGE),
                        phase = block.phase,
                        title = block.title.orEmpty(),
                        targetHoursInput = block.targetWeeklyDurationSeconds?.let { formatHours(it) }.orEmpty(),
                        zonePreset = ZoneSharePreset.of(block.targetZoneShare),
                        customZones = block.targetZoneShare?.map { it.toString() } ?: customZones,
                        notes = block.notes.orEmpty()
                    )
                }
            } else {
                val start = startDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: LocalDate.now()
                updateState { copy(seasonId = seasonId, seasons = seasons, startMonday = mondayOf(start)) }
            }
            updateState { copy(savedForm = formFields) }
            refreshOverlaps()
        }
    }

    override fun onAction(action: BaseAction) {
        when (action) {
            is BlockEditorAction.ChangeStart -> { updateState { copy(
                startMonday = mondayOf(action.date)
            ) }; refreshOverlaps() }
            is BlockEditorAction.ChangeWeeks -> { updateState { copy(
                weeksCount = action.weeks.coerceIn(BLOCK_WEEKS_RANGE)
            ) }; refreshOverlaps() }
            is BlockEditorAction.SelectPhase -> updateState { copy(phase = action.phase) }
            is BlockEditorAction.SelectSeason -> updateState { copy(seasonId = action.seasonId) }
            is BlockEditorAction.ChangeTitle -> updateState { copy(title = action.value) }
            is BlockEditorAction.ChangeTargetHours -> updateState { copy(
                targetHoursInput = action.value,
                error = null
            ) }
            is BlockEditorAction.SelectZonePreset -> updateState {
                copy(
                    zonePreset = action.preset,
                    customZones = action.preset.shares?.map { it.toString() } ?: customZones,
                    error = null
                )
            }
            is BlockEditorAction.ChangeCustomZone -> updateState {
                copy(customZones = customZones.toMutableList().also { it[action.index] = action.value }, error = null)
            }
            is BlockEditorAction.ChangeNotes -> updateState { copy(notes = action.value) }
            BlockEditorAction.ShiftNext -> shiftNext()
            BlockEditorAction.Shorten -> shorten()
            BlockEditorAction.Save -> save()
            is BlockEditorAction.ShowFill -> updateState { copy(isFillDialogVisible = action.visible, message = null) }
            is BlockEditorAction.SelectFillMode -> updateState { copy(fillMode = action.mode) }
            is BlockEditorAction.FillFromTemplate -> fillFromTemplate(action.templateId)
            BlockEditorAction.AskDelete -> updateState { copy(isDeleteDialogVisible = true) }
            BlockEditorAction.CancelDelete -> updateState { copy(isDeleteDialogVisible = false) }
            BlockEditorAction.ConfirmDelete -> {
                val id = stateValue.blockId ?: return
                updateState { copy(isDeleteDialogVisible = false) }
                viewModelScope.launch(Dispatchers.IO) {
                    interactor.deleteBlock(id)
                    navigation.back()
                }
            }
        }
    }

    private fun draftBlock(): TrainingBlock = TrainingBlock(
        id = stateValue.blockId ?: -1,
        startDate = stateValue.startMonday,
        endDate = stateValue.endSunday,
        phase = stateValue.phase
    )

    private fun refreshOverlaps() = updateState { copy(overlaps = overlapsWith(draftBlock(), others)) }

    /** Следующие пересекающиеся блоки сдвигаются целиком на конец этого (их длина сохраняется). */
    private fun shiftNext() {
        val end = stateValue.endSunday
        viewModelScope.launch(Dispatchers.IO) {
            var cursor = end.plusDays(1)
            others.filter { !it.endDate.isBefore(stateValue.startMonday) }.sortedBy { it.startDate }.forEach { block ->
                if (!block.startDate.isAfter(end) || block.startDate.isBefore(cursor)) {
                    val weeks = block.weeksCount().toLong()
                    if (block.startDate.isBefore(cursor)) {
                        val moved = block.copy(startDate = cursor, endDate = cursor.plusWeeks(weeks).minusDays(1))
                        interactor.saveBlock(moved)
                        cursor = moved.endDate.plusDays(1)
                    }
                }
            }
            others = interactor.getActiveBlocks().filter { it.id != stateValue.blockId }
            refreshOverlaps()
        }
    }

    /** Этот блок заканчивается перед началом ближайшего следующего (не меньше недели). */
    private fun shorten() {
        val next = stateValue.overlaps.filter { !it.startDate.isBefore(
            stateValue.startMonday
        ) }.minByOrNull { it.startDate }
        val weeks = next?.let { ChronoUnit.WEEKS.between(stateValue.startMonday, it.startDate).toInt() } ?: return
        updateState { copy(weeksCount = weeks.coerceIn(BLOCK_WEEKS_RANGE)) }
        refreshOverlaps()
    }

    private fun save() {
        val s = stateValue
        val hours = s.targetHoursInput.trim().replace(
            ',',
            '.'
        ).takeIf { it.isNotEmpty() }?.let { it.toDoubleOrNull() ?: -1.0 }
        if (hours != null && (hours <= 0.0 || hours > 7 * 24)) {
            updateState { copy(error = "Цель недели — от 0,1 до 168 ч") }
            return
        }
        val zones = when (s.zonePreset) {
            ZoneSharePreset.NONE -> null
            ZoneSharePreset.CUSTOM -> s.customZones.map { it.trim().toIntOrNull() ?: -1 }.takeIf { list ->
                list.all { it in 0..100 } && list.sum() == 100
            } ?: run {
                updateState { copy(error = "Доли Z1–Z5 — целые проценты, в сумме 100") }
                return
            }
            else -> s.zonePreset.shares
        }
        val base = existing
        val block = (base ?: TrainingBlock(startDate = s.startMonday, endDate = s.endSunday, phase = s.phase)).copy(
            seasonId = s.seasonId,
            startDate = s.startMonday,
            endDate = s.endSunday,
            phase = s.phase,
            title = s.title.trim().ifEmpty { null },
            targetWeeklyDurationSeconds = hours?.let { (it * 3600).roundToInt() },
            targetZoneShare = zones,
            notes = s.notes.trim().ifEmpty { null }
        )
        updateState { copy(isSaving = true, error = null) }
        viewModelScope.launch(Dispatchers.IO) {
            interactor.saveBlock(block).onSuccess {
                analytics.trackEvent(
                    AnalyticsEvent.DiaryBlockSaved(
                        phase = AnalyticsEvent.DiaryTrainingPhase.valueOf(block.phase.name),
                        weeksCount = s.weeksCount,
                        hasTargetVolume = block.targetWeeklyDurationSeconds != null,
                        hasZoneTarget = zones != null,
                        isNew = base == null
                    )
                )
                navigation.back()
            }.onFailure { updateState { copy(isSaving = false, error = "Не удалось сохранить") } }
        }
    }

    /**
     * Все недели сохранённого блока — из шаблона; длительности умножаются на `цель блока / объём шаблона` с
     * округлением до 5 минут (раздел 5.6 спеки).
     */
    private fun fillFromTemplate(templateId: Long) {
        val block = existing ?: return
        updateState { copy(isFillDialogVisible = false) }
        viewModelScope.launch(Dispatchers.IO) {
            val template = templateInteractor.getById(templateId) ?: return@launch
            val scale = scaleFor(template, block.targetWeeklyDurationSeconds)
            val mondays = generateSequence(
                block.startDate
            ) { it.plusWeeks(1) }.takeWhile { !it.isAfter(block.endDate) }.toList()
            val sessions = planInteractor.getActive()
            val linked = linkedWorkouts(workoutInteractor.getWorkoutsLight().getOrNull().orEmpty()).keys
            val toDelete = if (stateValue.fillMode == WeekCopyMode.REPLACE) {
                mondays.flatMap { copyableSessions(sessions, it) }.filterNot { it.id in linked }
            } else emptyList()
            val created = planInteractor.apply(
                WeekPlanChange(mondays.flatMap { sessionsFromTemplate(template, it, scale) }, toDelete)
            )
            analytics.trackEvent(AnalyticsEvent.DiaryTemplateApplied(AnalyticsEvent.DiaryTemplateTarget.BLOCK, created))
            updateState { copy(message = "Добавлено плановых: $created") }
        }
    }

    private fun formatHours(seconds: Int): String {
        val hours = seconds / 3600.0
        return if (hours == hours.toInt().toDouble()) hours.toInt().toString() else "%.1f".format(
            hours
        ).replace('.', ',')
    }
}
