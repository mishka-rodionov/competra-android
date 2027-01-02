package com.competra.diary.data.season

import com.competra.domain.models.diary.PlanTemplate
import com.competra.domain.diary.plan.WeekCopyMode
import com.competra.diary.presentation.common.ZoneSharePreset
import com.competra.domain.models.diary.Season
import com.competra.domain.models.diary.TrainingBlock
import com.competra.domain.models.diary.TrainingPhase
import com.competra.ui.BaseAction
import com.competra.ui.BaseState
import java.time.LocalDate

/**
 * Форма блока плана: целые недели (понедельник недели начала и число недель 1–8), фаза, цель объёма недели и
 * распределение по зонам.
 *
 * @property overlaps Блоки, с которыми пересечётся этот, — предупреждение с «Сдвинуть следующий блок» / «Укоротить».
 * @property savedForm Загруженные значения [formFields], с ними сравниваются правки; null — ещё не загружены.
 */
data class BlockEditorState(
    val blockId: Long? = null,
    val seasonId: Long? = null,
    val seasons: List<Season> = emptyList(),
    val startMonday: LocalDate = LocalDate.now(),
    val weeksCount: Int = 4,
    val phase: TrainingPhase = TrainingPhase.BASE,
    val title: String = "",
    val targetHoursInput: String = "",
    val zonePreset: ZoneSharePreset = ZoneSharePreset.NONE,
    val customZones: List<String> = listOf("", "", "", "", ""),
    val notes: String = "",
    val overlaps: List<TrainingBlock> = emptyList(),
    val isSaving: Boolean = false,
    val isDeleteDialogVisible: Boolean = false,
    val templates: List<PlanTemplate> = emptyList(),
    val isFillDialogVisible: Boolean = false,
    val fillMode: WeekCopyMode = WeekCopyMode.APPEND,
    val message: String? = null,
    val error: String? = null,
    val savedForm: List<Any?>? = null
) : BaseState {
    /** Воскресенье последней недели. */
    val endSunday: LocalDate get() = startMonday.plusWeeks(weeksCount.toLong()).minusDays(1)

    /** Поля, которые правит пользователь: по ним видно, есть ли что терять при выходе. */
    val formFields: List<Any?>
        get() = listOf(
            seasonId, startMonday, weeksCount, phase, title, notes,
            targetHoursInput, zonePreset, customZones.takeIf { zonePreset == ZoneSharePreset.CUSTOM }
        )

    /** Есть ли правки, которые пропадут при выходе. Вернули прежнее значение — правки нет. */
    val hasUnsavedChanges: Boolean get() = savedForm != null && savedForm != formFields
}

/** Действия редактора блока. */
sealed class BlockEditorAction : BaseAction {
    data class ChangeStart(val date: LocalDate) : BlockEditorAction()
    data class ChangeWeeks(val weeks: Int) : BlockEditorAction()
    data class SelectPhase(val phase: TrainingPhase) : BlockEditorAction()
    data class SelectSeason(val seasonId: Long?) : BlockEditorAction()
    data class ChangeTitle(val value: String) : BlockEditorAction()
    data class ChangeTargetHours(val value: String) : BlockEditorAction()
    data class SelectZonePreset(val preset: ZoneSharePreset) : BlockEditorAction()
    data class ChangeCustomZone(val index: Int, val value: String) : BlockEditorAction()
    data class ChangeNotes(val value: String) : BlockEditorAction()

    /** Пересечение: сдвинуть следующие блоки за конец этого. */
    data object ShiftNext : BlockEditorAction()

    /** Пересечение: укоротить этот блок до начала следующего. */
    data object Shorten : BlockEditorAction()
    data object Save : BlockEditorAction()

    /** «Заполнить блок из шаблона»: показать / скрыть выбор шаблона (этап 3д). */
    data class ShowFill(val visible: Boolean) : BlockEditorAction()
    data class SelectFillMode(val mode: WeekCopyMode) : BlockEditorAction()

    /** Заполнить все недели блока шаблоном [templateId] с масштабом под цель блока. */
    data class FillFromTemplate(val templateId: Long) : BlockEditorAction()
    data object AskDelete : BlockEditorAction()
    data object CancelDelete : BlockEditorAction()
    data object ConfirmDelete : BlockEditorAction()
}
