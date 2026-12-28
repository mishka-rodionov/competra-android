package com.competra.local.database

import java.sql.Connection
import java.sql.ResultSet

/**
 * Снимки схемы прошлых версий для тестов миграций на настоящем SQLite (sqlite-jdbc): каждая версия — предыдущая
 * плюс SQL её миграции, как у пользователя после обновления.
 */
internal object MigrationSnapshots {

    /** Таблица `workouts` версии 65 — как её создаёт Room для `WorkoutEntity` версии 65. */
    fun createV65(connection: Connection) = connection.createStatement().use { st ->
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
    }

    /** Версия 66: снимок 65 + [MIGRATION_65_66_SQL]. */
    fun createV66(connection: Connection) {
        createV65(connection)
        execute(connection, MIGRATION_65_66_SQL)
    }

    /** Версия 67: снимок 66 + [MIGRATION_66_67_SQL]. */
    fun createV67(connection: Connection) {
        createV66(connection)
        execute(connection, MIGRATION_66_67_SQL)
    }

    /** Версия 68: снимок 67 + [MIGRATION_67_68_SQL]. */
    fun createV68(connection: Connection) {
        createV67(connection)
        execute(connection, MIGRATION_67_68_SQL)
    }

    /** Версия 69: снимок 68 + [MIGRATION_68_69_SQL]. */
    fun createV69(connection: Connection) {
        createV68(connection)
        execute(connection, MIGRATION_68_69_SQL)
    }

    /** Версия 70: снимок 69 + [MIGRATION_69_70_SQL]. */
    fun createV70(connection: Connection) {
        createV69(connection)
        execute(connection, MIGRATION_69_70_SQL)
    }

    /** Версия 71: снимок 70 + [MIGRATION_70_71_SQL]. */
    fun createV71(connection: Connection) {
        createV70(connection)
        execute(connection, MIGRATION_70_71_SQL)
    }

    fun execute(connection: Connection, sql: List<String>) = connection.createStatement().use { st -> sql.forEach { st.execute(
        it
    ) } }

    fun <T> query(connection: Connection, sql: String, row: (ResultSet) -> T): List<T> =
        connection.createStatement().use { st ->
            st.executeQuery(sql).use { rs -> buildList { while (rs.next()) add(row(rs)) } }
        }
}
