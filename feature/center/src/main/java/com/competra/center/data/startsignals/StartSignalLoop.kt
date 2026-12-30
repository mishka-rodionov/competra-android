package com.competra.center.data.startsignals

import kotlin.math.ceil
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Что делает цикл [StartSignalLoop] в нужные моменты: звук, баннер, уведомление.
 * Реализация — foreground-сервис соревнования.
 */
interface StartSignalOutput {

    /** Звонок за 10 секунд до старта. */
    fun playChime()

    /**
     * Отсчёт «3‑2‑1‑старт».
     *
     * @param offsetMs Сколько миллисекунд от начала отсчёта (момента «−3 с») уже прошло.
     */
    fun playCountdown(offsetMs: Long)

    /** Прервать начатый отсчёт: старт, к которому он вёл, перенесён или удалён. */
    fun stopCountdown()

    /** До старта [slot] осталось [secondsUntilStart] секунд (1..10); [nextSlot] — следующий за ним. */
    suspend fun onUpcoming(slot: StartSignalSlot, secondsUntilStart: Int, nextSlot: StartSignalSlot?)

    /** Объявленный через [onUpcoming] старт не состоится: он перенесён или удалён. */
    suspend fun onUpcomingCancelled()

    /** [slot] только что стартовал. */
    suspend fun onStarted(slot: StartSignalSlot)

    /** Ближайший слот и секунды до него; `null` — стартов впереди нет. */
    fun onNextSlot(slot: StartSignalSlot?, secondsUntilStart: Int)
}

/**
 * Цикл предстартовых сигналов по стартовому протоколу.
 *
 * Не опрашивает время с фиксированным шагом, а просыпается ровно на границах секунд обратного
 * отсчёта до ближайшего слота — в эти моменты звучат сигналы, меняется цифра в баннере
 * и обновляется уведомление.
 *
 * Протокол может меняться по ходу старта (дозаявка, правка времени, удаление участника, данные
 * с сервера): цикл сразу переходит на новые слоты, помня, что уже прозвучало.
 *
 * Не потокобезопасен: [run] вызывается один раз, в однопоточном диспетчере.
 *
 * @param output Приёмник сигналов.
 * @param clock Источник текущего времени (подменяется в тестах).
 */
class StartSignalLoop(
    private val output: StartSignalOutput,
    private val clock: () -> Long = System::currentTimeMillis
) {
    /** Ещё не стартовавшие слоты по порядку; `null` — протокол ещё не получен. */
    private var pending: List<StartSignalSlot>? = null

    /** Времена слотов, для которых звонок уже прозвучал (или пропущен как запоздавший). */
    private val chimedStarts = mutableSetOf<Long>()

    /** Слот, к которому ведёт последний запущенный отсчёт «3‑2‑1‑старт». */
    private var countdownStart: Long? = null

    /** Слот, который сейчас объявлен в баннере как предстоящий. */
    private var announcedStart: Long? = null

    /** Ведёт сигналы по протоколу [protocol] и всем его изменениям, пока корутину не отменят. */
    suspend fun run(protocol: Flow<List<StartSignalSlot>>) {
        protocol.distinctUntilChanged().collectLatest { slots ->
            applyProtocol(slots)
            while (true) {
                val untilNextTick = tick() ?: break
                delay(untilNextTick)
            }
        }
    }

    /** Заменяет слоты и отменяет сигналы для стартов, которых в протоколе больше нет. */
    private suspend fun applyProtocol(slots: List<StartSignalSlot>) {
        val now = clock()
        val known = pending?.mapTo(mutableSetOf()) { it.startTime }
        val updated = slots.filter { slot ->
            if (known == null) {
                // Слот, стартовавший в последние 2 секунды до запуска сервиса, ещё показываем как «GO»
                slot.startTime > now - STARTED_ALERT_WINDOW_MS
            } else {
                // Слот в прошлом — либо уже отработан, либо время вписали задним числом: молчим.
                // Исключение — слот, который ждали, но ещё не успели отметить стартовавшим.
                slot.startTime > now || slot.startTime in known
            }
        }.sortedBy { it.startTime }
        pending = updated

        val starts = updated.mapTo(mutableSetOf()) { it.startTime }
        countdownStart?.let { start ->
            if (start > now && start !in starts) {
                output.stopCountdown()
                countdownStart = null
            }
        }
        announcedStart?.let { start ->
            if (start !in starts) {
                output.onUpcomingCancelled()
                announcedStart = null
            }
        }
    }

    /**
     * Выполняет всё, что положено на текущий момент.
     *
     * @return через сколько миллисекунд вызвать снова; `null` — стартов впереди нет.
     */
    private suspend fun tick(): Long? {
        val now = clock()
        startDueSlots(now)

        val slots = pending.orEmpty()
        val nextSlot = slots.firstOrNull()
        if (nextSlot == null) {
            output.onNextSlot(null, 0)
            return null
        }

        val msUntilStart = nextSlot.startTime - now
        // ceil: на границе секунды N (msUntilStart == N*1000) значение уже N
        val secondsUntilStart = ceil(msUntilStart.toDouble() / MILLIS_IN_SECOND).toInt()

        // Звонок за 10 секунд — если проснулись вовремя (не при запуске сервиса посреди отсчёта)
        if (secondsUntilStart <= CHIME_SECONDS && chimedStarts.add(nextSlot.startTime)) {
            if (CHIME_SECONDS * MILLIS_IN_SECOND - msUntilStart <= MAX_CHIME_LATENESS_MS) output.playChime()
        }

        // «3‑2‑1‑старт» одним фрагментом; опоздание компенсируется сдвигом внутри фрагмента
        if (secondsUntilStart <= COUNTDOWN_SECONDS && countdownStart != nextSlot.startTime) {
            countdownStart = nextSlot.startTime
            output.playCountdown(COUNTDOWN_SECONDS * MILLIS_IN_SECOND - msUntilStart)
        }

        // Событие для UI-баннера в диапазоне 1..10 секунд
        // (0 не используется: при msUntilStart→0 слот переходит в стартовавшие → GO)
        if (secondsUntilStart in 1..CHIME_SECONDS) {
            announcedStart = nextSlot.startTime
            output.onUpcoming(nextSlot, secondsUntilStart, slots.getOrNull(1))
        }

        // Уведомление — после звука и баннера, чтобы IPC не задерживал сигналы
        output.onNextSlot(nextSlot, secondsUntilStart)

        // Спим до следующей границы секунды отсчёта до ближайшего слота
        val untilBoundary = Math.floorMod(msUntilStart, MILLIS_IN_SECOND).takeIf { it > 0L } ?: MILLIS_IN_SECOND
        return untilBoundary + BOUNDARY_MARGIN_MS
    }

    /** Старт наступивших слотов: событие «GO» — один раз на слот. */
    private suspend fun startDueSlots(now: Long) {
        while (true) {
            val slot = pending?.firstOrNull()?.takeIf { it.startTime <= now } ?: return
            pending = pending.orEmpty().drop(1)
            val sinceStart = now - slot.startTime
            if (sinceStart < STARTED_ALERT_WINDOW_MS) {
                // Сервис поднялся уже после «−3 с» — догоняем остаток отсчёта со стартовым сигналом
                if (countdownStart != slot.startTime) {
                    countdownStart = slot.startTime
                    output.playCountdown(COUNTDOWN_SECONDS * MILLIS_IN_SECOND + sinceStart)
                }
                if (announcedStart == slot.startTime) announcedStart = null
                output.onStarted(slot)
            }
        }
    }

    private companion object {
        const val MILLIS_IN_SECOND = 1000L

        /** За сколько секунд до старта звучит звонок и появляется баннер. */
        const val CHIME_SECONDS = 10

        /** С какой секунды до старта идут короткие сигналы отсчёта. */
        const val COUNTDOWN_SECONDS = 3

        /** Звонок, запоздавший больше чем на это время (запуск посреди отсчёта), не играется. */
        const val MAX_CHIME_LATENESS_MS = 500L

        /** Сколько после старта слот ещё считается «только что стартовавшим». */
        const val STARTED_ALERT_WINDOW_MS = 2000L

        /** Запас после границы секунды, чтобы округление уже дало новое значение. */
        const val BOUNDARY_MARGIN_MS = 2L
    }
}
