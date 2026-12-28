package com.competra.healthconnect

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.aggregate.AggregateMetric
import androidx.health.connect.client.changes.UpsertionChange
import androidx.health.connect.client.records.CyclingPedalingCadenceRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ElevationGainedRecord
import androidx.health.connect.client.records.ExerciseRouteResult
import androidx.health.connect.client.records.ExerciseSegment
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.PowerRecord
import androidx.health.connect.client.records.StepsCadenceRecord
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ChangesTokenRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.competra.domain.diary.healthconnect.HcExerciseSession
import com.competra.domain.diary.healthconnect.HcHeartRateSample
import com.competra.domain.diary.healthconnect.HcInterval
import com.competra.domain.diary.healthconnect.HcLap
import com.competra.domain.diary.healthconnect.HcRoute
import com.competra.domain.diary.healthconnect.HcRoutePoint
import com.competra.domain.diary.healthconnect.HcSessionData
import com.competra.domain.models.diary.HealthConnectAccess
import com.competra.domain.models.diary.HealthConnectAvailability
import com.competra.domain.repository.diary.HcChanges
import com.competra.domain.repository.diary.HealthConnectSource
import java.time.Instant

/**
 * Включён ли Health Connect в этой сборке: во флейворе `huawei` его нет (спека `watch-sync.md`, раздел 5.1) — блок на
 * экране «Часы и сервисы» скрыт. Задаёт `:app` по флейвору.
 */
data class HealthConnectConfig(val isEnabled: Boolean)

/**
 * [HealthConnectSource] на `androidx.health.connect:connect-client`. Читает сессии тренировок и к каждой — пульс,
 * суммы дистанции и набора, средние каденса и мощности **того же источника** в интервале сессии; записи Competra
 * пропускаются. Чтение без нужного разрешения не падает: соответствующих данных просто нет.
 */
class HealthConnectSourceImpl(
    private val context: Context,
    private val config: HealthConnectConfig
) : HealthConnectSource {

    private val client: HealthConnectClient by lazy { HealthConnectClient.getOrCreate(context) }

    override suspend fun availability(): HealthConnectAvailability {
        if (!config.isEnabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return HealthConnectAvailability.UNSUPPORTED
        return when (HealthConnectClient.getSdkStatus(context, PROVIDER_PACKAGE)) {
            HealthConnectClient.SDK_AVAILABLE -> HealthConnectAvailability.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthConnectAvailability.NEEDS_INSTALL
            else -> HealthConnectAvailability.UNSUPPORTED
        }
    }

    override suspend fun grantedAccess(): Set<HealthConnectAccess> {
        if (availability() != HealthConnectAvailability.AVAILABLE) return emptySet()
        return HealthConnectPermissions.accessOf(grantedPermissions())
    }

    private suspend fun grantedPermissions(): Set<String> =
        runCatching { client.permissionController.getGrantedPermissions() }.getOrDefault(emptySet())

    override suspend fun isBackgroundReadSupported(): Boolean = isFeatureAvailable(
        HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_IN_BACKGROUND
    )

    override suspend fun isHistoryReadSupported(): Boolean = isFeatureAvailable(
        HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_HISTORY
    )

    private suspend fun isFeatureAvailable(feature: Int): Boolean {
        if (availability() != HealthConnectAvailability.AVAILABLE) return false
        return runCatching { client.features.getFeatureStatus(feature) == HealthConnectFeatures.FEATURE_STATUS_AVAILABLE }
            .getOrDefault(false)
    }

    override suspend fun changesToken(): String =
        client.getChangesToken(ChangesTokenRequest(recordTypes = setOf(ExerciseSessionRecord::class)))

    override suspend fun readSessions(fromMs: Long, toMs: Long): List<HcSessionData> {
        val granted = grantedPermissions()
        val sessions = mutableListOf<ExerciseSessionRecord>()
        var pageToken: String? = null
        do {
            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = ExerciseSessionRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(Instant.ofEpochMilli(fromMs), Instant.ofEpochMilli(toMs)),
                    pageToken = pageToken
                )
            )
            sessions += response.records
            pageToken = response.pageToken
        } while (pageToken != null)
        return sessions.filter { !it.isOwn() }.map { it.toData(granted) }
    }

    override suspend fun readChanges(token: String): HcChanges {
        val granted = grantedPermissions()
        val upserted = linkedMapOf<String, ExerciseSessionRecord>()
        var current = token
        while (true) {
            val response = client.getChanges(current)
            if (response.changesTokenExpired) return HcChanges(emptyList(), null, isTokenExpired = true)
            response.changes.forEach { change ->
                val record = (change as? UpsertionChange)?.record as? ExerciseSessionRecord ?: return@forEach
                if (!record.isOwn()) upserted[record.metadata.id] = record
            }
            current = response.nextChangesToken
            if (!response.hasMore) break
        }
        return HcChanges(upserted.values.map { it.toData(granted) }, current, isTokenExpired = false)
    }

    override suspend fun readSession(id: String): HcSessionData? {
        val record = runCatching { client.readRecord(ExerciseSessionRecord::class, id).record }.getOrNull() ?: return null
        return record.takeIf { !it.isOwn() }?.toData(grantedPermissions())
    }

    override fun deviceLabel(): String {
        val manufacturer = Build.MANUFACTURER.orEmpty().replaceFirstChar { it.uppercase() }
        val model = Build.MODEL.orEmpty()
        return if (model.startsWith(manufacturer, ignoreCase = true)) model else "$manufacturer $model".trim()
    }

    /** Свои записи не читаем (на случай будущей записи в Health Connect, открытый вопрос 4). */
    private fun ExerciseSessionRecord.isOwn(): Boolean = metadata.dataOrigin.packageName == context.packageName

    private suspend fun ExerciseSessionRecord.toData(granted: Set<String>): HcSessionData {
        val origin = metadata.dataOrigin
        val range = TimeRangeFilter.between(startTime, endTime)
        val aggregates = aggregates(granted, range, origin)
        return HcSessionData(
            session = HcExerciseSession(
                id = metadata.id,
                packageName = origin.packageName,
                exerciseType = HealthConnectExerciseTypes.keyOf(exerciseType),
                title = title,
                notes = notes,
                startMs = startTime.toEpochMilli(),
                endMs = endTime.toEpochMilli(),
                pauses = segments
                    .filter { it.segmentType == ExerciseSegment.EXERCISE_SEGMENT_TYPE_PAUSE || it.segmentType == ExerciseSegment.EXERCISE_SEGMENT_TYPE_REST }
                    .map { HcInterval(it.startTime.toEpochMilli(), it.endTime.toEpochMilli()) },
                laps = laps.map { HcLap(it.startTime.toEpochMilli(), it.endTime.toEpochMilli(), it.length?.inMeters) },
                route = when (val result = exerciseRouteResult) {
                    is ExerciseRouteResult.Data -> HcRoute.Points(
                        result.exerciseRoute.route.map {
                            HcRoutePoint(it.time.toEpochMilli(), it.latitude, it.longitude, it.altitude?.inMeters)
                        }
                    )
                    is ExerciseRouteResult.ConsentRequired -> HcRoute.ConsentRequired
                    else -> HcRoute.None
                }
            ),
            heartRate = if (HealthConnectPermissions.HEART_RATE in granted) heartRate(range, origin) else emptyList(),
            distanceMeters = aggregates.distance,
            elevationGainMeters = aggregates.elevation,
            stepsCadence = aggregates.stepsCadence,
            cyclingCadence = aggregates.cyclingCadence,
            powerWatts = aggregates.power,
            appLabel = appLabel(origin.packageName)
        )
    }

    private suspend fun heartRate(range: TimeRangeFilter, origin: DataOrigin): List<HcHeartRateSample> {
        val samples = mutableListOf<HcHeartRateSample>()
        var pageToken: String? = null
        do {
            val response = runCatching {
                client.readRecords(
                    ReadRecordsRequest(
                        recordType = HeartRateRecord::class,
                        timeRangeFilter = range,
                        dataOriginFilter = setOf(origin),
                        pageToken = pageToken
                    )
                )
            }.getOrNull() ?: break
            response.records.forEach { record ->
                record.samples.forEach { samples += HcHeartRateSample(it.time.toEpochMilli(), it.beatsPerMinute.toInt(), origin.packageName) }
            }
            pageToken = response.pageToken
        } while (pageToken != null)
        return samples
    }

    private class Aggregates(
        val distance: Double?,
        val elevation: Double?,
        val stepsCadence: Double?,
        val cyclingCadence: Double?,
        val power: Double?
    )

    /** Суммы и средние того же источника; только по выданным разрешениям (иначе Health Connect отказал бы во всём запросе). */
    private suspend fun aggregates(granted: Set<String>, range: TimeRangeFilter, origin: DataOrigin): Aggregates {
        val metrics = buildSet<AggregateMetric<*>> {
            if (HealthConnectPermissions.DISTANCE in granted) add(DistanceRecord.DISTANCE_TOTAL)
            if (HealthConnectPermissions.ELEVATION in granted) add(ElevationGainedRecord.ELEVATION_GAINED_TOTAL)
            if (HealthConnectPermissions.STEPS_CADENCE in granted) add(StepsCadenceRecord.RATE_AVG)
            if (HealthConnectPermissions.CYCLING_CADENCE in granted) add(CyclingPedalingCadenceRecord.RPM_AVG)
            if (HealthConnectPermissions.POWER in granted) add(PowerRecord.POWER_AVG)
        }
        if (metrics.isEmpty()) return Aggregates(null, null, null, null, null)
        val result = runCatching {
            client.aggregate(AggregateRequest(metrics = metrics, timeRangeFilter = range, dataOriginFilter = setOf(origin)))
        }.getOrNull() ?: return Aggregates(null, null, null, null, null)
        return Aggregates(
            distance = result[DistanceRecord.DISTANCE_TOTAL]?.inMeters,
            elevation = result[ElevationGainedRecord.ELEVATION_GAINED_TOTAL]?.inMeters,
            stepsCadence = result[StepsCadenceRecord.RATE_AVG],
            cyclingCadence = result[CyclingPedalingCadenceRecord.RPM_AVG],
            power = result[PowerRecord.POWER_AVG]?.inWatts
        )
    }

    /** Название приложения из системы; не видно (пакетная видимость) — `null`, тогда покажем пакет или известное имя. */
    private fun appLabel(packageName: String): String? = runCatching {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(packageName, PackageManager.GET_META_DATA)).toString()
    }.getOrNull()

    companion object {
        /** Пакет Health Connect на Android 9–13. */
        const val PROVIDER_PACKAGE = "com.google.android.apps.healthdata"
    }
}
