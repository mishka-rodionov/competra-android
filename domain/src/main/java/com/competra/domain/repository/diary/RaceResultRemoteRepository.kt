package com.competra.domain.repository.diary

import com.competra.domain.models.diary.RaceResult

/** Результаты пользователя на соревнованиях Competra (eSport `GET /diary/race-results`). */
interface RaceResultRemoteRepository {

    /** Опубликованные результаты со днём старта в [from]…[to] (`YYYY-MM-DD`, включительно, необязательны). */
    suspend fun getRaceResults(from: String? = null, to: String? = null): Result<List<RaceResult>>
}
