package com.competra.domain.models.orienteering

/** Где чип привязан к участнику (docs/specs/chip-reuse.md). */
enum class ChipIssuedWhere {
    /** Выдача на старте. */
    START,

    /** Привязка при разборе считывания на финише. */
    FINISH,

    /** Правка организатором. */
    MANUAL;

    companion object {
        fun fromString(raw: String?): ChipIssuedWhere = entries.firstOrNull { it.name == raw } ?: START
    }
}

/** Почему привязка закрыта. */
enum class ChipReleaseReason {
    /** Результат сохранён — чип вернулся в оборот. */
    READ,

    /** Освобождён организатором. */
    MANUAL,

    /** Чип перепривязан другому участнику. */
    REASSIGNED;

    companion object {
        fun fromStringOrNull(raw: String?): ChipReleaseReason? = entries.firstOrNull { it.name == raw }
    }
}

/**
 * Временная привязка чипа к участнику в режиме переиспользования чипов
 * ([OrienteeringCompetition.chipReuse]): кто получил чип, когда, в каком заходе, когда сдал.
 *
 * Инварианты (сервер восстанавливает их при синхронизации): у чипа не больше одной активной
 * привязки, у участника — не больше одной на заход.
 *
 * @property id Клиентский UUID.
 * @property runId Заход лабиринта; null — соревнование без заходов.
 * @property issuedAt Когда выдан (мс, время телефона).
 * @property releasedAt Когда освобождён; null — чип сейчас у участника.
 * @property resultId Серверный id результата, сохранённого по этой привязке.
 * @property isSynced Изменение выгружено на сервер.
 */
data class ChipAssignment(
    val id: String,
    val competitionId: String,
    val chipNumber: Long,
    val participantId: String,
    val runId: String? = null,
    val issuedAt: Long,
    val issuedWhere: ChipIssuedWhere = ChipIssuedWhere.START,
    val releasedAt: Long? = null,
    val releaseReason: ChipReleaseReason? = null,
    val resultId: String? = null,
    val isSynced: Boolean = false,
    val serverUpdatedAt: Long? = null
) {
    val isActive: Boolean get() = releasedAt == null

    /** Закрывает привязку: [at] — время, [reason] — причина. */
    fun released(at: Long, reason: ChipReleaseReason, resultId: String? = this.resultId): ChipAssignment =
        copy(releasedAt = at, releaseReason = reason, resultId = resultId, isSynced = false)
}

/** Активная привязка чипа [chipNumber] (самая поздняя, если вдруг их несколько). */
fun List<ChipAssignment>.activeForChip(chipNumber: Long): ChipAssignment? =
    filter { it.isActive && it.chipNumber == chipNumber }.maxByOrNull { it.issuedAt }

/** Активная привязка участника в заходе ([runId] = null — соревнование без заходов). */
fun List<ChipAssignment>.activeForParticipant(participantId: String, runId: String?): ChipAssignment? =
    filter { it.isActive && it.participantId == participantId && it.runId == runId }.maxByOrNull { it.issuedAt }

/**
 * Отметки чипа, относящиеся к текущему участнику, в режиме переиспользования (chip-reuse.md, сценарий 3).
 *
 * Чип мог не очистить после предыдущего участника: тогда на нём остались его отметки. Распознаём
 * по самим отметкам, а не по `clearTime` (решение 04.12.2026): если на чипе есть отметки предыдущего
 * результата этого чипа (совпадают станция и время), отбрасываем всё до последней такой отметки
 * включительно. Время станций сравнивается со временем станций, допуск на часы телефона не нужен.
 *
 * @param chipSplits отметки, считанные с чипа.
 * @param previousSplits отметки предыдущего результата с этим номером чипа (по `readAt`); пусто — не было.
 */
fun punchesForAssignment(chipSplits: List<SplitTime>, previousSplits: List<SplitTime>): ChipPunches {
    if (previousSplits.isEmpty() || chipSplits.isEmpty()) return ChipPunches(chipSplits, notCleared = false)
    val previous = previousSplits.map { it.controlPoint to it.timestamp }.toSet()
    val lastPreviousIndex = chipSplits.indexOfLast { (it.controlPoint to it.timestamp) in previous }
    if (lastPreviousIndex < 0) return ChipPunches(chipSplits, notCleared = false)
    return ChipPunches(chipSplits.drop(lastPreviousIndex + 1), notCleared = true)
}

/**
 * Отметки участника после отбора [punchesForAssignment].
 *
 * @property splits отметки текущего участника; пусто при [notCleared] — повторное считывание.
 * @property notCleared на чипе были отметки предыдущего результата (чип не очищен).
 */
data class ChipPunches(val splits: List<SplitTime>, val notCleared: Boolean) {
    /** Чип считан повторно: все отметки — уже сохранённого результата, новых нет. */
    val isReread: Boolean get() = notCleared && splits.isEmpty()
}

/**
 * Выдача чипа [chipNumber] участнику [participantId] (chip-reuse.md, сценарий 1): активная привязка чипа
 * у другого участника закрывается с `REASSIGNED`, прежний чип участника в этом заходе — с `MANUAL`,
 * создаётся новая привязка.
 *
 * @param id id новой привязки (клиентский UUID).
 * @param now время выдачи (мс).
 * @return изменённые и новая привязки — сохранить все.
 */
fun List<ChipAssignment>.issueChip(
    id: String,
    competitionId: String,
    chipNumber: Long,
    participantId: String,
    runId: String?,
    now: Long,
    where: ChipIssuedWhere,
): ChipIssue {
    val chipHolder = activeForChip(chipNumber)
    val changes = mutableListOf<ChipAssignment>()
    if (chipHolder != null) {
        val reason = if (chipHolder.participantId == participantId) ChipReleaseReason.MANUAL else ChipReleaseReason.REASSIGNED
        changes += chipHolder.released(now, reason)
    }
    activeForParticipant(participantId, runId)?.takeIf { it.id != chipHolder?.id }?.let {
        changes += it.released(now, ChipReleaseReason.MANUAL)
    }
    changes += ChipAssignment(
        id = id,
        competitionId = competitionId,
        chipNumber = chipNumber,
        participantId = participantId,
        runId = runId,
        issuedAt = now,
        issuedWhere = where
    )
    return ChipIssue(changes = changes, reassigned = chipHolder != null && chipHolder.participantId != participantId)
}

/** Итог [issueChip]: что сохранить и был ли чип перепривязан от другого участника. */
data class ChipIssue(val changes: List<ChipAssignment>, val reassigned: Boolean)
