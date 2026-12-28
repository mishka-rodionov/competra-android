package com.competra.domain.diary.healthconnect

import com.competra.domain.models.diary.DeviceSyncError
import com.competra.domain.models.diary.DeviceWorkoutDraft
import com.competra.domain.models.diary.HealthConnectAccess
import com.competra.domain.models.diary.HealthConnectAvailability
import com.competra.domain.models.diary.HealthConnectState
import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.Workout
import com.competra.domain.models.diary.WorkoutSource
import com.competra.domain.models.diary.WorkoutSourceLink
import com.competra.domain.models.diary.WorkoutStatus
import com.competra.domain.models.diary.WorkoutType
import com.competra.domain.models.diary.WorkoutWithDetails
import com.competra.domain.repository.diary.DeviceWorkoutLocalRepository
import com.competra.domain.repository.diary.HcChanges
import com.competra.domain.repository.diary.HealthConnectSource
import com.competra.domain.repository.diary.HealthConnectStateRepository
import com.competra.domain.repository.diary.WorkoutLocalRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Синхронизация Health Connect → дневник: первое чтение, токен изменений, дубли, черновики, надгробия. */
class HealthConnectImporterTest {

    private val now = 1_795_100_000_000L
    private val start = now - 3 * 86_400_000L

    private fun session(id: String, startMs: Long = start, minutes: Int = 60, type: String = "running") = HcSessionData(
        HcExerciseSession(id, "fi.polar.polarflow", type, "Бег", null, startMs, startMs + minutes * 60_000L)
    )

    private class FakeSource : HealthConnectSource {
        var access = setOf(HealthConnectAccess.EXERCISE, HealthConnectAccess.HEART_RATE)
        var sessions = listOf<HcSessionData>()
        var changes = HcChanges(emptyList(), "t2", isTokenExpired = false)
        val reads = mutableListOf<Pair<Long, Long>>()
        override suspend fun availability() = HealthConnectAvailability.AVAILABLE
        override suspend fun grantedAccess() = access
        override suspend fun isBackgroundReadSupported() = true
        override suspend fun isHistoryReadSupported() = true
        override suspend fun changesToken() = "t1"
        override suspend fun readSessions(fromMs: Long, toMs: Long): List<HcSessionData> {
            reads += fromMs to toMs
            return sessions
        }
        override suspend fun readChanges(token: String) = changes
        override suspend fun readSession(id: String) = sessions.firstOrNull { it.session.id == id }
        override fun deviceLabel() = "Pixel 8"
    }

    private class FakeState(initial: HealthConnectState) : HealthConnectStateRepository {
        val flow = MutableStateFlow(initial)
        val newIds = mutableSetOf<Long>()
        val routes = MutableStateFlow(emptySet<String>())
        override fun observe(): Flow<HealthConnectState> = flow
        override suspend fun get() = flow.value
        override suspend fun update(
            transform: (HealthConnectState) -> HealthConnectState
        ) { flow.value = transform(flow.value) }
        override suspend fun newWorkoutIds() = newIds.toSet()
        override suspend fun addNewWorkoutIds(ids: Collection<Long>) { newIds += ids }
        override suspend fun clearNewWorkoutIds() = newIds.clear()
        override fun observeRouteConsentPending(): Flow<Set<String>> = routes
        override suspend fun addRouteConsentPending(
            externalIds: Collection<String>
        ) { routes.value = routes.value + externalIds }
        override suspend fun removeRouteConsentPending(externalId: String) { routes.value = routes.value - externalId }
        override fun observeHintDismissed(): Flow<Boolean> = MutableStateFlow(false)
        override suspend fun dismissHint() = Unit
    }

    private class FakeDevices : DeviceWorkoutLocalRepository {
        val drafts = MutableStateFlow(emptyList<DeviceWorkoutDraft>())
        val dismissed = mutableSetOf<WorkoutSourceLink>()
        override fun observeDrafts(): Flow<List<DeviceWorkoutDraft>> = drafts
        override suspend fun getDrafts() = drafts.value
        override suspend fun saveDraft(draft: DeviceWorkoutDraft) {
            drafts.value = drafts.value.filter { it.device.link != draft.device.link } + draft
        }
        override suspend fun deleteDraft(
            link: WorkoutSourceLink
        ) { drafts.value = drafts.value.filter { it.device.link != link } }
        override suspend fun deleteDraftsFor(
            workoutId: Long
        ) { drafts.value = drafts.value.filter { it.duplicateOfWorkoutId != workoutId } }
        override suspend fun getDismissedLinks() = dismissed.toSet()
        override suspend fun rememberDismissed(links: Collection<WorkoutSourceLink>) { dismissed += links }
    }

    private class FakeWorkouts : WorkoutLocalRepository {
        val stored = linkedMapOf<Long, WorkoutWithDetails>()
        private var nextId = 100L
        var writes = 0
        override suspend fun saveWorkout(
            workout: WorkoutWithDetails,
            markUnsynced: Boolean
        ): Result<WorkoutWithDetails> {
            writes++
            val id = workout.workout.id.takeIf { it != 0L } ?: nextId++
            val saved = workout.copy(workout = workout.workout.copy(id = id, isSynced = !markUnsynced))
            stored[id] = saved
            return Result.success(saved)
        }
        override suspend fun updateWorkout(
            workout: WorkoutWithDetails,
            markUnsynced: Boolean
        ): Result<Any> = saveWorkout(
            workout,
            markUnsynced
        )
        override suspend fun getWorkouts() = Result.success(stored.values.filter { !it.workout.isDeleted })
        override suspend fun getWorkoutById(id: Long) = Result.success(stored[id])
        override suspend fun getWorkoutsLight() = Result.success(stored.values.map { it.workout })
        override suspend fun getHeartRates(fromMs: Long, toMs: Long) = Result.success(emptyMap<Long, String>())
        override suspend fun getInProgressWorkout() = Result.success<WorkoutWithDetails?>(null)
        override suspend fun markWorkoutDeleted(id: Long) = Result.success(Unit)
        override suspend fun linkToPlan(
            workoutId: Long,
            plannedSessionId: Long?,
            workoutTypeFromPlan: WorkoutType?
        ) = Result.success(
            Unit
        )
        override suspend fun setRpe(workoutId: Long, rpe: Int?) = Result.success(Unit)
        override suspend fun setManualZones(workoutId: Long, seconds: List<Int>?) = Result.success(Unit)
        override suspend fun getUnsyncedWorkouts() = stored.values.filter { !it.workout.isSynced }
        override suspend fun getWorkoutsMarkedForDeletion() = emptyList<WorkoutWithDetails>()
        override suspend fun purgeWorkoutLocally(id: Long) { stored.remove(id) }
        override suspend fun getAllIncludingDeleted() = stored.values.toList()
    }

    private val source = FakeSource()
    private val workouts = FakeWorkouts()
    private val devices = FakeDevices()
    private val state = FakeState(HealthConnectState(isConnected = true))
    private val importer = HealthConnectImporter(source, workouts, devices, state, clock = { now })

    @Test
    fun `not connected or no permission - nothing is read`() = runBlocking {
        state.flow.value = HealthConnectState(isConnected = false)
        assertEquals(null, importer.sync().failure)
        assertTrue(source.reads.isEmpty())

        state.flow.value = HealthConnectState(isConnected = true)
        source.access = emptySet()
        assertEquals(DeviceSyncError.NO_PERMISSION, importer.sync().failure)
        assertEquals(DeviceSyncError.NO_PERMISSION, state.flow.value.lastError)
        assertTrue(source.reads.isEmpty())
    }

    @Test
    fun `first sync reads 30 days, saves workouts, token and new ids, skips records without duration`() = runBlocking {
        source.sessions = listOf(session("a"), session("b", startMs = start + 86_400_000L), session("empty", minutes = 0))
        val report = importer.sync()
        assertEquals(listOf(now - 30L * 86_400_000L to now), source.reads)
        assertEquals(2, report.createdIds.size)
        assertEquals(1, report.skippedCount)
        assertEquals(listOf("polar", "polar"), report.sourceAppKeys)
        assertEquals("t1", state.flow.value.changesToken)
        assertEquals(now, state.flow.value.lastSyncAt)
        assertEquals(1, state.flow.value.skippedCount)
        assertEquals(report.createdIds.toSet(), state.newIds)
        assertTrue(
            workouts.stored.values.all { it.workout.source == WorkoutSource.HEALTH_CONNECT && !it.workout.isSynced }
        )

        // Повтор по токену: та же запись изменилась — обновление без дубля и без «новой».
        source.changes = HcChanges(listOf(session("a", minutes = 55)), "t3", isTokenExpired = false)
        state.newIds.clear()
        val again = importer.sync()
        assertEquals(1, source.reads.size)
        assertTrue(again.createdIds.isEmpty())
        assertEquals(1, again.updatedCount)
        assertEquals(2, workouts.stored.size)
        assertEquals("t3", state.flow.value.changesToken)
        assertTrue(state.newIds.isEmpty())

        // Ничего не изменилось — тренировка не перезаписывается.
        val writes = workouts.writes
        source.changes = HcChanges(listOf(session("a", minutes = 55)), "t4", isTokenExpired = false)
        importer.sync()
        assertEquals(writes, workouts.writes)
    }

    @Test
    fun `expired token reads 30 days again without duplicates`() = runBlocking {
        source.sessions = listOf(session("a"))
        importer.sync()
        source.changes = HcChanges(emptyList(), null, isTokenExpired = true)
        val report = importer.sync()
        assertEquals(2, source.reads.size)
        assertTrue(report.createdIds.isEmpty())
        assertEquals(1, workouts.stored.size)
        assertEquals("t1", state.flow.value.changesToken)
    }

    @Test
    fun `phone duplicate becomes a draft, dismissed records are not imported, history needs its permission`() = runBlocking {
        val phone = WorkoutWithDetails(
            Workout(
                id = 5,
                sportType = SportType.RUNNING,
                status = WorkoutStatus.COMPLETED,
                startedAt = start + 30_000,
                durationSeconds = 3550,
                source = WorkoutSource.APP
            )
        )
        workouts.stored[5] = phone
        devices.dismissed += WorkoutSourceLink(WorkoutSource.HEALTH_CONNECT, "gone")
        source.sessions = listOf(session("a"), session("gone", startMs = start + 2 * 86_400_000L))
        val report = importer.sync()
        assertEquals(1, report.draftsCount)
        assertTrue(report.createdIds.isEmpty())
        assertEquals(5L, devices.drafts.value.single().duplicateOfWorkoutId)
        assertEquals(1, workouts.stored.size)

        // Тот же черновик при следующем чтении обновляется, а не дублируется.
        source.changes = HcChanges(listOf(session("a", minutes = 59)), "t2", isTokenExpired = false)
        importer.sync()
        assertEquals(1, devices.drafts.value.size)
        assertEquals(59 * 60, devices.drafts.value.single().device.durationSeconds)

        assertEquals(DeviceSyncError.NO_PERMISSION, importer.sync(HealthConnectImporter.Mode.HISTORY).failure)
        source.access = source.access + HealthConnectAccess.HISTORY
        importer.sync(HealthConnectImporter.Mode.HISTORY)
        assertEquals(now - 365L * 86_400_000L, source.reads.last().first)
        assertEquals(now, state.flow.value.historyLoadedAt)
    }

    @Test
    fun `route that needs consent is remembered`() = runBlocking {
        source.sessions = listOf(session("a").let { it.copy(session = it.session.copy(route = HcRoute.ConsentRequired)) })
        importer.sync()
        assertEquals(setOf("a"), state.routes.value)
    }
}
