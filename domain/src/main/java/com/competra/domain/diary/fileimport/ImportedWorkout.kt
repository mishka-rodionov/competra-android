package com.competra.domain.diary.fileimport

import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.WorkoutLap

/** Формат файла тренировки. */
enum class ImportFormat {
    FIT, GPX, TCX;

    /** Имя для аналитики и подписей: `fit` / `gpx` / `tcx`. */
    val key: String get() = name.lowercase()
}

/**
 * Тренировка, разобранная из файла (спека `training-plan-stages-3-4.md`, раздел 6.4) — черновик для экрана проверки.
 * Одна сессия файла; мультиспорт FIT даёт несколько таких тренировок.
 *
 * Тот же черновик возвращает сервер в `POST /api/diary/import` (eSport, `domain/diary/fileimport/`) — разбор в
 * обоих репо одинаковый, общие тестовые файлы в `src/test/resources/import/`.
 *
 * @property format Формат файла.
 * @property sourceApp Производитель или сервис из файла: `garmin` / `polar` / `suunto` / `coros` / `wahoo` /
 *   `strava` / `other`; `null` — в файле не указан.
 * @property sportType Вид спорта по файлу; `null` — сопоставить не удалось, выбирает пользователь.
 * @property sportName Вид спорта, как он записан в файле (`running`, `swimming`), для подписи «В файле: …».
 * @property startedAt Начало, Unix ms.
 * @property durationSeconds Длительность без пауз (время таймера часов), с.
 * @property elapsedSeconds Полное время от начала до конца, с.
 * @property distanceMeters Дистанция, м; `null` — нет.
 * @property elevationGainMeters Набор высоты, м; `null` — нет высот.
 * @property trackEncoded Трек в формате `TrackCodec` относительно [startedAt]; `null` — без GPS.
 * @property trackPointsCount Сколько точек в треке.
 * @property heartRateEncoded Пульс в формате `HeartRateCodec`; `null` — без пульса.
 * @property avgHeartRate Средний пульс по отсчётам, уд/мин.
 * @property maxHeartRate Максимальный пульс, уд/мин.
 * @property avgCadence Средний каденс как в файле — циклов в минуту (у бега — шагов одной ноги, см. [cadenceFor]).
 * @property avgPowerWatts Средняя мощность, Вт.
 * @property laps Круги; меньше двух кругов в файле — пусто (один круг повторял бы итог).
 * @property isThinned Точки прорежены до одной в секунду (файл больше 20 МБ или больше 200 000 точек).
 */
data class ImportedWorkout(
    val format: ImportFormat,
    val sourceApp: String?,
    val sportType: SportType?,
    val sportName: String?,
    val startedAt: Long,
    val durationSeconds: Int,
    val elapsedSeconds: Int,
    val distanceMeters: Int?,
    val elevationGainMeters: Int?,
    val trackEncoded: String?,
    val trackPointsCount: Int,
    val heartRateEncoded: String?,
    val avgHeartRate: Int?,
    val maxHeartRate: Int?,
    val avgCadence: Int?,
    val avgPowerWatts: Int?,
    val laps: List<WorkoutLap>,
    val isThinned: Boolean
) {
    /** Есть пульс. */
    val hasHeartRate: Boolean get() = heartRateEncoded != null

    /** Есть GPS-трек. */
    val hasTrack: Boolean get() = trackEncoded != null

    /**
     * Каденс для дневника выбранного вида спорта: у бега — шагов в минуту (в файлах — шаги одной ноги, поэтому × 2),
     * у велосипеда — оборотов в минуту как есть.
     */
    fun cadenceFor(sport: SportType): Int? = when (sport) {
        SportType.RUNNING -> avgCadence?.let { it * 2 }
        SportType.CYCLING -> avgCadence
        else -> null
    }
}

/** Почему файл не удалось импортировать. */
enum class ImportFailure {
    /** Не FIT, не GPX и не TCX. */
    UNSUPPORTED_FORMAT,

    /** Файл повреждён или обрезан так, что данных не осталось. */
    CORRUPTED,

    /** В файле нет времени — это маршрут, а не тренировка (GPX без `<time>`, FIT-курс). */
    NO_TIME,

    /** В файле нет ни одной тренировки (пустой трек, только переходы мультиспорта). */
    NO_ACTIVITY
}

/** Результат разбора файла. */
sealed interface WorkoutImportResult {
    /** Разобрано: [workouts] — по сессии на тренировку, по времени начала. */
    data class Success(val format: ImportFormat, val workouts: List<ImportedWorkout>) : WorkoutImportResult

    /** Не разобрано. */
    data class Failure(val reason: ImportFailure) : WorkoutImportResult
}
