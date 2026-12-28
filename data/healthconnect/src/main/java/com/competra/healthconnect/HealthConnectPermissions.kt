package com.competra.healthconnect

import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.CyclingPedalingCadenceRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ElevationGainedRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.PowerRecord
import androidx.health.connect.client.records.StepsCadenceRecord
import com.competra.domain.models.diary.HealthConnectAccess

/**
 * Разрешения Health Connect (спека `watch-sync.md`, раздел 5.2). Тот же список объявлен в `app/src/main/AndroidManifest.xml`
 * и проходит декларацию в Play Console — меняешь здесь, поправь манифест и декларацию.
 */
object HealthConnectPermissions {

    val EXERCISE = HealthPermission.getReadPermission(ExerciseSessionRecord::class)
    /**
     * Маршруты всех тренировок без согласия на каждую (платформа Android 15+, `HealthPermissions.READ_EXERCISE_ROUTES`).
     * В `connect-client` 1.1.0 константы нет. Без него маршрут чужой тренировки — по согласию на сессию
     * (`ExerciseRouteRequestContract`, раздел 5.2).
     */
    const val ROUTES = "android.permission.health.READ_EXERCISE_ROUTES"
    val HEART_RATE = HealthPermission.getReadPermission(HeartRateRecord::class)
    val DISTANCE = HealthPermission.getReadPermission(DistanceRecord::class)
    val ELEVATION = HealthPermission.getReadPermission(ElevationGainedRecord::class)
    val STEPS_CADENCE = HealthPermission.getReadPermission(StepsCadenceRecord::class)
    val CYCLING_CADENCE = HealthPermission.getReadPermission(CyclingPedalingCadenceRecord::class)
    val POWER = HealthPermission.getReadPermission(PowerRecord::class)
    const val BACKGROUND = HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND
    const val HISTORY = HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY

    /** Запрос при подключении: тренировки, маршрут, пульс, дистанция и набор, каденс и мощность (необязательные). */
    val CONNECT: Set<String> = setOf(
        EXERCISE,
        ROUTES,
        HEART_RATE,
        DISTANCE,
        ELEVATION,
        STEPS_CADENCE,
        CYCLING_CADENCE,
        POWER
    )

    /** Выданные разрешения → доступ дневника. */
    fun accessOf(granted: Set<String>): Set<HealthConnectAccess> = buildSet {
        if (EXERCISE in granted) add(HealthConnectAccess.EXERCISE)
        if (ROUTES in granted) add(HealthConnectAccess.ROUTES)
        if (HEART_RATE in granted) add(HealthConnectAccess.HEART_RATE)
        if (DISTANCE in granted || ELEVATION in granted) add(HealthConnectAccess.DISTANCE)
        if (STEPS_CADENCE in granted || CYCLING_CADENCE in granted || POWER in granted) add(
                HealthConnectAccess.CADENCE_POWER
            )
        if (BACKGROUND in granted) add(HealthConnectAccess.BACKGROUND)
        if (HISTORY in granted) add(HealthConnectAccess.HISTORY)
    }
}
