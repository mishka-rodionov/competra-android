package com.competra.domain.diary

import com.competra.domain.models.sensors.HeartRateSample
import kotlin.math.roundToInt

/** Средний и максимальный пульс тренировки, уд/мин. */
data class HeartRateAggregates(
    val avgBpm: Int,
    val maxBpm: Int
)

/**
 * Кодирует/декодирует пульс тренировки одной строкой (по образцу [TrackCodec]).
 *
 * Формат: отсчёты через `;`, поля через `:` — `tOffsetSec:bpm`, смещение в секундах от
 * `startedAt` тренировки. Подряд идущие одинаковые значения не сжимаются (простота важнее):
 * час тренировки — около 30 КБ.
 *
 * Кодек продублирован на бэкенде (eSport, `domain/diary/HeartRateCodec.kt`) и в вебе
 * (`competra-web-ts/src/lib/heartRate.ts`) — при изменении формата править все копии.
 */
object HeartRateCodec {

    private const val SAMPLE_SEPARATOR = ";"
    private const val FIELD_SEPARATOR = ":"

    /** Пульс вне этого диапазона — шум (ремень лежит на столе, сухие электроды), не пишется. */
    const val MIN_VALID_BPM = 25

    /** Верхняя граница правдоподобного пульса. */
    const val MAX_VALID_BPM = 240

    /** Кодирует отсчёты (в переданном порядке) относительно [startedAtMs]. */
    fun encode(startedAtMs: Long, samples: List<HeartRateSample>): String =
        samples.joinToString(SAMPLE_SEPARATOR) { sample ->
            "${(sample.timestampMs - startedAtMs) / 1000L}$FIELD_SEPARATOR${sample.bpm}"
        }

    /** Декодирует строку; битые фрагменты и пульс вне [MIN_VALID_BPM]..[MAX_VALID_BPM] пропускаются. */
    fun decode(startedAtMs: Long, encoded: String?): List<HeartRateSample> {
        if (encoded.isNullOrBlank()) return emptyList()
        return encoded.split(SAMPLE_SEPARATOR).mapNotNull { chunk ->
            val fields = chunk.split(FIELD_SEPARATOR)
            if (fields.size != 2) return@mapNotNull null
            val tOffsetSec = fields[0].trim().toLongOrNull() ?: return@mapNotNull null
            val bpm = fields[1].trim().toIntOrNull() ?: return@mapNotNull null
            if (!isValidBpm(bpm)) return@mapNotNull null
            HeartRateSample(timestampMs = startedAtMs + tOffsetSec * 1000L, bpm = bpm)
        }
    }

    /** Пульс правдоподобен для записи. */
    fun isValidBpm(bpm: Int): Boolean = bpm in MIN_VALID_BPM..MAX_VALID_BPM

    /**
     * Средний (среднее арифметическое отсчётов с округлением) и максимальный пульс. Отсчёты идут
     * раз в секунду, поэтому среднее по отсчётам — это среднее по времени. `null` — отсчётов нет.
     */
    fun aggregates(samples: List<HeartRateSample>): HeartRateAggregates? {
        if (samples.isEmpty()) return null
        return HeartRateAggregates(
            avgBpm = (samples.sumOf { it.bpm.toLong() }.toDouble() / samples.size).roundToInt(),
            maxBpm = samples.maxOf { it.bpm }
        )
    }
}

/**
 * Копит отсчёты тренировки не чаще одного в секунду: несколько уведомлений за одну секунду от
 * начала тренировки схлопываются в последнее. Так у каждого отсчёта своё смещение в [HeartRateCodec].
 *
 * @param startedAtMs Начало тренировки — от него считаются секунды.
 */
class HeartRateSampler(private val startedAtMs: Long) {

    private val _samples = mutableListOf<HeartRateSample>()

    /** Накопленные отсчёты, по возрастанию времени. */
    val samples: List<HeartRateSample> get() = _samples.toList()

    /** Добавляет отсчёт; неправдоподобный пульс и отсчёты раньше начала тренировки отбрасываются. */
    fun add(sample: HeartRateSample) {
        if (!HeartRateCodec.isValidBpm(sample.bpm) || sample.timestampMs < startedAtMs) return
        val second = (sample.timestampMs - startedAtMs) / 1000L
        val last = _samples.lastOrNull()
        if (last != null && (last.timestampMs - startedAtMs) / 1000L >= second) {
            _samples[_samples.lastIndex] = sample.copy(timestampMs = maxOf(sample.timestampMs, last.timestampMs))
        } else {
            _samples += sample
        }
    }

    /** Убирает все отсчёты. */
    fun clear() = _samples.clear()
}
