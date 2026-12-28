package com.competra.local.database

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.sql.Connection
import java.sql.DriverManager

/** Миграция 69 → 70 (круги тренировки, этап 4а) на снимке версии 69. */
class Migration69To70Test {

    private lateinit var connection: Connection

    @Before
    fun setUp() {
        connection = DriverManager.getConnection("jdbc:sqlite::memory:")
        MigrationSnapshots.createV69(connection)
        MigrationSnapshots.execute(
            connection,
            listOf(
                "INSERT INTO workouts (id, remoteId, sportType, status, startedAt, durationSeconds, trainingKind, source, isSynced, " +
                    "lastModified, isDeleted) VALUES (1, 701, 'RUNNING', 'COMPLETED', 1781416800000, 1200, 'REGULAR', 'APP', 1, 10, 0)",
                "INSERT INTO workouts (id, sportType, status, trainingKind, isSynced, lastModified, isDeleted) " +
                    "VALUES (2, 'CYCLING', 'COMPLETED', 'REGULAR', 0, 11, 0)"
            )
        )
    }

    @After
    fun tearDown() = connection.close()

    @Test
    fun `laps table is created, workouts are kept, laps go away with the workout`() {
        MigrationSnapshots.execute(connection, MIGRATION_69_70_SQL)

        assertEquals(
            listOf(
                "workoutId", "lapIndex", "stepIndex", "startOffsetSeconds", "endOffsetSeconds", "distanceMeters",
                "avgHeartRate", "avgPaceSecPerKm", "targetShare", "isManual"
            ),
            MigrationSnapshots.query(connection, "PRAGMA table_info(workout_laps)") { it.getString("name") }
        )
        val indices = MigrationSnapshots.query(
            connection,
            "SELECT name FROM sqlite_master WHERE type = 'index'"
        ) { it.getString(1) }
        assertTrue(indices.contains("index_workout_laps_workoutId"))
        assertEquals(
            listOf(701L, 0L),
            MigrationSnapshots.query(
                connection,
                "SELECT COALESCE(remoteId, 0) FROM workouts ORDER BY id"
            ) { it.getLong(1) }
        )

        MigrationSnapshots.execute(
            connection,
            listOf(
                "PRAGMA foreign_keys = ON",
                "INSERT INTO workout_laps (workoutId, lapIndex, startOffsetSeconds, endOffsetSeconds, distanceMeters, isManual) VALUES (1, 0, 0, 400, 1200, 1)",
                "INSERT INTO workout_laps (workoutId, lapIndex, startOffsetSeconds, endOffsetSeconds, isManual) VALUES (1, 1, 400, 900, 0)",
                "DELETE FROM workouts WHERE id = 1"
            )
        )
        assertEquals(
            0,
            MigrationSnapshots.query(connection, "SELECT COUNT(*) FROM workout_laps") { it.getInt(1) }.single()
        )
    }
}
