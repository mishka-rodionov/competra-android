package com.competra.domain.diary.azimuth

import com.competra.domain.diary.TrackCodec
import com.competra.domain.diary.TrackPoint
import com.competra.domain.models.diary.azimuth.AzimuthLegResult
import com.competra.domain.models.diary.azimuth.AzimuthMode
import com.competra.domain.models.diary.azimuth.CoursePoint
import com.google.gson.GsonBuilder
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Общие с web тестовые примеры разбора (`src/test/resources/azimuth/fixtures.json`; копия —
 * `competra-web-ts/scripts/azimuth-fixtures.json`, проверка — `pnpm check:azimuth`). Профиль, раскраска
 * и итоги, посчитанные Kotlin, должны совпадать с ожидаемыми — ровно так же их проверяет TypeScript-порт.
 *
 * Пересоздать примеры (после изменения алгоритма — в обоих репо):
 * `AZIMUTH_FIXTURES_OUT=/abs/path/fixtures.json ./gradlew :domain:testDebugUnitTest --tests '*AzimuthFixturesTest*'`.
 */
class AzimuthFixturesTest {

    private val gson = GsonBuilder().setPrettyPrinting().serializeNulls().create()

    @Test
    fun `analysis matches shared fixtures`() {
        val json = javaClass.classLoader!!.getResource("azimuth/fixtures.json")!!.readText()
        val fixtures = gson.fromJson(json, Fixtures::class.java)
        assumeTrue(fixtures.cases.isNotEmpty())
        for (case in fixtures.cases) {
            val actual = analyze(case)
            val expected = case.expected
            assertEquals(case.name, expected.smoothed.size, actual.smoothed.size)
            expected.smoothed.zip(actual.smoothed).forEach { (e, a) ->
                assertEquals(case.name, e[0], a[0], 1e-9)
                assertEquals(case.name, e[1], a[1], 1e-9)
            }
            assertEquals(case.name, expected.profiles.size, actual.profiles.size)
            expected.profiles.zip(actual.profiles).forEach { (e, a) ->
                assertEquals(case.name, e.legIndex, a.legIndex)
                assertEquals(case.name, e.lengthMeters, a.lengthMeters, 1e-6)
                assertEquals(case.name, e.points.size, a.points.size)
                e.points.zip(a.points).forEach { (ep, ap) ->
                    assertEquals(case.name, ep.trackIndex, ap.trackIndex)
                    assertEquals(case.name, ep.s, ap.s, 1e-6)
                    assertEquals(case.name, ep.d, ap.d, 1e-6)
                    assertEquals(case.name, ep.isSearch, ap.isSearch)
                }
            }
            assertEquals(case.name, expected.coloring, actual.coloring)
            assertEquals(
                case.name,
                expected.summary.systematicDriftDeg ?: Double.NaN,
                actual.summary.systematicDriftDeg ?: Double.NaN,
                1e-9
            )
            assertEquals(
                case.name,
                expected.summary.driftSpreadDeg ?: Double.NaN,
                actual.summary.driftSpreadDeg ?: Double.NaN,
                1e-9
            )
            assertEquals(
                case.name,
                expected.summary.inCorridorShare ?: Double.NaN,
                actual.summary.inCorridorShare ?: Double.NaN,
                1e-9
            )
            assertEquals(
                case.name,
                expected.summary.copy(systematicDriftDeg = null, driftSpreadDeg = null, inCorridorShare = null),
                actual.summary.copy(systematicDriftDeg = null, driftSpreadDeg = null, inCorridorShare = null)
            )
        }
    }

    /** Пишет примеры заново, если задан `AZIMUTH_FIXTURES_OUT` (абсолютный путь файла). */
    @Test
    fun `generate fixtures`() {
        val out = System.getenv("AZIMUTH_FIXTURES_OUT")
        assumeTrue(!out.isNullOrBlank())
        val cases = listOf(driftCase(), skipCase())
        File(out!!).writeText(gson.toJson(Fixtures(version = 1, cases = cases)) + "\n")
    }

    private fun analyze(case: Case): Expected {
        val track = TrackCodec.decode(case.startedAtMs, case.trackEncoded)
        val smoothed = AzimuthTrackAnalysis.smooth(track)
        val profiles = AzimuthTrackAnalysis.profiles(case.points, case.legs, smoothed, case.startedAtMs)
        val coloring = AzimuthTrackAnalysis.coloring(smoothed, profiles, case.corridorHalfWidthMeters)
        return Expected(
            smoothed = smoothed.map { listOf(it.lat, it.lon) },
            profiles = profiles.map { p ->
                ExpectedProfile(
                    p.legIndex,
                    p.lengthMeters,
                    p.points.map { ExpectedPoint(it.trackIndex, it.progressMeters, it.deviationMeters, it.isSearch) }
                )
            },
            coloring = coloring.map { ExpectedChunk(it.level.name, it.points.size) },
            summary = ExpectedSummary.of(AzimuthSummary.of(case.legs))
        )
    }

    // ====== Генерация примеров ======

    private val t = AzimuthTestTracks

    /** Детерминированный шум (LCG): примеры не зависят от платформенного Random. */
    private class Noise(private var seed: Long) {
        fun next(): Double {
            seed = (seed * 6364136223846793005L + 1442695040888963407L)
            return ((seed ushr 11).toDouble() / (1L shl 53).toDouble()) * 2.0 - 1.0
        }
    }

    private data class RawFix(val sec: Int, val x: Double, val y: Double, val accuracy: Double)

    private fun driftCase(): Case {
        val points = listOf(
            t.point("С", 0.0, 0.0),
            t.point("31", 60.0, 380.0),
            t.point("32", 420.0, 520.0),
            t.point("Ф", 450.0, 260.0)
        )
        val noise = Noise(42)
        val path = listOf(Triple(0, 0.0, 0.0), Triple(1, 0.0, 0.0)) +
            t.walk(listOf(0.0 to 0.0, 30.0 to 120.0, 95.0 to 360.0, 70.0 to 395.0, 60.0 to 380.0), 3.5, 1).drop(1) +
            t.walk(listOf(60.0 to 380.0, 200.0 to 470.0, 440.0 to 545.0, 420.0 to 520.0), 3.8, 0).let { shift(it, lastSec = 0) }
        val fixes = withNoise(path, noise, poorFrom = 150, poorTo = 163)
        val tail = t.walk(listOf(420.0 to 520.0, 470.0 to 400.0, 455.0 to 280.0, 450.0 to 260.0), 3.6, 0)
        val all = append(fixes, tail, noise)
        return buildCase("drift right with poor GPS", points, all, corridor = 20, skipAtSec = emptyList())
    }

    private fun skipCase(): Case {
        val points =
            listOf(
                t.point("С", 0.0, 0.0),
                t.point("1", -200.0, 300.0),
                t.point("2", 100.0, 600.0),
                t.point("Ф", 0.0, 750.0)
            )
        val noise = Noise(7)
        val path = listOf(Triple(0, 0.0, 0.0)) +
            t.walk(listOf(0.0 to 0.0, -150.0 to 330.0, -260.0 to 340.0), 3.2, 0).drop(1)
        val fixes = withNoise(path, noise, poorFrom = -1, poorTo = -1)
        val skipSec = fixes.last().sec
        val tail = t.walk(listOf(-260.0 to 340.0, 60.0 to 610.0, 100.0 to 600.0, 0.0 to 750.0), 3.5, 0)
        val all = append(fixes, tail, noise)
        return buildCase("skipped control", points, all, corridor = 25, skipAtSec = listOf(skipSec))
    }

    private fun shift(path: List<Triple<Int, Double, Double>>, lastSec: Int) = path.map { it.copy(
        first = it.first + lastSec
    ) }

    private fun withNoise(path: List<Triple<Int, Double, Double>>, noise: Noise, poorFrom: Int, poorTo: Int): List<RawFix> {
        var sec = -1
        return path.map { (_, x, y) ->
            sec++
            val poor = sec in poorFrom..poorTo
            val accuracy = if (poor) 30.0 else 4.0 + 3.0 * (noise.next() + 1.0)
            RawFix(sec, x + noise.next() * accuracy * 0.6, y + noise.next() * accuracy * 0.6, accuracy)
        }
    }

    private fun append(fixes: List<RawFix>, tail: List<Triple<Int, Double, Double>>, noise: Noise): List<RawFix> {
        val start = fixes.last().sec
        return fixes + tail.drop(1).mapIndexed { i, (_, x, y) ->
            val accuracy = 4.0 + 3.0 * (noise.next() + 1.0)
            RawFix(start + i + 1, x + noise.next() * accuracy * 0.6, y + noise.next() * accuracy * 0.6, accuracy)
        }
    }

    private fun buildCase(name: String, points: List<CoursePoint>, fixes: List<RawFix>, corridor: Int, skipAtSec: List<Int>): Case {
        val engine = LineFollowEngine(points, corridor, AzimuthMode.CORRIDOR, t.STARTED_AT_MS)
        val track = mutableListOf<TrackPoint>()
        for (fix in fixes) {
            val f = t.fix(fix.x, fix.y, fix.sec, fix.accuracy)
            engine.onFix(f)
            // Сервис пишет в трек фиксы точнее 30 м — как и обычная тренировка.
            if (fix.accuracy <= 30.0) track += TrackPoint(f.latitude, f.longitude, f.timestampMs)
            if (fix.sec in skipAtSec) engine.skipControl(f.timestampMs)
        }
        engine.finish(t.STARTED_AT_MS + fixes.last().sec * 1000L)
        val encoded = TrackCodec.encode(t.STARTED_AT_MS, track)
        val base = Case(name, t.STARTED_AT_MS, corridor, points, engine.results, encoded, EMPTY)
        return base.copy(expected = analyze(base))
    }

    // ====== Формат файла ======

    private data class Fixtures(val version: Int, val cases: List<Case>)

    private data class Case(
        val name: String,
        val startedAtMs: Long,
        val corridorHalfWidthMeters: Int,
        val points: List<CoursePoint>,
        val legs: List<AzimuthLegResult>,
        val trackEncoded: String,
        val expected: Expected
    )

    private data class Expected(
        val smoothed: List<List<Double>>,
        val profiles: List<ExpectedProfile>,
        val coloring: List<ExpectedChunk>,
        val summary: ExpectedSummary
    )

    private data class ExpectedProfile(val legIndex: Int, val lengthMeters: Double, val points: List<ExpectedPoint>)

    private data class ExpectedPoint(val trackIndex: Int, val s: Double, val d: Double, val isSearch: Boolean)

    private data class ExpectedChunk(val level: String, val count: Int)

    private data class ExpectedSummary(
        val systematicDriftDeg: Double?,
        val driftSpreadDeg: Double?,
        val driftLegsCount: Int,
        val inCorridorShare: Double?,
        val totalSearchSeconds: Int,
        val legsCompleted: Int,
        val legsSkipped: Int,
        val hasPoorGps: Boolean
    ) {
        companion object {
            fun of(s: AzimuthSummary) = ExpectedSummary(
                s.systematicDriftDeg,
                s.driftSpreadDeg,
                s.driftLegsCount,
                s.inCorridorShare,
                s.totalSearchSeconds,
                s.legsCompleted,
                s.legsSkipped,
                s.hasPoorGps
            )
        }
    }

    private companion object {
        val EMPTY =
            Expected(emptyList(), emptyList(), emptyList(), ExpectedSummary(null, null, 0, null, 0, 0, 0, false))
    }
}
