package com.competra.center.data.interactors

import android.util.Log
import com.competra.center.data.creator.OrienteeringCreatorAction
import com.competra.domain.models.orienteering.ByChoiceMode
import com.competra.domain.models.orienteering.NO_DISTANCE_ID
import com.competra.domain.models.orienteering.competitionRanks
import com.competra.domain.models.orienteering.ranksByScore
import com.competra.domain.models.orienteering.CourseFormat
import com.competra.domain.models.orienteering.NO_DISTANCE_ID
import com.competra.domain.models.orienteering.defaultFormat
import com.competra.domain.models.orienteering.effectiveFormat
import com.competra.domain.models.orienteering.overtimePolicyFor
import com.competra.domain.models.orienteering.OrienteeringCompetition
import com.competra.domain.models.ParticipantGroup
import com.competra.domain.models.ResultStatus
import com.competra.domain.models.orienteering.GroupProtocol
import com.competra.domain.models.orienteering.GroupWithParticipantsAndResults
import com.competra.domain.models.orienteering.OrienteeringCompetitionDetails
import com.competra.domain.models.orienteering.OrienteeringParticipant
import com.competra.domain.models.orienteering.OrienteeringResult
import com.competra.domain.models.orienteering.ParticipantWithResult
import com.competra.domain.models.orienteering.CompetitionStatus
import com.competra.domain.models.orienteering.Distance
import com.competra.domain.models.orienteering.DrawSettings
import com.competra.domain.models.orienteering.OrienteeringDirection
import com.competra.domain.models.orienteering.StartTimeMode
import com.competra.domain.models.orienteering.applyOvertimePolicy
import com.competra.domain.models.orienteering.forRun
import com.competra.domain.models.orienteering.isParticipantDeletionLocked
import com.competra.domain.models.canBeMarkedDns
import com.competra.domain.models.orienteering.effectiveControlTimeMinutes
import com.competra.domain.repository.orienteering.OrienteeringCompetitionLocalRepository
import com.competra.domain.repository.orienteering.OrienteeringCompetitionRemoteRepository
import com.competra.domain.sync.planServerMerge
import com.competra.domain.models.orienteering.PastParticipation
import com.competra.domain.sync.SyncTrigger
import com.competra.domain.repository.orienteering.CompetitionRunLocalRepository
import com.competra.domain.models.orienteering.ChipAssignment
import com.competra.domain.models.orienteering.CompetitionRuns
import kotlinx.coroutines.flow.Flow

/**
 * Интерактор для работы с соревнованиями по спортивному ориентированию.
 * Обеспечивает синхронизацию данных между локальным и удалённым репозиториями,
 * реализует основную бизнес-логику приложения.
 *
 * @param localRepository Репозиторий для работы с локальной базой данных
 * @param remoteRepository Репозиторий для работы с удалённым сервером
 * @param syncTrigger Триггер немедленной «бесшумной» синхронизации после локальной мутации
 * @param runRepository Заходы лабиринта, сетка и привязки чипов (docs/specs/labyrinth.md, chip-reuse.md)
 */
class OrienteeringCompetitionInteractor(
    private val localRepository: OrienteeringCompetitionLocalRepository,
    private val remoteRepository: OrienteeringCompetitionRemoteRepository,
    private val syncTrigger: SyncTrigger,
    private val runRepository: CompetitionRunLocalRepository,
) {

    private fun touch() = syncTrigger.requestImmediateSync()

    /**
     * Явно запускает синхронизацию накопленных локальных изменений с сервером.
     * Используется в мастере создания соревнования, где промежуточные мутации
     * сохраняются с `silent = true`, а единственная синхронизация выполняется
     * в конце флоу.
     */
    fun commitPendingChanges() {
        syncTrigger.requestImmediateSync()
    }

    suspend fun saveCompetitionNew(
        orienteeringCompetition: OrienteeringCompetition,
        silent: Boolean = false
    ): Result<OrienteeringCompetition> {
        return localRepository.saveCompetition(orienteeringCompetition).also { if (!silent) touch() }
    }

    /**
     * Сохраняет соревнование локально с пометкой isSynced=false.
     * Фактическая выгрузка на сервер выполняется фоновым SyncOrchestrator/SyncCenterWorker
     * при появлении сети.
     */
    suspend fun publishCompetitionToServer(competition: OrienteeringCompetition): Result<OrienteeringCompetition> {
        return localRepository.updateCompetition(competition).mapCatching { competition }.also { touch() }
    }

    /**
     * Помечает группы как несинхронизированные. Worker подхватит и выгрузит на сервер.
     */
    suspend fun publishGroupsToServer(
        competitionId: String,
        groups: List<ParticipantGroup>
    ): Result<Unit> {
        return runCatching {
            groups.forEach { localRepository.updateParticipantGroup(it) }
        }.also { touch() }
    }

    suspend fun updateCompetitionNew(
        orienteeringCompetition: OrienteeringCompetition,
        silent: Boolean = false
    ): Result<OrienteeringCompetition> {
        return localRepository.updateCompetition(orienteeringCompetition).mapCatching { orienteeringCompetition }
            .also { applyControlTimeToStoredResults(orienteeringCompetition.competitionId) }
            .also { if (!silent) touch() }
    }

    suspend fun updateCompetition(
        orienteeringCompetition: OrienteeringCompetition,
        participantGroups: List<ParticipantGroup>? = null
    ): OrienteeringCreatorAction {
        val competitionId = orienteeringCompetition.competitionId

        // 1. Пытаемся обновить на сервере
//        remoteRepository.updateCompetition(orienteeringCompetition).onSuccess {
//            participantGroups?.let {
//                remoteRepository.updateCompetitionParticipantsGroups(competitionId, participantGroups)
//            }
//        }

        // 2. Всегда обновляем локально
        localUpdate(orienteeringCompetition, participantGroups)

        return OrienteeringCreatorAction.FailedCompetitionCreate("Ошибка")
    }

    suspend fun localUpdate(
        orienteeringCompetition: OrienteeringCompetition,
        participantGroups: List<ParticipantGroup>?,
        silent: Boolean = false
    ) {
        localRepository.updateCompetition(orienteeringCompetition).onSuccess {
            participantGroups?.let {
                localRepository.updateParticipantsGroups(orienteeringCompetition.competitionId, participantGroups)
            }
            applyControlTimeToStoredResults(orienteeringCompetition.competitionId)
        }.onFailure {

        }
        if (!silent) touch()
    }

    /**
     * Получает соревнование по его идентификатору из локального хранилища.
     *
     * @param competitionId Идентификатор соревнования
     * @return Данные соревнования или null, если соревнование не найдено
     */
    suspend fun getCompetition(competitionId: String): OrienteeringCompetition? {
        return localRepository.getCompetition(competitionId).getOrNull()
    }

    suspend fun getCompetitionWithDetails(competitionId: String): Result<OrienteeringCompetitionDetails> {
        return localRepository.getCompetitionWithDetails(competitionId)
    }

    /**
     * Поток соревнований пользователя из локальной БД — экран показывает его сразу, не дожидаясь
     * сервера. Свежие данные с сервера подтягивает [refreshCompetitionsFromServer]: записав их
     * в БД, он вызывает новую эмиссию этого потока.
     *
     * @param userId Идентификатор пользователя
     */
    fun observeCompetitionsByUserId(userId: String): Flow<List<OrienteeringCompetition>> =
        localRepository.observeCompetitionsByUserid(userId)

    /**
     * Загружает список соревнований пользователя с сервера и сливает его с локальной БД
     * ([OrienteeringCompetitionLocalRepository.mergeCompetitionsFromServer]).
     *
     * @param userId Идентификатор пользователя
     * @return failure, если сервер недоступен или ответил ошибкой — локальные данные не меняются
     */
    suspend fun refreshCompetitionsFromServer(userId: String): Result<Unit> =
        remoteRepository.getCompetitionsByUserid().mapCatching { competitions ->
            localRepository.mergeCompetitionsFromServer(userId, competitions).getOrThrow()
        }

    /**
     * Сохраняет участника соревнования локально, затем синхронизирует с сервером.
     * При успешной синхронизации обновляет флаг isSynced в локальной БД.
     *
     * @param participant Данные участника для сохранения
     * @return Сохранённый участник или null в случае ошибки
     */
    suspend fun saveParticipant(participant: OrienteeringParticipant): OrienteeringParticipant? {
        return localRepository.saveParticipant(participant).getOrNull().also { touch() }
    }

    /**
     * Возвращает существующий результат участника по его ID, или null если записи нет.
     */
    suspend fun getResultByParticipantId(participantId: String): OrienteeringResult? {
        return localRepository.getResultByParticipant(participantId).getOrNull()
    }

    /** Результат участника в заходе ([runId] = null — соревнование без заходов). */
    suspend fun getResultByParticipantAndRun(participantId: String, runId: String?): OrienteeringResult? =
        localRepository.getResultByParticipantAndRun(participantId, runId).getOrNull()

    /** Все результаты участника (у лабиринта — по одному на заход). */
    suspend fun getResultsByParticipant(participantId: String): List<OrienteeringResult> =
        localRepository.getResultsByParticipant(participantId).getOrNull().orEmpty()

    /** Результаты соревнования, снятые чипом [chipNumber], по времени считывания (переиспользование чипов). */
    suspend fun getResultsByChipNumber(competitionId: String, chipNumber: Long): List<OrienteeringResult> =
        localRepository.getResultsByChipNumber(competitionId, chipNumber).getOrNull().orEmpty()

    // --- Заходы лабиринта и привязки чипов ---

    /** Заходы и сетка соревнования (локальные id групп и дистанций); пусто — без заходов. */
    suspend fun getRuns(competitionId: String): CompetitionRuns = runRepository.getRuns(competitionId)

    fun observeRuns(competitionId: String): Flow<CompetitionRuns> = runRepository.observeRuns(competitionId)

    /**
     * Сохраняет заходы и сетку соревнования и пересчитывает места по заходам (дистанция захода могла смениться).
     *
     * @param silent true — не запускать синхронизацию (шаги мастера создания).
     */
    suspend fun saveRuns(competitionId: String, runs: CompetitionRuns, silent: Boolean = false) {
        runRepository.saveRuns(competitionId, runs)
        if (runs.hasRuns) recalculateAllRunRanks(competitionId)
        if (!silent) touch()
    }

    /** Все результаты соревнования из локальной БД (у лабиринта — по одному на участника и заход). */
    suspend fun getCompetitionResults(competitionId: String): List<OrienteeringResult> =
        localRepository.getResultsByCompetition(competitionId).getOrNull().orEmpty()

    /** Заходы, в которых уже есть результаты, — такие заходы нельзя удалить в редакторе. */
    suspend fun getRunIdsWithResults(competitionId: String): Set<String> =
        localRepository.getResultsByCompetition(competitionId).getOrNull().orEmpty()
            .filter { !it.isDeleted && it.runId != null }
            .mapNotNull { it.runId }
            .toSet()

    /** Привязки чипов соревнования из локальной БД. */
    suspend fun getChipAssignments(
        competitionId: String
    ): List<ChipAssignment> = runRepository.getAssignments(competitionId)

    fun observeChipAssignments(competitionId: String): Flow<List<ChipAssignment>> =
        runRepository.observeAssignments(competitionId)

    /** Сохраняет изменённые привязки (выдача, освобождение, перепривязка) и запускает синхронизацию. */
    suspend fun saveChipAssignments(assignments: List<ChipAssignment>) {
        if (assignments.isEmpty()) return
        runRepository.saveAssignments(assignments)
        touch()
    }

    /**
     * Подтягивает привязки соревнования с сервера (выдача могла быть на другом телефоне).
     *
     * @return false — сервер недоступен.
     */
    suspend fun refreshChipAssignments(competitionId: String): Boolean {
        val server = remoteRepository.getChipAssignments(competitionId).getOrNull() ?: return false
        runRepository.mergeAssignmentsFromServer(server)
        return true
    }

    /**
     * Пересчитывает места во всех парах (группа, заход) соревнования с заходами — после смены сетки.
     */
    private suspend fun recalculateAllRunRanks(competitionId: String) {
        val results = localRepository.getResultsByCompetition(competitionId).getOrNull().orEmpty()
        results.filter { it.runId != null && !it.isDeleted }
            .map { it.groupId to it.runId }
            .distinct()
            .forEach { (groupId, runId) -> rankGroupRun(competitionId, groupId, runId) }
    }

    /**
     * Пересчитывает места в паре (группа, заход): места в лабиринте — по заходу; [runId] = null — как
     * раньше, по всей группе.
     */
    private suspend fun rankGroupRun(
        competitionId: String,
        groupId: Long,
        runId: String?,
        extra: OrienteeringResult? = null
    ): List<OrienteeringResult> {
        val current = localRepository.getResultForGroup(competitionId, groupId).getOrNull().orEmpty()
            .filter { it.runId == runId }
        val all = (current + listOfNotNull(extra)).distinctBy { it.participantId }
        if (all.isEmpty()) return emptyList()
        val updated = all.withRecalculatedRanks(
            format = groupFormat(competitionId, groupId, runId),
            outOfCompetitionIds = outOfCompetitionIds(competitionId)
        )
        localRepository.updateResults(updated)
        return updated
    }

    /**
     * Применяет конфликтующий результат: перезаписывает локальную запись (сохраняя её ID)
     * и синхронизирует с сервером.
     *
     * @param existing  Существующая запись в БД (сохраняем её локальный id и remoteId).
     * @param newResult Новые данные результата.
     */
    suspend fun applyConflictResult(existing: OrienteeringResult, newResult: OrienteeringResult) {
        val updated = newResult.copy(id = existing.id, remoteId = newResult.remoteId ?: existing.remoteId)
        localRepository.updateResults(listOf(updated)).onSuccess {
            updateResultsAndRanks(updated)
        }
        touch()
    }

    /**
     * Обновляет список участников в локальном хранилище.
     *
     * @param participants Список участников для обновления
     */
    suspend fun updateParticipants(participants: List<OrienteeringParticipant>) {
        localRepository.updateParticipants(participants = participants)
        touch()
    }

    suspend fun syncParticipantsAfterDraw(participants: List<OrienteeringParticipant>) {
        if (participants.isEmpty()) return
        // Локально пометить участников как несинхронизированные.
        // SyncCenterWorker сам выгрузит их на сервер с актуальными remoteId групп/соревнования.
        localRepository.updateParticipants(participants)
        touch()
    }

    /**
     * Помечает соревнование на удаление (soft-delete) и запускает синхронизацию.
     *
     * Запись остаётся в локальной БД с isDeleted=true и исчезает из списков пользователя.
     * SyncCenterWorker отправит DELETE на сервер и после успеха физически удалит запись
     * вместе со всеми связанными данными. Если соревнование ни разу не было на сервере,
     * Worker удалит его локально сразу.
     *
     * @param competitionId Идентификатор соревнования.
     * @return Result операции пометки на удаление.
     */
    suspend fun deleteCompetition(competitionId: String): Result<Unit> {
        return localRepository.markCompetitionDeleted(competitionId).also { touch() }
    }

    /**
     * Помечает участника на удаление (soft-delete) и запускает синхронизацию.
     *
     * Участник сразу исчезает из списков; SyncCenterWorker отправит DELETE на сервер и после
     * успеха физически удалит запись. Без этого серверная копия возвращала бы участника
     * при следующей загрузке данных.
     *
     * После старта соревнования удаление запрещено ([isParticipantDeletionLocked]) —
     * неявку отмечают через [setParticipantDns].
     *
     * @param participant Участник для удаления
     * @return Result операции пометки на удаление; failure, если соревнование уже стартовало
     */
    suspend fun deleteParticipant(participant: OrienteeringParticipant): Result<Unit> {
        val status = localRepository.getCompetition(participant.competitionId).getOrNull()?.competition?.status
        if (status?.isParticipantDeletionLocked == true) {
            return Result.failure(IllegalStateException("Соревнование уже стартовало — участника нельзя удалить"))
        }
        return localRepository.markParticipantDeleted(participant.id).also { touch() }
    }

    /**
     * Удаляет участника, ошибочно внесённого при разборе считывания (режим «Регистрация на финише»).
     *
     * В этом режиме участников заводят прямо на финише, поэтому запрет удаления после старта
     * ([isParticipantDeletionLocked]) не действует — сервер разрешает то же самое. Результат
     * участника, если он был, помечается на удаление, места в группе пересчитываются.
     *
     * @return failure, если соревнование не в режиме «Регистрация на финише».
     */
    suspend fun deleteParticipantAtFinish(participant: OrienteeringParticipant): Result<Unit> {
        val competition = localRepository.getCompetition(participant.competitionId).getOrNull()
        if (competition?.isFinishRegistration != true) {
            return Result.failure(
                IllegalStateException("Удалять участников на финише можно только в режиме «Регистрация на финише»")
            )
        }
        localRepository.getResultsByParticipant(participant.id).getOrNull().orEmpty().forEach { result ->
            localRepository.updateResults(listOf(result.cleared().copy(isDeleted = true)))
            recalculateGroupRanks(result.competitionId, result.groupId)
        }
        return localRepository.markParticipantDeleted(participant.id).also { touch() }
    }

    /**
     * Сбрасывает результат участника в «зарегистрирован, без результата» (статус REGISTERED) —
     * например, когда организатор отвязал чип, считанный не тому участнику. Места в группе
     * пересчитываются.
     */
    suspend fun clearParticipantResult(result: OrienteeringResult) {
        applyConflictResult(result, result.cleared())
    }

    /**
     * Пересчитывает места в группе по уже сохранённым результатам — например, после того как
     * участник с результатом ушёл из группы (сменил группу или удалён).
     */
    suspend fun recalculateGroupRanks(competitionId: String, groupId: Long) {
        val results = localRepository.getResultForGroup(competitionId, groupId).getOrNull().orEmpty()
        if (results.isEmpty()) return
        // Места считаются в каждом заходе отдельно; без заходов — одна «пара» с runId = null.
        results.map { it.runId }.distinct().forEach { runId -> rankGroupRun(competitionId, groupId, runId) }
        touch()
    }

    /**
     * Удаляет результат (помечает на удаление — синхронизация удалит его на сервере) и пересчитывает
     * места его пары (группа, заход). Нужен лабиринту: результат, записанный не в тот заход.
     */
    suspend fun deleteResult(result: OrienteeringResult) {
        localRepository.updateResults(listOf(result.cleared().copy(isDeleted = true)))
        rankGroupRun(result.competitionId, result.groupId, result.runId)
        touch()
    }

    /** Результат без времени, отметок и места — участник просто зарегистрирован. */
    private fun OrienteeringResult.cleared(): OrienteeringResult = copy(
        status = ResultStatus.REGISTERED,
        startTime = null,
        finishTime = null,
        totalTime = null,
        rank = null,
        splits = emptyList(),
        totalScore = null,
        scorePenalty = 0,
        isStatusManual = false,
        isEdited = false,
        readAt = null
    )

    /**
     * Ставит или снимает участнику статус «Не стартовал» (DNS) и пересчитывает места в группе.
     *
     * DNS ставится только участнику без результата или со статусом REGISTERED/DNF
     * ([canBeMarkedDns]). При снятии статус возвращается в DNF, если соревнование уже
     * завершено (как у остальных неявившихся, см. [markNonFinishedAsDNF]), иначе — в REGISTERED.
     *
     * @param participant Участник.
     * @param isDns true — отметить «Не стартовал», false — снять отметку.
     * @return Result операции; failure, если текущий статус результата не допускает изменение.
     */
    suspend fun setParticipantDns(participant: OrienteeringParticipant, isDns: Boolean): Result<Unit> = runCatching {
        val runs = runRepository.getRuns(participant.competitionId)
        if (runs.hasRuns) {
            setParticipantDnsInRuns(participant, isDns, runs)
            return@runCatching
        }
        val existing = localRepository.getResultByParticipant(participant.id).getOrNull()
        val updated = if (isDns) {
            check(existing?.status.canBeMarkedDns) { "У участника уже есть результат — отметить «Не стартовал» нельзя" }
            existing?.copy(status = ResultStatus.DNS, finishTime = null, totalTime = null, rank = null)
                ?: OrienteeringResult(
                    competitionId = participant.competitionId,
                    participantId = participant.id,
                    groupId = participant.groupId,
                    startTime = null,
                    finishTime = null,
                    totalTime = null,
                    rank = null,
                    status = ResultStatus.DNS,
                    penaltyTime = 0,
                    splits = null
                )
        } else {
            checkNotNull(
                existing?.takeIf { it.status == ResultStatus.DNS }
            ) { "Участник не отмечен как «Не стартовал»" }
            val competitionStatus = localRepository.getCompetition(participant.competitionId)
                .getOrNull()?.competition?.status
            val isFinished = competitionStatus == CompetitionStatus.FINISHED ||
                competitionStatus == CompetitionStatus.ARCHIVED
            existing.copy(status = if (isFinished) ResultStatus.DNF else ResultStatus.REGISTERED)
        }
        if (existing == null) {
            localRepository.saveParticipantResult(updated).getOrThrow()
        } else {
            localRepository.updateResults(listOf(updated)).getOrThrow()
        }
        updateResultsAndRanks(updated)
    }

    /**
     * «Не стартовал» в соревновании с заходами: ставится во всех заходах группы, где у участника ещё нет
     * результата (или REGISTERED/DNF); снимается — во всех заходах с DNS.
     */
    private suspend fun setParticipantDnsInRuns(
        participant: OrienteeringParticipant,
        isDns: Boolean,
        runs: CompetitionRuns
    ) {
        val existingByRun = localRepository.getResultsByParticipant(participant.id).getOrNull().orEmpty()
            .filterNot { it.isDeleted }.associateBy { it.runId }
        val groupRuns = runs.runsOfGroup(participant.groupId)
        if (isDns) {
            val targets = groupRuns.filter { existingByRun[it.id]?.status.canBeMarkedDns }
            check(targets.isNotEmpty()) { "У участника уже есть результаты — отметить «Не стартовал» нельзя" }
            targets.forEach { run ->
                val existing = existingByRun[run.id]
                val updated = existing?.copy(status = ResultStatus.DNS, finishTime = null, totalTime = null, rank = null)
                    ?: OrienteeringResult(
                        competitionId = participant.competitionId,
                        participantId = participant.id,
                        groupId = participant.groupId,
                        status = ResultStatus.DNS,
                        runId = run.id
                    )
                if (existing == null) localRepository.saveParticipantResult(updated).getOrThrow()
                else localRepository.updateResults(listOf(updated)).getOrThrow()
                rankGroupRun(participant.competitionId, participant.groupId, run.id)
            }
        } else {
            val dns = existingByRun.values.filter { it.status == ResultStatus.DNS }
            check(dns.isNotEmpty()) { "Участник не отмечен как «Не стартовал»" }
            val competitionStatus = localRepository.getCompetition(
                participant.competitionId
            ).getOrNull()?.competition?.status
            val isFinished = competitionStatus == CompetitionStatus.FINISHED || competitionStatus == CompetitionStatus.ARCHIVED
            localRepository.updateResults(
                dns.map { it.copy(status = if (isFinished) ResultStatus.DNF else ResultStatus.REGISTERED) }
            ).getOrThrow()
            dns.forEach { rankGroupRun(participant.competitionId, participant.groupId, it.runId) }
        }
        touch()
    }

    /**
     * Обновляет участника только в локальной базе данных.
     *
     * @param participant Участник для обновления
     * @return Result операции локального сохранения
     */
    suspend fun updateParticipantLocally(participant: OrienteeringParticipant): Result<Any> {
        val previous = localRepository.getParticipants(participant.competitionId).getOrNull()
            ?.find { it.id == participant.id }
        val saved = localRepository.updateParticipants(listOf(participant))
        // Участник ВК не получает места, поэтому смена флага сдвигает места всей группы.
        if (saved.isSuccess && previous != null && previous.isOutOfCompetition != participant.isOutOfCompetition) {
            localRepository.getResultByParticipant(participant.id).getOrNull()?.let { result ->
                recalculateGroupRanks(result.competitionId, result.groupId)
            }
        }
        return saved.also { touch() }
    }

    /**
     * Синхронизирует участника с сервером.
     * При успехе обновляет флаг isSynced в локальной БД.
     *
     * @param participant Участник для синхронизации
     */
    /**
     * Локально помечает участника как несинхронизированного. Worker подхватит и выгрузит на сервер.
     */
    suspend fun syncParticipantWithServer(participant: OrienteeringParticipant) {
        localRepository.updateParticipants(listOf(participant))
        touch()
    }

    /**
     * Создаёт информацию о группах участников для соревнования.
     *
     * Внутренняя функция, которая:
     * 1. Пытается сохранить группы на сервере
     * 2. При успехе - сохраняет их локально
     * 3. При неудаче - сохраняет только локально
     *
     * @param competitionId Идентификатор соревнования
     * @param participantGroups Список групп участников для сохранения
     */
    /**
     * Сохраняет группы локально. Worker позже выгрузит их на сервер.
     */
    suspend fun createParticipantsGroupsInfo(
        competitionId: String,
        participantGroups: List<ParticipantGroup>
    ) {
        localSaveParticipantGroups(participantGroups)
    }

    suspend fun localSaveParticipantGroups(
        participantGroups: List<ParticipantGroup>,
        silent: Boolean = false
    ) {
        localRepository.saveParticipantsGroups(participantGroups)
        participantGroups.firstOrNull()?.let { applyControlTimeToStoredResults(it.competitionId) }
        if (!silent) touch()
    }

    suspend fun updateParticipantGroup(
        participantGroup: ParticipantGroup,
        silent: Boolean = false
    ): Result<Any> {
        return localRepository.updateParticipantGroup(participantGroup)
            .also { applyControlTimeToStoredResults(participantGroup.competitionId) }
            .also { if (!silent) touch() }
    }

    /**
     * Приводит уже сохранённые результаты соревнования в соответствие с текущим контрольным
     * временем и политикой его применения, пересчитывая места.
     *
     * Сервер делает то же самое у себя при изменении настроек (ResultRanking в проекте eSport);
     * локальный пересчёт нужен, чтобы судья видел актуальные статусы сразу и офлайн.
     * Статусы выводятся заново, поэтому снятие обратимо: вернули IGNORE — вернулись места.
     */
    suspend fun applyControlTimeToStoredResults(competitionId: String) {
        val competition = localRepository.getCompetition(competitionId).getOrNull() ?: return
        val groups = localRepository.getResultByGroups(competitionId).getOrNull() ?: return
        val distances = localRepository.getDistances(competitionId).getOrNull().orEmpty()
        val runs = runRepository.getRuns(competitionId)
        if (runs.hasRuns) {
            applyControlTimeToRunResults(competition, groups, runs)
            return
        }

        val updated = groups.flatMap { groupData ->
            val controlTimeMinutes = effectiveControlTimeMinutes(groupData.group, competition)
            // Формат и политика КВ — по дистанции группы (у соревнования может быть несколько форматов).
            val format = groupData.group.effectiveFormat(distances, competition.defaultFormat)
            val results = groupData.participants.mapNotNull { it.result }
            val derived = results.map { result ->
                // Ручной статус организатора («Снят» / «Засчитать») контрольное время не перетирает.
                if (result.isStatusManual) return@map result
                val status = applyOvertimePolicy(
                    status = result.status,
                    totalTimeSeconds = result.totalTime,
                    controlTimeMinutes = controlTimeMinutes,
                    policy = competition.overtimePolicyFor(format)
                )
                if (status == result.status) {
                    result
                } else {
                    result.copy(
                        status = status,
                        rank = if (status == ResultStatus.OVERTIME) null else result.rank
                    )
                }
            }
            // Места пересчитываем всегда: смена формата дистанции меняет их и без смены статусов.
            val reranked = derived.withRecalculatedRanks(
                format,
                groupData.participants.filter { it.participant.isOutOfCompetition }.mapTo(
                    mutableSetOf()
                ) { it.participant.id }
            )
            // Ничего не поменялось — не трогаем БД: функция вызывается при каждом сохранении настроек.
            if (reranked.sortedBy { it.id } == results.sortedBy { it.id }) emptyList() else reranked
        }

        if (updated.isNotEmpty()) {
            localRepository.updateResults(updated)
        }
    }

    /**
     * [applyControlTimeToStoredResults] для соревнования с заходами: КВ и места — в каждой паре
     * (группа, заход), формат — по дистанции захода.
     */
    private suspend fun applyControlTimeToRunResults(
        competition: OrienteeringCompetition,
        groups: List<GroupWithParticipantsAndResults>,
        runs: CompetitionRuns
    ) {
        val allResults = localRepository.getResultsByCompetition(competition.competitionId).getOrNull().orEmpty()
            .filter { it.runId != null && !it.isDeleted }
        groups.forEach { groupData ->
            val controlTimeMinutes = effectiveControlTimeMinutes(groupData.group, competition)
            allResults.filter { it.groupId == groupData.group.groupId }.groupBy { it.runId }.forEach { (runId, results) ->
                if (runs.run(runId) == null) return@forEach
                val format = groupFormat(competition.competitionId, groupData.group.groupId, runId)
                val derived = results.map { result ->
                    if (result.isStatusManual) return@map result
                    val status = applyOvertimePolicy(
                        status = result.status,
                        totalTimeSeconds = result.totalTime,
                        controlTimeMinutes = controlTimeMinutes,
                        policy = competition.overtimePolicyFor(format)
                    )
                    if (status == result.status) result
                    else result.copy(status = status, rank = if (status == ResultStatus.OVERTIME) null else result.rank)
                }
                val reranked = derived.withRecalculatedRanks(
                    format,
                    groupData.participants.filter { it.participant.isOutOfCompetition }.mapTo(
                        mutableSetOf()
                    ) { it.participant.id }
                )
                if (reranked.sortedBy { it.id } != results.sortedBy { it.id }) localRepository.updateResults(reranked)
            }
        }
    }

    /**
     * Получает список участников соревнования из локального хранилища.
     *
     * @param competitionId Идентификатор соревнования
     * @return Result со списком участников или ошибкой
     */
    suspend fun getParticipants(competitionId: String): Result<List<OrienteeringParticipant>> {
        return localRepository.getParticipants(competitionId = competitionId)
    }

    /**
     * Поток участников соревнования из локального хранилища: эмитит заново при каждом изменении
     * (дозаявка, правка времени старта, данные с сервера).
     *
     * @param competitionId Идентификатор соревнования
     */
    fun observeParticipants(competitionId: String): Flow<List<OrienteeringParticipant>> =
        localRepository.observeParticipants(competitionId)

    /**
     * Получает участника соревнования по номеру чипа.
     *
     * @param competitionId Идентификатор соревнования
     * @param chipNumber Номер чипа участника
     * @return Result с данными участника или ошибкой
     */
    suspend fun getParticipantByChipNumber(
        competitionId: String,
        chipNumber: Int
    ): Result<OrienteeringParticipant> {
        return localRepository.getParticipantByChipNumber(
            competitionId = competitionId,
            chipNumber = chipNumber
        )
    }

    /**
     * Получает группу участников по её идентификатору.
     *
     * @param groupId Идентификатор группы
     * @return Result с данными группы или ошибкой
     */
    suspend fun getParticipantGroup(groupId: Long): Result<ParticipantGroup> {
        return localRepository.getParticipantGroup(groupId)
    }

    /**
     * Сохраняет результат участника локально, пересчитывает места,
     * затем синхронизирует результат с сервером.
     * При успешной синхронизации обновляет флаг isSynced в локальной БД.
     */
    suspend fun saveParticipantResult(orienteeringResult: OrienteeringResult) {
        localRepository.saveParticipantResult(orienteeringResult).onSuccess { savedId ->
            val savedResult = orienteeringResult.copy(id = savedId as Long)
            updateResultsAndRanks(newResults = savedResult)
        }.onFailure {
            Log.d("LOG_TAG", "saveParticipantResult: ${it.message}")
        }
        touch()
    }

    /**
     * Пересчитывает места (rank) для списка результатов соревнования.
     *
     * Алгоритм работы:
     * 1. Фильтрует только финишировавших участников (status = FINISHED)
     * 2. Сортирует их по возрастанию общего времени (totalTime + penaltyTime)
     * 3. Присваивает места, начиная с 1
     * 4. Обрабатывает участников с одинаковым временем - присваивает одинаковые места
     * 5. Сохраняет исходные места для не финишировавших участников
     *
     * @param results Исходный список результатов
     * @return Новый список результатов с пересчитанными местами
     */
    fun recalculateRanks(results: List<OrienteeringResult>): List<OrienteeringResult> {
        // Разделяем финишировавших и остальных
        val (finished, others) = results.partition { it.status == ResultStatus.FINISHED }

        if (finished.isEmpty()) return results

        // Сортируем финишировавших по общему времени (totalTime + penaltyTime)
        val sortedFinished = finished.sortedBy { result ->
            (result.totalTime ?: Long.MAX_VALUE) + (result.penaltyTime)
        }

        // Пересчитываем места с учетом возможных совпадений времени
        var currentRank = 1
        var previousTime: Long? = null
        var skipCount = 0

        val rankedFinished = sortedFinished.mapIndexed { index, result ->
            val totalTimeWithPenalty = (result.totalTime ?: Long.MAX_VALUE) + result.penaltyTime

            when {
                // Если это первый участник или время отличается от предыдущего
                previousTime == null || totalTimeWithPenalty != previousTime -> {
                    currentRank = index + 1 - skipCount
                    previousTime = totalTimeWithPenalty
                    result.copy(rank = currentRank)
                }
                // Если время совпадает с предыдущим - присваиваем то же место
                else -> {
                    skipCount++
                    result.copy(rank = currentRank)
                }
            }
        }

        // Возвращаем все результаты (финишировавшие с новыми местами, остальные без изменений)
        return rankedFinished + others
    }

    /**
     * Пересчитывает места с учётом формата соревнования: для score-О (BY_CHOICE + [ByChoiceMode.SCORE]) —
     * по сумме баллов убыв. с тай-брейком по времени прохождения дистанции, для остальных форматов,
     * в т.ч. «по выбору» с минимумом КП, — по общему времени с учётом штрафа (возрастание).
     *
     * Тай-брейк BY_CHOICE использует [OrienteeringResult.totalTime] (finish - start участника),
     * а не [OrienteeringResult.finishTime] (абсолютное время по часам) — при разных/интервальных
     * стартах абсолютное время финиша не отражает, кто пробежал быстрее.
     *
     * Участники вне конкурса ([outOfCompetitionIds]) места не получают (rank = null) и места
     * остальных не сдвигают. Равные результаты делят место по [competitionRanks] (1, 1, 3).
     * Та же логика на сервере — ResultRanking.recalculateGroup в eSport.
     *
     * @param outOfCompetitionIds id участников вне конкурса ([OrienteeringParticipant.isOutOfCompetition]).
     */
    fun recalculateRanksV2(
        results: List<OrienteeringResult>,
        direction: OrienteeringDirection = OrienteeringDirection.FORWARD,
        byChoiceMode: ByChoiceMode = ByChoiceMode.DEFAULT,
        outOfCompetitionIds: Set<String> = emptySet()
    ): List<OrienteeringResult> {
        val (allFinished, others) = results.partition { it.status == ResultStatus.FINISHED }
        val (outOfCompetition, finished) = allFinished.partition { it.participantId in outOfCompetitionIds }
        val byScore = ranksByScore(direction, byChoiceMode)
        val unranked = outOfCompetition.map { it.copy(rank = null) }

        if (finished.isEmpty()) return unranked + others

        val sortedFinished = if (byScore) {
            finished.sortedWith(
                compareByDescending<OrienteeringResult> { it.totalScore ?: 0 }
                    .thenBy { it.totalTime ?: Long.MAX_VALUE }
            )
        } else {
            finished.sortedBy { (it.totalTime ?: Long.MAX_VALUE) + it.penaltyTime }
        }

        // Для score-О ключ должен включать totalTime — иначе два участника с одинаковыми
        // очками, но разным временем (тай-брейк уже учтён сортировкой выше), получат одно и то
        // же место вместо разных.
        fun rankKey(result: OrienteeringResult): Any = if (byScore) {
            (result.totalScore ?: 0) to (result.totalTime ?: Long.MAX_VALUE)
        } else {
            (result.totalTime ?: Long.MAX_VALUE) + result.penaltyTime
        }

        val ranks = competitionRanks(sortedFinished.map(::rankKey))
        val rankedFinished = sortedFinished.mapIndexed { index, result -> result.copy(rank = ranks[index]) }

        return rankedFinished + unranked + others
    }

    /** Обновляет места по формату [format] группы и возвращает отсортированный список. */
    fun List<OrienteeringResult>.withRecalculatedRanks(
        format: CourseFormat,
        outOfCompetitionIds: Set<String> = emptySet()
    ): List<OrienteeringResult> = withRecalculatedRanks(format.direction, format.byChoiceMode, outOfCompetitionIds)

    /**
     * Эффективный формат группы — по её дистанции, иначе формат соревнования (см. [CourseFormat]).
     * Места и проверка отметок в группе считаются по нему.
     */
    suspend fun groupFormat(competitionId: String, groupId: Long, runId: String? = null): CourseFormat {
        val competition = localRepository.getCompetition(competitionId).getOrNull()
        val distance = groupDistanceId(competitionId, groupId, runId)
            ?.let { localRepository.getDistanceById(it).getOrNull() }
        return distance.effectiveFormat(competition)
    }

    /**
     * Дистанция группы: в заходе [runId] — из сетки «группа × заход», без заходов — дистанция группы.
     * null — не назначена.
     */
    suspend fun groupDistanceId(competitionId: String, groupId: Long, runId: String?): Long? {
        if (runId != null) return runRepository.getRuns(competitionId).distanceIdFor(runId, groupId)
        return localRepository.getParticipantGroup(groupId).getOrNull()?.distanceId?.takeIf { it != NO_DISTANCE_ID }
    }

    /**
     * Расширение для списка OrienteeringResult - обновляет ранги и возвращает отсортированный список
     */
    fun List<OrienteeringResult>.withRecalculatedRanks(
        direction: OrienteeringDirection = OrienteeringDirection.FORWARD,
        byChoiceMode: ByChoiceMode = ByChoiceMode.DEFAULT,
        outOfCompetitionIds: Set<String> = emptySet()
    ): List<OrienteeringResult> {
        return recalculateRanksV2(
            this,
            direction,
            byChoiceMode,
            outOfCompetitionIds
        ).sortedBy { it.rank ?: Int.MAX_VALUE }
    }

    /** id участников соревнования вне конкурса — для пересчёта мест по локальной БД. */
    private suspend fun outOfCompetitionIds(competitionId: String): Set<String> =
        localRepository.getParticipants(competitionId).getOrNull().orEmpty()
            .filter { it.isOutOfCompetition }
            .mapTo(mutableSetOf()) { it.id }

    /**
     * Пример использования в Interactor/Repository:
     */
    suspend fun updateResultsAndRanks(
        newResults: OrienteeringResult
    ): List<OrienteeringResult> {
        // Места — в паре (группа, заход): у лабиринта у участника по результату на заход.
        val updatedResults = rankGroupRun(
            newResults.competitionId,
            newResults.groupId,
            newResults.runId,
            extra = newResults
        )
        touch()

        return updatedResults
    }

    suspend fun getResultsByGroups(competitionId: String): Result<List<GroupWithParticipantsAndResults>> {
        return localRepository.getResultByGroups(competitionId)
    }

    /**
     * Результаты с сервера, а не из локальной БД. Нужны для завершённых соревнований: результаты
     * могли быть внесены не с этого устройства (другой судейский телефон, веб), фоновая
     * синхронизация только выгружает локальные изменения и не скачивает чужие результаты обратно.
     *
     * У серверных [ParticipantGroup] не бывает осмысленного локального groupId (см. комментарий
     * в ParticipantGroupResponse.toDomain() — "устанавливается при zip-сопоставлении"), поэтому
     * здесь groupId явно проставляется равным remoteId — иначе у всех групп groupId=0 и экраны
     * группового просмотра (таблица сплитов, график гонки) не могут найти нужную группу.
     */
    suspend fun getResultsByGroupsRemote(competitionId: String): Result<List<GroupWithParticipantsAndResults>> {
        return runCatching {
            val groups = remoteRepository.getCompetitionParticipantsGroups(competitionId).getOrThrow()
            val participants = remoteRepository.getParticipantsForCompetition(competitionId).getOrThrow()
            val results = remoteRepository.getResultsByCompetition(competitionId).getOrThrow()

            val resultsByParticipant = results.associateBy { it.participantId }
            val participantsByGroup = participants.groupBy { it.groupId }
            // У серверной группы distanceId — серверный id дистанции. Экраны ищут дистанцию (формат,
            // КП, баллы) в локальной БД по локальному id — переводим, иначе группа с дистанцией
            // «по выбору» показывалась бы в формате соревнования (сортировка по времени, без баллов).
            val localDistanceIdByRemote = localRepository.getDistances(competitionId).getOrNull().orEmpty()
                .mapNotNull { distance -> distance.remoteId?.let { it to distance.id } }
                .toMap()

            groups.map { group ->
                val groupParticipants = participantsByGroup[group.remoteId] ?: emptyList()
                GroupWithParticipantsAndResults(
                    group = group.copy(
                        groupId = group.remoteId ?: 0L,
                        distanceId = localDistanceIdByRemote[group.distanceId] ?: NO_DISTANCE_ID
                    ),
                    participants = groupParticipants.map { participant ->
                        ParticipantWithResult(participant = participant, result = resultsByParticipant[participant.id])
                    }
                )
            }
        }
    }

    /**
     * Результаты для отображения: для завершённых соревнований — с сервера (см.
     * [getResultsByGroupsRemote], с fallback на локальные при ошибке сети), для остальных —
     * из локальной БД без сетевых запросов. Общая точка входа для всех экранов, показывающих
     * результаты/сплиты/график гонки (экран результатов, таблица сплитов группы, график гонки,
     * сплиты участника).
     */
    suspend fun getResultsByGroupsAuto(competitionId: String): List<GroupWithParticipantsAndResults> {
        val isFinished = getCompetition(competitionId)?.competition?.status in
            listOf(CompetitionStatus.FINISHED, CompetitionStatus.ARCHIVED)
        return if (isFinished) {
            getResultsByGroupsRemote(competitionId).getOrNull()
                ?: getResultsByGroups(competitionId).getOrNull()
                ?: emptyList()
        } else {
            getResultsByGroups(competitionId).getOrNull() ?: emptyList()
        }
    }

    /**
     * Протокол группы для таблицы сплитов и графиков организатора.
     *
     * Заходы ведутся по локальной БД, как и экран результатов: сетка заходов хранит локальные id групп.
     *
     * @param groupId Id группы с экрана результатов.
     * @param runId Заход; null — соревнование без заходов.
     * @return null — группы нет или она не бежит заход [runId].
     */
    suspend fun getGroupProtocol(competitionId: String, groupId: Long, runId: String?): GroupProtocol? =
        if (runId == null) {
            getResultsByGroupsAuto(competitionId).firstOrNull { it.group.groupId == groupId }
                ?.let { GroupProtocol(it, getDistanceById(it.group.distanceId).getOrNull()) }
        } else {
            getRunGroupProtocol(competitionId, groupId, runId)
        }

    private suspend fun getRunGroupProtocol(competitionId: String, groupId: Long, runId: String): GroupProtocol? {
        val runs = getRuns(competitionId)
        val distanceId = runs.distanceIdFor(runId, groupId) ?: return null
        return getResultsByGroups(competitionId).getOrNull().orEmpty().firstOrNull { it.group.groupId == groupId }
            ?.let { group ->
                GroupProtocol(
                    results = group.forRun(runId, runs, getCompetitionResults(competitionId)),
                    distance = getDistanceById(distanceId).getOrNull(),
                    run = runs.run(runId)
                )
            }
    }

    /**
     * Утверждает результаты соревнования, делая их недоступными для редактирования.
     *
     * @param competitionId Идентификатор соревнования.
     * @return Результат операции.
     */
    suspend fun approveResults(competitionId: String): Result<Any> {
        return localRepository.updateIsEditableForCompetition(competitionId, false).also { touch() }
    }

    /**
     * Обновляет результат участника и пересчитывает ранги в группе.
     *
     * @param orienteeringResult Результат для обновления.
     */
    suspend fun updateParticipantResult(orienteeringResult: OrienteeringResult) {
        localRepository.updateResults(listOf(orienteeringResult)).onSuccess {
            updateResultsAndRanks(orienteeringResult)
        }
        touch()
    }

    /**
     * Батчево накатывает результаты, распознанные при импорте из HTML-протокола (восстановление
     * после сбоя): bulk-upsert через [OrienteeringCompetitionLocalRepository.saveResults]
     * (в отличие от updateResults, корректно создаёт и отсутствующие строки), затем пересчитывает
     * места по каждой затронутой группе — аналогично [updateResultsAndRanks], но одним проходом.
     */
    suspend fun importResults(results: List<OrienteeringResult>): Result<Any> {
        if (results.isEmpty()) return Result.success(Unit)

        return localRepository.saveResults(results).onSuccess {
            val affectedGroups = results.map { Triple(it.competitionId, it.groupId, it.runId) }.distinct()
            affectedGroups.forEach { (competitionId, groupId, runId) -> rankGroupRun(competitionId, groupId, runId) }
            touch()
        }
    }

    /**
     * Загружает дистанции и группы участников с сервера и синхронизирует их в локальную БД.
     *
     * Алгоритм:
     * 1. Получает дистанции с сервера и сливает с локальными по правилам [planServerMerge]
     *    (update/insert/удаление пропавших с сервера)
     * 2. Перезагружает дистанции из локальной БД, строит карту remoteId → localId
     * 3. Получает группы с сервера, конвертирует distanceId (remote → local) и сливает с локальными
     *    ([OrienteeringCompetitionLocalRepository.mergeParticipantGroupsFromServer])
     *
     * Дистанция или группа с несинхронизированными изменениями (isSynced == false, в т.ч. пометка
     * на удаление) серверной копией не перезаписывается и не удаляется — иначе ещё не запушенная
     * правка (например, номера финишного КП) тихо затиралась бы устаревшими серверными данными и
     * навсегда помечалась бы как синхронизированная.
     *
     * @param remoteCompetitionId Серверный ID соревнования.
     * @param localCompetitionId Локальный ID соревнования в Room.
     * @return true, если сервер ответил и данные слиты; false — сервер недоступен (локальная БД не тронута).
     */
    suspend fun fetchAndSyncFromServer(competitionId: String): Boolean {
        val serverDistances = remoteRepository
            .getDistancesForCompetition(competitionId)
            .getOrNull() ?: return false

        // Включает и помеченные на удаление (isDeleted) — иначе их «воскресит» вставка с сервера.
        // Локальный id дистанции автогенерируемый, поэтому сопоставляем по remoteId.
        val distancePlan = planServerMerge(
            local = localRepository.getDistances(competitionId).getOrNull().orEmpty(),
            server = serverDistances.filter { it.remoteId != null },
            localKey = { it.remoteId },
            serverKey = { it.remoteId!! },
            isLocalSynced = { it.isSynced },
            isLocalOnServer = { it.remoteId != null }
        )
        // Дистанция удалена на сервере (например, из веба) — удаляем и локально
        distancePlan.toDelete.forEach { localRepository.purgeDistanceLocally(it.id) }
        distancePlan.toUpdate.forEach { (local, server) ->
            localRepository.updateDistance(server.copy(id = local.id), markUnsynced = false)
        }
        distancePlan.toInsert.forEach { server ->
            localRepository.saveDistance(server, markUnsynced = false)
        }

        val remoteToLocalDistanceId = localRepository.getDistances(competitionId)
            .getOrNull().orEmpty()
            .filter { it.remoteId != null }
            .associate { it.remoteId!! to it.id }

        val serverGroups = remoteRepository
            .getCompetitionParticipantsGroups(competitionId)
            .getOrNull() ?: return false

        val fixedGroups = serverGroups.map { group ->
            group.copy(
                competitionId = competitionId,
                // Неизвестный id (дистанцию удалили) — «не назначена»: иначе серверный id мог бы
                // совпасть с локальным PK чужой дистанции.
                distanceId = remoteToLocalDistanceId[group.distanceId] ?: NO_DISTANCE_ID
            )
        }
        localRepository.mergeParticipantGroupsFromServer(competitionId, fixedGroups)
        fetchRunsFromServer(competitionId, remoteToLocalDistanceId)
        return true
    }

    /**
     * Заходы и сетка с сервера: id групп и дистанций переводятся в локальные. Невыгруженные локальные
     * правки заходов не перетираются. Клетки с неизвестной группой или дистанцией пропускаются.
     */
    private suspend fun fetchRunsFromServer(competitionId: String, remoteToLocalDistanceId: Map<Long, Long>) {
        if (runRepository.hasUnsyncedRuns(competitionId)) return
        val server = remoteRepository.getRuns(competitionId).getOrNull() ?: return
        val remoteToLocalGroupId = localRepository.getCompetitionWithDetails(competitionId).getOrNull()
            ?.groupsWithParticipants.orEmpty()
            .mapNotNull { g -> g.group.remoteId?.let { it to g.group.groupId } }
            .toMap()
        val grid = server.grid.mapNotNull { cell ->
            val group = remoteToLocalGroupId[cell.groupId] ?: return@mapNotNull null
            val distance = remoteToLocalDistanceId[cell.distanceId] ?: return@mapNotNull null
            cell.copy(groupId = group, distanceId = distance)
        }
        runRepository.saveRuns(competitionId, CompetitionRuns(server.runs, grid), markUnsynced = false)
    }

    /**
     * История участников организатора с сервера — все его соревнования, кроме [excludeCompetitionId]
     * и тестовых, в том числе не загруженные на это устройство. В локальную БД не пишется.
     */
    suspend fun getServerParticipantHistory(excludeCompetitionId: String): Result<List<PastParticipation>> =
        remoteRepository.getParticipantHistory(excludeCompetitionId)

    /**
     * Загружает участников с сервера и синхронизирует их в локальную БД.
     *
     * Алгоритм:
     * 1. Получает участников с сервера по remoteCompetitionId
     * 2. Строит карту server groupId → local groupId (по remoteId группы)
     * 3. Сливает серверный снимок с локальным по правилам [planServerMerge]:
     *    - синхронизированный участник обновляется серверной версией;
     *    - участник с неотправленными изменениями (правка или пометка на удаление) не трогается —
     *      его выгрузит push, конфликт решит сервер (409 → ConflictResolver);
     *    - новый серверный участник вставляется;
     *    - синхронизированный участник, пропавший с сервера (например, отменил регистрацию
     *      из веба — бэкенд удаляет запись), удаляется локально.
     *
     * Вызывать ПОСЛЕ fetchAndSyncFromServer, чтобы группы уже были синхронизированы.
     *
     * @param remoteCompetitionId Серверный ID соревнования.
     * @param localCompetitionId Локальный ID соревнования в Room.
     * @return true, если сервер ответил и участники слиты; false — сервер недоступен.
     */
    suspend fun fetchAndSyncParticipantsFromServer(competitionId: String): Boolean {
        val serverParticipants = remoteRepository
            .getParticipantsForCompetition(competitionId)
            .getOrNull() ?: return false

        // Карта serverGroupId → localGroupId для корректной привязки участника к группе
        val remoteToLocalGroupId = localRepository.getCompetitionWithDetails(competitionId)
            .getOrNull()
            ?.groupsWithParticipants
            ?.map { it.group }
            ?.filter { it.remoteId != null }
            ?.associate { it.remoteId!! to it.groupId }
            ?: emptyMap()

        // Включает и помеченных на удаление (isDeleted) — иначе их «воскресит» вставка с сервера
        val localParticipants = localRepository.getParticipantsIncludingDeleted(competitionId).getOrNull().orEmpty()

        // id участника общий для клиента и сервера, поэтому сопоставляем по id, а не по remoteId:
        // remoteId появляется только после успешного push, и участник, чей ответ push потерялся,
        // иначе попал бы во вставку (REPLACE → CASCADE-удаление его результатов).
        val plan = planServerMerge(
            local = localParticipants,
            server = serverParticipants,
            localKey = { it.id },
            serverKey = { it.id },
            isLocalSynced = { it.isSynced },
            isLocalOnServer = { it.remoteId != null }
        )

        // Удаляем точечно, без пересоздания списка, чтобы не задеть CASCADE-результаты остальных
        plan.toDelete.forEach { localRepository.deleteParticipant(it.id) }

        fun OrienteeringParticipant.toLocal(isChipGiven: Boolean) = copy(
            competitionId = competitionId,
            groupId = remoteToLocalGroupId[groupId] ?: groupId,
            isChipGiven = isChipGiven
        )

        // Сохраняем локальные isChipGiven — сервер не является источником истины для этого поля.
        // Обновляем без DELETE+INSERT, чтобы не триггерить CASCADE удаление результатов.
        val updated = plan.toUpdate.map { (local, server) -> server.toLocal(isChipGiven = local.isChipGiven) }
        if (updated.isNotEmpty()) localRepository.updateParticipants(updated, markUnsynced = false)

        plan.toInsert.forEach { server ->
            localRepository.saveParticipant(server.toLocal(isChipGiven = server.isChipGiven), markUnsynced = false)
        }
        return true
    }

    /**
     * Публикует дистанции соревнования на сервер.
     * После успешной публикации обновляет remoteId и isSynced для каждой дистанции локально.
     *
     * @param remoteCompetitionId Серверный ID соревнования.
     * @param localCompetitionId Локальный ID соревнования в Room.
     * @param distances Список дистанций для публикации.
     * @return Список дистанций с проставленными remoteId или ошибка.
     */
    /**
     * Помечает дистанции как несинхронизированные. Worker выгрузит их на сервер при появлении сети.
     */
    suspend fun publishDistancesToServer(
        competitionId: String,
        distances: List<Distance>
    ): Result<List<Distance>> {
        return runCatching {
            distances.forEach { localRepository.updateDistance(it) }
            distances
        }.also { touch() }
    }

    /**
     * Сохраняет новую дистанцию для соревнования.
     *
     * @param distance Модель дистанции.
     * @return Результат операции с ID сохраненной записи.
     */
    suspend fun saveDistance(distance: Distance, silent: Boolean = false): Result<Long> {
        return localRepository.saveDistance(distance).also { if (!silent) touch() }
    }

    /**
     * Сохраняет дистанцию и пересчитывает места её групп, если сменился формат дистанции
     * (места по времени ↔ по баллам, другая политика КВ).
     */
    suspend fun updateDistanceAndRanks(distance: Distance, silent: Boolean = false): Result<Any> {
        val previous = localRepository.getDistanceById(distance.id).getOrNull()
        return updateDistance(distance, silent).also {
            if (it.isSuccess && (previous?.direction != distance.direction || previous?.byChoiceMode != distance.byChoiceMode)) {
                applyControlTimeToStoredResults(distance.competitionId)
            }
        }
    }

    /**
     * Обновляет существующую дистанцию.
     *
     * @param distance Модель дистанции.
     * @return Результат операции.
     */
    suspend fun updateDistance(distance: Distance, silent: Boolean = false): Result<Any> {
        return localRepository.updateDistance(distance).also { if (!silent) touch() }
    }

    /**
     * Удаляет дистанцию. Ни разу не выгруженная на сервер удаляется локально сразу; выгруженная
     * помечается на удаление (soft-delete) — SyncCenterWorker отправит DELETE и удалит запись.
     *
     * @param distance дистанция для удаления.
     * @param silent true — не запускать синхронизацию (шаги мастера создания).
     */
    suspend fun deleteDistance(distance: Distance, silent: Boolean = false): Result<Unit> = runCatching {
        if (distance.remoteId == null) {
            localRepository.purgeDistanceLocally(distance.id)
        } else {
            localRepository.updateDistance(distance.copy(isDeleted = true)).getOrThrow()
            if (!silent) touch()
        }
    }

    /**
     * Удаляет группу участников по тем же правилам, что и [deleteDistance].
     *
     * @param group группа для удаления.
     * @param silent true — не запускать синхронизацию.
     */
    suspend fun deleteParticipantGroup(group: ParticipantGroup, silent: Boolean = false): Result<Unit> = runCatching {
        if (group.remoteId == null) {
            localRepository.purgeGroupLocally(group.groupId)
        } else {
            localRepository.updateParticipantGroup(group.copy(isDeleted = true)).getOrThrow()
            if (!silent) touch()
        }
    }

    suspend fun getDistanceById(distanceId: Long): Result<Distance?> {
        return localRepository.getDistanceById(distanceId)
    }

    /**
     * Получает список дистанций соревнования.
     */
    suspend fun getDistances(competitionId: String): Result<List<Distance>> {
        return localRepository.getDistances(competitionId)
    }

    /**
     * Помечает соревнование как «жеребьёвка проведена», запоминает её режим и параметры
     * (по ним дозаявка подбирает свободную минуту) и сохраняет в локальной БД.
     */
    suspend fun setDrawConducted(competitionId: String, drawSettings: DrawSettings) {
        val competition = localRepository.getCompetition(competitionId).getOrNull() ?: return
        localRepository.updateCompetition(competition.copy(isDrawConducted = true, drawSettings = drawSettings))
        touch()
    }

    /**
     * Возвращает true, если все участники соревнования имеют терминальный статус результата.
     * Не изменяет никакие данные.
     */
    suspend fun areAllParticipantsFinished(competitionId: String): Boolean {
        val participants = localRepository.getParticipants(competitionId).getOrNull() ?: return false
        if (participants.isEmpty()) return false
        val terminalStatuses = setOf(
            ResultStatus.FINISHED,
            ResultStatus.OVERTIME,
            ResultStatus.DSQ,
            ResultStatus.DNS,
            ResultStatus.DNF
        )
        return participants.all { p -> isParticipantDone(p, terminalStatuses) }
    }

    /**
     * У участника терминальный статус: без заходов — результата, с заходами — во всех заходах его группы.
     */
    private suspend fun isParticipantDone(
        participant: OrienteeringParticipant,
        terminalStatuses: Set<ResultStatus>
    ): Boolean {
        val runs = runRepository.getRuns(participant.competitionId)
        if (!runs.hasRuns) {
            return localRepository.getResultByParticipant(participant.id).getOrNull()?.status in terminalStatuses
        }
        val byRun = localRepository.getResultsByParticipant(participant.id).getOrNull().orEmpty()
            .filterNot { it.isDeleted }.associateBy { it.runId }
        return runs.runsOfGroup(participant.groupId).all { byRun[it.id]?.status in terminalStatuses }
    }

    /**
     * Если регистрация настроена закрываться в момент старта соревнования
     * (т.е. `registrationEnd == startDate`) и время старта уже наступило, а статус
     * всё ещё [CompetitionStatus.REGISTRATION_OPEN] — переводит соревнование
     * в [CompetitionStatus.IN_PROGRESS] и синхронизирует с сервером.
     *
     * Работает только для [StartTimeMode.STRICT]. Для [StartTimeMode.USER_SET] и
     * [StartTimeMode.BY_START_STATION] время старта в форме создания — лишь информация,
     * фактический старт инициирует организатор (USER_SET — ручной запуск таймера,
     * BY_START_STATION — отметка на стартовой станции), поэтому автоматически менять
     * статус по `startDate` нельзя.
     *
     * @param competitionId Идентификатор соревнования.
     * @return true если статус был автоматически переключён.
     */
    suspend fun tryAutoStartFromRegistration(competitionId: String): Boolean {
        val competition = localRepository.getCompetition(competitionId).getOrNull() ?: return false
        val base = competition.competition
        val regEnd = base.registrationEnd
        val isAtStartMode = regEnd != null && regEnd == base.startDate
        val timeReached = System.currentTimeMillis() >= base.startDate
        val isStrictMode = competition.startTimeMode == StartTimeMode.STRICT
        if (!isStrictMode || !isAtStartMode || !timeReached ||
            base.status != CompetitionStatus.REGISTRATION_OPEN
        ) {
            return false
        }
        val started = competition.copy(
            competition = base.copy(status = CompetitionStatus.IN_PROGRESS)
        )
        localRepository.updateCompetition(started)
        touch()
        return true
    }

    /**
     * Проверяет, завершили ли все участники соревнование (имеют терминальный статус результата).
     * Если да — меняет статус соревнования на FINISHED и синхронизирует с сервером.
     *
     * @param competitionId Идентификатор соревнования.
     * @return true если автоматически перевёл соревнование в FINISHED.
     */
    suspend fun tryAutoFinish(competitionId: String): Boolean {
        val participants = localRepository.getParticipants(competitionId).getOrNull() ?: return false
        if (participants.isEmpty()) return false

        val terminalStatuses = setOf(
            ResultStatus.FINISHED,
            ResultStatus.OVERTIME,
            ResultStatus.DSQ,
            ResultStatus.DNS,
            ResultStatus.DNF
        )
        val allDone = participants.all { p -> isParticipantDone(p, terminalStatuses) }
        if (!allDone) return false

        val competition = localRepository.getCompetition(competitionId).getOrNull() ?: return false
        if (competition.competition.status == CompetitionStatus.FINISHED) return false

        val finished = competition.copy(
            competition = competition.competition.copy(status = CompetitionStatus.FINISHED)
        )
        localRepository.updateCompetition(finished)
        touch()
        return true
    }

    /**
     * Проставляет статус DNF всем участникам, которые не имеют результата
     * со статусом FINISHED, DSQ или DNS.
     *
     * Вызывается при завершении соревнования.
     */
    suspend fun markNonFinishedAsDNF(competitionId: String) {
        val participants = localRepository.getParticipants(competitionId).getOrNull() ?: return
        val terminalStatuses = setOf(
            ResultStatus.FINISHED,
            ResultStatus.OVERTIME,
            ResultStatus.DSQ,
            ResultStatus.DNS
        )

        val runs = runRepository.getRuns(competitionId)
        if (runs.hasRuns) {
            participants.forEach { participant ->
                val byRun = localRepository.getResultsByParticipant(participant.id).getOrNull().orEmpty()
                    .filterNot { it.isDeleted }.associateBy { it.runId }
                runs.runsOfGroup(participant.groupId).forEach { run ->
                    val existing = byRun[run.id]
                    when {
                        existing == null -> localRepository.saveParticipantResult(
                            OrienteeringResult(
                                competitionId = competitionId,
                                participantId = participant.id,
                                groupId = participant.groupId,
                                status = ResultStatus.DNF,
                                runId = run.id
                            )
                        )
                        existing.status !in terminalStatuses ->
                            localRepository.updateResults(listOf(existing.copy(status = ResultStatus.DNF)))
                    }
                }
            }
            touch()
            return
        }
        participants.forEach { participant ->
            val existing = localRepository.getResultByParticipant(participant.id).getOrNull()
            when {
                existing == null -> {
                    val dnf = OrienteeringResult(
                        competitionId = competitionId,
                        participantId = participant.id,
                        groupId = participant.groupId,
                        startTime = participant.startTime.takeIf { it > 0 },
                        finishTime = null,
                        totalTime = null,
                        rank = null,
                        status = ResultStatus.DNF,
                        penaltyTime = 0,
                        splits = null
                    )
                    localRepository.saveParticipantResult(dnf)
                }
                existing.status !in terminalStatuses -> {
                    localRepository.updateResults(listOf(existing.copy(status = ResultStatus.DNF)))
                }
            }
        }
        touch()
    }

}
