package com.competra.local.database

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.sql.Connection
import java.sql.DriverManager

/** Миграция 67 → 68 (сезон и блоки, этап 3а) на снимке версии 67: таблицы с индексами Room, прежние данные целы. */
class Migration67To68Test {

    private lateinit var connection: Connection

    @Before
    fun setUp() {
        connection = DriverManager.getConnection("jdbc:sqlite::memory:")
        MigrationSnapshots.createV67(connection)
        MigrationSnapshots.execute(
            connection,
            listOf(
                "INSERT INTO planned_sessions (id, plannedDate, sportType, workoutType, trainingKind, sortOrder, isSynced, " +
                    "lastModified, isDeleted, racePriority) VALUES (1, '2027-06-14', 'ORIENTEERING', 'RACE', 'REGULAR', 0, 1, 10, 0, 'A')"
            )
        )
    }

    @After
    fun tearDown() = connection.close()

    @Test
    fun `seasons and training blocks tables are created`() {
        MigrationSnapshots.execute(connection, MIGRATION_67_68_SQL)

        assertEquals(
            listOf(
                "id", "remoteId", "title", "startDate", "endDate", "goal", "isSynced", "lastModified", "isDeleted",
                "serverUpdatedAt", "syncError"
            ),
            MigrationSnapshots.query(connection, "PRAGMA table_info(seasons)") { it.getString("name") }
        )
        assertEquals(
            listOf(
                "id", "remoteId", "seasonId", "startDate", "endDate", "phase", "title", "targetWeeklyDurationSeconds",
                "targetZoneShare", "notes", "isSynced", "lastModified", "isDeleted", "serverUpdatedAt", "syncError"
            ),
            MigrationSnapshots.query(connection, "PRAGMA table_info(training_blocks)") { it.getString("name") }
        )
        val indices = MigrationSnapshots.query(
            connection,
            "SELECT name FROM sqlite_master WHERE type = 'index'"
        ) { it.getString(1) }
        assertTrue(
            indices.containsAll(
                listOf(
                    "idx_seasons_unsynced",
                    "idx_seasons_remote",
                    "idx_training_blocks_unsynced",
                    "idx_training_blocks_remote",
                    "idx_training_blocks_start"
                )
            )
        )
        MigrationSnapshots.execute(
            connection,
            listOf(
                "INSERT INTO seasons (title, startDate, endDate, isSynced, lastModified, isDeleted) VALUES ('Сезон 2027', '2026-11-01', '2027-10-31', 0, 1, 0)",
                "INSERT INTO training_blocks (seasonId, startDate, endDate, phase, targetZoneShare, isSynced, lastModified, isDeleted) " +
                    "VALUES (1, '2026-11-02', '2026-11-29', 'BASE', '80,10,5,3,2', 0, 1, 0)"
            )
        )
        assertEquals(
            listOf("BASE"),
            MigrationSnapshots.query(
                connection,
                "SELECT phase FROM training_blocks WHERE seasonId = 1"
            ) { it.getString(1) }
        )
        assertEquals(
            listOf("A"),
            MigrationSnapshots.query(connection, "SELECT racePriority FROM planned_sessions") { it.getString(1) }
        )
    }
}
