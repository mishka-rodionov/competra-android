package com.competra.core.sync

import com.competra.domain.exception.NetworkException
import com.competra.domain.models.diary.PlanTemplate
import com.competra.domain.repository.diary.PlanTemplateLocalRepository
import com.competra.domain.repository.diary.PlanTemplateRemoteRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Дневник: ошибка сервера не должна терять удаление и помечать правку отклонённой. */
class PlanTemplateSyncOrchestratorTest {

    private val deleted =
        PlanTemplate(id = 1L, remoteId = 10L, title = "Старая", sessions = emptyList(), isDeleted = true)
    private val edited = PlanTemplate(id = 2L, remoteId = 20L, title = "Новая", sessions = emptyList())

    private class LocalRepository(templates: List<PlanTemplate>) : PlanTemplateLocalRepository by emptyRepository() {

        private val templates = templates.toMutableList()
        val remainingIds: List<Long> get() = templates.map { it.id }
        val savedErrors = mutableListOf<String?>()

        override suspend fun getUnsynced() = templates.toList()

        override suspend fun purge(id: Long) {
            templates.removeAll { it.id == id }
        }

        override suspend fun save(template: PlanTemplate, markUnsynced: Boolean): Result<PlanTemplate> {
            savedErrors += template.syncError
            return Result.success(template)
        }
    }

    private class RemoteRepository(private val code: Int) : PlanTemplateRemoteRepository {
        private fun <T> failure(): Result<T> = Result.failure(NetworkException(code, "Ошибка $code"))
        override suspend fun saveTemplates(templates: List<PlanTemplate>): Result<List<PlanTemplate>> = failure()
        override suspend fun getTemplates(): Result<List<PlanTemplate>> = failure()
        override suspend fun deleteTemplate(remoteId: Long): Result<Unit> = failure()
    }

    @Test
    fun `сервер упал - повторим, записи не тронуты`() = runTest {
        val local = LocalRepository(listOf(deleted, edited))

        assertTrue(PlanTemplateSyncOrchestrator(local, RemoteRepository(503)).sync())
        assertEquals(listOf(1L, 2L), local.remainingIds)
        assertEquals(emptyList<String?>(), local.savedErrors)
    }

    @Test
    fun `нет входа - синхронизация прервана, записи не тронуты`() = runTest {
        val local = LocalRepository(listOf(deleted, edited))

        val error = runCatching { PlanTemplateSyncOrchestrator(local, RemoteRepository(401)).sync() }.exceptionOrNull()

        assertTrue(error is SessionExpiredException)
        assertEquals(listOf(1L, 2L), local.remainingIds)
        assertEquals(emptyList<String?>(), local.savedErrors)
    }

    @Test
    fun `на сервере записи нет - удаление завершено`() = runTest {
        val local = LocalRepository(listOf(deleted))

        PlanTemplateSyncOrchestrator(local, RemoteRepository(404)).sync()

        assertEquals(emptyList<Long>(), local.remainingIds)
    }
}
