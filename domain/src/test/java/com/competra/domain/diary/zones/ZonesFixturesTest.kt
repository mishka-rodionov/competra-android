package com.competra.domain.diary.zones

import com.competra.domain.diary.HeartRateZones
import com.competra.domain.diary.plan.PlanComplianceLevel
import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.Workout
import com.competra.domain.models.diary.WorkoutStatus
import com.competra.domain.models.diary.WorkoutType
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Общие с web примеры ручных зон и сравнения с целью блока (`src/test/resources/diary/zones-fixtures.json`; копия —
 * `competra-web-ts/scripts/diary-zones-fixtures.json`, проверка — `pnpm check:diary-zones`). Ожидаемые значения
 * посчитаны вручную, обе платформы сверяются с ними одинаково.
 */
class ZonesFixturesTest {

    private val fixtures: Fixtures = Gson().fromJson(
        javaClass.classLoader!!.getResource("diary/zones-fixtures.json")!!.readText(),
        Fixtures::class.java
    )

    private val zones = HeartRateZones(
        maxHeartRate = 200,
        restingHeartRate = null,
        isMaxEstimated = false,
        bounds = fixtures.zoneBounds
    )

    private fun zonesOrNull(enabled: Boolean) = zones.takeIf { enabled }

    @Test
    fun `defaults match the fixtures`() {
        val d = fixtures.defaults
        assertEquals(d.durationToleranceSeconds, ManualZoneDefaults.DURATION_TOLERANCE_SECONDS)
        assertEquals(d.tempoZ2Percent, ManualZoneDefaults.TEMPO_Z2_PERCENT)
        assertEquals(d.intervalsZ1Percent, ManualZoneDefaults.INTERVALS_Z1_PERCENT)
        assertEquals(d.intervalsZ2Percent, ManualZoneDefaults.INTERVALS_Z2_PERCENT)
        assertEquals(d.greenMaxDeviation, ZoneTargetDefaults.GREEN_MAX_DEVIATION)
        assertEquals(d.yellowMaxDeviation, ZoneTargetDefaults.YELLOW_MAX_DEVIATION)
        assertEquals(d.minCoveragePercent, ZoneTargetDefaults.MIN_COVERAGE_PERCENT)
        assertEquals(d.hintHardExcess, ZoneTargetDefaults.HINT_HARD_EXCESS)
    }

    @Test
    fun `presets by workout type`() {
        assertTrue(fixtures.presets.isNotEmpty())
        fixtures.presets.forEach { c ->
            assertEquals(
                c.name,
                c.expectedMinutes,
                manualZonePresetMinutes(ManualZonePreset.valueOf(c.preset), c.durationSeconds)
            )
        }
        fixtures.presetForType.forEach { c ->
            assertEquals(
                c.type.toString(),
                c.preset?.let(ManualZonePreset::valueOf),
                ManualZonePreset.forType(WorkoutType.fromName(c.type))
            )
        }
    }

    @Test
    fun `validation and codec`() {
        fixtures.validation.forEach { c -> assertEquals(
            c.name,
            c.expectedError,
            validateManualZones(c.seconds, c.durationSeconds)
        ) }
        fixtures.codec.forEach { c ->
            assertEquals(c.json.toString(), c.expected, decodeManualZones(c.json))
            c.expected?.let { assertEquals(c.json.toString(), it, decodeManualZones(encodeManualZones(it))) }
        }
    }

    @Test
    fun `heart rate wins over manual zones`() {
        fixtures.workoutZoneTime.forEach { c ->
            val actual = zoneTimeOf(c.workout.toDomain(), zonesOrNull(c.zones))
            val e = c.expected
            if (e == null) {
                assertNull(c.name, actual)
            } else {
                assertEquals(c.name, ZoneTimeSource.valueOf(e.source), actual?.source)
                assertEquals(c.name, e.secondsByZone, actual?.secondsByZone)
            }
        }
    }

    @Test
    fun `period totals and coverage`() {
        fixtures.totals.forEach { c ->
            val t = zoneTimeTotals(c.workouts.map { it.toDomain() }, zonesOrNull(c.zones))
            val e = c.expected
            assertEquals(c.name, e.secondsByZone, t.secondsByZone)
            assertEquals(c.name, e.workoutsCount, t.workoutsCount)
            assertEquals(c.name, e.byHeartRate, t.byHeartRate)
            assertEquals(c.name, e.manual, t.manual)
            assertEquals(c.name, e.durationSeconds, t.durationSeconds)
            assertEquals(c.name, e.coveredDurationSeconds, t.coveredDurationSeconds)
        }
    }

    @Test
    fun `bands and target bands`() {
        fixtures.targetBands.forEach { c -> assertEquals(c.name, c.expected, targetBands(c.share)) }
        fixtures.bandPercents.forEach { c -> assertEquals(
            c.secondsByZone.toString(),
            c.expected,
            bandPercents(c.secondsByZone)
        ) }
    }

    @Test
    fun `comparison with block target`() {
        assertTrue(fixtures.comparisons.isNotEmpty())
        fixtures.comparisons.forEach { c ->
            val actual = compareWithTarget(
                zoneTimeTotals(c.workouts.map { it.toDomain() }, zonesOrNull(c.zones)),
                c.targetZoneShare
            )
            val e = c.expected
            if (e == null) {
                assertNull(c.name, actual)
                return@forEach
            }
            assertEquals(c.name, e.targetBands, actual?.targetBands)
            assertEquals(c.name, e.insufficient, actual?.isInsufficient)
            assertEquals(
                c.name,
                e.bands.map { BandComparison(
                    IntensityBand.valueOf(it.band),
                    it.target,
                    it.fact,
                    it.deviation,
                    PlanComplianceLevel.valueOf(it.level)
                ) },
                actual?.bands
            )
            e.coveredWorkouts?.let { assertEquals(c.name, it, actual?.totals?.coveredWorkouts) }
            e.workoutsCount?.let { assertEquals(c.name, it, actual?.totals?.workoutsCount) }
        }
    }

    @Test
    fun `hint rule - hard band above target two weeks in a row`() {
        fixtures.hint.forEach { c ->
            fun week(list: List<FixtureWorkout>) = compareWithTarget(
                zoneTimeTotals(list.map { it.toDomain() }, zones),
                c.targetZoneShare
            )
            assertEquals(c.name, c.expected, isHardAboveTargetTwoWeeks(week(c.previous), week(c.current)))
        }
    }

    private data class Fixtures(
        val defaults: Defaults,
        val zoneBounds: List<Int>,
        val presets: List<PresetCase>,
        val presetForType: List<PresetForType>,
        val validation: List<ValidationCase>,
        val codec: List<CodecCase>,
        val workoutZoneTime: List<ZoneTimeCase>,
        val totals: List<TotalsCase>,
        val targetBands: List<TargetBandsCase>,
        val bandPercents: List<BandPercentsCase>,
        val comparisons: List<ComparisonCase>,
        val hint: List<HintCase>
    )

    private data class Defaults(
        val durationToleranceSeconds: Int,
        val tempoZ2Percent: Int,
        val intervalsZ1Percent: Int,
        val intervalsZ2Percent: Int,
        val greenMaxDeviation: Int,
        val yellowMaxDeviation: Int,
        val minCoveragePercent: Int,
        val hintHardExcess: Int
    )

    private data class FixtureWorkout(
        val status: String,
        val isDeleted: Boolean,
        val startedAt: Long,
        val durationSeconds: Int?,
        val hrEncoded: String?,
        val manualZoneSeconds: List<Int>?
    ) {
        fun toDomain() = Workout(
            sportType = SportType.RUNNING,
            status = WorkoutStatus.valueOf(status),
            isDeleted = isDeleted,
            startedAt = startedAt,
            durationSeconds = durationSeconds,
            hrEncoded = hrEncoded,
            manualZoneSeconds = manualZoneSeconds
        )
    }

    private data class PresetCase(val name: String, val preset: String, val durationSeconds: Int?, val expectedMinutes: List<Int>?)
    private data class PresetForType(val type: String?, val preset: String?)
    private data class ValidationCase(
        val name: String,
        val seconds: List<Int>,
        val durationSeconds: Int?,
        val expectedError: String?
    )
    private data class CodecCase(val json: String?, val expected: List<Int>?)
    private data class ZoneTimeExpected(val source: String, val secondsByZone: List<Long>)
    private data class ZoneTimeCase(
        val name: String,
        val zones: Boolean,
        val workout: FixtureWorkout,
        val expected: ZoneTimeExpected?
    )
    private data class TotalsExpected(
        val secondsByZone: List<Long>,
        val workoutsCount: Int,
        val byHeartRate: Int,
        val manual: Int,
        val durationSeconds: Long,
        val coveredDurationSeconds: Long
    )
    private data class TotalsCase(
        val name: String,
        val zones: Boolean,
        val workouts: List<FixtureWorkout>,
        val expected: TotalsExpected
    )
    private data class TargetBandsCase(val name: String, val share: List<Int>?, val expected: List<Int>?)
    private data class BandPercentsCase(val secondsByZone: List<Long>, val expected: List<Int>?)
    private data class BandExpected(
        val band: String,
        val target: Int,
        val fact: Int,
        val deviation: Int,
        val level: String
    )
    private data class ComparisonExpected(
        val targetBands: List<Int>,
        val insufficient: Boolean,
        val bands: List<BandExpected>,
        val coveredWorkouts: Int?,
        val workoutsCount: Int?
    )
    private data class ComparisonCase(
        val name: String,
        val targetZoneShare: List<Int>?,
        val zones: Boolean,
        val workouts: List<FixtureWorkout>,
        val expected: ComparisonExpected?
    )
    private data class HintCase(
        val name: String,
        val targetZoneShare: List<Int>?,
        val previous: List<FixtureWorkout>,
        val current: List<FixtureWorkout>,
        val expected: Boolean
    )
}
