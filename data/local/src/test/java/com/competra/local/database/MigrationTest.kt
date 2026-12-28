package com.competra.local.database

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.sql.Connection
import java.sql.DriverManager

/**
 * SQL миграции 65 → 66 на настоящем SQLite (sqlite-jdbc): снимок таблицы `workouts` версии 65 с
 * PLANNED-тренировками → [MIGRATION_65_66_SQL]. Схема снимка — как её создаёт Room для `WorkoutEntity`
 * версии 65.
 */
class MigrationTest {

    private lateinit var connection: Connection

    @Before
    fun setUp() {
        connection = DriverManager.getConnection("jdbc:sqlite::memory:")
        connection.createStatement().use { st ->
            st.execute(
                "CREATE TABLE workouts (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, remoteId INTEGER, " +
                    "sportType TEXT NOT NULL, status TEXT NOT NULL, scheduledDate INTEGER, startedAt INTEGER, " +
                    "durationSeconds INTEGER, distanceMeters INTEGER, elevationGainMeters INTEGER, notes TEXT, " +
                    "trackEncoded TEXT, hrEncoded TEXT, avgHeartRate INTEGER, maxHeartRate INTEGER, " +
                    "trainingKind TEXT NOT NULL DEFAULT 'REGULAR', trainingCourseId INTEGER, azimuthMode TEXT, " +
                    "corridorHalfWidthMeters INTEGER, medianGpsAccuracyMeters REAL, isSynced INTEGER NOT NULL, " +
                    "lastModified INTEGER NOT NULL, isDeleted INTEGER NOT NULL, serverUpdatedAt INTEGER, syncError TEXT)"
            )
            st.execute("CREATE INDEX idx_workouts_unsynced ON workouts (isSynced)")
            // 1 — выгруженная PLANNED, 2 — не выгруженная PLANNED, 3 — выполненная, 4 — уже удалённая PLANNED.
            st.execute(
                "INSERT INTO workouts (id, remoteId, sportType, status, scheduledDate, isSynced, lastModified, isDeleted) VALUES " +
                    "(1, 501, 'RUNNING', 'PLANNED', 1764763200000, 1, 10, 0), " +
                    "(2, NULL, 'CYCLING', 'PLANNED', 1764849600000, 0, 10, 0), " +
                    "(3, 503, 'RUNNING', 'COMPLETED', NULL, 1, 10, 0), " +
                    "(4, 504, 'SKIING', 'PLANNED', 1764936000000, 0, 10, 1)"
            )
        }
    }

    @After
    fun tearDown() = connection.close()

    @Test
    fun `planned workouts are marked deleted and unsynced, no planned sessions are created`() {
        migrate()

        val rows = query("SELECT id, isDeleted, isSynced, lastModified FROM workouts ORDER BY id") {
            listOf(it.getLong(1), it.getLong(2), it.getLong(3), it.getLong(4))
        }
        assertEquals(listOf(1L, 1L, 0L), rows[0].take(3))
        assertTrue("lastModified обновлён", rows[0][3] > 10L)
        assertEquals(listOf(2L, 1L, 0L), rows[1].take(3))
        assertEquals(listOf(3L, 0L, 1L, 10L), rows[2])
        assertEquals("уже удалённая не трогается", listOf(4L, 1L, 0L, 10L), rows[3])

        assertEquals(0, query("SELECT COUNT(*) FROM planned_sessions") { it.getInt(1) }.single())
    }

    @Test
    fun `new columns and the planned_sessions table exist with Room's indices`() {
        migrate()

        val workoutColumns = query("PRAGMA table_info(workouts)") { it.getString("name") }
        assertTrue(workoutColumns.containsAll(listOf("plannedSessionId", "workoutType", "rpe")))
        val sessionColumns = query("PRAGMA table_info(planned_sessions)") { it.getString("name") }
        assertEquals(
            listOf(
                "id", "remoteId", "plannedDate", "sportType", "workoutType", "trainingKind", "title", "description",
                "targetDurationSeconds", "targetDistanceMeters", "targetIntensityType", "targetIntensityValue",
                "trainingCourseId", "sortOrder", "isSynced", "lastModified", "isDeleted", "serverUpdatedAt", "syncError"
            ),
            sessionColumns
        )
        val indices = query("SELECT name FROM sqlite_master WHERE type = 'index'") { it.getString(1) }
        assertTrue(
            indices.containsAll(
                listOf(
                    "idx_planned_sessions_unsynced",
                    "idx_planned_sessions_remote",
                    "idx_planned_sessions_date",
                    "idx_workouts_planned_session"
                )
            )
        )
        connection.createStatement().use { st ->
            st.execute("UPDATE workouts SET plannedSessionId = 7, workoutType = 'EASY', rpe = 6 WHERE id = 3")
        }
        assertEquals(listOf(7L), query("SELECT plannedSessionId FROM workouts WHERE rpe = 6") { it.getLong(1) })
    }

    private fun migrate() = connection.createStatement().use { st -> MIGRATION_65_66_SQL.forEach { st.execute(it) } }

    private fun <T> query(sql: String, row: (java.sql.ResultSet) -> T): List<T> =
        connection.createStatement().use { st ->
            st.executeQuery(sql).use { rs ->
                buildList { while (rs.next()) add(row(rs)) }
            }
        }
}
