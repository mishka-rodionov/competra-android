package com.competra.domain.diary.fileimport

import com.competra.domain.diary.HeartRateCodec
import com.competra.domain.diary.TrackCodec
import com.competra.domain.models.diary.RunDetails
import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.Workout
import com.competra.domain.models.diary.WorkoutLap
import com.competra.domain.models.diary.WorkoutSource
import com.competra.domain.models.diary.WorkoutStatus
import com.competra.domain.models.diary.WorkoutType
import com.competra.domain.models.diary.WorkoutWithDetails
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Дубли (общие с web примеры `import/duplicate-fixtures.json`, копия — `competra-web-ts/scripts/diary-import-duplicate-fixtures.json`,
 * проверка — `pnpm check:diary-import`), новая тренировка из черновика и замена дубля.
 */
class WorkoutImportMergeTest {

    private val start = 1_781_416_800_000L

    private fun draft(
        sport: SportType? = SportType.RUNNING,
        startedAt: Long = start,
        duration: Int = 1000,
        elapsed: Int = duration
    ) = ImportedWorkout(
        format = ImportFormat.FIT,
        sourceApp = "garmin",
        sportType = sport,
        sportName = "running",
        startedAt = startedAt,
        durationSeconds = duration,
        elapsedSeconds = elapsed,
        distanceMeters = 3000,
        elevationGainMeters = 25,
        trackEncoded = TrackCodec.encode(startedAt, listOf(
            com.competra.domain.diary.TrackPoint(60.0, 30.0, startedAt),
            com.competra.domain.diary.TrackPoint(60.001, 30.0, startedAt + 10_000)
        )),
        trackPointsCount = 2,
        heartRateEncoded = "0:120;10:130",
        avgHeartRate = 125,
        maxHeartRate = 130,
        avgCadence = 86,
        avgPowerWatts = null,
        laps = listOf(
            WorkoutLap(
                lapIndex = 0,
                startOffsetSeconds = 0,
                endOffsetSeconds = 500,
                distanceMeters = 1500,
                isManual = true
            ),
            WorkoutLap(lapIndex = 1, startOffsetSeconds = 500, endOffsetSeconds = 1000, distanceMeters = 1500)
        ),
        isThinned = false
    )

    @Test
    fun `duplicate fixtures`() {
        val root = JsonParser.parseString(
            javaClass.classLoader!!.getResource("import/duplicate-fixtures.json")!!.readText()
        ).asJsonObject
        root.getAsJsonArray("cases").map { it.asJsonObject }.forEach { case ->
            val existing = case.getAsJsonArray("existing").map { it.asJsonObject }.map { w ->
                Workout(
                    id = w.get("id").asLong,
                    sportType = SportType.valueOf(w.get("sportType").asString),
                    status = WorkoutStatus.valueOf(w.get("status").asString),
                    startedAt = w.get("startedAt").asLong,
                    durationSeconds = w.get("durationSeconds").asInt,
                    source = w.str("source")?.let(WorkoutSource::valueOf),
                    isDeleted = w.get("isDeleted").asBoolean
                )
            }
            val imported = case.getAsJsonObject("imported")
            val sport = SportType.valueOf(imported.get("sportType").asString)
            val found = WorkoutImportDuplicates.find(
                draft(
                    sport,
                    imported.get("startedAt").asLong,
                    imported.get("durationSeconds").asInt,
                    imported.get("elapsedSeconds").asInt
                ),
                sport,
                existing
            )
            assertEquals(case.get("name").asString, case.str("duplicateId")?.toLong(), found?.id)
        }
    }

    private fun JsonObject.str(name: String): String? = get(name)?.takeIf { !it.isJsonNull }?.asString

    @Test
    fun `new workout from file`() {
        val workout = draft().toNewWorkout(
            SportType.RUNNING,
            rpe = 6,
            plannedSessionId = 3,
            workoutType = WorkoutType.EASY
        )
        assertEquals(WorkoutSource.FILE, workout.workout.source)
        assertEquals(WorkoutStatus.COMPLETED, workout.workout.status)
        assertEquals(172, workout.runDetails?.cadenceSpm)
        assertEquals(2, workout.laps.size)
        assertEquals(6, workout.workout.rpe)
        assertEquals(3L, workout.workout.plannedSessionId)

        val strength = draft(SportType.STRENGTH).toNewWorkout(SportType.STRENGTH, null, null, null)
        assertNull(strength.workout.trackEncoded)
        assertNull(strength.workout.distanceMeters)
        assertEquals("0:120;10:130", strength.workout.hrEncoded)
    }

    @Test
    fun `replace keeps rpe note and plan and takes measured values`() {
        val existing = WorkoutWithDetails(
            workout = Workout(
                id = 7, remoteId = 70, sportType = SportType.RUNNING, status = WorkoutStatus.COMPLETED, startedAt = start + 60_000,
                durationSeconds = 950, distanceMeters = 2900, notes = "Темповая", trackEncoded = "1:1:0", rpe = 7,
                plannedSessionId = 11, workoutType = WorkoutType.TEMPO, source = WorkoutSource.APP
            ),
            runDetails = RunDetails(workoutId = 7, cadenceSpm = 160)
        )
        val replaced = draft().replaceInto(
            existing,
            rpe = 3,
            plannedSessionId = 99,
            workoutTypeFromPlan = WorkoutType.EASY
        )
        val w = replaced.workout
        assertEquals(7L, w.id)
        assertEquals(70L, w.remoteId)
        assertEquals(7, w.rpe)
        assertEquals("Темповая", w.notes)
        assertEquals(11L, w.plannedSessionId)
        assertEquals(WorkoutType.TEMPO, w.workoutType)
        assertEquals(WorkoutSource.FILE, w.source)
        assertEquals(start, w.startedAt)
        assertEquals(1000, w.durationSeconds)
        assertEquals(3000, w.distanceMeters)
        assertEquals(25, w.elevationGainMeters)
        assertEquals("0:120;10:130", w.hrEncoded)
        assertEquals(172, replaced.runDetails?.cadenceSpm)
        assertEquals(2, replaced.laps.size)
    }

    @Test
    fun `replace into race workout keeps result fields and shifts track to chip start`() {
        val raceStart = start + 8 * 60_000L
        val existing = WorkoutWithDetails(
            workout = Workout(
                id = 8, sportType = SportType.ORIENTEERING, status = WorkoutStatus.COMPLETED, startedAt = raceStart,
                durationSeconds = 2535, distanceMeters = 5200, elevationGainMeters = 120, notes = "3 место из 27 · 42:15",
                source = WorkoutSource.COMPETITION, externalId = "123", workoutType = WorkoutType.RACE
            )
        )
        val replaced = draft(
            duration = 3300
        ).replaceInto(existing, rpe = 8, plannedSessionId = null, workoutTypeFromPlan = null)
        val w = replaced.workout
        assertEquals(WorkoutSource.COMPETITION, w.source)
        assertEquals("123", w.externalId)
        assertEquals(raceStart, w.startedAt)
        assertEquals(2535, w.durationSeconds)
        assertEquals(5200, w.distanceMeters)
        assertEquals(120, w.elevationGainMeters)
        assertEquals(8, w.rpe)
        // Точки часов до старта по чипу — с отрицательным смещением, абсолютное время то же.
        assertEquals("-480:120;-470:130", w.hrEncoded)
        assertEquals(listOf(start, start + 10_000), TrackCodec.decode(raceStart, w.trackEncoded).map { it.timestampMs })
        assertEquals(
            listOf(start, start + 10_000),
            HeartRateCodec.decode(raceStart, w.hrEncoded).map { it.timestampMs }
        )
        assertEquals(listOf(-480, 20), replaced.laps.map { it.startOffsetSeconds })
    }
}
