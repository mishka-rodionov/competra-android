package com.competra.domain.diary

import com.competra.domain.models.sensors.HeartRateSample
import java.time.Instant
import java.time.Period
import java.time.ZoneOffset

/**
 * Пять пульсовых зон: границы на 50–60–70–80–90–100 % от ЧСС макс, а при заданной ЧСС покоя —
 * от резерва пульса (Карвонен: `покой + p × (макс − покой)`). Расчёт продублирован в вебе
 * (`competra-web-ts/src/lib/heartRate.ts`) — границы на обеих платформах должны совпадать.
 *
 * @property maxHeartRate ЧСС макс, по которой считаны зоны.
 * @property restingHeartRate ЧСС покоя (null — зоны в процентах от ЧСС макс).
 * @property isMaxEstimated ЧСС макс не задана в профиле и оценена по возрасту.
 * @property bounds Шесть границ: зона `i` (1..5) — пульс в `bounds[i-1] until bounds[i]`, зона 5 — от
 *   `bounds[4]` и выше.
 */
data class HeartRateZones(
    val maxHeartRate: Int,
    val restingHeartRate: Int?,
    val isMaxEstimated: Boolean,
    val bounds: List<Int>
) {

    /** Зона пульса [bpm]: 0 — ниже первой зоны, 1..5 — зоны. */
    fun zoneOf(bpm: Int): Int {
        if (bpm < bounds[0]) return 0
        for (zone in 1 until ZONE_COUNT) {
            if (bpm < bounds[zone]) return zone
        }
        return ZONE_COUNT
    }

    companion object {
        /** Число зон. */
        const val ZONE_COUNT = 5

        /** Границы зон в процентах. */
        val ZONE_PERCENTS = listOf(50, 60, 70, 80, 90, 100)

        /**
         * Зоны по профилю. ЧСС макс не задана — оценка по возрасту `208 − 0,7 × возраст`
         * ([isMaxEstimated]); нет и даты рождения — `null`, зоны не показываются.
         *
         * @param birthDateMs Дата рождения, Unix ms (0 или меньше — не задана).
         * @param nowMs Момент, на который считается возраст.
         */
        fun from(maxHeartRate: Int?, restingHeartRate: Int?, birthDateMs: Long?, nowMs: Long): HeartRateZones? {
            val estimated = maxHeartRate == null
            val max = maxHeartRate ?: estimateMaxHeartRate(birthDateMs, nowMs) ?: return null
            val resting = restingHeartRate?.takeIf { it < max }
            return HeartRateZones(
                maxHeartRate = max,
                restingHeartRate = resting,
                isMaxEstimated = estimated,
                bounds = ZONE_PERCENTS.map { percent -> bound(max, resting, percent) }
            )
        }

        /** Оценка ЧСС макс по возрасту (Танака): `208 − 0,7 × возраст`, округление до целого. `null` — нет даты рождения. */
        fun estimateMaxHeartRate(birthDateMs: Long?, nowMs: Long): Int? {
            val age = ageYears(birthDateMs, nowMs) ?: return null
            // 208 − 0,7 × возраст = (2080 − 7 × возраст) / 10, округление половины вверх — целочисленно, как в вебе.
            return Math.floorDiv(2080 - 7 * age + 5, 10)
        }

        /** Полных лет на [nowMs] по UTC-датам (так же считает веб). `null` — дата не задана или в будущем. */
        fun ageYears(birthDateMs: Long?, nowMs: Long): Int? {
            if (birthDateMs == null || birthDateMs <= 0L || birthDateMs > nowMs) return null
            val birth = Instant.ofEpochMilli(birthDateMs).atOffset(ZoneOffset.UTC).toLocalDate()
            val now = Instant.ofEpochMilli(nowMs).atOffset(ZoneOffset.UTC).toLocalDate()
            return Period.between(birth, now).years
        }

        /** Граница зоны: процент от максимума или от резерва, округление половины вверх целочисленно. */
        private fun bound(max: Int, resting: Int?, percent: Int): Int =
            if (resting == null) Math.floorDiv(max * percent + 50, 100)
            else resting + Math.floorDiv((max - resting) * percent + 50, 100)
    }
}

/** Отсчёт дольше этого после предыдущего (обрыв связи, пауза) засчитывается только этим временем. */
const val MAX_HEART_RATE_SAMPLE_GAP_SEC = 5L

/**
 * Время в зонах, секунды: индекс 0 — ниже первой зоны, 1..5 — зоны. Отсчёт длится до следующего,
 * но не дольше [MAX_HEART_RATE_SAMPLE_GAP_SEC]; последний — 1 секунду.
 */
fun timeInZonesSec(samples: List<HeartRateSample>, zones: HeartRateZones): List<Long> {
    val result = LongArray(HeartRateZones.ZONE_COUNT + 1)
    samples.forEachIndexed { i, sample ->
        val duration = if (i < samples.lastIndex) {
            ((samples[i + 1].timestampMs - sample.timestampMs) / 1000L).coerceIn(0L, MAX_HEART_RATE_SAMPLE_GAP_SEC)
        } else {
            1L
        }
        result[zones.zoneOf(sample.bpm)] += duration
    }
    return result.toList()
}

/** Отсчёт пульса дальше этого по времени от точки трека к ней не привязывается. */
const val HEART_RATE_MATCH_WINDOW_MS = 5_000L

/**
 * Пульс в момент [timestampMs]: ближайший по времени отсчёт не дальше [windowMs] (при равенстве —
 * более ранний). [samples] — по возрастанию времени. `null` — рядом отсчётов нет.
 */
fun heartRateAt(samples: List<HeartRateSample>, timestampMs: Long, windowMs: Long = HEART_RATE_MATCH_WINDOW_MS): Int? {
    if (samples.isEmpty()) return null
    var lo = 0
    var hi = samples.lastIndex
    while (lo < hi) {
        val mid = (lo + hi) / 2
        if (samples[mid].timestampMs < timestampMs) lo = mid + 1 else hi = mid
    }
    // lo — первый отсчёт не раньше timestampMs (или последний, если все раньше).
    val candidates = listOfNotNull(samples.getOrNull(lo - 1), samples[lo])
    val nearest = candidates.minBy { kotlin.math.abs(it.timestampMs - timestampMs) }
    return nearest.bpm.takeIf { kotlin.math.abs(nearest.timestampMs - timestampMs) <= windowMs }
}

/**
 * Кусок трека одного цвета при раскраске по пульсу.
 *
 * @property level Зона 0..5 (при [HeartRateTrackColoring.byZones]) или ступень шкалы
 *   0..[HEART_RATE_COLOR_STEPS]−1 от минимального к максимальному пульсу; `null` — пульса рядом нет.
 * @property points Точки куска; соседние куски делят точку стыка.
 */
data class HeartRateChunk(
    val level: Int?,
    val points: List<TrackPoint>
)

/** Число ступеней шкалы пульса, когда зон нет. */
const val HEART_RATE_COLOR_STEPS = 16

/**
 * Трек, раскрашенный по пульсу.
 *
 * @property byZones Уровни — пульсовые зоны; иначе — ступени шкалы от [minBpm] до [maxBpm].
 */
data class HeartRateTrackColoring(
    val chunks: List<HeartRateChunk>,
    val byZones: Boolean,
    val minBpm: Int,
    val maxBpm: Int
)

/**
 * Раскраска трека по пульсу: цвет отрезка — по пульсу в его начале ([heartRateAt]). Есть зоны —
 * цвет зоны, нет — ступень шкалы от минимального до максимального пульса тренировки. `null` — в
 * треке меньше двух точек или нет пульса.
 */
fun heartRateTrackColoring(
    points: List<TrackPoint>,
    samples: List<HeartRateSample>,
    zones: HeartRateZones?
): HeartRateTrackColoring? {
    if (points.size < 2 || samples.isEmpty()) return null
    val minBpm = samples.minOf { it.bpm }
    val maxBpm = samples.maxOf { it.bpm }

    fun level(bpm: Int?): Int? {
        if (bpm == null) return null
        if (zones != null) return zones.zoneOf(bpm)
        if (maxBpm == minBpm) return (HEART_RATE_COLOR_STEPS - 1) / 2
        return Math.round((bpm - minBpm).toDouble() / (maxBpm - minBpm) * (HEART_RATE_COLOR_STEPS - 1)).toInt()
    }

    val edgeLevels = (0 until points.lastIndex).map { i -> level(heartRateAt(samples, points[i].timestampMs)) }
    val chunks = mutableListOf<HeartRateChunk>()
    var start = 0
    for (i in 1..edgeLevels.size) {
        if (i == edgeLevels.size || edgeLevels[i] != edgeLevels[start]) {
            chunks += HeartRateChunk(edgeLevels[start], points.subList(start, i + 1))
            start = i
        }
    }
    return HeartRateTrackColoring(chunks, byZones = zones != null, minBpm = minBpm, maxBpm = maxBpm)
}

/**
 * Проверка ЧСС макс / покоя профиля — та же, что на сервере (eSport `HeartRateProfile`): оба
 * значения необязательны, каждое 30–250 уд/мин, пульс покоя меньше максимального.
 */
object HeartRateProfileValidation {

    const val MIN_PROFILE_BPM = 30
    const val MAX_PROFILE_BPM = 250

    /** Текст ошибки для пользователя или `null`, если значения допустимы. */
    fun validate(maxHeartRate: Int?, restingHeartRate: Int?): String? {
        val range = MIN_PROFILE_BPM..MAX_PROFILE_BPM
        if (maxHeartRate != null && maxHeartRate !in range) {
            return "ЧСС макс должна быть от $MIN_PROFILE_BPM до $MAX_PROFILE_BPM уд/мин"
        }
        if (restingHeartRate != null && restingHeartRate !in range) {
            return "ЧСС покоя должна быть от $MIN_PROFILE_BPM до $MAX_PROFILE_BPM уд/мин"
        }
        if (maxHeartRate != null && restingHeartRate != null && restingHeartRate >= maxHeartRate) {
            return "ЧСС покоя должна быть меньше ЧСС макс"
        }
        return null
    }
}
