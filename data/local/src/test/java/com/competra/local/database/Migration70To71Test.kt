package com.competra.local.database

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.sql.Connection
import java.sql.DriverManager

/** Миграция 70 → 71 (синхронизация с часов, `watch-sync.md`, И1) на снимке версии 70. */
class Migration70To71Test {

    private lateinit var connection: Connection

    @Before
    fun setUp() {
        connection = DriverManager.getConnection("jdbc:sqlite::memory:")
        MigrationSnapshots.createV70(connection)
        MigrationSnapshots.execute(
            connection,
            listOf(
                "INSERT INTO workouts (id, remoteId, sportType, status, startedAt, durationSeconds, trainingKind, source, externalId, " +
                    "sourceCompetitionId, isSynced, lastModified, isDeleted) VALUES (1, 701, 'ORIENTEERING', 'COMPLETED', 1781416800000, " +
                    "2535, 'REGULAR', 'COMPETITION', 'participant-1', 'comp-1', 1, 10, 0)",
                "INSERT INTO workouts (id, sportType, status, trainingKind, source, isSynced, lastModified, isDeleted) " +
                    "VALUES (2, 'RUNNING', 'COMPLETED', 'REGULAR', 'APP', 0, 11, 0)"
            )
        )
    }

    @After
    fun tearDown() = connection.close()

    @Test
    fun `new column and tables, race external ids move into links, migration is repeatable`() {
        MigrationSnapshots.execute(connection, MIGRATION_70_71_SQL)

        val workoutColumns = MigrationSnapshots.query(
            connection,
            "PRAGMA table_info(workouts)"
        ) { it.getString("name") }
        assertTrue(workoutColumns.contains("sourceApp"))
        assertEquals(
            listOf("workoutId", "source", "externalId"),
            MigrationSnapshots.query(connection, "PRAGMA table_info(workout_source_links)") { it.getString("name") }
        )
        assertEquals(
            listOf("source", "externalId", "dismissedAt"),
            MigrationSnapshots.query(connection, "PRAGMA table_info(dismissed_device_records)") { it.getString("name") }
        )
        assertEquals(
            listOf("source", "externalId", "duplicateOfWorkoutId", "createdAt", "payload"),
            MigrationSnapshots.query(connection, "PRAGMA table_info(device_workout_drafts)") { it.getString("name") }
        )
        val indices = MigrationSnapshots.query(
            connection,
            "SELECT name FROM sqlite_master WHERE type = 'index'"
        ) { it.getString(1) }
        assertTrue(indices.contains("index_workout_source_links_workoutId"))
        assertTrue(indices.contains("index_device_workout_drafts_duplicateOfWorkoutId"))

        assertEquals(
            listOf("1|COMPETITION|participant-1"),
            MigrationSnapshots.query(connection, "SELECT workoutId, source, externalId FROM workout_source_links") {
                "${it.getLong(1)}|${it.getString(2)}|${it.getString(3)}"
            }
        )
        assertEquals(
            listOf(701L, 0L),
            MigrationSnapshots.query(
                connection,
                "SELECT COALESCE(remoteId, 0) FROM workouts ORDER BY id"
            ) { it.getLong(1) }
        )

        // Ключ связи — одна тренировка на внешний id.
        MigrationSnapshots.execute(
            connection,
            listOf(
                "INSERT OR REPLACE INTO workout_source_links (workoutId, source, externalId) VALUES (2, 'COMPETITION', 'participant-1')"
            )
        )
        assertEquals(
            listOf(2L),
            MigrationSnapshots.query(connection, "SELECT workoutId FROM workout_source_links") { it.getLong(1) }
        )
    }
}
