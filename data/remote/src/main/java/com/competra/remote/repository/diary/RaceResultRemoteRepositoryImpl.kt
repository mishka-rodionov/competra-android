package com.competra.remote.repository.diary

import com.competra.domain.models.diary.RaceResult
import com.competra.domain.repository.diary.RaceResultRemoteRepository
import com.competra.remote.datasource.diary.RaceResultRemoteDataSource
import com.competra.remote.response.mappers.toDomain

/** Реализация [RaceResultRemoteRepository] на Retrofit. */
class RaceResultRemoteRepositoryImpl(
    private val dataSource: RaceResultRemoteDataSource
) : RaceResultRemoteRepository {

    override suspend fun getRaceResults(from: String?, to: String?): Result<List<RaceResult>> =
        dataSource.getRaceResults(from, to).mapCatching { it.result.orEmpty().map { result -> result.toDomain() } }
}
