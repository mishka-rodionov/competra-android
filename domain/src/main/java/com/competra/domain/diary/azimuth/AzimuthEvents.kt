package com.competra.domain.diary.azimuth

import com.competra.domain.models.diary.azimuth.AzimuthLegResult

/** С какой стороны от линии перегона спортсмен (по ходу движения). */
enum class DeviationSide {
    LEFT,
    RIGHT;

    /** Куда надо поправиться: в противоположную сторону. */
    val correction: DeviationSide get() = if (this == LEFT) RIGHT else LEFT

    companion object {
        /** Сторона по отклонению со знаком (`+` — справа). */
        fun of(deviationMeters: Double): DeviationSide = if (deviationMeters >= 0.0) RIGHT else LEFT
    }
}

/** Почему «Тренер» предупреждает о направлении до выхода из коридора. */
enum class DirectionWarningReason {
    /** Ранняя проверка в 30–50 м от КП. */
    EARLY_CHECK,

    /** Направление движения долго расходится с перегоном. */
    TREND
}

/** Событие движка [LineFollowEngine]; сервис записи переводит их в сигналы. */
sealed interface AzimuthEvent {

    /**
     * Спортсмен вошёл в радиус точки дистанции.
     *
     * @property controlIndex Номер точки (0 — старт).
     */
    data class ControlReached(
        val controlIndex: Int,
        val label: String,
        val isStart: Boolean,
        val isFinish: Boolean
    ) : AzimuthEvent

    /** Начался перегон [legIndex]: спортсмен ушёл с КП. */
    data class LegStarted(val legIndex: Int) : AzimuthEvent

    /** Спортсмен вышел из коридора на сторону [side] (поправляться — в [DeviationSide.correction]). */
    data class CorridorLeft(val legIndex: Int, val side: DeviationSide, val deviationMeters: Double) : AzimuthEvent

    /** Спортсмен всё ещё вне коридора — повтор сигнала. */
    data class OutOfCorridorReminder(
        val legIndex: Int,
        val side: DeviationSide,
        val deviationMeters: Double
    ) : AzimuthEvent

    /** Спортсмен вернулся в коридор. */
    data class CorridorReturned(val legIndex: Int) : AzimuthEvent

    /** «Тренер»: направление уводит на сторону [side] ещё до выхода из коридора. */
    data class DirectionWarning(
        val legIndex: Int,
        val side: DeviationSide,
        val reason: DirectionWarningReason
    ) : AzimuthEvent

    /** Перегон закрыт (КП взят или пропущен). */
    data class LegFinished(val result: AzimuthLegResult) : AzimuthEvent

    /** Точного GPS нет дольше [AzimuthDefaults.NO_GPS_TIMEOUT_MS] — подсказки молчат. */
    data object GpsLost : AzimuthEvent

    /** Точный GPS вернулся. */
    data object GpsRestored : AzimuthEvent

    /** Взят финиш — тренировку можно завершать. */
    data object CourseFinished : AzimuthEvent
}

/** Фаза тренировки (спека, раздел 4.3). */
enum class AzimuthPhase {
    /** Ждём, пока спортсмен окажется у старта. */
    WAITING_START,

    /** Спортсмен в радиусе КП [AzimuthEngineState.controlIndex]. */
    AT_CONTROL,

    /** Идёт перегон. */
    ON_LEG,

    /** Перпендикуляр через КП пересечён — промах зафиксирован, идёт поиск КП. */
    SEARCHING_CONTROL,

    /** Дистанция пройдена или тренировка завершена. */
    FINISHED
}

/** Состояние точного GPS. */
enum class AzimuthGpsStatus {
    /** Ни одного годного фикса ещё не было. */
    SEARCHING,

    /** Годные фиксы идут. */
    OK,

    /** Годных фиксов нет дольше [AzimuthDefaults.NO_GPS_TIMEOUT_MS]. */
    POOR
}

/**
 * Снимок состояния движка для экрана бега.
 *
 * @property controlIndex Последняя взятая точка (или начальная точка текущего перегона).
 * @property legIndex Текущий перегон или `null`, если спортсмен не на перегоне.
 * @property progressMeters Продвижение `s` по текущему перегону.
 * @property deviationMeters Отклонение `d` от линии текущего перегона, со знаком.
 */
data class AzimuthEngineState(
    val phase: AzimuthPhase,
    val controlIndex: Int,
    val legIndex: Int?,
    val legsCount: Int,
    val progressMeters: Double?,
    val legLengthMeters: Double?,
    val deviationMeters: Double?,
    val isOutOfCorridor: Boolean,
    val gpsStatus: AzimuthGpsStatus,
    val completedLegs: Int,
    val skippedLegs: Int
)

/**
 * Фикс GPS для движка.
 *
 * @property accuracyMeters Точность фикса (`Location.accuracy`), м.
 */
data class AzimuthFix(
    val latitude: Double,
    val longitude: Double,
    val timestampMs: Long,
    val accuracyMeters: Double
)
