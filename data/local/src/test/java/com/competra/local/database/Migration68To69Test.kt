package com.competra.local.database

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.sql.Connection
import java.sql.DriverManager

/** Миграция 68 → 69 (пропуски и шаблоны недели, этап 3г–3д) на снимке версии 68. */
class Migration68To69Test {

    private lateinit var connection: Connection

    @Before
    fun setUp() {
        connection = DriverManager.getConnection("jdbc:sqlite::memory:")
        MigrationSnapshots.createV68(connection)
        MigrationSnapshots.execute(
            connection,
            listOf(
                "INSERT INTO planned_sessions (id, remoteId, plannedDate, sportType, workoutType, trainingKind, sortOrder, isSynced, " +
                    "lastModified, isDeleted) VALUES (1, 601, '2026-12-03', 'RUNNING', 'EASY', 'REGULAR', 0, 1, 10, 0)",
                "INSERT INTO seasons (title, startDate, endDate, isSynced, lastModified, isDeleted) VALUES ('Сезон 2027', '2026-11-01', '2027-10-31', 1, 1, 0)"
            )
        )
    }

    @After
    fun tearDown() = connection.close()

    @Test
    fun `skip columns and plan templates table are added, data is kept`() {
        MigrationSnapshots.execute(connection, MIGRATION_68_69_SQL)

        val planColumns = MigrationSnapshots.query(
            connection,
            "PRAGMA table_info(planned_sessions)"
        ) { it.getString("name") }
        assertTrue(planColumns.containsAll(listOf("skipReason", "skipNote")))
        assertEquals(
            listOf("id", "remoteId", "title", "sessionsJson", "isSynced", "lastModified", "isDeleted", "serverUpdatedAt", "syncError"),
            MigrationSnapshots.query(connection, "PRAGMA table_info(plan_templates)") { it.getString("name") }
        )
        val indices = MigrationSnapshots.query(
            connection,
            "SELECT name FROM sqlite_master WHERE type = 'index'"
        ) { it.getString(1) }
        assertTrue(indices.containsAll(listOf("idx_plan_templates_unsynced", "idx_plan_templates_remote")))

        assertEquals(listOf<Any?>(
            601L,
            null
        ), MigrationSnapshots.query(connection, "SELECT remoteId, skipReason FROM planned_sessions") {
            listOf(it.getLong(1), it.getString(2))
        }.single())
        assertEquals(1, MigrationSnapshots.query(connection, "SELECT COUNT(*) FROM seasons") { it.getInt(1) }.single())
    }
}
