package com.competra.local.database

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.sql.Connection
import java.sql.DriverManager

/** Миграция 66 → 67 (старты в плане, этап 3в) на снимке версии 66: новые колонки, данные целы. */
class Migration66To67Test {

    private lateinit var connection: Connection

    @Before
    fun setUp() {
        connection = DriverManager.getConnection("jdbc:sqlite::memory:")
        MigrationSnapshots.createV66(connection)
        MigrationSnapshots.execute(
            connection,
            listOf(
                "INSERT INTO workouts (id, remoteId, sportType, status, startedAt, isSynced, lastModified, isDeleted, rpe, plannedSessionId) " +
                    "VALUES (1, 501, 'ORIENTEERING', 'COMPLETED', 1764763200000, 1, 10, 0, 7, 3)",
                "INSERT INTO planned_sessions (id, remoteId, plannedDate, sportType, workoutType, trainingKind, sortOrder, " +
                    "isSynced, lastModified, isDeleted) VALUES (3, 601, '2026-12-03', 'ORIENTEERING', 'RACE', 'REGULAR', 0, 1, 10, 0)"
            )
        )
    }

    @After
    fun tearDown() = connection.close()

    @Test
    fun `race columns are added and existing rows keep their data`() {
        MigrationSnapshots.execute(connection, MIGRATION_66_67_SQL)

        val workoutColumns = MigrationSnapshots.query(
            connection,
            "PRAGMA table_info(workouts)"
        ) { it.getString("name") }
        assertTrue(workoutColumns.containsAll(listOf("source", "externalId", "sourceCompetitionId")))
        val planColumns = MigrationSnapshots.query(
            connection,
            "PRAGMA table_info(planned_sessions)"
        ) { it.getString("name") }
        assertTrue(planColumns.containsAll(listOf("racePriority", "sourceCompetitionId", "sourceDay")))

        assertEquals(
            listOf(listOf<Any?>(501L, 7L, 3L, null, 1L)),
            MigrationSnapshots.query(
                connection,
                "SELECT remoteId, rpe, plannedSessionId, source, isSynced FROM workouts"
            ) {
                listOf(it.getLong(1), it.getLong(2), it.getLong(3), it.getString(4), it.getLong(5))
            }
        )
        MigrationSnapshots.execute(
            connection,
            listOf(
                "UPDATE planned_sessions SET racePriority = 'A', sourceCompetitionId = 'c-1', sourceDay = 0 WHERE id = 3"
            )
        )
        assertEquals(
            listOf("A"),
            MigrationSnapshots.query(
                connection,
                "SELECT racePriority FROM planned_sessions WHERE sourceCompetitionId = 'c-1'"
            ) { it.getString(1) }
        )
    }
}
