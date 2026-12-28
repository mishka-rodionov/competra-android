package com.competra.local.database

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.sql.Connection
import java.sql.DriverManager

/**
 * Миграция 72 → 73 (спортивный лабиринт и переиспользование чипов). Таблицы соревнований и результатов
 * версии 72 — в сокращённом виде: миграция только добавляет к ним колонки.
 */
class Migration72To73Test {

    private lateinit var connection: Connection

    @Before
    fun setUp() {
        connection = DriverManager.getConnection("jdbc:sqlite::memory:")
        MigrationSnapshots.execute(
            connection,
            listOf(
                "PRAGMA foreign_keys = ON",
                "CREATE TABLE orienteering_competitions (competitionId TEXT NOT NULL, title TEXT NOT NULL, " +
                    "isFinishRegistration INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(competitionId))",
                "CREATE TABLE orienteering_results (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, competitionId TEXT NOT NULL, " +
                    "participantId TEXT NOT NULL, status TEXT NOT NULL, readAt INTEGER)",
                "INSERT INTO orienteering_competitions (competitionId, title) VALUES ('c1', 'Классика')",
                "INSERT INTO orienteering_results (competitionId, participantId, status) VALUES ('c1', 'p1', 'FINISHED')"
            )
        )
    }

    @After
    fun tearDown() = connection.close()

    @Test
    fun `existing competitions stay classic and new tables accept runs, grid and chip assignments`() {
        MigrationSnapshots.execute(connection, MIGRATION_72_73_SQL)

        assertEquals(
            listOf("CLASSIC|SUM|DISQUALIFY|0|0"),
            MigrationSnapshots.query(
                connection,
                "SELECT discipline, runsAggregation, mispunchPolicy, IFNULL(mispunchPenaltySeconds, 0), chipReuse FROM orienteering_competitions"
            ) { "${it.getString(1)}|${it.getString(2)}|${it.getString(3)}|${it.getInt(4)}|${it.getInt(5)}" }
        )
        val resultColumns = MigrationSnapshots.query(
            connection,
            "PRAGMA table_info(orienteering_results)"
        ) { it.getString("name") }
        assertTrue(resultColumns.containsAll(listOf("runId", "chipNumber", "chipClearTime")))

        MigrationSnapshots.execute(
            connection,
            listOf(
                "INSERT INTO competition_runs (id, competitionId, orderIndex, title) VALUES ('r1', 'c1', 1, 'Заход 1')",
                "INSERT INTO run_group_distances (runId, groupId, distanceId, competitionId) VALUES ('r1', 5, 7, 'c1')",
                "INSERT INTO chip_assignments (id, competitionId, chipNumber, participantId, runId, issuedAt, issuedWhere) " +
                    "VALUES ('a1', 'c1', 17, 'p1', 'r1', 1000, 'START')"
            )
        )
        assertEquals(
            listOf("1|0"),
            MigrationSnapshots.query(
                connection,
                "SELECT counted, isSynced FROM competition_runs"
            ) { "${it.getInt(1)}|${it.getInt(2)}" }
        )

        // Удаление захода удаляет его клетки сетки, удаление соревнования — привязки чипов.
        MigrationSnapshots.execute(connection, listOf("DELETE FROM competition_runs WHERE id = 'r1'"))
        assertEquals(
            listOf(0),
            MigrationSnapshots.query(connection, "SELECT COUNT(*) FROM run_group_distances") { it.getInt(1) }
        )
        MigrationSnapshots.execute(connection, listOf("DELETE FROM orienteering_competitions"))
        assertEquals(
            listOf(0),
            MigrationSnapshots.query(connection, "SELECT COUNT(*) FROM chip_assignments") { it.getInt(1) }
        )
    }
}
