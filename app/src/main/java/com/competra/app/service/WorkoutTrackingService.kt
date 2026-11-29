package com.competra.app.service

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Location
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.competra.analytics.AnalyticsEvent
import com.competra.analytics.AnalyticsTracker
import com.competra.app.R
import com.competra.core.sensors.BluetoothPermissions
import com.competra.core.sensors.SensorHub
import com.competra.core.tracking.GpsLocationSource
import com.competra.diary.data.interactors.WorkoutInteractor
import com.competra.diary.presentation.editor.toAnalytics
import com.competra.domain.diary.HeartRateCodec
import com.competra.domain.diary.HeartRateSampler
import com.competra.domain.diary.TrackCodec
import com.competra.domain.diary.TrackPoint
import com.competra.domain.models.sensors.PairedSensor
import com.competra.domain.models.sensors.SensorState
import com.competra.domain.models.sensors.SensorType
import com.competra.domain.models.sensors.SensorUnavailableReason
import com.competra.domain.repository.sensors.PairedSensorRepository
import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.Workout
import com.competra.domain.models.diary.WorkoutStatus
import com.competra.domain.models.diary.WorkoutWithDetails
import com.competra.domain.repository.diary.WorkoutLocalRepository
import com.competra.ui.WorkoutTrackingRepository
import com.competra.ui.WorkoutTrackingSnapshot
import com.competra.ui.WorkoutTrackingStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

/**
 * Foreground service live-трекинга тренировки. Пишет GPS-точки через
 * [android.location.LocationManager] (не Google Play Services — см. Context в плане: приложение
 * распространяется во флейворах gplay/rustore/huawei, на Huawei без HMS play-services ненадёжны).
 *
 * Точки чек-пойнтятся в Room каждые [CHECKPOINT_INTERVAL_MS] — если сервис убьёт система
 * посреди тренировки, теряются только последние секунды, а не весь трек.
 *
 * Если сохранён пульсометр и есть разрешение Bluetooth, сервис подключается к нему через
 * [SensorHub] (подключение не задерживает старт) и пишет пульс 1 раз в секунду тем же чек-пойнтом.
 * На паузе связь держится и пульс виден, но в запись не попадает. Тип foreground-сервиса —
 * `location`, с датчиком — `location|connectedDevice`.
 */
class WorkoutTrackingService : Service() {

    private val workoutInteractor: WorkoutInteractor by inject()
    private val localRepository: WorkoutLocalRepository by inject()
    private val trackingRepository: WorkoutTrackingRepository by inject()
    private val sensorHub: SensorHub by inject()
    private val pairedSensorRepository: PairedSensorRepository by inject()
    private val analytics: AnalyticsTracker by inject()

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private var workoutId: Long = 0L
    private var sportType: SportType = SportType.RUNNING
    private var startedAtMs: Long = 0L
    private var pausedAccumulatedMs: Long = 0L
    private var lastResumeMs: Long = 0L
    private var status: WorkoutTrackingStatus = WorkoutTrackingStatus.RUNNING

    private val points = mutableListOf<TrackPoint>()
    private var distanceMeters = 0.0
    private var elevationGainMeters = 0.0
    private var lastLocation: Location? = null
    private var lastLocationAtMs: Long = 0L
    private var lastCheckpointAtMs: Long = 0L
    private var tickerJob: Job? = null

    private var heartRateSampler = HeartRateSampler(0L)
    private var heartRateSensor: PairedSensor? = null
    private var sensorState: SensorState? = null
    private var lastHeartRateBpm: Int? = null
    private var lastHeartRateAtMs: Long = 0L
    private var wasSensorConnected = false
    private var sensorDisconnects = 0
    private var sensorJobs: List<Job> = emptyList()

    private data class SpeedSample(val distanceMeters: Double, val durationMs: Long)
    private val recentSpeedSamples = ArrayDeque<SpeedSample>()
    private var currentSpeedMps = 0.0

    private val gps: GpsLocationSource by inject()
    private val notificationManager by lazy { getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PAUSE -> pauseTracking()
            ACTION_RESUME -> resumeTracking()
            ACTION_STOP -> stopTracking(discard = intent.getBooleanExtra(EXTRA_DISCARD, false))
            else -> {
                val sport = intent?.getStringExtra(EXTRA_SPORT_TYPE)?.let { runCatching { SportType.valueOf(it) }.getOrNull() }
                startTracking(sport ?: SportType.RUNNING)
            }
        }
        return START_REDELIVER_INTENT
    }

    private fun startTracking(sport: SportType) {
        sportType = sport
        startedAtMs = System.currentTimeMillis()
        lastResumeMs = startedAtMs
        pausedAccumulatedMs = 0L
        status = WorkoutTrackingStatus.RUNNING
        points.clear()
        distanceMeters = 0.0
        elevationGainMeters = 0.0
        lastLocation = null
        lastLocationAtMs = 0L
        recentSpeedSamples.clear()
        currentSpeedMps = 0.0
        lastCheckpointAtMs = startedAtMs
        heartRateSampler = HeartRateSampler(startedAtMs)
        resetSensor()

        startForegroundWithTypes(withSensor = false)
        startHeartRateSensor()

        serviceScope.launch {
            val toSave = WorkoutWithDetails(
                workout = Workout(sportType = sportType, status = WorkoutStatus.IN_PROGRESS, startedAt = startedAtMs)
            )
            localRepository.saveWorkout(toSave, markUnsynced = false).onSuccess { saved ->
                workoutId = saved.workout.id
            }
        }

        requestLocationUpdates()
        pushSnapshot()
        startTicker()
    }

    /**
     * Секундный тикер времени — независим от GPS-фиксов, которые могут не приходить
     * (нет сигнала, стоим на месте до срабатывания minDistance) и раньше оставляли
     * "Время" на экране замороженным между фиксами.
     */
    private fun startForegroundWithTypes(withSensor: Boolean) {
        val types = if (withSensor) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION or ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
        } else {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(), types)
    }

    private fun resetSensor() {
        sensorJobs.forEach { it.cancel() }
        sensorJobs = emptyList()
        heartRateSensor = null
        sensorState = null
        lastHeartRateBpm = null
        lastHeartRateAtMs = 0L
        wasSensorConnected = false
        sensorDisconnects = 0
    }

    /**
     * Подключается к сохранённому пульсометру, если он есть и разрешение Bluetooth выдано. Без
     * разрешения сервис остаётся только `location` — как без пульсометра.
     */
    private fun startHeartRateSensor() {
        serviceScope.launch {
            val sensor = pairedSensorRepository.getSensor(SensorType.HEART_RATE) ?: return@launch
            heartRateSensor = sensor
            if (!BluetoothPermissions.canConnect(this@WorkoutTrackingService)) {
                sensorState = SensorState.Unavailable(SensorUnavailableReason.NO_PERMISSION)
                return@launch
            }
            sensorState = SensorState.Connecting
            runCatching { startForegroundWithTypes(withSensor = true) }

            sensorJobs = listOf(
                launch {
                    sensorHub.connect(sensor).collect { state -> onSensorState(state) }
                },
                launch {
                    sensorHub.heartRate.collect { sample ->
                        lastHeartRateBpm = sample.bpm
                        lastHeartRateAtMs = sample.timestampMs
                        if (status == WorkoutTrackingStatus.RUNNING) heartRateSampler.add(sample)
                    }
                },
                launch {
                    sensorHub.deviceInfo.collect { info ->
                        info[sensor.address]?.batteryPercent?.let { pairedSensorRepository.updateBattery(sensor.address, it) }
                    }
                }
            )
        }
    }

    private fun onSensorState(state: SensorState) {
        val connected = state is SensorState.Connected || state is SensorState.NoContact
        if (state is SensorState.Disconnected && wasSensorConnected) sensorDisconnects++
        wasSensorConnected = connected
        sensorState = state
    }

    /** Текущий пульс — последний отсчёт, если он свежий. */
    private fun currentHeartRate(): Int? =
        lastHeartRateBpm?.takeIf { System.currentTimeMillis() - lastHeartRateAtMs <= HEART_RATE_STALE_MS }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = serviceScope.launch {
            while (isActive) {
                delay(1000)
                pushSnapshot()
                updateNotification()
            }
        }
    }

    /** Без разрешения или с выключенным GPS подписки нет — время тикает, точки не пишутся. */
    private fun requestLocationUpdates() {
        gps.start(MIN_TIME_MS, MIN_DISTANCE_M) { location -> handleNewLocation(location) }
    }

    private fun handleNewLocation(location: Location) {
        if (status != WorkoutTrackingStatus.RUNNING) return
        if (location.accuracy > MAX_ACCURACY_M) return

        val now = System.currentTimeMillis()
        lastLocation?.let { previous ->
            val segmentDistanceMeters = previous.distanceTo(location).toDouble()
            distanceMeters += segmentDistanceMeters
            if (previous.hasAltitude() && location.hasAltitude()) {
                val delta = location.altitude - previous.altitude
                if (delta > ALTITUDE_NOISE_THRESHOLD_M) elevationGainMeters += delta
            }
            updateSpeed(segmentDistanceMeters, now - lastLocationAtMs)
        }
        lastLocation = location
        lastLocationAtMs = now
        points.add(TrackPoint(location.latitude, location.longitude, now))

        pushSnapshot()
        updateNotification()

        if (now - lastCheckpointAtMs >= CHECKPOINT_INTERVAL_MS) {
            lastCheckpointAtMs = now
            checkpoint()
        }
    }

    /**
     * Сглаживает мгновенную скорость средним по последним [SPEED_SAMPLE_WINDOW] отрезкам трека —
     * скорость из одиночного GPS-фикса слишком дёргается. Отрезки длиннее [MAX_SPEED_SEGMENT_MS]
     * (пауза, потеря сигнала) в расчёт не берутся и сбрасывают накопленное среднее, чтобы после
     * паузы/провала сигнала не подмешивался этот большой разрыв по времени.
     */
    private fun updateSpeed(segmentDistanceMeters: Double, segmentDurationMs: Long) {
        if (segmentDurationMs <= 0 || segmentDurationMs > MAX_SPEED_SEGMENT_MS) {
            recentSpeedSamples.clear()
            currentSpeedMps = 0.0
            return
        }

        recentSpeedSamples.addLast(SpeedSample(segmentDistanceMeters, segmentDurationMs))
        while (recentSpeedSamples.size > SPEED_SAMPLE_WINDOW) recentSpeedSamples.removeFirst()

        val totalDistanceMeters = recentSpeedSamples.sumOf { it.distanceMeters }
        val totalDurationMs = recentSpeedSamples.sumOf { it.durationMs }
        currentSpeedMps = totalDistanceMeters / (totalDurationMs / 1000.0)
    }

    private fun elapsedSeconds(): Int {
        val runningMs = if (status == WorkoutTrackingStatus.RUNNING) System.currentTimeMillis() - lastResumeMs else 0L
        return ((pausedAccumulatedMs + runningMs) / 1000L).toInt()
    }

    private fun pushSnapshot() {
        trackingRepository.update(
            WorkoutTrackingSnapshot(
                status = status,
                sportType = sportType,
                elapsedSeconds = elapsedSeconds(),
                distanceMeters = distanceMeters.toInt(),
                elevationGainMeters = elevationGainMeters.toInt(),
                points = points.toList(),
                speedMetersPerSecond = currentSpeedMps,
                heartRateBpm = currentHeartRate(),
                sensorState = sensorState
            )
        )
    }

    /** Промежуточная запись трека в Room — страховка от потери данных при убийстве сервиса системой. */
    private fun checkpoint() {
        val id = workoutId
        if (id == 0L) return
        serviceScope.launch {
            val current = localRepository.getWorkoutById(id).getOrNull() ?: return@launch
            localRepository.updateWorkout(
                current.copy(
                    workout = current.workout.copy(
                        trackEncoded = TrackCodec.encode(startedAtMs, points.toList()),
                        distanceMeters = distanceMeters.toInt(),
                        elevationGainMeters = elevationGainMeters.toInt(),
                        durationSeconds = elapsedSeconds()
                    ).withHeartRate()
                ),
                markUnsynced = false
            )
        }
    }

    /** Пульс в тренировку: строка кодека и агрегаты; без отсчётов — поля пусты. */
    private fun Workout.withHeartRate(): Workout {
        val samples = heartRateSampler.samples
        val aggregates = HeartRateCodec.aggregates(samples)
        return copy(
            hrEncoded = if (samples.isEmpty()) null else HeartRateCodec.encode(startedAtMs, samples),
            avgHeartRate = aggregates?.avgBpm,
            maxHeartRate = aggregates?.maxBpm
        )
    }

    private fun pauseTracking() {
        if (status != WorkoutTrackingStatus.RUNNING) return
        pausedAccumulatedMs += System.currentTimeMillis() - lastResumeMs
        status = WorkoutTrackingStatus.PAUSED
        gps.stop()
        recentSpeedSamples.clear()
        currentSpeedMps = 0.0
        pushSnapshot()
        updateNotification()
    }

    private fun resumeTracking() {
        if (status != WorkoutTrackingStatus.PAUSED) return
        lastResumeMs = System.currentTimeMillis()
        status = WorkoutTrackingStatus.RUNNING
        requestLocationUpdates()
        pushSnapshot()
        updateNotification()
    }

    private fun stopTracking(discard: Boolean) {
        gps.stop()
        val id = workoutId

        if (id == 0L) {
            finishService()
            return
        }

        serviceScope.launch {
            if (discard) {
                localRepository.purgeWorkoutLocally(id)
            } else {
                localRepository.getWorkoutById(id).getOrNull()?.let { current ->
                    val completed = current.workout.copy(
                        status = WorkoutStatus.COMPLETED,
                        trackEncoded = TrackCodec.encode(startedAtMs, points.toList()),
                        distanceMeters = distanceMeters.toInt(),
                        elevationGainMeters = elevationGainMeters.toInt(),
                        durationSeconds = elapsedSeconds()
                    ).withHeartRate()
                    workoutInteractor.updateWorkout(current.copy(workout = completed)).onSuccess {
                        analytics.trackEvent(
                            AnalyticsEvent.DiaryWorkoutSaved(
                                sportType = sportType.toAnalytics(),
                                status = AnalyticsEvent.DiaryWorkoutStatus.COMPLETED,
                                isNew = true,
                                hasHeartRate = completed.hrEncoded != null
                            )
                        )
                    }
                }
            }
            if (heartRateSensor != null && sensorDisconnects > 0) {
                analytics.trackEvent(AnalyticsEvent.DiarySensorDisconnected(sensorDisconnects))
            }
            finishService()
        }
    }

    private fun finishService() {
        tickerJob?.cancel()
        resetSensor()
        trackingRepository.clear()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun buildNotification() = NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_launcher_foreground)
        .setContentTitle(if (status == WorkoutTrackingStatus.PAUSED) "Тренировка на паузе" else "Тренировка идёт")
        .setContentText(notificationText())
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .build()

    private fun notificationText(): String {
        val km = distanceMeters / 1000.0
        val minutes = elapsedSeconds() / 60
        val base = "%.1f км • %d мин".format(km, minutes)
        return currentHeartRate()?.let { "$base • ♥ $it" } ?: base
    }

    private fun updateNotification() {
        notificationManager.notify(NOTIFICATION_ID, buildNotification())
    }

    override fun onDestroy() {
        super.onDestroy()
        gps.stop()
        serviceScope.cancel()
    }

    companion object {
        const val NOTIFICATION_ID = 1002
        const val CHANNEL_ID = "workout_tracking"

        private const val MIN_TIME_MS = 3000L
        private const val MIN_DISTANCE_M = 5f
        private const val MAX_ACCURACY_M = 30f
        private const val ALTITUDE_NOISE_THRESHOLD_M = 2.0
        private const val CHECKPOINT_INTERVAL_MS = 30_000L
        private const val SPEED_SAMPLE_WINDOW = 3
        private const val MAX_SPEED_SEGMENT_MS = 15_000L
        /** Пульс старше этого на экране и в уведомлении не показывается. */
        private const val HEART_RATE_STALE_MS = 5_000L

        private const val ACTION_PAUSE = "com.competra.app.action.PAUSE_TRACKING"
        private const val ACTION_RESUME = "com.competra.app.action.RESUME_TRACKING"
        private const val ACTION_STOP = "com.competra.app.action.STOP_TRACKING"
        private const val EXTRA_SPORT_TYPE = "sport_type"
        private const val EXTRA_DISCARD = "discard"

        fun startIntent(context: Context, sportType: SportType): Intent =
            Intent(context, WorkoutTrackingService::class.java).apply {
                putExtra(EXTRA_SPORT_TYPE, sportType.name)
            }

        fun pauseIntent(context: Context): Intent =
            Intent(context, WorkoutTrackingService::class.java).apply { action = ACTION_PAUSE }

        fun resumeIntent(context: Context): Intent =
            Intent(context, WorkoutTrackingService::class.java).apply { action = ACTION_RESUME }

        fun stopIntent(context: Context, discard: Boolean): Intent =
            Intent(context, WorkoutTrackingService::class.java).apply {
                action = ACTION_STOP
                putExtra(EXTRA_DISCARD, discard)
            }
    }
}
