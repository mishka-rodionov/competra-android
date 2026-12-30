package com.competra.core.sync

import com.competra.domain.exception.NetworkException
import com.competra.domain.models.Competition
import com.competra.domain.models.KindOfSport
import com.competra.domain.models.ParticipantGroup
import com.competra.domain.models.orienteering.CompetitionStatus
import com.competra.domain.models.orienteering.OrienteeringCompetition
import com.competra.domain.models.orienteering.OrienteeringDirection
import com.competra.domain.models.orienteering.PunchingSystem
import com.competra.domain.models.orienteering.ResultsStatus
import com.competra.domain.models.orienteering.StartTimeMode
import com.competra.domain.repository.orienteering.OrienteeringCompetitionLocalRepository
import com.competra.domain.repository.orienteering.OrienteeringCompetitionRemoteRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/** Что происходит с локальными записями соревнования, когда сервер отвечает ошибкой. */
class SyncOrchestratorTest {

    private val group = ParticipantGroup(
        groupId = 7L,
        competitionId = "c1",
        title = "М21",
        gender = null,
        distanceId = 1L,
        remoteId = 70L,
        isDeleted = true
    )

    private val competition = OrienteeringCompetition(
        competitionId = "c1",
        competition = Competition(
            title = "Кубок",
            startDate = 0L,
            kindOfSport = KindOfSport.Orienteering,
            status = CompetitionStatus.CREATED,
            resultsStatus = ResultsStatus.NOT_PUBLISHED,
            timeZoneId = "UTC"
        ),
        direction = OrienteeringDirection.FORWARD,
        punchingSystem = PunchingSystem.PUNCH,
        startTimeMode = StartTimeMode.STRICT
    )

    private inner class LocalRepository(
        private val deletedGroups: MutableList<ParticipantGroup> = mutableListOf(),
        private val unsyncedCompetitions: List<OrienteeringCompetition> = emptyList()
    ) : OrienteeringCompetitionLocalRepository by emptyRepository() {

        val savedErrors = mutableListOf<String?>()
        val remainingGroups: List<ParticipantGroup> get() = deletedGroups

        override suspend fun getGroupsMarkedForDeletion() = deletedGroups.toList()

        override suspend fun purgeGroupLocally(groupId: Long) {
            deletedGroups.removeAll { it.groupId == groupId }
        }

        override suspend fun getUnsyncedCompetitions() = unsyncedCompetitions

        override suspend fun updateCompetition(
            orienteeringCompetition: OrienteeringCompetition,
            markUnsynced: Boolean
        ): Result<Any> {
            savedErrors += orienteeringCompetition.competition.syncError
            return Result.success(Unit)
        }
    }

    private class RemoteRepository(private val error: Throwable) :
        OrienteeringCompetitionRemoteRepository by emptyRepository() {

        override suspend fun deleteGroupRemotely(remoteGroupId: Long): Result<Unit> = Result.failure(error)

        override suspend fun createCompetition(competition: OrienteeringCompetition): Result<OrienteeringCompetition> =
            Result.failure(error)
    }

    private suspend fun sync(local: LocalRepository, error: Throwable): Result<SyncOrchestrator.Outcome> = runCatching {
        SyncOrchestrator(local, RemoteRepository(error), ConflictResolver(local), emptyRepository()).syncAll()
    }

    @Test
    fun `удаление - сервер упал или сессия истекла - запись остаётся до повтора`() = runTest {
        listOf(NetworkException(500, null), NetworkException(401, "Unauthorized"), IOException("нет сети")).forEach {
            val local = LocalRepository(deletedGroups = mutableListOf(group))

            assertTrue("$it", sync(local, it).exceptionOrNull() is IOException)
            assertEquals("$it", listOf(group), local.remainingGroups)
        }
    }

    @Test
    fun `удаление - на сервере записи уже нет - стираем и на телефоне`() = runTest {
        listOf(200, 404).forEach { code ->
            val local = LocalRepository(deletedGroups = mutableListOf(group))

            assertEquals(SyncOrchestrator.Outcome.AllDone, sync(local, NetworkException(code, null)).getOrThrow())
            assertTrue("код $code", local.remainingGroups.isEmpty())
        }
    }

    @Test
    fun `отправка - сбой сервера повторяем и не записываем как ошибку соревнования`() = runTest {
        val local = LocalRepository(unsyncedCompetitions = listOf(competition))

        assertTrue(sync(local, NetworkException(502, null)).exceptionOrNull() is IOException)
        assertEquals(emptyList<String?>(), local.savedErrors)
    }

    @Test
    fun `отправка - отказ сервера записываем в соревнование`() = runTest {
        val local = LocalRepository(unsyncedCompetitions = listOf(competition))

        assertEquals(SyncOrchestrator.Outcome.Partial, sync(local, NetworkException(422, "Нельзя")).getOrThrow())
        assertEquals(listOf<String?>("Нельзя"), local.savedErrors)
    }
}
