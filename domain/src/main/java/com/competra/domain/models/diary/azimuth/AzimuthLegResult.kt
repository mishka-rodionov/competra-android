package com.competra.domain.models.diary.azimuth

/**
 * Итог перегона азимутной тренировки. Считается во время бега и хранится в тренировке: таблица
 * разбора показывает ровно то, что слышал спортсмен. Отклонения — со знаком: `+` справа от линии
 * по ходу, `−` слева.
 *
 * @property legIndex Номер перегона: от точки `legIndex` к `legIndex + 1` дистанции.
 * @property fromLabel Подпись начальной точки.
 * @property toLabel Подпись конечной точки.
 * @property lengthMeters Длина перегона по прямой.
 * @property durationSeconds Время от ухода с КП до входа в радиус следующего (или до пропуска).
 * @property maxDeviationMeters Отклонение с наибольшим модулем, со знаком.
 * @property meanDeviationMeters Среднее отклонение со знаком — куда уводило.
 * @property rmsDeviationMeters Среднеквадратичное отклонение — насколько ровно бежал.
 * @property finishMissMeters Промах у КП — отклонение при пересечении перпендикуляра через КП; `null` — КП пропущен.
 * @property angularErrorDeg Угловая ошибка `atan(промах / длина)`, градусы со знаком; `null` — КП пропущен.
 * @property outOfCorridorSeconds Время вне коридора.
 * @property searchSeconds Поиск КП: от пересечения перпендикуляра до входа в радиус КП.
 * @property isSkipped КП пропущен («Пропустить КП» или тренировку завершили на этом перегоне).
 * @property hasPoorGps На перегоне были отрезки без точного GPS — они исключены из расчёта.
 * @property startOffsetSeconds Начало перегона, секунды от начала тренировки — по нему разбор режет трек.
 * @property endOffsetSeconds Конец перегона, секунды от начала тренировки.
 */
data class AzimuthLegResult(
    val legIndex: Int,
    val fromLabel: String,
    val toLabel: String,
    val lengthMeters: Int,
    val durationSeconds: Int?,
    val maxDeviationMeters: Int?,
    val meanDeviationMeters: Int?,
    val rmsDeviationMeters: Int?,
    val finishMissMeters: Int?,
    val angularErrorDeg: Double?,
    val outOfCorridorSeconds: Int?,
    val searchSeconds: Int?,
    val isSkipped: Boolean,
    val hasPoorGps: Boolean,
    val startOffsetSeconds: Int? = null,
    val endOffsetSeconds: Int? = null
)
