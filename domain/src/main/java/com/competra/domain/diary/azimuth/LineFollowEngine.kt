package com.competra.domain.diary.azimuth

import com.competra.domain.models.diary.azimuth.AzimuthLegResult
import com.competra.domain.models.diary.azimuth.AzimuthMode
import com.competra.domain.models.diary.azimuth.CoursePoint
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sqrt

/**
 * Движок тренировки азимута (спека, разделы 4–6): на каждом фиксе GPS считает продвижение и отклонение
 * от прямой текущего перегона, ведёт жизненный цикл перегонов и выдаёт события
 * ([AzimuthEvent]), которые сервис записи переводит в сигналы. Чистый Kotlin, без Android.
 *
 * - Фиксы точнее [AzimuthDefaults.MAX_GPS_ACCURACY_M] сглаживаются [ConstantVelocityKalman]
 *   в проекции вокруг старта; остальные только учитываются в медиане точности.
 * - Перегон k начинается, когда спортсмен вышел из радиуса КП k и `s > 10 м`; начало перегона —
 *   фактический КП, а не место спортсмена. При `s ≥ |AB|` фиксируется промах, дальше — поиск КП
 *   до входа в радиус КП k+1 (коридор не проверяется).
 * - «Пропустить КП» закрывает перегон без промаха; следующий начинается от текущего места.
 *
 * @param points Точки дистанции по порядку (минимум две).
 * @param corridorHalfWidthMeters Полуширина коридора W.
 * @param mode Режим: предупреждения «Тренера» выдаются только в [AzimuthMode.COACH]; события коридора —
 *   во всех режимах (нужны для времени вне коридора), что из них озвучивать, решает сервис.
 * @param workoutStartedAtMs Начало тренировки — от него считаются смещения перегонов.
 */
class LineFollowEngine(
    private val points: List<CoursePoint>,
    corridorHalfWidthMeters: Int,
    private val mode: AzimuthMode,
    private val workoutStartedAtMs: Long
) {

    init {
        require(points.size >= 2) { "Нужны хотя бы две точки дистанции" }
    }

    private val corridor = corridorHalfWidthMeters.toDouble()
    private val frame = LocalFrame(points.first().latitude, points.first().longitude)
    private val kalman = ConstantVelocityKalman()

    private var phase = AzimuthPhase.WAITING_START
    private var controlIndex = 0
    private var leg: LegRun? = null
    private var gpsStatus = AzimuthGpsStatus.SEARCHING
    private var lastGoodFixAtMs: Long? = null
    private var positionLat: Double? = null
    private var positionLon: Double? = null
    private var velocity: FilteredPosition? = null
    private val accuracies = mutableListOf<Double>()
    private val finishedLegs = mutableListOf<AzimuthLegResult>()

    /** Итоги закрытых перегонов. */
    val results: List<AzimuthLegResult> get() = finishedLegs.toList()

    /** Медианная точность всех фиксов за тренировку, м; `null` — фиксов не было. */
    val medianAccuracyMeters: Double? get() = median(accuracies)

    /** Текущее состояние для экрана бега. */
    val state: AzimuthEngineState
        get() {
            val current = leg
            return AzimuthEngineState(
                phase = phase,
                controlIndex = controlIndex,
                legIndex = current?.index,
                legsCount = points.size - 1,
                progressMeters = current?.lastS,
                legLengthMeters = current?.geometry?.lengthMeters,
                deviationMeters = current?.lastD,
                isOutOfCorridor = current?.isOut == true,
                gpsStatus = gpsStatus,
                completedLegs = finishedLegs.count { !it.isSkipped },
                skippedLegs = finishedLegs.count { it.isSkipped }
            )
        }

    /** Обрабатывает фикс GPS. */
    fun onFix(fix: AzimuthFix): List<AzimuthEvent> {
        if (phase == AzimuthPhase.FINISHED) return emptyList()
        val events = mutableListOf<AzimuthEvent>()
        accuracies += fix.accuracyMeters
        if (fix.accuracyMeters > AzimuthDefaults.MAX_GPS_ACCURACY_M) {
            checkGps(fix.timestampMs, events)
            return events
        }

        if (gpsStatus == AzimuthGpsStatus.POOR) {
            events += AzimuthEvent.GpsRestored
            leg?.let {
                it.exceedSinceMs = null
                it.trendSinceMs = null
                it.lastSampleAtMs = null
            }
        }
        gpsStatus = AzimuthGpsStatus.OK
        lastGoodFixAtMs = fix.timestampMs

        val filtered = kalman.update(
            frame.x(fix.longitude),
            frame.y(fix.latitude),
            fix.timestampMs,
            fix.accuracyMeters
        )
        val lat = frame.latitude(filtered.y)
        val lon = frame.longitude(filtered.x)
        positionLat = lat
        positionLon = lon
        velocity = filtered

        val radius = max(AzimuthDefaults.CONTROL_RADIUS_MIN_M, fix.accuracyMeters)
        process(lat, lon, fix.timestampMs, radius, events)
        return events
    }

    /**
     * Продолжение после паузы: GPS на паузе выключен — отсчёт «нет точного GPS» и фильтр начинаются
     * заново, задержки коридора сбрасываются.
     */
    fun resume(nowMs: Long) {
        if (gpsStatus != AzimuthGpsStatus.POOR) lastGoodFixAtMs = nowMs
        kalman.reset()
        leg?.let {
            it.exceedSinceMs = null
            it.trendSinceMs = null
            it.lastSampleAtMs = null
        }
    }

    /** Секундный тик без фикса — нужен, чтобы заметить пропажу GPS. */
    fun onTick(nowMs: Long): List<AzimuthEvent> {
        if (phase == AzimuthPhase.FINISHED) return emptyList()
        val events = mutableListOf<AzimuthEvent>()
        checkGps(nowMs, events)
        return events
    }

    /**
     * «Пропустить КП»: текущий перегон закрывается без промаха, следующий начинается от текущего места.
     * У старта (спортсмен ещё не дошёл до старта) не действует.
     */
    fun skipControl(nowMs: Long): List<AzimuthEvent> {
        val events = mutableListOf<AzimuthEvent>()
        when (phase) {
            AzimuthPhase.WAITING_START, AzimuthPhase.FINISHED -> return events
            AzimuthPhase.AT_CONTROL -> {
                val skipped = newLeg(controlIndex, points[controlIndex].latitude, points[controlIndex].longitude, nowMs)
                events += AzimuthEvent.LegFinished(closeLeg(skipped, nowMs, skipped = true))
            }
            AzimuthPhase.ON_LEG, AzimuthPhase.SEARCHING_CONTROL -> {
                val current = leg ?: return events
                events += AzimuthEvent.LegFinished(closeLeg(current, nowMs, skipped = true))
            }
        }
        val next = (finishedLegs.lastOrNull()?.legIndex ?: controlIndex) + 1
        leg = null
        if (next >= points.lastIndex) {
            phase = AzimuthPhase.FINISHED
            controlIndex = points.lastIndex
            events += AzimuthEvent.CourseFinished
        } else {
            controlIndex = next
            val fromLat = positionLat ?: points[next].latitude
            val fromLon = positionLon ?: points[next].longitude
            leg = newLeg(next, fromLat, fromLon, nowMs)
            phase = AzimuthPhase.ON_LEG
            events += AzimuthEvent.LegStarted(next)
        }
        return events
    }

    /**
     * Завершение вручную: текущий перегон закрывается как незавершённый (пропущенный), непройденные
     * перегоны в итоги не попадают.
     */
    fun finish(nowMs: Long): List<AzimuthEvent> {
        val events = mutableListOf<AzimuthEvent>()
        if (phase == AzimuthPhase.ON_LEG || phase == AzimuthPhase.SEARCHING_CONTROL) {
            leg?.let { events += AzimuthEvent.LegFinished(closeLeg(it, nowMs, skipped = true)) }
        }
        leg = null
        phase = AzimuthPhase.FINISHED
        return events
    }

    private fun checkGps(nowMs: Long, events: MutableList<AzimuthEvent>) {
        if (gpsStatus == AzimuthGpsStatus.POOR) return
        val since = lastGoodFixAtMs ?: workoutStartedAtMs
        if (nowMs - since >= AzimuthDefaults.NO_GPS_TIMEOUT_MS) {
            gpsStatus = AzimuthGpsStatus.POOR
            events += AzimuthEvent.GpsLost
            leg?.let {
                it.hasPoorGps = true
                it.exceedSinceMs = null
                it.trendSinceMs = null
            }
        }
    }

    private fun process(lat: Double, lon: Double, nowMs: Long, radius: Double, events: MutableList<AzimuthEvent>) {
        when (phase) {
            AzimuthPhase.WAITING_START -> {
                val start = points.first()
                if (planarDistanceMeters(start.latitude, start.longitude, lat, lon) <= radius) {
                    phase = AzimuthPhase.AT_CONTROL
                    controlIndex = 0
                    events += AzimuthEvent.ControlReached(0, start.label, isStart = true, isFinish = false)
                }
            }
            AzimuthPhase.AT_CONTROL -> {
                val from = points[controlIndex]
                val geometry = LegGeometry.of(from, points[controlIndex + 1])
                val outside = planarDistanceMeters(from.latitude, from.longitude, lat, lon) > radius
                if (outside && geometry.progress(lat, lon) > AzimuthDefaults.LEG_START_MIN_PROGRESS_M) {
                    val started = newLeg(controlIndex, from.latitude, from.longitude, nowMs)
                    leg = started
                    phase = AzimuthPhase.ON_LEG
                    events += AzimuthEvent.LegStarted(started.index)
                    onLegFix(started, lat, lon, nowMs, radius, events)
                }
            }
            AzimuthPhase.ON_LEG, AzimuthPhase.SEARCHING_CONTROL -> leg?.let { onLegFix(
                it,
                lat,
                lon,
                nowMs,
                radius,
                events
            ) }
            AzimuthPhase.FINISHED -> Unit
        }
    }

    private fun onLegFix(run: LegRun, lat: Double, lon: Double, nowMs: Long, radius: Double, events: MutableList<AzimuthEvent>) {
        val s = run.geometry.progress(lat, lon)
        val d = run.geometry.deviation(lat, lon)
        val length = run.geometry.lengthMeters

        if (!run.crossedPerpendicular && s >= length) {
            val prevS = run.lastS
            val prevD = run.lastD
            run.missMeters = if (prevS != null && prevD != null && prevS < length && s != prevS) {
                prevD + (d - prevD) * (length - prevS) / (s - prevS)
            } else {
                d
            }
            run.crossedPerpendicular = true
            run.perpendicularAtMs = nowMs
            run.isOut = false
            run.exceedSinceMs = null
            phase = AzimuthPhase.SEARCHING_CONTROL
        }

        val target = points[run.index + 1]
        val reached = planarDistanceMeters(target.latitude, target.longitude, lat, lon) <= radius

        if (!run.crossedPerpendicular && !reached) {
            run.addSample(d)
            corridorCheck(run, d, nowMs, events)
            if (mode == AzimuthMode.COACH) coachChecks(run, s, d, nowMs, events)
        }
        run.lastS = s
        run.lastD = d
        run.lastSampleAtMs = nowMs

        if (reached) {
            if (!run.crossedPerpendicular) {
                run.missMeters = d
                run.perpendicularAtMs = nowMs
                run.crossedPerpendicular = true
            }
            events += AzimuthEvent.LegFinished(closeLeg(run, nowMs, skipped = false))
            leg = null
            controlIndex = run.index + 1
            val isFinish = controlIndex == points.lastIndex
            events += AzimuthEvent.ControlReached(controlIndex, target.label, isStart = false, isFinish = isFinish)
            if (isFinish) {
                phase = AzimuthPhase.FINISHED
                events += AzimuthEvent.CourseFinished
            } else {
                phase = AzimuthPhase.AT_CONTROL
            }
        }
    }

    /** Коридор (спека, 6.1): выход — `|d| > W` дольше 3 с, возврат — `|d| < 0,7·W`, повтор раз в 4 с. */
    private fun corridorCheck(run: LegRun, d: Double, nowMs: Long, events: MutableList<AzimuthEvent>) {
        val absD = abs(d)
        val previousSampleAt = run.lastSampleAtMs
        if (!run.isOut) {
            if (absD > corridor) {
                val since = run.exceedSinceMs ?: nowMs.also { run.exceedSinceMs = it }
                if (nowMs - since >= AzimuthDefaults.CORRIDOR_EXIT_DELAY_MS) {
                    run.isOut = true
                    run.outOfCorridorMs += nowMs - since
                    run.lastReminderAtMs = nowMs
                    events += AzimuthEvent.CorridorLeft(run.index, DeviationSide.of(d), absD)
                }
            } else {
                run.exceedSinceMs = null
            }
        } else {
            if (previousSampleAt != null) {
                val dt = nowMs - previousSampleAt
                if (dt in 1..AzimuthDefaults.MAX_SAMPLE_GAP_MS) run.outOfCorridorMs += dt
            }
            if (absD < AzimuthDefaults.CORRIDOR_RETURN_FACTOR * corridor) {
                run.isOut = false
                run.exceedSinceMs = null
                events += AzimuthEvent.CorridorReturned(run.index)
            } else if (nowMs - run.lastReminderAtMs >= repeatIntervalMs(absD)) {
                run.lastReminderAtMs = nowMs
                events += AzimuthEvent.OutOfCorridorReminder(run.index, DeviationSide.of(d), absD)
            }
        }
    }

    /** Интервал повтора сигнала вне коридора; в «Тренере» учащается с ростом отклонения. */
    private fun repeatIntervalMs(absD: Double): Long {
        if (mode != AzimuthMode.COACH || absD <= corridor) return AzimuthDefaults.OFF_CORRIDOR_REPEAT_MS
        return (AzimuthDefaults.OFF_CORRIDOR_REPEAT_MS * corridor / absD).roundToLong()
            .coerceIn(AzimuthDefaults.COACH_MIN_REPEAT_MS, AzimuthDefaults.OFF_CORRIDOR_REPEAT_MS)
    }

    /** «Тренер» (спека, 6.2): ранняя проверка ухода с КП и тенденция направления. */
    private fun coachChecks(run: LegRun, s: Double, d: Double, nowMs: Long, events: MutableList<AzimuthEvent>) {
        if (!run.earlyCheckDone && s >= AzimuthDefaults.COACH_EARLY_CHECK_FROM_M) {
            run.earlyCheckDone = true
            if (s <= AzimuthDefaults.COACH_EARLY_CHECK_TO_M) {
                val errorDeg = radToDeg(atan2(d, s))
                if (abs(errorDeg) > AzimuthDefaults.COACH_EARLY_CHECK_MAX_ERROR_DEG && !run.isOut) {
                    events += AzimuthEvent.DirectionWarning(run.index, DeviationSide.of(d), DirectionWarningReason.EARLY_CHECK)
                }
            }
        }

        val v = velocity
        if (v == null || v.speed <= AzimuthDefaults.MIN_SPEED_FOR_DIRECTION_MPS || run.isOut) {
            run.trendSinceMs = null
            return
        }
        val headingDeg = radToDeg(atan2(v.vx, v.vy))
        val diff = normalizeAngleDeg(headingDeg - run.geometry.bearingDeg)
        if (abs(diff) > AzimuthDefaults.COACH_TREND_MAX_ERROR_DEG) {
            val since = run.trendSinceMs ?: nowMs.also { run.trendSinceMs = it }
            if (!run.trendWarned && nowMs - since >= AzimuthDefaults.COACH_TREND_DURATION_MS) {
                run.trendWarned = true
                val side = if (diff > 0) DeviationSide.RIGHT else DeviationSide.LEFT
                events += AzimuthEvent.DirectionWarning(run.index, side, DirectionWarningReason.TREND)
            }
        } else {
            run.trendSinceMs = null
            run.trendWarned = false
        }
    }

    private fun newLeg(index: Int, fromLat: Double, fromLon: Double, nowMs: Long): LegRun {
        val to = points[index + 1]
        return LegRun(
            index = index,
            fromLabel = points[index].label,
            toLabel = to.label,
            geometry = LegGeometry(fromLat, fromLon, to.latitude, to.longitude),
            startedAtMs = nowMs,
            hasPoorGps = gpsStatus == AzimuthGpsStatus.POOR
        )
    }

    private fun closeLeg(run: LegRun, nowMs: Long, skipped: Boolean): AzimuthLegResult {
        val result = run.toResult(nowMs, skipped, workoutStartedAtMs)
        finishedLegs += result
        return result
    }

    /** Перегон в процессе: геометрия, накопленная статистика и состояние коридора. */
    private class LegRun(
        val index: Int,
        val fromLabel: String,
        val toLabel: String,
        val geometry: LegGeometry,
        val startedAtMs: Long,
        var hasPoorGps: Boolean
    ) {
        var count = 0
        var sumD = 0.0
        var sumD2 = 0.0
        var maxD: Double? = null

        var lastS: Double? = null
        var lastD: Double? = null
        /** Время предыдущего годного фикса на перегоне — для накопления времени вне коридора. */
        var lastSampleAtMs: Long? = null

        var crossedPerpendicular = false
        var missMeters: Double? = null
        var perpendicularAtMs: Long? = null

        var exceedSinceMs: Long? = null
        var isOut = false
        var lastReminderAtMs = 0L
        var outOfCorridorMs = 0L

        var earlyCheckDone = false
        var trendSinceMs: Long? = null
        var trendWarned = false

        fun addSample(d: Double) {
            count++
            sumD += d
            sumD2 += d * d
            val max = maxD
            if (max == null || abs(d) > abs(max)) maxD = d
        }

        fun toResult(nowMs: Long, skipped: Boolean, workoutStartedAtMs: Long): AzimuthLegResult {
            val length = geometry.lengthMeters
            val miss = if (skipped) null else missMeters
            val search = perpendicularAtMs?.takeIf { crossedPerpendicular }?.let { ((nowMs - it) / 1000L).toInt() }
            return AzimuthLegResult(
                legIndex = index,
                fromLabel = fromLabel,
                toLabel = toLabel,
                lengthMeters = length.roundToInt(),
                durationSeconds = ((nowMs - startedAtMs) / 1000L).toInt(),
                maxDeviationMeters = maxD?.roundToInt(),
                meanDeviationMeters = if (count > 0) (sumD / count).roundToInt() else null,
                rmsDeviationMeters = if (count > 0) sqrt(sumD2 / count).roundToInt() else null,
                finishMissMeters = miss?.roundToInt(),
                angularErrorDeg = miss?.takeIf { length > 0.0 }?.let { roundTo1(radToDeg(atan(it / length))) },
                outOfCorridorSeconds = ((outOfCorridorMs + 500L) / 1000L).toInt(),
                searchSeconds = search,
                isSkipped = skipped,
                hasPoorGps = hasPoorGps,
                startOffsetSeconds = ((startedAtMs - workoutStartedAtMs) / 1000L).toInt(),
                endOffsetSeconds = ((nowMs - workoutStartedAtMs) / 1000L).toInt()
            )
        }
    }

    private companion object {
        fun roundTo1(value: Double): Double = (value * 10.0).roundToInt() / 10.0

        fun median(values: List<Double>): Double? {
            if (values.isEmpty()) return null
            val sorted = values.sorted()
            val mid = sorted.size / 2
            return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2.0
        }
    }
}
