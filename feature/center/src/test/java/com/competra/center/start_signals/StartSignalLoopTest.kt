package com.competra.center.start_signals

import com.competra.center.data.start_signals.StartSignalLoop
import com.competra.center.data.start_signals.StartSignalOutput
import com.competra.center.data.start_signals.StartSignalSlot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Сигналы сервиса соревнования [StartSignalLoop]: моменты звуков и реакция на изменения протокола.
 * Время в тестах — секунды от начала; журнал сигналов — «секунда: событие».
 */
@OptIn(ExperimentalCoroutinesApi::class)
class StartSignalLoopTest {

    private val signals = mutableListOf<String>()
    private val banner = mutableListOf<String>()

    @Test
    fun `звонок, отсчёт и старт звучат по протоколу`() = runTest {
        launchLoop(MutableStateFlow(protocol(60 to "1", 120 to "2")))

        advanceSeconds(130)

        assertEquals(
            listOf("50: звонок", "57: отсчёт", "60: старт 1", "110: звонок", "117: отсчёт", "120: старт 2"),
            signals
        )
    }

    @Test
    fun `дозаявленный во время старта участник получает сигналы`() = runTest {
        val protocol = MutableStateFlow(protocol(60 to "1"))
        launchLoop(protocol)

        advanceSeconds(70) // протокол уже закончился, цикл ждёт изменений
        protocol.value = protocol(60 to "1", 180 to "Л")
        advanceSeconds(120)

        assertEquals(
            listOf("50: звонок", "57: отсчёт", "60: старт 1", "170: звонок", "177: отсчёт", "180: старт Л"),
            signals
        )
    }

    @Test
    fun `первый участник появился в пустом протоколе`() = runTest {
        val protocol = MutableStateFlow(emptyList<StartSignalSlot>())
        launchLoop(protocol)

        advanceSeconds(5)
        protocol.value = protocol(60 to "1")
        advanceSeconds(60)

        assertEquals(listOf("50: звонок", "57: отсчёт", "60: старт 1"), signals)
    }

    @Test
    fun `перенос старта до звонка — сигналы только по новому времени`() = runTest {
        val protocol = MutableStateFlow(protocol(60 to "1"))
        launchLoop(protocol)

        advanceSeconds(30)
        protocol.value = protocol(90 to "1")
        advanceSeconds(70)

        assertEquals(listOf("80: звонок", "87: отсчёт", "90: старт 1"), signals)
    }

    @Test
    fun `перенос старта посреди отсчёта обрывает его и убирает баннер`() = runTest {
        val protocol = MutableStateFlow(protocol(60 to "1"))
        launchLoop(protocol)

        advanceSeconds(58)
        protocol.value = protocol(90 to "1")
        advanceSeconds(42)

        assertEquals(
            listOf("50: звонок", "57: отсчёт", "58: обрыв отсчёта", "80: звонок", "87: отсчёт", "90: старт 1"),
            signals
        )
        assertTrue("58: убран" in banner)
    }

    @Test
    fun `удаление участника во время баннера убирает баннер`() = runTest {
        val protocol = MutableStateFlow(protocol(60 to "1"))
        launchLoop(protocol)

        advanceSeconds(55)
        protocol.value = emptyList()
        advanceSeconds(20)

        assertEquals(listOf("50: звонок"), signals)
        assertEquals("55: убран", banner.last())
    }

    @Test
    fun `изменения протокола не повторяют прозвучавшие сигналы`() = runTest {
        val protocol = MutableStateFlow(protocol(60 to "1", 120 to "2"))
        launchLoop(protocol)

        advanceSeconds(50, plusMs = 100) // сразу после звонка
        protocol.value = protocol(60 to "1", 120 to "2", 180 to "3")
        advanceSeconds(8) // во время отсчёта: в слот добавили ещё одного
        protocol.value = protocol(60 to "1", 60 to "1а", 120 to "2", 180 to "3")
        advanceSeconds(3) // через секунду после старта
        protocol.value = protocol(60 to "1", 60 to "1а", 120 to "2")
        advanceSeconds(40)

        assertEquals(listOf("50: звонок", "57: отсчёт", "60: старт 1, 1а"), signals)
    }

    @Test
    fun `время старта задним числом не даёт сигналов`() = runTest {
        val protocol = MutableStateFlow(protocol(600 to "1"))
        launchLoop(protocol)

        advanceSeconds(100)
        protocol.value = protocol(99 to "Л", 600 to "1") // например, время с чипа при считывании
        advanceSeconds(10)

        assertEquals(emptyList<String>(), signals)
    }

    @Test
    fun `более ранний слот не лишает сигналов следующий`() = runTest {
        val protocol = MutableStateFlow(protocol(120 to "2"))
        launchLoop(protocol)

        advanceSeconds(20)
        protocol.value = protocol(60 to "Л", 120 to "2")
        advanceSeconds(110)

        assertEquals(
            listOf("50: звонок", "57: отсчёт", "60: старт Л", "110: звонок", "117: отсчёт", "120: старт 2"),
            signals
        )
    }

    @Test
    fun `запуск посреди отсчёта играет остаток без звонка`() = runTest {
        launchLoop(MutableStateFlow(protocol(2 to "1")))

        advanceSeconds(10)

        assertEquals(listOf("0: отсчёт с 1000 мс", "2: старт 1"), signals)
    }

    @Test
    fun `слот, стартовавший больше двух секунд назад, при запуске пропускается`() = runTest {
        launchLoop(MutableStateFlow(protocol(-1 to "1", -5 to "0")))

        advanceSeconds(10)

        assertEquals(listOf("0: отсчёт с 4000 мс", "0: старт 1"), signals)
    }

    private fun TestScope.launchLoop(protocol: MutableStateFlow<List<StartSignalSlot>>) {
        val loop = StartSignalLoop(
            output = JournalOutput { testScheduler.currentTime / 1000 },
            clock = { BASE_TIME + testScheduler.currentTime }
        )
        backgroundScope.launch { loop.run(protocol) }
    }

    /** Проматывает время и выполняет всё, что назначено на этот момент (границы секунд — с запасом 2 мс). */
    private fun TestScope.advanceSeconds(seconds: Int, plusMs: Long = 0L) =
        advanceTimeBy(seconds * 1000L + plusMs)

    private fun protocol(vararg starts: Pair<Int, String>): List<StartSignalSlot> = starts
        .groupBy({ it.first }, { it.second })
        .map { (second, numbers) ->
            StartSignalSlot(
                startTime = BASE_TIME + second * 1000L,
                starters = numbers.map { StartSignalSlot.Starter(it, "Фамилия", "Имя") }
            )
        }

    private inner class JournalOutput(private val second: () -> Long) : StartSignalOutput {

        override fun playChime() {
            signals += "${second()}: звонок"
        }

        override fun playCountdown(offsetMs: Long) {
            // Пробуждение на 2 мс позже границы секунды — норма, перемотку на столько не отмечаем
            signals += "${second()}: отсчёт" + if (offsetMs > 2) " с $offsetMs мс" else ""
        }

        override fun stopCountdown() {
            signals += "${second()}: обрыв отсчёта"
        }

        override suspend fun onUpcoming(slot: StartSignalSlot, secondsUntilStart: Int, nextSlot: StartSignalSlot?) {
            banner += "${second()}: $secondsUntilStart"
        }

        override suspend fun onUpcomingCancelled() {
            banner += "${second()}: убран"
        }

        override suspend fun onStarted(slot: StartSignalSlot) {
            signals += "${second()}: старт ${slot.starters.joinToString { it.startNumber }}"
        }

        override fun onNextSlot(slot: StartSignalSlot?, secondsUntilStart: Int) = Unit
    }

    private companion object {
        const val BASE_TIME = 1_800_000_000_000L
    }
}
