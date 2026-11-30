package com.competra.domain.models.diary

import java.time.LocalDate

/** Фаза блока плана (спека `training-plan-stages-3-4.md`, раздел 3.1). */
enum class TrainingPhase {
    /** «Базовый». */
    BASE,

    /** «Развивающий». */
    BUILD,

    /** «Подводящий». */
    PEAK,

    /** «Соревновательный». */
    RACE,

    /** «Восстановительный». */
    RECOVERY,

    /** «Переходный». */
    TRANSITION;

    companion object {
        /** Фаза по имени из API или Room; незнакомая — `null` (блок пропускается). */
        fun fromName(name: String?): TrainingPhase? = name?.let { value -> entries.firstOrNull { it.name == value } }
    }
}

/**
 * Сезон: отрезок дат с целью; блоки и годовой график строятся внутри сезона. По умолчанию — с 1 ноября по 31
 * октября (зимний и летний сезон одним циклом). Сезоны могут пересекаться.
 *
 * @property id Локальный идентификатор.
 * @property remoteId Идентификатор на сервере.
 * @property title «Сезон 2027».
 * @property goal «ЧР по спринту, топ-10».
 */
data class Season(
    val id: Long = 0,
    val remoteId: Long? = null,
    val title: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val goal: String? = null,
    val isSynced: Boolean = false,
    val lastModified: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val serverUpdatedAt: Long? = null,
    val syncError: String? = null
)

/**
 * Блок плана: 1–8 целых недель (пн–вс) с фазой и целевым объёмом недели. Блок может быть и вне сезона. Блоки
 * одного спортсмена не должны пересекаться — пересечение показывает клиент, сервер его не проверяет.
 *
 * @property seasonId Локальный id сезона; на сервер уходит [seasonRemoteId] (заполняет синк).
 * @property targetWeeklyDurationSeconds Целевой объём недели, с.
 * @property targetZoneShare Цель распределения времени по зонам Z1..Z5, %, сумма 100.
 */
data class TrainingBlock(
    val id: Long = 0,
    val remoteId: Long? = null,
    val seasonId: Long? = null,
    val seasonRemoteId: Long? = null,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val phase: TrainingPhase,
    val title: String? = null,
    val targetWeeklyDurationSeconds: Int? = null,
    val targetZoneShare: List<Int>? = null,
    val notes: String? = null,
    val isSynced: Boolean = false,
    val lastModified: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val serverUpdatedAt: Long? = null,
    val syncError: String? = null
)
