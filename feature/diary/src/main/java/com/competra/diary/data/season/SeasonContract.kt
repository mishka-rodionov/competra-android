package com.competra.diary.data.season

import com.competra.domain.models.diary.PlanTemplate
import com.competra.domain.diary.season.SeasonWeek
import com.competra.domain.models.diary.Season
import com.competra.domain.models.diary.TrainingBlock
import com.competra.ui.BaseAction
import com.competra.domain.diary.zones.ZoneTargetComparison
import com.competra.ui.BaseState
import java.time.LocalDate

/**
 * Форма сезона в диалоге «Новый сезон» / «Изменить сезон».
 *
 * @property seasonId Правка; null — новый.
 */
data class SeasonDraft(
    val seasonId: Long? = null,
    val title: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val goal: String = "",
    val error: String? = null
)

/**
 * Состояние «Сезона».
 *
 * @property seasons Сезоны спортсмена (новые сверху).
 * @property selectedSeasonId Выбранный сезон; null — сезонов нет.
 * @property weeks Недели годового графика выбранного сезона.
 * @property blocks Блоки внутри выбранного сезона (и вне сезонов, попадающие в его даты).
 * @property overlapping Id пересекающихся блоков — предупреждение.
 * @property selectedWeek Нажатая неделя графика.
 * @property draft Открытый диалог сезона.
 * @property blockZones Распределение по зонам блока против его цели (этап 4е), по id блока; нет — цели или данных нет.
 * @property weekZones То же для недель внутри блока, по понедельнику.
 */
data class SeasonState(
    val isLoading: Boolean = true,
    val today: LocalDate = LocalDate.now(),
    val seasons: List<Season> = emptyList(),
    val selectedSeasonId: Long? = null,
    val weeks: List<SeasonWeek> = emptyList(),
    val blocks: List<TrainingBlock> = emptyList(),
    val overlapping: Set<Long> = emptySet(),
    val selectedWeek: SeasonWeek? = null,
    val draft: SeasonDraft? = null,
    val templates: List<PlanTemplate> = emptyList(),
    val isDeleteDialogVisible: Boolean = false,
    val blockZones: Map<Long, ZoneTargetComparison> = emptyMap(),
    val weekZones: Map<LocalDate, ZoneTargetComparison> = emptyMap()
) : BaseState {
    val selectedSeason: Season? get() = seasons.firstOrNull { it.id == selectedSeasonId }
}

/** Действия «Сезона». */
sealed class SeasonAction : BaseAction {
    data object Back : SeasonAction()
    data class SelectSeason(val seasonId: Long) : SeasonAction()
    data object NewSeason : SeasonAction()
    data object EditSeason : SeasonAction()
    data class ChangeDraft(val draft: SeasonDraft) : SeasonAction()
    data object SaveDraft : SeasonAction()
    data object CancelDraft : SeasonAction()
    data object AskDeleteSeason : SeasonAction()
    data object CancelDeleteSeason : SeasonAction()
    data object ConfirmDeleteSeason : SeasonAction()
    data class SelectWeek(val week: SeasonWeek?) : SeasonAction()
    data class OpenBlock(val blockId: Long) : SeasonAction()

    /** Удалить шаблон недели (этап 3д). */
    data class DeleteTemplate(val templateId: Long) : SeasonAction()

    /** «Добавить блок» — с недели [startDate] (по умолчанию — после последнего блока или текущей). */
    data class AddBlock(val startDate: LocalDate? = null) : SeasonAction()
}
