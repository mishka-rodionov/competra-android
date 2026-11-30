package com.competra.diary.data.stats

import com.competra.domain.diary.HeartRateZones
import com.competra.domain.diary.stats.CumulativeVolume
import com.competra.domain.diary.stats.DiaryPeriod
import com.competra.domain.diary.stats.DiaryPeriodSummary
import com.competra.domain.diary.stats.DiaryPeriodType
import com.competra.domain.diary.stats.SportTotals
import com.competra.domain.diary.stats.VolumeBucket
import com.competra.domain.diary.load.LoadBucket
import com.competra.domain.diary.load.LoadSummary
import com.competra.domain.diary.plan.PlanProgress
import com.competra.domain.models.diary.SportType
import com.competra.ui.BaseAction
import com.competra.ui.BaseState
import java.time.LocalDate

/** Что показывают столбики объёма: время или километры. */
enum class VolumeMetric { TIME, DISTANCE }

/**
 * Состояние «Статистики» дневника (только выполненные тренировки).
 *
 * @property today Сегодня по часам устройства.
 * @property period Выбранный период; по умолчанию — текущий месяц.
 * @property sportFilter Фильтр вида спорта; null — «Все».
 * @property availableSports Виды спорта с тренировками в периоде (и выбранный фильтр, даже если в периоде его нет).
 * @property summary Итог периода; null — ещё считается.
 * @property previousTotals Итог прошлого периода той же длины — для «+12 %».
 * @property buckets Столбики объёма: дни недели или недели месяца / года.
 * @property volumeMetric «Время» или «Км» на столбиках и накопительной линии.
 * @property zones Пульсовые зоны профиля; null — не заданы (подсказка «Задайте ЧСС макс в профиле»).
 * @property cumulative Накопительный объём этого года (только для года).
 * @property previousCumulative Накопительный объём прошлого года (только для года).
 * @property isLoading Первая загрузка тренировок.
 * @property loadBuckets Нагрузка (sRPE) и план (сумма целей) по тем же корзинам, что и [buckets].
 * @property load Нагрузка периода: sRPE с покрытием «по 4 из 5 тренировок» и TRIMP по тренировкам с пульсом.
 * @property planProgress План и факт периода; пусто — плановых в периоде нет.
 */
data class StatsState(
    val today: LocalDate = LocalDate.now(),
    val period: DiaryPeriod = DiaryPeriod.of(DiaryPeriodType.MONTH, today),
    val sportFilter: SportType? = null,
    val availableSports: List<SportType> = emptyList(),
    val summary: DiaryPeriodSummary? = null,
    val previousTotals: SportTotals = SportTotals.EMPTY,
    val buckets: List<VolumeBucket> = emptyList(),
    val volumeMetric: VolumeMetric = VolumeMetric.TIME,
    val zones: HeartRateZones? = null,
    val cumulative: CumulativeVolume? = null,
    val previousCumulative: CumulativeVolume? = null,
    val isLoading: Boolean = true,
    val loadBuckets: List<LoadBucket> = emptyList(),
    val load: LoadSummary = LoadSummary(0, 0, 0),
    val planProgress: PlanProgress = PlanProgress(0, 0, 0, 0, null)
) : BaseState {

    /** Открыт текущий (или будущий) период — стрелка «вперёд» не нужна. */
    val isCurrentPeriod: Boolean get() = !today.isAfter(period.range.endInclusive)
}

/** Действия на экране «Статистика». */
sealed class StatsAction : BaseAction {
    /** Открыть «Форму» (этап 3б). */
    data object OpenForm : StatsAction()

    /** «Назад». */
    data object BackClick : StatsAction()

    /** Выбран период «Неделя | Месяц | Год» — текущий период этой длины. */
    data class SelectPeriodType(val type: DiaryPeriodType) : StatsAction()

    /** Стрелка ‹ — прошлый период. */
    data object PreviousPeriod : StatsAction()

    /** Стрелка › — следующий период. */
    data object NextPeriod : StatsAction()

    /** Фильтр вида спорта; null — «Все». */
    data class SelectSport(val sportType: SportType?) : StatsAction()

    /** Переключатель «Время | Км». */
    data class SelectMetric(val metric: VolumeMetric) : StatsAction()

    /** «Задайте ЧСС макс в профиле» — редактор профиля. */
    data object ConfigureZonesClick : StatsAction()
}
