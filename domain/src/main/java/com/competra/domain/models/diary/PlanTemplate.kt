package com.competra.domain.models.diary

/**
 * Шаблон недели плана (этап 3д): «Базовая неделя 6 ч». Плановые по дням недели; в Room и на сервере — JSON.
 *
 * @property id Локальный идентификатор.
 * @property remoteId Идентификатор на сервере.
 */
data class PlanTemplate(
    val id: Long = 0,
    val remoteId: Long? = null,
    val title: String,
    val sessions: List<TemplateSession>,
    val isSynced: Boolean = false,
    val lastModified: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val serverUpdatedAt: Long? = null,
    val syncError: String? = null
)

/**
 * Плановая шаблона: как плановая, но вместо дня — день недели.
 *
 * @property dayOfWeek 1 — понедельник … 7 — воскресенье.
 */
data class TemplateSession(
    val dayOfWeek: Int,
    val sortOrder: Int = 0,
    val sportType: SportType,
    val workoutType: WorkoutType,
    val title: String? = null,
    val description: String? = null,
    val targetDurationSeconds: Int? = null,
    val targetDistanceMeters: Int? = null,
    val targetIntensity: TargetIntensity? = null
)
