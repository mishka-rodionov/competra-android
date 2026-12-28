package com.competra.local.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Миграция с версии 27 на 28.
 * Добавляет поле startIntervalSeconds в таблицу orienteering_competitions.
 */
val MIGRATION_27_28 = object : Migration(27, 28) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE orienteering_competitions ADD COLUMN startIntervalSeconds INTEGER"
        )
    }
}

/**
 * Миграция с версии 32 на 33.
 * Добавляет поле imageUrl в таблицу orienteering_competitions.
 */
val MIGRATION_32_33 = object : Migration(32, 33) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE orienteering_competitions ADD COLUMN imageUrl TEXT"
        )
    }
}

/**
 * Миграция с версии 35 на 36.
 * Переименовывает колонку photo → avatarUrl в таблице users.
 */
val MIGRATION_35_36 = object : Migration(35, 36) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE users_new (
                id TEXT NOT NULL,
                firstName TEXT NOT NULL,
                lastName TEXT NOT NULL,
                middleName TEXT,
                birthDate INTEGER NOT NULL,
                gender TEXT NOT NULL,
                avatarUrl TEXT NOT NULL DEFAULT '',
                phoneNumber TEXT,
                email TEXT NOT NULL,
                qualification TEXT NOT NULL,
                PRIMARY KEY(id)
            )
        """.trimIndent())
        db.execSQL(
            "INSERT INTO users_new SELECT id, firstName, lastName, middleName, birthDate, gender, photo, phoneNumber, email, qualification FROM users"
        )
        db.execSQL("DROP TABLE users")
        db.execSQL("ALTER TABLE users_new RENAME TO users")
    }
}

/**
 * Миграция с версии 34 на 35.
 * Добавляет поле isDrawConducted в таблицу orienteering_competitions.
 */
val MIGRATION_34_35 = object : Migration(34, 35) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE orienteering_competitions ADD COLUMN isDrawConducted INTEGER NOT NULL DEFAULT 0"
        )
    }
}

/**
 * Миграция с версии 33 на 34.
 * Меняет тип participantId в orienteering_results с INTEGER на TEXT,
 * чтобы соответствовать String-типу PK в orienteering_participants.
 */
val MIGRATION_33_34 = object : Migration(33, 34) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS orienteering_results_new (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                competitionId INTEGER NOT NULL,
                groupId INTEGER NOT NULL,
                participantId TEXT NOT NULL,
                startTime INTEGER,
                finishTime INTEGER,
                totalTime INTEGER,
                rank INTEGER,
                status TEXT NOT NULL,
                penaltyTime INTEGER NOT NULL DEFAULT 0,
                splits TEXT,
                isEditable INTEGER NOT NULL DEFAULT 1,
                isEdited INTEGER NOT NULL DEFAULT 0,
                isSynced INTEGER NOT NULL DEFAULT 0,
                FOREIGN KEY(competitionId) REFERENCES orienteering_competitions(localCompetitionId) ON DELETE CASCADE,
                FOREIGN KEY(participantId) REFERENCES orienteering_participants(id) ON DELETE CASCADE
            )
        """.trimIndent())
        db.execSQL("""
            INSERT INTO orienteering_results_new
            SELECT id, competitionId, groupId, CAST(participantId AS TEXT),
                   startTime, finishTime, totalTime, rank, status,
                   penaltyTime, splits, isEditable, isEdited, isSynced
            FROM orienteering_results
        """.trimIndent())
        db.execSQL("DROP TABLE orienteering_results")
        db.execSQL("ALTER TABLE orienteering_results_new RENAME TO orienteering_results")
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS index_orienteering_results_competitionId ON orienteering_results(competitionId)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS index_orienteering_results_participantId ON orienteering_results(participantId)"
        )
    }
}

/**
 * Миграция с версии 36 на 37.
 * Доводит все синхронизируемые сущности до общего «sync trait»:
 * добавляет serverUpdatedAt и syncError всем, isDeleted/lastModified участникам и результатам,
 * remoteId результатам. Также добавляет индексы по isSynced для быстрой выборки несинхронизированных.
 *
 * Поле serverUpdatedAt в Competition (Embedded) и в orienteering_competitions добавляется
 * без префикса, т.к. Competition.kt не использует prefix в @Embedded.
 */
val MIGRATION_36_37 = object : Migration(36, 37) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // Competition (@Embedded в orienteering_competitions): serverUpdatedAt + syncError.
        // syncError было в data class Competition давно, но миграция для него не существовала —
        // добиваем ALTER TABLE сейчас. Если поле уже есть (на новых установках через Room
        // generated schema) — ловим SQLException и продолжаем.
        db.execSQL("ALTER TABLE orienteering_competitions ADD COLUMN serverUpdatedAt INTEGER")
        runCatching {
            db.execSQL("ALTER TABLE orienteering_competitions ADD COLUMN syncError TEXT")
        }

        // participant_groups
        db.execSQL("ALTER TABLE participant_groups ADD COLUMN serverUpdatedAt INTEGER")
        db.execSQL("ALTER TABLE participant_groups ADD COLUMN syncError TEXT")

        // distances
        db.execSQL("ALTER TABLE distances ADD COLUMN serverUpdatedAt INTEGER")
        db.execSQL("ALTER TABLE distances ADD COLUMN syncError TEXT")

        // organizers
        db.execSQL("ALTER TABLE organizers ADD COLUMN serverUpdatedAt INTEGER")
        db.execSQL("ALTER TABLE organizers ADD COLUMN syncError TEXT")

        // stages
        db.execSQL("ALTER TABLE stages ADD COLUMN serverUpdatedAt INTEGER")
        db.execSQL("ALTER TABLE stages ADD COLUMN syncError TEXT")

        // orienteering_participants — добавляем sync-поля
        db.execSQL("ALTER TABLE orienteering_participants ADD COLUMN isDeleted INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE orienteering_participants ADD COLUMN lastModified INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE orienteering_participants ADD COLUMN serverUpdatedAt INTEGER")
        db.execSQL("ALTER TABLE orienteering_participants ADD COLUMN syncError TEXT")

        // orienteering_results — добавляем sync-поля + remoteId
        db.execSQL("ALTER TABLE orienteering_results ADD COLUMN remoteId TEXT")
        db.execSQL("ALTER TABLE orienteering_results ADD COLUMN isDeleted INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE orienteering_results ADD COLUMN lastModified INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE orienteering_results ADD COLUMN serverUpdatedAt INTEGER")
        db.execSQL("ALTER TABLE orienteering_results ADD COLUMN syncError TEXT")

        // Индексы под быструю выборку незасинканных
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_competitions_unsynced ON orienteering_competitions(isSynced)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_groups_unsynced ON participant_groups(isSynced)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_distances_unsynced ON distances(isSynced)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_participants_unsynced ON orienteering_participants(isSynced)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_results_unsynced ON orienteering_results(isSynced)")
    }
}

val MIGRATION_37_38 = object : Migration(37, 38) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE distances ADD COLUMN finishControlPoint INTEGER")
    }
}

/**
 * Миграция с версии 38 на 39.
 * Добавляет колонку timeZoneId для соревнований — IANA-идентификатор часового пояса
 * (например, "Europe/Moscow"). Для существующих записей дефолт 'UTC', чтобы
 * текущая интерпретация (как-было до фичи) не менялась.
 */
val MIGRATION_38_39 = object : Migration(38, 39) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE orienteering_competitions ADD COLUMN timeZoneId TEXT NOT NULL DEFAULT 'UTC'")
    }
}

val MIGRATION_39_40 = object : Migration(39, 40) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE orienteering_competitions ADD COLUMN orient_server_updated_at INTEGER")
    }
}

val MIGRATION_40_41 = object : Migration(40, 41) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE orienteering_competitions ADD COLUMN resultsUrl TEXT")
    }
}

/**
 * Миграция с версии 42 на 43.
 * Добавляет поле isTest соревнования (встроено через @Embedded Competition,
 * без префикса) в таблицу orienteering_competitions. Тестовые соревнования
 * исключаются из публичной ленты на сервере, локально хранятся как обычные.
 */
val MIGRATION_42_43 = object : Migration(42, 43) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE orienteering_competitions ADD COLUMN isTest INTEGER NOT NULL DEFAULT 0")
    }
}

/**
 * Миграция с версии 44 на 45.
 * Добавляет таблицы тренировочного дневника: workouts (общие поля + sync-trait) и
 * специфичные для вида спорта детали (run_details/bike_details/ski_details, 1:1 по workoutId).
 */
val MIGRATION_44_45 = object : Migration(44, 45) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS workouts (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                remoteId INTEGER,
                sportType TEXT NOT NULL,
                status TEXT NOT NULL,
                scheduledDate INTEGER,
                startedAt INTEGER,
                durationSeconds INTEGER,
                distanceMeters INTEGER,
                elevationGainMeters INTEGER,
                notes TEXT,
                isSynced INTEGER NOT NULL DEFAULT 0,
                lastModified INTEGER NOT NULL,
                isDeleted INTEGER NOT NULL DEFAULT 0,
                serverUpdatedAt INTEGER,
                syncError TEXT
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_workouts_unsynced ON workouts(isSynced)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS run_details (
                workoutId INTEGER PRIMARY KEY NOT NULL,
                cadenceSpm INTEGER,
                FOREIGN KEY(workoutId) REFERENCES workouts(id) ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_run_details_workoutId ON run_details(workoutId)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS bike_details (
                workoutId INTEGER PRIMARY KEY NOT NULL,
                cadenceRpm INTEGER,
                powerWatts INTEGER,
                FOREIGN KEY(workoutId) REFERENCES workouts(id) ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_bike_details_workoutId ON bike_details(workoutId)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS ski_details (
                workoutId INTEGER PRIMARY KEY NOT NULL,
                style TEXT NOT NULL,
                FOREIGN KEY(workoutId) REFERENCES workouts(id) ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_ski_details_workoutId ON ski_details(workoutId)")
    }
}

/**
 * Миграция с версии 45 на 46.
 * Добавляет колонку trackEncoded для live GPS-трекинга — закодированный одной строкой трек
 * тренировки (см. `TrackCodec` в `:domain`). Статус тренировки `IN_PROGRESS` (новое значение
 * enum'а WorkoutStatus) не требует изменений схемы — колонка status и так TEXT.
 */
val MIGRATION_45_46 = object : Migration(45, 46) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE workouts ADD COLUMN trackEncoded TEXT")
    }
}

/**
 * Миграция с версии 46 на 47.
 * Добавляет поддержку формата "по выбору" (score-О): лимит времени, штраф за минуту опоздания
 * и порог сильного опоздания у группы участников; сумму баллов и штраф в очках у результата.
 */
val MIGRATION_46_47 = object : Migration(46, 47) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE participant_groups ADD COLUMN timeLimitMinutes INTEGER")
        db.execSQL("ALTER TABLE participant_groups ADD COLUMN scorePenaltyPerMinute INTEGER")
        db.execSQL("ALTER TABLE participant_groups ADD COLUMN maxLatenessMinutes INTEGER")
        db.execSQL("ALTER TABLE orienteering_results ADD COLUMN totalScore INTEGER")
        db.execSQL("ALTER TABLE orienteering_results ADD COLUMN scorePenalty INTEGER NOT NULL DEFAULT 0")
    }
}

/**
 * Миграция с версии 47 на 48.
 * Добавляет опциональный клуб-организатор соревнования (встроено через
 * @Embedded Competition, без префикса) в таблицу orienteering_competitions.
 */
val MIGRATION_47_48 = object : Migration(47, 48) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE orienteering_competitions ADD COLUMN organizingClubId TEXT")
    }
}

/**
 * Миграция с версии 48 на 49.
 * Добавляет номер стартового контрольного пункта (отдельная физическая старт-станция) —
 * используется при StartTimeMode.BY_START_STATION как источник реального времени старта участника,
 * по аналогии с уже существующим finishControlPoint.
 */
val MIGRATION_48_49 = object : Migration(48, 49) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE distances ADD COLUMN startControlPoint INTEGER")
    }
}

/**
 * Миграция с версии 49 на 50.
 * Контрольное время (КВ) для любого направления: КВ соревнования как умолчание для групп
 * (группа переопределяет его уже существующим timeLimitMinutes) и политика применения —
 * IGNORE / DISQUALIFY / SCORE_PENALTY.
 *
 * Существующим BY_CHOICE-стартам проставляем SCORE_PENALTY: их лимит времени со штрафом
 * очками работал и до появления политики.
 */
val MIGRATION_49_50 = object : Migration(49, 50) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE orienteering_competitions ADD COLUMN controlTimeMinutes INTEGER")
        db.execSQL(
            "ALTER TABLE orienteering_competitions ADD COLUMN overtimePolicy TEXT NOT NULL DEFAULT 'IGNORE'"
        )
        db.execSQL(
            "UPDATE orienteering_competitions SET overtimePolicy = 'SCORE_PENALTY' WHERE direction = 'BY_CHOICE'"
        )
    }
}

/**
 * Миграция с версии 50 на 51.
 * Геопривязанная карта дистанции (прикрепляется через веб, на Android только читается): адрес
 * растра и углы в WGS84. Верхний правый угол задаёт привязку по трём точкам для повёрнутых карт;
 * без него верхний левый и нижний правый — bbox «север вверх» (см. DistanceMap).
 */
val MIGRATION_50_51 = object : Migration(50, 51) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE distances ADD COLUMN mapUrl TEXT")
        db.execSQL("ALTER TABLE distances ADD COLUMN mapTopLeftLat REAL")
        db.execSQL("ALTER TABLE distances ADD COLUMN mapTopLeftLng REAL")
        db.execSQL("ALTER TABLE distances ADD COLUMN mapTopRightLat REAL")
        db.execSQL("ALTER TABLE distances ADD COLUMN mapTopRightLng REAL")
        db.execSQL("ALTER TABLE distances ADD COLUMN mapBottomRightLat REAL")
        db.execSQL("ALTER TABLE distances ADD COLUMN mapBottomRightLng REAL")
    }
}

/**
 * Миграция с версии 51 на 52.
 * Буфер онлайн-трекинга бегуна: локальная сессия и неотправленные точки. Переживает потерю сети,
 * убийство процесса и перезапуск телефона; точки удаляются после подтверждения сервером.
 */
val MIGRATION_51_52 = object : Migration(51, 52) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS live_track_runner_sessions (" +
                "sessionId TEXT NOT NULL PRIMARY KEY, competitionId TEXT NOT NULL, status TEXT NOT NULL, " +
                "closeReason TEXT, startedAt INTEGER NOT NULL, deadlineAt INTEGER NOT NULL, " +
                "uploadIntervalSec INTEGER NOT NULL, lastAckedBatchSeq INTEGER NOT NULL, inFlightBatchSeq INTEGER, " +
                "stopRequested INTEGER NOT NULL, stopDelivered INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS index_live_track_runner_sessions_competitionId " +
                "ON live_track_runner_sessions (competitionId)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS live_track_runner_points (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, sessionId TEXT NOT NULL, t INTEGER NOT NULL, " +
                "lat REAL NOT NULL, lon REAL NOT NULL, accuracy REAL, batchSeq INTEGER)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS index_live_track_runner_points_sessionId_batchSeq " +
                "ON live_track_runner_points (sessionId, batchSeq)"
        )
    }
}

/**
 * Миграция с версии 52 на 53.
 * Координаты старта и финиша дистанции (из IOF XML) — по ним считается длина первого перегона
 * (от старта до первого КП) и перегона на финиш, а значит и темп участника на них.
 */
val MIGRATION_52_53 = object : Migration(52, 53) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE distances ADD COLUMN startLatitude REAL")
        db.execSQL("ALTER TABLE distances ADD COLUMN startLongitude REAL")
        db.execSQL("ALTER TABLE distances ADD COLUMN finishLatitude REAL")
        db.execSQL("ALTER TABLE distances ADD COLUMN finishLongitude REAL")
    }
}

/**
 * Миграция с версии 53 на 54.
 * Формат «по выбору» с минимумом КП: режим итога у соревнования (по умолчанию — score-О, как у всех
 * существующих BY_CHOICE-стартов) и минимум КП у дистанции (null — все КП).
 */
val MIGRATION_53_54 = object : Migration(53, 54) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE orienteering_competitions ADD COLUMN byChoiceMode TEXT NOT NULL DEFAULT 'SCORE'")
        db.execSQL("ALTER TABLE distances ADD COLUMN minControlsCount INTEGER")
    }
}

/**
 * Миграция с версии 54 на 55.
 * Настройки командного зачёта соревнования (строкой «метод|N|области», см. CompetitionConverters);
 * null — зачёта нет. Сам зачёт не хранится — вычисляется из результатов.
 */
val MIGRATION_54_55 = object : Migration(54, 55) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE orienteering_competitions ADD COLUMN teamScoring TEXT")
    }
}

/**
 * Миграция с версии 55 на 56.
 * Своё N командного зачёта у группы (null — как у соревнования, см. TeamScoring).
 */
val MIGRATION_55_56 = object : Migration(55, 56) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE participant_groups ADD COLUMN teamCountedResults INTEGER")
    }
}

/**
 * Миграция с версии 56 на 57.
 * Режим и параметры проведённой жеребьёвки — по ним дозаявка подбирает свободную стартовую минуту.
 */
val MIGRATION_56_57 = object : Migration(56, 57) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE orienteering_competitions ADD COLUMN drawMode TEXT")
        db.execSQL("ALTER TABLE orienteering_competitions ADD COLUMN drawCorridors INTEGER")
        db.execSQL("ALTER TABLE orienteering_competitions ADD COLUMN drawGap INTEGER")
    }
}

/**
 * Миграция с версии 57 на 58.
 * Организатор (ФИО) соревнования — текстом, как на сервере (встроено через @Embedded Competition).
 */
val MIGRATION_57_58 = object : Migration(57, 58) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE orienteering_competitions ADD COLUMN organizerName TEXT")
    }
}

/**
 * Миграция с версии 58 на 59.
 * Онлайн-трек без сети: сессию создаёт телефон (isRegistered — сервер о ней знает, rejectMessage —
 * отказ сервера) и кэш соревнований пользователя для карточки «Сегодня старт».
 */
val MIGRATION_58_59 = object : Migration(58, 59) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE live_track_runner_sessions ADD COLUMN isRegistered INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE live_track_runner_sessions ADD COLUMN rejectMessage TEXT")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS my_starts (" +
                "competitionId TEXT NOT NULL, title TEXT NOT NULL, startDate INTEGER NOT NULL, endDate INTEGER, " +
                "timeZoneId TEXT NOT NULL, address TEXT, status TEXT NOT NULL, controlTimeMinutes INTEGER, " +
                "PRIMARY KEY(competitionId))"
        )
    }
}

/**
 * Миграция с версии 59 на 60.
 * «Регистрация на финише»: флаг соревнования, ручной статус и время считывания у результата,
 * локальная очередь неразобранных считываний чипов.
 */
val MIGRATION_59_60 = object : Migration(59, 60) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE orienteering_competitions ADD COLUMN isFinishRegistration INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE orienteering_results ADD COLUMN isStatusManual INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE orienteering_results ADD COLUMN readAt INTEGER")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS unassigned_chip_reads (" +
                "competitionId TEXT NOT NULL, chipNumber INTEGER NOT NULL, readAt INTEGER NOT NULL, " +
                "clearTime INTEGER NOT NULL, splits TEXT NOT NULL, " +
                "PRIMARY KEY(competitionId, chipNumber), " +
                "FOREIGN KEY(competitionId) REFERENCES orienteering_competitions(competitionId) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE)"
        )
    }
}

/**
 * Миграция с версии 60 на 61.
 * Участник вне конкурса (ВК): результат без места, не идёт в командный зачёт и рейтинг.
 */
val MIGRATION_60_61 = object : Migration(60, 61) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE orienteering_participants ADD COLUMN isOutOfCompetition INTEGER NOT NULL DEFAULT 0")
    }
}

/**
 * Миграция с версии 61 на 62.
 * Формат на дистанции: своё направление и режим «по выбору» у дистанции (null — как у соревнования)
 * и две политики КВ соревнования — по времени (прежняя колонка `overtimePolicy`) и по баллам.
 * У score-О соревнований прежняя политика относилась к баллам — переносим её в новую колонку.
 */
val MIGRATION_61_62 = object : Migration(61, 62) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE distances ADD COLUMN direction TEXT")
        db.execSQL("ALTER TABLE distances ADD COLUMN byChoiceMode TEXT")
        db.execSQL(
            "ALTER TABLE orienteering_competitions ADD COLUMN scoreOvertimePolicy TEXT NOT NULL DEFAULT 'SCORE_PENALTY'"
        )
        db.execSQL(
            "UPDATE orienteering_competitions SET scoreOvertimePolicy = overtimePolicy, overtimePolicy = 'IGNORE' " +
                "WHERE direction = 'BY_CHOICE' AND byChoiceMode = 'SCORE'"
        )
        db.execSQL(
            "UPDATE orienteering_competitions SET overtimePolicy = 'IGNORE' WHERE overtimePolicy = 'SCORE_PENALTY'"
        )
    }
}

/**
 * Миграция с версии 62 на 63.
 * Пульсометр в «Дневнике тренировок»: пульс тренировки (строка HeartRateCodec + средний/максимальный),
 * сохранённые датчики (список — под будущие типы датчиков) и ЧСС макс/покоя в локальной копии профиля.
 */
val MIGRATION_62_63 = object : Migration(62, 63) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE workouts ADD COLUMN hrEncoded TEXT")
        db.execSQL("ALTER TABLE workouts ADD COLUMN avgHeartRate INTEGER")
        db.execSQL("ALTER TABLE workouts ADD COLUMN maxHeartRate INTEGER")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS paired_sensors (" +
                "address TEXT NOT NULL, type TEXT NOT NULL, name TEXT NOT NULL, manufacturer TEXT, " +
                "batteryPercent INTEGER, pairedAt INTEGER NOT NULL, PRIMARY KEY(address))"
        )
        db.execSQL("ALTER TABLE users ADD COLUMN maxHeartRate INTEGER")
        db.execSQL("ALTER TABLE users ADD COLUMN restingHeartRate INTEGER")
    }
}

/**
 * Миграция с версии 63 на 64.
 * Тренировка азимута в «Дневнике»: тренировочные дистанции, итоги перегонов и поля азимутной
 * тренировки у workouts (вид, дистанция, режим, коридор, медиана точности GPS).
 */
val MIGRATION_63_64 = object : Migration(63, 64) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE workouts ADD COLUMN trainingKind TEXT NOT NULL DEFAULT 'REGULAR'")
        db.execSQL("ALTER TABLE workouts ADD COLUMN trainingCourseId INTEGER")
        db.execSQL("ALTER TABLE workouts ADD COLUMN azimuthMode TEXT")
        db.execSQL("ALTER TABLE workouts ADD COLUMN corridorHalfWidthMeters INTEGER")
        db.execSQL("ALTER TABLE workouts ADD COLUMN medianGpsAccuracyMeters REAL")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS training_courses (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, remoteId INTEGER, name TEXT NOT NULL, " +
                "pointsJson TEXT NOT NULL, mapUrl TEXT, mapTopLeftLat REAL, mapTopLeftLng REAL, " +
                "mapTopRightLat REAL, mapTopRightLng REAL, mapBottomRightLat REAL, mapBottomRightLng REAL, " +
                "mapFilePath TEXT, source TEXT NOT NULL, sourceDistanceRemoteId INTEGER, " +
                "isSynced INTEGER NOT NULL, lastModified INTEGER NOT NULL, isDeleted INTEGER NOT NULL, " +
                "serverUpdatedAt INTEGER, syncError TEXT)"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_training_courses_unsynced ON training_courses (isSynced)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_training_courses_remote ON training_courses (remoteId)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS azimuth_leg_results (" +
                "workoutId INTEGER NOT NULL, legIndex INTEGER NOT NULL, fromLabel TEXT NOT NULL, toLabel TEXT NOT NULL, " +
                "lengthMeters INTEGER NOT NULL, durationSeconds INTEGER, maxDeviationMeters INTEGER, " +
                "meanDeviationMeters INTEGER, rmsDeviationMeters INTEGER, finishMissMeters INTEGER, " +
                "angularErrorDeg REAL, outOfCorridorSeconds INTEGER, searchSeconds INTEGER, " +
                "isSkipped INTEGER NOT NULL, hasPoorGps INTEGER NOT NULL, startOffsetSeconds INTEGER, " +
                "endOffsetSeconds INTEGER, PRIMARY KEY(workoutId, legIndex), " +
                "FOREIGN KEY(workoutId) REFERENCES workouts(id) ON UPDATE NO ACTION ON DELETE CASCADE)"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS index_azimuth_leg_results_workoutId ON azimuth_leg_results (workoutId)")
    }
}

/**
 * Миграция 64 → 65: вид спорта «Спортивное ориентирование». Азимутные тренировки, записанные бегом
 * или лыжами, переводятся в `ORIENTEERING`. Флаг синка не трогаем: сервер переводит их так же сам.
 */
val MIGRATION_64_65 = object : Migration(64, 65) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("UPDATE workouts SET sportType = 'ORIENTEERING' WHERE trainingKind = 'AZIMUTH'")
    }
}

/**
 * Миграция 65 → 66: план и факт в «Дневнике» (`docs/specs/training-plan.md`, этап 2). Плановые тренировки —
 * отдельная таблица `planned_sessions`; у тренировки — ссылка на плановую, тип тренировки и RPE.
 *
 * Свои `PLANNED`-тренировки телефон помечает удалёнными и к выгрузке (`isDeleted = 1`, `isSynced = 0`), а не
 * переводит в плановые: перевод делает только сервер (решение 3 раздела 12), плановые приходят синком.
 * Не выгруженные на сервер `PLANNED` при этом теряются — сознательно.
 *
 * SQL вынесен в [MIGRATION_65_66_SQL], чтобы его проверял JVM-тест на настоящем SQLite (`MigrationTest`).
 */
val MIGRATION_65_66 = object : Migration(65, 66) {
    override fun migrate(db: SupportSQLiteDatabase) {
        MIGRATION_65_66_SQL.forEach { db.execSQL(it) }
    }
}

/** Команды миграции [MIGRATION_65_66] по порядку. */
val MIGRATION_65_66_SQL: List<String> = listOf(
    "CREATE TABLE IF NOT EXISTS planned_sessions (" +
        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, remoteId INTEGER, plannedDate TEXT NOT NULL, " +
        "sportType TEXT NOT NULL, workoutType TEXT NOT NULL, trainingKind TEXT NOT NULL, title TEXT, " +
        "description TEXT, targetDurationSeconds INTEGER, targetDistanceMeters INTEGER, " +
        "targetIntensityType TEXT, targetIntensityValue INTEGER, trainingCourseId INTEGER, " +
        "sortOrder INTEGER NOT NULL, isSynced INTEGER NOT NULL, lastModified INTEGER NOT NULL, " +
        "isDeleted INTEGER NOT NULL, serverUpdatedAt INTEGER, syncError TEXT)",
    "CREATE INDEX IF NOT EXISTS idx_planned_sessions_unsynced ON planned_sessions (isSynced)",
    "CREATE INDEX IF NOT EXISTS idx_planned_sessions_remote ON planned_sessions (remoteId)",
    "CREATE INDEX IF NOT EXISTS idx_planned_sessions_date ON planned_sessions (plannedDate)",
    "ALTER TABLE workouts ADD COLUMN plannedSessionId INTEGER",
    "ALTER TABLE workouts ADD COLUMN workoutType TEXT",
    "ALTER TABLE workouts ADD COLUMN rpe INTEGER",
    "CREATE INDEX IF NOT EXISTS idx_workouts_planned_session ON workouts (plannedSessionId)",
    "UPDATE workouts SET isDeleted = 1, isSynced = 0, lastModified = CAST(strftime('%s', 'now') AS INTEGER) * 1000 " +
        "WHERE status = 'PLANNED' AND isDeleted = 0"
)

/**
 * Миграция 66 → 67: старты в плане (`docs/specs/training-plan-stages-3-4.md`, этап 3в). У плановой — приоритет
 * старта и соревнование Competra, из регистрации на которое её создал сервер; у тренировки — источник и внешний id
 * (тренировка-старт из результатов). Данные не меняются: новые поля приходят синком.
 */
val MIGRATION_66_67 = object : Migration(66, 67) {
    override fun migrate(db: SupportSQLiteDatabase) {
        MIGRATION_66_67_SQL.forEach { db.execSQL(it) }
    }
}

/** Команды миграции [MIGRATION_66_67] по порядку. */
val MIGRATION_66_67_SQL: List<String> = listOf(
    "ALTER TABLE planned_sessions ADD COLUMN racePriority TEXT",
    "ALTER TABLE planned_sessions ADD COLUMN sourceCompetitionId TEXT",
    "ALTER TABLE planned_sessions ADD COLUMN sourceDay INTEGER",
    "ALTER TABLE workouts ADD COLUMN source TEXT",
    "ALTER TABLE workouts ADD COLUMN externalId TEXT",
    "ALTER TABLE workouts ADD COLUMN sourceCompetitionId TEXT"
)

/**
 * Миграция 67 → 68: сезон и блоки плана (`docs/specs/training-plan-stages-3-4.md`, этап 3а) — таблицы `seasons` и
 * `training_blocks`. Данные приходят синком.
 */
val MIGRATION_67_68 = object : Migration(67, 68) {
    override fun migrate(db: SupportSQLiteDatabase) {
        MIGRATION_67_68_SQL.forEach { db.execSQL(it) }
    }
}

/** Команды миграции [MIGRATION_67_68] по порядку. */
val MIGRATION_67_68_SQL: List<String> = listOf(
    "CREATE TABLE IF NOT EXISTS seasons (" +
        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, remoteId INTEGER, title TEXT NOT NULL, startDate TEXT NOT NULL, " +
        "endDate TEXT NOT NULL, goal TEXT, isSynced INTEGER NOT NULL, lastModified INTEGER NOT NULL, " +
        "isDeleted INTEGER NOT NULL, serverUpdatedAt INTEGER, syncError TEXT)",
    "CREATE INDEX IF NOT EXISTS idx_seasons_unsynced ON seasons (isSynced)",
    "CREATE INDEX IF NOT EXISTS idx_seasons_remote ON seasons (remoteId)",
    "CREATE TABLE IF NOT EXISTS training_blocks (" +
        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, remoteId INTEGER, seasonId INTEGER, startDate TEXT NOT NULL, " +
        "endDate TEXT NOT NULL, phase TEXT NOT NULL, title TEXT, targetWeeklyDurationSeconds INTEGER, " +
        "targetZoneShare TEXT, notes TEXT, isSynced INTEGER NOT NULL, lastModified INTEGER NOT NULL, " +
        "isDeleted INTEGER NOT NULL, serverUpdatedAt INTEGER, syncError TEXT)",
    "CREATE INDEX IF NOT EXISTS idx_training_blocks_unsynced ON training_blocks (isSynced)",
    "CREATE INDEX IF NOT EXISTS idx_training_blocks_remote ON training_blocks (remoteId)",
    "CREATE INDEX IF NOT EXISTS idx_training_blocks_start ON training_blocks (startDate)"
)

/**
 * Миграция 68 → 69: пропуск с причиной и шаблоны недели (`docs/specs/training-plan-stages-3-4.md`, этап 3г–3д) —
 * колонки `skipReason` / `skipNote` у плановой и таблица `plan_templates`.
 */
val MIGRATION_68_69 = object : Migration(68, 69) {
    override fun migrate(db: SupportSQLiteDatabase) {
        MIGRATION_68_69_SQL.forEach { db.execSQL(it) }
    }
}

/** Команды миграции [MIGRATION_68_69] по порядку. */
val MIGRATION_68_69_SQL: List<String> = listOf(
    "ALTER TABLE planned_sessions ADD COLUMN skipReason TEXT",
    "ALTER TABLE planned_sessions ADD COLUMN skipNote TEXT",
    "CREATE TABLE IF NOT EXISTS plan_templates (" +
        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, remoteId INTEGER, title TEXT NOT NULL, sessionsJson TEXT NOT NULL, " +
        "isSynced INTEGER NOT NULL, lastModified INTEGER NOT NULL, isDeleted INTEGER NOT NULL, serverUpdatedAt INTEGER, syncError TEXT)",
    "CREATE INDEX IF NOT EXISTS idx_plan_templates_unsynced ON plan_templates (isSynced)",
    "CREATE INDEX IF NOT EXISTS idx_plan_templates_remote ON plan_templates (remoteId)"
)

/**
 * Миграция 69 → 70: круги тренировки (`docs/specs/training-plan-stages-3-4.md`, этап 4а, таблица `workout_laps`) —
 * приходят из импортированных файлов FIT / TCX, в этапе 4б — из шагов структуры.
 */
val MIGRATION_69_70 = object : Migration(69, 70) {
    override fun migrate(db: SupportSQLiteDatabase) {
        MIGRATION_69_70_SQL.forEach { db.execSQL(it) }
    }
}

/**
 * 70 → 71: синхронизация тренировок с часов (спека `watch-sync.md`, этап И1) — кто записал тренировку
 * (`workouts.sourceApp`), внешние id тренировок (`workout_source_links`, без внешнего ключа — см.
 * `WorkoutSourceLinkEntity`), надгробия удалённых записей с часов и черновики дублей тренировок телефона. Внешние id
 * тренировок-стартов переносятся в связи.
 */
val MIGRATION_70_71 = object : Migration(70, 71) {
    override fun migrate(db: SupportSQLiteDatabase) {
        MIGRATION_70_71_SQL.forEach { db.execSQL(it) }
    }
}

/** Команды миграции [MIGRATION_70_71] по порядку. */
val MIGRATION_70_71_SQL: List<String> = listOf(
    "ALTER TABLE workouts ADD COLUMN sourceApp TEXT",
    "CREATE TABLE IF NOT EXISTS workout_source_links (workoutId INTEGER NOT NULL, source TEXT NOT NULL, " +
        "externalId TEXT NOT NULL, PRIMARY KEY(source, externalId))",
    "CREATE INDEX IF NOT EXISTS index_workout_source_links_workoutId ON workout_source_links (workoutId)",
    "INSERT OR IGNORE INTO workout_source_links (workoutId, source, externalId) " +
        "SELECT id, source, externalId FROM workouts WHERE source IS NOT NULL AND externalId IS NOT NULL",
    "CREATE TABLE IF NOT EXISTS dismissed_device_records (source TEXT NOT NULL, externalId TEXT NOT NULL, " +
        "dismissedAt INTEGER NOT NULL, PRIMARY KEY(source, externalId))",
    "CREATE TABLE IF NOT EXISTS device_workout_drafts (source TEXT NOT NULL, externalId TEXT NOT NULL, " +
        "duplicateOfWorkoutId INTEGER NOT NULL, createdAt INTEGER NOT NULL, payload TEXT NOT NULL, PRIMARY KEY(source, externalId))",
    "CREATE INDEX IF NOT EXISTS index_device_workout_drafts_duplicateOfWorkoutId ON device_workout_drafts (duplicateOfWorkoutId)"
)

/**
 * 71 → 72: время по зонам вручную у тренировки без пульса (спека `training-plan-stages-3-4.md`, этап 4е, раздел 13.5) —
 * `workouts.manualZoneSeconds`, JSON из пяти секунд Z1..Z5; у существующих тренировок — NULL («не введены»).
 */
val MIGRATION_71_72 = object : Migration(71, 72) {
    override fun migrate(db: SupportSQLiteDatabase) {
        MIGRATION_71_72_SQL.forEach { db.execSQL(it) }
    }
}

/** Команды миграции [MIGRATION_71_72] по порядку. */
val MIGRATION_71_72_SQL: List<String> = listOf(
    "ALTER TABLE workouts ADD COLUMN manualZoneSeconds TEXT"
)

/** Команды миграции [MIGRATION_69_70] по порядку. */
val MIGRATION_69_70_SQL: List<String> = listOf(
    "CREATE TABLE IF NOT EXISTS workout_laps (" +
        "workoutId INTEGER NOT NULL, lapIndex INTEGER NOT NULL, stepIndex INTEGER, startOffsetSeconds INTEGER NOT NULL, " +
        "endOffsetSeconds INTEGER NOT NULL, distanceMeters INTEGER, avgHeartRate INTEGER, avgPaceSecPerKm INTEGER, " +
        "targetShare INTEGER, isManual INTEGER NOT NULL, PRIMARY KEY(workoutId, lapIndex), " +
        "FOREIGN KEY(workoutId) REFERENCES workouts(id) ON UPDATE NO ACTION ON DELETE CASCADE)",
    "CREATE INDEX IF NOT EXISTS index_workout_laps_workoutId ON workout_laps (workoutId)"
)

/**
 * 72 → 73: спортивный лабиринт и переиспользование чипов (`docs/specs/labyrinth.md`, `docs/specs/chip-reuse.md`) —
 * дисциплина, итог по заходам, политика ошибок и `chipReuse` у соревнования; заход, чип и время очистки чипа у
 * результата; таблицы заходов, сетки «группа × заход → дистанция» и привязок чипов.
 */
val MIGRATION_72_73 = object : Migration(72, 73) {
    override fun migrate(db: SupportSQLiteDatabase) {
        MIGRATION_72_73_SQL.forEach { db.execSQL(it) }
    }
}

/** Команды миграции [MIGRATION_72_73] по порядку. */
val MIGRATION_72_73_SQL: List<String> = listOf(
    "ALTER TABLE orienteering_competitions ADD COLUMN discipline TEXT NOT NULL DEFAULT 'CLASSIC'",
    "ALTER TABLE orienteering_competitions ADD COLUMN runsAggregation TEXT NOT NULL DEFAULT 'SUM'",
    "ALTER TABLE orienteering_competitions ADD COLUMN mispunchPolicy TEXT NOT NULL DEFAULT 'DISQUALIFY'",
    "ALTER TABLE orienteering_competitions ADD COLUMN mispunchPenaltySeconds INTEGER",
    "ALTER TABLE orienteering_competitions ADD COLUMN chipReuse INTEGER NOT NULL DEFAULT 0",
    "ALTER TABLE orienteering_results ADD COLUMN runId TEXT",
    "ALTER TABLE orienteering_results ADD COLUMN chipNumber INTEGER",
    "ALTER TABLE orienteering_results ADD COLUMN chipClearTime INTEGER",
    "CREATE TABLE IF NOT EXISTS competition_runs (id TEXT NOT NULL, competitionId TEXT NOT NULL, orderIndex INTEGER NOT NULL, " +
        "title TEXT NOT NULL, counted INTEGER NOT NULL DEFAULT 1, isDeleted INTEGER NOT NULL DEFAULT 0, " +
        "isSynced INTEGER NOT NULL DEFAULT 0, serverUpdatedAt INTEGER, PRIMARY KEY(id), " +
        "FOREIGN KEY(competitionId) REFERENCES orienteering_competitions(competitionId) ON UPDATE NO ACTION ON DELETE CASCADE)",
    "CREATE INDEX IF NOT EXISTS index_competition_runs_competitionId ON competition_runs (competitionId)",
    "CREATE TABLE IF NOT EXISTS run_group_distances (runId TEXT NOT NULL, groupId INTEGER NOT NULL, distanceId INTEGER NOT NULL, " +
        "competitionId TEXT NOT NULL, PRIMARY KEY(runId, groupId), " +
        "FOREIGN KEY(runId) REFERENCES competition_runs(id) ON UPDATE NO ACTION ON DELETE CASCADE)",
    "CREATE INDEX IF NOT EXISTS index_run_group_distances_competitionId ON run_group_distances (competitionId)",
    "CREATE TABLE IF NOT EXISTS chip_assignments (id TEXT NOT NULL, competitionId TEXT NOT NULL, chipNumber INTEGER NOT NULL, " +
        "participantId TEXT NOT NULL, runId TEXT, issuedAt INTEGER NOT NULL, issuedWhere TEXT NOT NULL, releasedAt INTEGER, " +
        "releaseReason TEXT, resultId TEXT, isSynced INTEGER NOT NULL DEFAULT 0, serverUpdatedAt INTEGER, PRIMARY KEY(id), " +
        "FOREIGN KEY(competitionId) REFERENCES orienteering_competitions(competitionId) ON UPDATE NO ACTION ON DELETE CASCADE)",
    "CREATE INDEX IF NOT EXISTS index_chip_assignments_competitionId_chipNumber ON chip_assignments (competitionId, chipNumber)"
)
