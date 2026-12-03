package com.competra.remote.repository.diary

import com.competra.domain.models.diary.WorkoutWithDetails
import com.competra.domain.repository.diary.WorkoutRemoteRepository
import com.competra.remote.datasource.diary.WorkoutRemoteDataSource
import com.competra.remote.request.mappers.toRequest
import com.competra.remote.response.mappers.toDomain

class WorkoutRemoteRepositoryImpl(
    private val workoutRemoteDataSource: WorkoutRemoteDataSource
) : WorkoutRemoteRepository {

    override suspend fun saveWorkouts(workouts: List<WorkoutWithDetails>): Result<List<WorkoutWithDetails>> {
        val requests = workouts.map { it.toRequest() }
        return workoutRemoteDataSource.saveWorkouts(requests).mapCatching { response ->
            // Сопоставляем локальные тренировки с серверными по порядку (zip), сохраняя
            // локальный id и проставляя remoteId/serverUpdatedAt из ответа.
            // Ответ — эхо отправленного, вид спорта и статус приложению знакомы; если всё же нет — оставляем
            // локальную запись как есть, следующий синк попробует снова.
            workouts.zip(response.result!!) { local, server ->
                val serverDomain = server.toDomain() ?: return@zip local
                serverDomain.copy(
                    workout = serverDomain.workout.copy(
                        id = local.workout.id,
                        trainingCourseId = local.workout.trainingCourseId,
                        // Сервер обнуляет чужую или удалённую плановую — тогда и локально ссылки нет.
                        plannedSessionId = local.workout.plannedSessionId.takeIf { server.plannedSessionId != null },
                        // Сервер, не знающий источника (eSport до watch-sync И1), вернёт его пустым — не теряем свой.
                        source = serverDomain.workout.source ?: local.workout.source,
                        sourceApp = serverDomain.workout.sourceApp ?: local.workout.sourceApp,
                        // eSport до этапа 4е поля не знает и вернёт null — свои ручные зоны не теряем.
                        manualZoneSeconds = serverDomain.workout.manualZoneSeconds ?: local.workout.manualZoneSeconds,
                        externalId = serverDomain.workout.externalId ?: local.workout.externalId
                    ),
                    sourceLinks = serverDomain.sourceLinks.ifEmpty { local.sourceLinks },
                    runDetails = serverDomain.runDetails?.copy(workoutId = local.workout.id),
                    bikeDetails = serverDomain.bikeDetails?.copy(workoutId = local.workout.id),
                    skiDetails = serverDomain.skiDetails?.copy(workoutId = local.workout.id)
                )
            }
        }
    }

    override suspend fun getWorkouts(): Result<List<WorkoutWithDetails>> =
        workoutRemoteDataSource.getWorkouts().mapCatching { it.result!!.mapNotNull { w -> w.toDomain() } }

    override suspend fun deleteWorkoutRemotely(remoteId: Long): Result<Unit> =
        workoutRemoteDataSource.deleteWorkout(remoteId).mapCatching { }
}
