package com.competra.app.service

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Process
import android.util.Log
import androidx.core.app.NotificationCompat
import com.competra.center.data.interactors.OrienteeringCompetitionInteractor
import com.competra.center.data.start_signals.StartSignalLoop
import com.competra.center.data.start_signals.StartSignalOutput
import com.competra.center.data.start_signals.StartSignalSlot
import com.competra.center.data.start_signals.toStartSignalSlots
import com.competra.app.R
import com.competra.ui.CompetitionStartTimeRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.android.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

/**
 * Foreground Service для управления соревнованием.
 * Запускает секундомер в уведомлении, отслеживает стартовые времена участников
 * и воспроизводит звуковые сигналы.
 *
 * NFC-чипы сервис намеренно не слушает: ридер работает только пока приложение на экране,
 * а результат сохраняет экран «Сканировать» соревнования. Параллельная подписка здесь
 * лишь дублировала бы сканы (и перехватывала бы их у инструментов «Станции и чипы»).
 */
class CompetitionForegroundService : Service() {

    private val startAlertRepository: CompetitionStartAlertRepository by inject()
    private val startTimeRepository: CompetitionStartTimeRepository by inject()
    private val interactor: OrienteeringCompetitionInteractor by inject()

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var competitionId: String? = null
    private var startTimeMs: Long = 0L

    private var monitoringJob: Job? = null

    /** Соревнование, по протоколу которого идёт [monitoringJob]. */
    private var monitoredCompetitionId: String? = null

    /**
     * Отдельный поток с аудиоприоритетом для цикла сигналов: общий пул [Dispatchers.IO]
     * могут занять синхронизация и БД, и тогда сигнал запоздает.
     */
    private val signalThreadLazy = lazy {
        HandlerThread("competition-start-signals").apply { start() }
    }
    private val signalThread by signalThreadLazy
    private val signalHandler by lazy {
        Handler(signalThread.looper).apply {
            // Повышенный приоритет — по возможности: на части прошивок он недоступен приложениям
            post { runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO) } }
        }
    }
    private val signalDispatcher by lazy { signalHandler.asCoroutineDispatcher() }

    /** Используется только из [signalThread]. */
    private val signalPlayerLazy = lazy { StartSignalPlayer() }
    private val signalPlayer by signalPlayerLazy

    private val notificationManager by lazy {
        getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val newCompetitionId = intent?.getStringExtra(EXTRA_COMPETITION_ID)
        val newStartTimeMs = intent?.getLongExtra(EXTRA_START_TIME_MS, 0L) ?: 0L

        // Обновляем поля только при наличии валидных значений в Intent.
        // Если Intent == null (edge-case при START_REDELIVER_INTENT), не загрязняем
        // startTimeRepository некорректным System.currentTimeMillis().
        if (!newCompetitionId.isNullOrEmpty()) competitionId = newCompetitionId
        if (newStartTimeMs > 0L) {
            startTimeMs = newStartTimeMs
            startTimeRepository.set(startTimeMs)
        }

        startForeground(NOTIFICATION_ID, buildNotification(""))

        if (!competitionId.isNullOrEmpty()) {
            launchParticipantMonitoring()
        }

        return START_REDELIVER_INTENT
    }

    // ─────────────────────────────────────── Monitoring participants ──

    /**
     * Запускает сигналы по протоколу соревнования. Цикл сам следит за изменениями протокола,
     * поэтому повторный `onStartCommand` для того же соревнования его не перезапускает — иначе
     * забылось бы, какие сигналы уже прозвучали.
     */
    private fun launchParticipantMonitoring() {
        val id = competitionId ?: return
        if (monitoredCompetitionId == id && monitoringJob?.isActive == true) return
        // Другое соревнование: второй цикл не нужен — сигналы задваивались бы.
        monitoringJob?.cancel()
        monitoredCompetitionId = id
        monitoringJob = serviceScope.launch(signalDispatcher) {
            // Синтез фрагментов занимает десятки мс — делаем сразу, а не в момент первого сигнала
            val player = signalPlayer
            StartSignalLoop(ServiceSignalOutput(player)).run(
                interactor.observeParticipants(id)
                    .map { it.toStartSignalSlots() }
                    // Протокол перестал читаться — продолжаем по последнему известному
                    .catch { Log.w(TAG, "Не удалось прочитать стартовый протокол", it) }
                    .flowOn(Dispatchers.IO)
            )
        }
    }

    /** Звук, баннер и уведомление для [StartSignalLoop]. Вызывается только из [signalThread]. */
    private inner class ServiceSignalOutput(private val player: StartSignalPlayer) : StartSignalOutput {

        override fun playChime() = player.playChime()

        override fun playCountdown(offsetMs: Long) = player.playCountdown(offsetMs)

        override fun stopCountdown() = player.stopCountdown()

        override suspend fun onUpcoming(slot: StartSignalSlot, secondsUntilStart: Int, nextSlot: StartSignalSlot?) =
            startAlertRepository.emit(
                ParticipantStartAlert.Upcoming(
                    starters = slot.toAlertStarters(),
                    countdownSeconds = secondsUntilStart,
                    nextStarters = nextSlot?.toAlertStarters().orEmpty()
                )
            )

        override suspend fun onUpcomingCancelled() = startAlertRepository.emit(ParticipantStartAlert.Cancelled)

        override suspend fun onStarted(slot: StartSignalSlot) =
            startAlertRepository.emit(ParticipantStartAlert.Started(starters = slot.toAlertStarters()))

        override fun onNextSlot(slot: StartSignalSlot?, secondsUntilStart: Int) {
            updateNotification(slot?.let { buildNextStarterText(it, secondsUntilStart) }.orEmpty())
        }
    }

    private fun StartSignalSlot.toAlertStarters(): List<ParticipantStartAlert.Starter> = starters.map {
        ParticipantStartAlert.Starter(
            participantName = "${it.lastName} ${it.firstName}",
            startNumber = it.startNumber
        )
    }

    /** Формирует строку уведомления для предстоящего стартового слота. */
    private fun buildNextStarterText(slot: StartSignalSlot, secondsUntilStart: Int): String {
        val first = slot.starters.first()
        val extra = slot.starters.size - 1
        val who = if (extra > 0) {
            "№${first.startNumber} ${first.lastName} +$extra"
        } else {
            "№${first.startNumber} ${first.lastName}"
        }
        return if (secondsUntilStart in 0..10) {
            "СТАРТ: $who • ${secondsUntilStart}с"
        } else {
            val minutes = secondsUntilStart / 60
            val seconds = secondsUntilStart % 60
            "→ $who • %02d:%02d".format(minutes, seconds)
        }
    }

    // ─────────────────────────────────────────── Notification helpers ──

    private fun buildNotification(contentText: String) =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Соревнование идёт")
            .setContentText(contentText)
            .setWhen(startTimeMs)
            .setUsesChronometer(true)
            .setChronometerCountDown(false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()

    private fun updateNotification(contentText: String) {
        notificationManager.notify(NOTIFICATION_ID, buildNotification(contentText))
    }

    // ──────────────────────────────────────────────────── Lifecycle ──

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
        // Освобождаем плеер в его же потоке — после текущего шага цикла сигналов
        if (signalThreadLazy.isInitialized()) {
            signalHandler.post {
                if (signalPlayerLazy.isInitialized()) signalPlayer.release()
                signalThread.quitSafely()
            }
        }
        startTimeRepository.clear()
    }

    companion object {
        const val NOTIFICATION_ID = 1001
        const val CHANNEL_ID = "competition_running"
        const val EXTRA_COMPETITION_ID = "competition_id"
        const val EXTRA_START_TIME_MS = "start_time_ms"

        private const val TAG = "CompetitionService"

        fun startIntent(context: Context, competitionId: String, startTimeMs: Long): Intent =
            Intent(context, CompetitionForegroundService::class.java).apply {
                putExtra(EXTRA_COMPETITION_ID, competitionId)
                putExtra(EXTRA_START_TIME_MS, startTimeMs)
            }
    }
}
