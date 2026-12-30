package com.competra.center.eventcontrol

import androidx.lifecycle.viewModelScope
import com.competra.analytics.AnalyticsTracker
import com.competra.center.data.event_control.OrientEventControlAction
import com.competra.center.data.interactors.OrienteeringCompetitionInteractor
import com.competra.center.presentation.event_control.orienteering.OrienteeringEventControlViewModel
import com.competra.data.navigation.NavigationImpl
import com.competra.domain.models.Competition
import com.competra.domain.models.KindOfSport
import com.competra.domain.models.ParticipantGroup
import com.competra.domain.models.orienteering.CompetitionRuns
import com.competra.domain.models.orienteering.CompetitionStatus
import com.competra.domain.models.orienteering.OrienteeringCompetition
import com.competra.domain.models.orienteering.OrienteeringCompetitionDetails
import com.competra.domain.models.orienteering.OrienteeringDirection
import com.competra.domain.models.orienteering.OrienteeringParticipant
import com.competra.domain.models.orienteering.ParticipantGroupParticipants
import com.competra.domain.models.orienteering.PunchingSystem
import com.competra.domain.models.orienteering.ResultsStatus
import com.competra.domain.models.orienteering.StartTimeMode
import com.competra.domain.repository.LoadingRepository
import com.competra.domain.repository.NetworkAvailabilityRepository
import com.competra.domain.repository.NetworkErrorRepository
import com.competra.domain.repository.orienteering.CompetitionRunLocalRepository
import com.competra.domain.repository.orienteering.OrienteeringCompetitionLocalRepository
import com.competra.domain.repository.orienteering.OrienteeringCompetitionRemoteRepository
import com.competra.domain.repository.orienteering.UnassignedChipReadRepository
import com.competra.domain.repository.participant_link.ParticipantLinkRepository
import com.competra.domain.sync.SyncTrigger
import com.competra.ui.CompetitionServiceCommand
import com.competra.ui.CompetitionServiceController
import com.competra.ui.CompetitionStartTimeRepository
import com.competra.utils.constants.EventsConstants
import java.lang.reflect.Proxy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Время старта соревнования и стартовый протокол в [OrienteeringEventControlViewModel]: гонг звучит
 * в запланированный момент, протокол сдвигается один раз — при нажатии «Старт».
 *
 * Часы теста отстают от таймеров, как на телефоне: каждый `delay(1000)` на деле длится
 * 1000 + [DELAY_OVERRUN_MS] мс.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CompetitionStartTimeTest {

    /** Как `Dispatchers.Main.immediate`: корутины с главного потока стартуют сразу. */
    private val dispatcher = UnconfinedTestDispatcher()

    private var competition = competition()
    private var participants = listOf(
        participant("1", DRAWN_FIRST),
        participant("2", DRAWN_FIRST + INTERVAL_MS),
        participant("3", DRAWN_FIRST + INTERVAL_MS)
    )
    private var protocolWrites = 0

    private val startTimeRepository = CompetitionStartTimeRepository()
    private val viewModels = mutableListOf<OrienteeringEventControlViewModel>()
    private val serviceCommands = mutableListOf<CompetitionServiceCommand>()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `после отсчёта время старта и протокол остаются запланированными`() = test {
        val viewModel = startedViewModel(countdownMinutes = 10)
        val gong = now() + 10 * MINUTE_MS

        advanceTimeBy(11 * MINUTE_MS)

        assertEquals(gong, competition.startTime)
        assertEquals(gong, startTimeRepository.startTimeMs.value)
        assertEquals(listOf(gong + INTERVAL_MS, gong + 2 * INTERVAL_MS, gong + 2 * INTERVAL_MS), startTimes())
        assertEquals("протокол сдвигается один раз", 1, protocolWrites)
        assertEquals(listOf(CompetitionServiceCommand.Start(ID, gong)), serviceCommands)
        assertFalse(viewModel.state.value.isTimerRunning)
        assertTrue(viewModel.state.value.isCompetitionRunning)
    }

    @Test
    fun `цифры отсчёта берутся от времени старта, а не накапливаются`() = test {
        val viewModel = startedViewModel(countdownMinutes = 10)
        val gong = now() + 10 * MINUTE_MS

        advanceTimeBy(9 * MINUTE_MS)

        val remaining = gong - now()
        val shown = viewModel.state.value.countdownMillis
        assertTrue("показано $shown, осталось $remaining", shown - remaining in 0..1100)
        assertTrue(viewModel.state.value.isTimerRunning)
    }

    @Test
    fun `старт без отсчёта — гонг в момент нажатия`() = test {
        val pressedAt = now()
        val viewModel = startedViewModel(countdownMinutes = 0)

        advanceTimeBy(MINUTE_MS)

        assertEquals(pressedAt, competition.startTime)
        assertEquals(pressedAt + INTERVAL_MS, startTimes().first())
        assertEquals(1, protocolWrites)
        assertFalse(viewModel.state.value.isTimerRunning)
        assertTrue(viewModel.state.value.stopwatchMillis > 0)
    }

    @Test
    fun `отмена отсчёта возвращает черновик, и гонг не наступает`() = test {
        val viewModel = startedViewModel(countdownMinutes = 5)
        advanceTimeBy(MINUTE_MS)

        viewModel.onAction(OrientEventControlAction.CancelCountdown)
        advanceTimeBy(10 * MINUTE_MS)

        assertNull(competition.startTime)
        assertEquals(CompetitionStatus.DRAFT, competition.competition.status)
        assertEquals(0L, startTimeRepository.startTimeMs.value)
        assertEquals(CompetitionServiceCommand.Stop, serviceCommands.last())
        assertFalse(viewModel.state.value.isTimerRunning)
        assertFalse(viewModel.state.value.isCompetitionRunning)
        assertEquals(0L, viewModel.state.value.stopwatchMillis)
    }

    @Test
    fun `повторный старт после отмены сдвигает протокол к новому гонгу`() = test {
        val viewModel = startedViewModel(countdownMinutes = 5)
        advanceTimeBy(MINUTE_MS)
        viewModel.onAction(OrientEventControlAction.CancelCountdown)

        viewModel.onAction(OrientEventControlAction.StartCompetition)
        val gong = now() + 5 * MINUTE_MS
        advanceTimeBy(10 * MINUTE_MS)

        assertEquals(gong, competition.startTime)
        assertEquals(gong + INTERVAL_MS, startTimes().first())
    }

    @Test
    fun `старт по стартовой станции не трогает времена участников`() = test {
        competition = competition(mode = StartTimeMode.BY_START_STATION)
        val before = startTimes()
        val gong = now() + MINUTE_MS

        startedViewModel(countdownMinutes = 1)
        advanceTimeBy(2 * MINUTE_MS)

        assertEquals(gong, competition.startTime)
        assertEquals(before, startTimes())
        assertEquals(0, protocolWrites)
    }

    @Test
    fun `экран открыт посреди отсчёта — отсчёт продолжается, после гонга идёт секундомер`() = test {
        val gong = now() + 2 * MINUTE_MS
        competition = competition(StartTimeMode.STRICT, CompetitionStatus.IN_PROGRESS, startTime = gong)

        val viewModel = openScreen()
        assertTrue(viewModel.state.value.isTimerRunning)
        advanceTimeBy(3 * MINUTE_MS)

        assertEquals(gong, competition.startTime)
        assertEquals(0, protocolWrites)
        assertFalse(viewModel.state.value.isTimerRunning)
        assertTrue(viewModel.state.value.stopwatchMillis in MINUTE_MS - 100..MINUTE_MS + 1000)
    }

    @Test
    fun `потерянное время старта восстанавливается равным гонгу`() = test {
        startedViewModel(countdownMinutes = 1)
        val gong = competition.startTime
        advanceTimeBy(5 * MINUTE_MS)

        // Перезапуск приложения, а время старта в БД потеряно
        startTimeRepository.clear()
        viewModels.forEach { it.viewModelScope.cancel() }
        competition = competition.copy(startTime = null)
        openScreen()

        assertEquals(gong, competition.startTime)
        assertEquals(gong, startTimeRepository.startTimeMs.value)
        assertEquals(1, protocolWrites)
    }

    /** Закрывает экраны после теста: их секундомер тикает бесконечно, и runTest ждал бы его вечно. */
    private fun test(block: suspend TestScope.() -> Unit) = runTest(StandardTestDispatcher(dispatcher.scheduler)) {
        try {
            block()
        } finally {
            viewModels.forEach { it.viewModelScope.cancel() }
        }
    }

    /** Текущее время с накопленным опозданием таймеров. */
    private fun now(): Long {
        val elapsed = dispatcher.scheduler.currentTime
        return BASE_TIME + elapsed + elapsed / 1000 * DELAY_OVERRUN_MS
    }

    private fun startTimes() = participants.map { it.startTime }

    /** Открывает экран управления и нажимает «Старт» с таймером [countdownMinutes]. */
    private fun TestScope.startedViewModel(countdownMinutes: Int): OrienteeringEventControlViewModel {
        val viewModel = openScreen()
        viewModel.onAction(OrientEventControlAction.UpdateCountdownTimerInput("$countdownMinutes"))
        viewModel.onAction(OrientEventControlAction.StartCompetition)
        runCurrent()
        return viewModel
    }

    private fun TestScope.openScreen(): OrienteeringEventControlViewModel {
        val navigation = NavigationImpl().apply { baseArgument = createArguments(EventsConstants.EVENT_ID.name to ID) }
        val viewModel = OrienteeringEventControlViewModel(
            navigation = navigation,
            orienteeringCompetitionInteractor = OrienteeringCompetitionInteractor(
                localRepository = localRepository(),
                remoteRepository = stub<OrienteeringCompetitionRemoteRepository> { _, _ -> error("сеть не нужна") },
                syncTrigger = object : SyncTrigger {
                    override fun requestImmediateSync() = Unit
                },
                runRepository = stub<CompetitionRunLocalRepository> { name, _ ->
                    if (name.startsWith("observe")) emptyFlow<Any>() else CompetitionRuns()
                }
            ),
            serviceController = object : CompetitionServiceController {
                override val commands = MutableSharedFlow<CompetitionServiceCommand>()
                override suspend fun start(competitionId: String, startTimeMs: Long) {
                    serviceCommands += CompetitionServiceCommand.Start(competitionId, startTimeMs)
                }
                override suspend fun stop() {
                    serviceCommands += CompetitionServiceCommand.Stop
                }
            },
            startTimeRepository = startTimeRepository,
            networkErrorRepository = NetworkErrorRepository(),
            loadingRepository = LoadingRepository(),
            analytics = stub<AnalyticsTracker> { _, _ -> Unit },
            participantLinkRepository = stub<ParticipantLinkRepository> { _, _ -> error("сеть не нужна") },
            networkAvailabilityRepository = NetworkAvailabilityRepository(),
            unassignedChipReadRepository = stub<UnassignedChipReadRepository> { _, _ -> emptyFlow<Any>() },
            clock = ::now
        )
        viewModels += viewModel
        viewModel.onAction(OrientEventControlAction.Reload)
        runCurrent()
        return viewModel
    }

    /** Локальная БД: соревнование и участники теста. Остальное экрану здесь не нужно. */
    private fun localRepository() = stub<OrienteeringCompetitionLocalRepository> { name, args ->
        when (name) {
            "getCompetition" -> competition
            "updateCompetition" -> competition = args[0] as OrienteeringCompetition
            "getParticipants" -> participants
            "updateParticipants" -> {
                val updated = (args[0] as List<*>).filterIsInstance<OrienteeringParticipant>().associateBy { it.id }
                participants = participants.map { updated[it.id] ?: it }
                protocolWrites++
            }
            "getCompetitionWithDetails" -> OrienteeringCompetitionDetails(
                competition = competition,
                groupsWithParticipants = listOf(ParticipantGroupParticipants(GROUP, participants))
            )
            "getResultByParticipant" -> null
            else -> emptyList<Any>()
        }
    }

    /** Заглушка интерфейса: [answer] получает имя метода без суффикса `Result` и аргументы. */
    private inline fun <reified T> stub(crossinline answer: (name: String, args: List<Any?>) -> Any?): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, args ->
            answer(method.name.substringBefore('-'), args.orEmpty().toList())
        } as T

    private companion object {
        const val ID = "competition"
        const val BASE_TIME = 1_800_000_000_000L
        const val MINUTE_MS = 60_000L
        const val INTERVAL_MS = 60_000L
        const val DELAY_OVERRUN_MS = 3L

        /** Первый старт по жеребьёвке — до старта соревнования времена ещё плановые. */
        const val DRAWN_FIRST = BASE_TIME - 3 * 60 * MINUTE_MS

        val GROUP = ParticipantGroup(
            groupId = 1L,
            competitionId = ID,
            title = "М21",
            gender = null,
            distanceId = 1L
        )

        fun competition(
            mode: StartTimeMode = StartTimeMode.USER_SET,
            status: CompetitionStatus = CompetitionStatus.REGISTRATION_CLOSED,
            startTime: Long? = null
        ) = OrienteeringCompetition(
            competitionId = ID,
            competition = Competition(
                id = ID,
                title = "Старт",
                startDate = BASE_TIME,
                kindOfSport = KindOfSport.Orienteering,
                status = status,
                resultsStatus = ResultsStatus.NOT_PUBLISHED,
                timeZoneId = "Europe/Moscow"
            ),
            direction = OrienteeringDirection.FORWARD,
            punchingSystem = PunchingSystem.SPORTIDUINO,
            startTimeMode = mode,
            startTime = startTime,
            startIntervalSeconds = 60
        )

        fun participant(id: String, startTime: Long) = OrienteeringParticipant(
            id = id, userId = "", firstName = "Имя$id", lastName = "Фамилия$id", groupId = 1L, groupName = "М21",
            competitionId = ID, commandName = "", startNumber = id, startTime = startTime, chipNumber = "",
            comment = "", isChipGiven = false
        )
    }
}
