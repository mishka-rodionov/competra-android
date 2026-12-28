package com.competra.local.database

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.sql.Connection
import java.sql.DriverManager

/** Миграция 71 → 72 (ручные зоны тренировки, этап 4е) на снимке версии 71. */
class Migration71To72Test {

    private lateinit var connection: Connection

    @Before
    fun setUp() {
        connection = DriverManager.getConnection("jdbc:sqlite::memory:")
        MigrationSnapshots.createV71(connection)
        MigrationSnapshots.execute(
            connection,
            listOf(
                "INSERT INTO workouts (id, remoteId, sportType, status, startedAt, durationSeconds, trainingKind, rpe, sourceApp, " +
                    "isSynced, lastModified, isDeleted) VALUES (1, 701, 'RUNNING', 'COMPLETED', 1781416800000, 2400, 'REGULAR', 4, " +
                    "'Garmin Connect', 1, 10, 0)"
            )
        )
    }

    @After
    fun tearDown() = connection.close()

    @Test
    fun `new column is null for existing workouts and accepts json`() {
        MigrationSnapshots.execute(connection, MIGRATION_71_72_SQL)

        val columns = MigrationSnapshots.query(connection, "PRAGMA table_info(workouts)") { it.getString("name") }
        assertTrue(columns.contains("manualZoneSeconds"))
        assertEquals(
            listOf("701|4|Garmin Connect|null"),
            MigrationSnapshots.query(connection, "SELECT remoteId, rpe, sourceApp, manualZoneSeconds FROM workouts") {
                "${it.getLong(1)}|${it.getInt(2)}|${it.getString(3)}|${it.getString(4)}"
            }
        )

        MigrationSnapshots.execute(
            connection,
            listOf("UPDATE workouts SET manualZoneSeconds = '[0,1800,600,0,0]' WHERE id = 1")
        )
        assertEquals(
            listOf("[0,1800,600,0,0]"),
            MigrationSnapshots.query(connection, "SELECT manualZoneSeconds FROM workouts") { it.getString(1) }
        )
    }
}
