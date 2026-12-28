package com.competra.domain.diary.form

import com.competra.domain.models.diary.PlannedSession
import com.competra.domain.models.diary.RacePriority
import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.TargetIntensity
import com.competra.domain.models.diary.Workout
import com.competra.domain.models.diary.WorkoutStatus
import com.competra.domain.models.diary.WorkoutType
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Общие с web примеры формы (`src/test/resources/diary/form-fixtures.json`; копия —
 * `competra-web-ts/scripts/diary-form-fixtures.json`, проверка — `pnpm check:diary-form`): ручной пример на 60
 * дней, начало истории, подстановка RPE и калибровка, зоны свежести, прогноз к старту. Значения — с точностью 0,01.
 */
class FormFixturesTest {

    private val root: JsonObject = JsonParser.parseString(
        javaClass.classLoader!!.getResource("diary/form-fixtures.json")!!.readText()
    ).asJsonObject

    private fun JsonObject.str(name: String): String? = get(name)?.takeIf { !it.isJsonNull }?.asString
    private fun JsonObject.int(name: String): Int? = get(name)?.takeIf { !it.isJsonNull }?.asInt
    private fun JsonObject.dbl(name: String): Double = get(name).asDouble
    private fun JsonElement.objects(): List<JsonObject> = asJsonArray.map { it.asJsonObject }

    private fun workoutsOf(array: JsonElement, zone: ZoneId): List<Workout> = array.objects().map { w ->
        Workout(
            sportType = SportType.RUNNING,
            status = WorkoutStatus.valueOf(w.str("status") ?: "COMPLETED"),
            startedAt = LocalDateTime.parse(w.str("startedAt")).atZone(zone).toInstant().toEpochMilli(),
            durationSeconds = w.int("durationSeconds"),
            rpe = w.int("rpe"),
            workoutType = WorkoutType.fromName(w.str("workoutType")),
            isDeleted = w.get("isDeleted")?.asBoolean ?: false
        )
    }

    private fun planOf(array: JsonElement): List<PlannedSession> = array.objects().map { p ->
        PlannedSession(
            plannedDate = LocalDate.parse(p.str("plannedDate")),
            sportType = SportType.fromName(p.str("sportType")) ?: SportType.RUNNING,
            workoutType = WorkoutType.fromName(p.str("workoutType")) ?: WorkoutType.OTHER,
            targetDurationSeconds = p.int("targetDurationSeconds"),
            targetIntensity = TargetIntensity.of(p.str("targetIntensityType"), p.int("targetIntensityValue")),
            racePriority = RacePriority.fromName(p.str("racePriority")),
            isDeleted = p.get("isDeleted")?.asBoolean ?: false
        )
    }

    private fun assertDay(message: String, expected: JsonObject, actual: FormDay) {
        assertEquals(message, expected.str("date"), actual.date.toString())
        listOf(
            "load" to actual.load,
            "ctl" to actual.ctl,
            "atl" to actual.atl,
            "tsb" to actual.tsb
        ).forEach { (name, value) ->
            assertEquals("$message $name", expected.dbl(name), value, 0.005)
        }
    }

    @Test
    fun `default RPE by workout type`() {
        root.getAsJsonObject("defaultRpe").entrySet().forEach { (type, value) ->
            assertEquals(type, value.asInt, defaultRpe(if (type == "NONE") null else WorkoutType.valueOf(type)))
        }
    }

    @Test
    fun `series - manual 60 days, history start, no workouts`() {
        root.get("series").objects().forEach { case ->
            val name = case.str("name")!!
            val zone = ZoneId.of(case.str("timeZone"))
            val workouts = workoutsOf(case.get("workouts"), zone)
            val loads = dailyLoads(workouts, zone, rpeCalibration(workouts))
            val series = formSeries(loads, LocalDate.parse(case.str("from")), LocalDate.parse(case.str("to")))
            val expected = case.getAsJsonObject("expected")
            assertEquals(name, expected.str("firstDay"), loads.firstDay?.toString())
            expected.int("workoutsCount")?.let { assertEquals(name, it, loads.workoutsCount) }
            expected.int("workoutsWithRpe")?.let { assertEquals(name, it, loads.workoutsWithRpe) }
            expected.int("daysCount")?.let { assertEquals(name, it, series.size) }
            val byDate = series.associateBy { it.date.toString() }
            val days = expected.get("days").objects()
            if (expected.has("daysCount")) {
                days.forEach { d -> assertDay(name, d, byDate.getValue(d.str("date")!!)) }
            } else {
                assertEquals(name, days.size, series.size)
                days.zip(series).forEach { (d, actual) -> assertDay(name, d, actual) }
            }
        }
    }

    @Test
    fun `series window starts with the same values as the full history`() {
        val case = root.get("series").objects().first()
        val zone = ZoneId.of(case.str("timeZone"))
        val workouts = workoutsOf(case.get("workouts"), zone)
        val window = root.getAsJsonObject("manualWindow")
        val series = formSeries(
            dailyLoads(workouts, zone, rpeCalibration(workouts)),
            LocalDate.parse(window.str("from")),
            LocalDate.parse(window.str("to"))
        )
        val expected = window.getAsJsonObject("expected")
        assertEquals(expected.int("daysCount"), series.size)
        assertDay("window", expected.getAsJsonObject("first"), series.first())
    }

    @Test
    fun `estimated RPE by type with personal calibration`() {
        val case = root.getAsJsonObject("calibration")
        val zone = ZoneId.of(case.str("timeZone"))
        val workouts = workoutsOf(case.get("workouts"), zone)
        val calibration = rpeCalibration(workouts)
        val expected = case.getAsJsonObject("expected")
        val medians = expected.getAsJsonObject(
            "medians"
        ).entrySet().associate { (k, v) -> WorkoutType.valueOf(k) to v.asDouble }
        assertEquals(medians, calibration.medians)
        expected.getAsJsonObject("estimates").entrySet().forEach { (type, value) ->
            assertEquals(
                type,
                value.asDouble,
                calibration.estimate(if (type == "NONE") null else WorkoutType.valueOf(type)),
                1e-9
            )
        }
        val loads = dailyLoads(workouts, zone, calibration)
        assertEquals(expected.int("workoutsCount"), loads.workoutsCount)
        assertEquals(expected.int("workoutsWithRpe"), loads.workoutsWithRpe)
        expected.getAsJsonObject("loads").entrySet().forEach { (day, value) ->
            assertEquals(day, value.asDouble, loads.loads.getValue(LocalDate.parse(day)), 0.005)
        }

        val below = root.getAsJsonObject("calibrationBelowThreshold")
        val belowWorkouts = workoutsOf(below.get("workouts"), zone)
        val belowCalibration = rpeCalibration(belowWorkouts)
        assertTrue(belowCalibration.medians.isEmpty())
        assertEquals(
            below.getAsJsonObject("expected").dbl("load"),
            dailyLoads(belowWorkouts, zone, belowCalibration).loads.getValue(LocalDate.parse("2026-08-20")),
            0.005
        )
    }

    @Test
    fun `freshness zones are shares of fitness`() {
        root.get("zones").objects().forEach { case ->
            val day = FormDay(LocalDate.of(2026, 1, 1), 0.0, case.dbl("ctl"), 0.0, case.dbl("tsb"))
            assertEquals(case.toString(), case.str("expected"), freshnessZone(day)?.name)
            val ratio = case.int("ratioPercent")
            if (ratio == null) assertNull(
                    freshnessRatio(day.copy(ctl = 0.0))
                ) else assertEquals(case.toString(), ratio.toLong(), roundHalfUp(freshnessRatio(day)!!))
        }
    }

    @Test
    fun `forecast to the race by the plan`() {
        val base = root.get("series").objects().first()
        val zone = ZoneId.of(base.str("timeZone"))
        val workouts = workoutsOf(base.get("workouts"), zone)
        val calibration = rpeCalibration(workouts)
        val series = formSeries(
            dailyLoads(workouts, zone, calibration),
            LocalDate.parse(base.str("from")),
            LocalDate.parse(base.str("to"))
        )
        val case = root.getAsJsonObject("forecast")
        val plan = planOf(case.get("plan"))
        val forecast = forecast(series, plan, LocalDate.parse(case.str("until")), calibration)
        val expected = case.getAsJsonObject("expected")
        assertEquals(expected.int("daysCount"), forecast.size)
        assertTrue(forecast.all { it.isForecast })
        val byDate = forecast.associateBy { it.date.toString() }
        expected.get("days").objects().forEach { d -> assertDay("forecast", d, byDate.getValue(d.str("date")!!)) }
        val race = expected.getAsJsonObject("raceDay")
        val raceDay = byDate.getValue(race.str("date")!!)
        assertEquals(race.dbl("tsb"), raceDay.tsb, 0.005)
        assertEquals(race.str("zone"), freshnessZone(raceDay)?.name)
        assertEquals(race.int("ratioPercent")!!.toLong(), roundHalfUp(freshnessRatio(raceDay)!!))
    }

    @Test
    fun `next race prefers priority A`() {
        val case = root.getAsJsonObject("nextRace")
        val today = LocalDate.parse(case.str("today"))
        assertEquals(case.str("expected"), nextRace(planOf(case.get("plan")), today)?.plannedDate?.toString())
        val withoutA = case.getAsJsonObject("withoutA")
        assertEquals(withoutA.str("expected"), nextRace(planOf(withoutA.get("plan")), today)?.plannedDate?.toString())
    }
}
