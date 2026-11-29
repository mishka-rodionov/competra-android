package com.competra.domain.models.diary.azimuth

import com.competra.domain.models.orienteering.DistanceMap

/**
 * Тренировочная дистанция спортсмена для тренировки азимута.
 *
 * @property id Локальный идентификатор.
 * @property remoteId Идентификатор на сервере.
 * @property name Название.
 * @property points Точки по порядку: старт, КП…, финиш. Перегон — отрезок между соседними точками.
 * @property map Геопривязанная карта-подложка (та же модель, что у дистанции соревнования) или `null`.
 * @property mapFilePath Путь к растру карты, скачанному в файлы приложения для работы без интернета;
 *   только локально, на сервер не уходит.
 * @property source Откуда взята дистанция.
 * @property sourceDistanceRemoteId Серверный id дистанции соревнования, с которой скопированы точки.
 * @property isSynced Флаг синхронизации с сервером.
 * @property lastModified Время последнего локального изменения.
 * @property isDeleted Мягкое удаление: дистанция скрыта из списка, но разборы тренировок по ней остаются.
 * @property serverUpdatedAt Время последнего подтверждённого сервером изменения.
 * @property syncError Текст последней ошибки синхронизации.
 */
data class TrainingCourse(
    val id: Long = 0,
    val remoteId: Long? = null,
    val name: String,
    val points: List<CoursePoint>,
    val map: DistanceMap? = null,
    val mapFilePath: String? = null,
    val source: TrainingCourseSource,
    val sourceDistanceRemoteId: Long? = null,
    val isSynced: Boolean = false,
    val lastModified: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val serverUpdatedAt: Long? = null,
    val syncError: String? = null
) {
    /** Число перегонов. */
    val legsCount: Int get() = (points.size - 1).coerceAtLeast(0)
}

/**
 * Точка тренировочной дистанции.
 *
 * @property label Подпись: «С» — старт, номер КП, «Ф» — финиш.
 * @property latitude Широта (WGS84).
 * @property longitude Долгота (WGS84).
 */
data class CoursePoint(
    val label: String,
    val latitude: Double,
    val longitude: Double
)

/** Источник тренировочной дистанции. */
enum class TrainingCourseSource {
    /** «Тренироваться на этой дистанции» у прошедшего соревнования. */
    COMPETITION_DISTANCE,

    /** Точки расставлены касанием на карте в приложении. */
    MANUAL,

    /** Создана в вебе из файлов Mapper (этап 2). */
    WEB_IMPORT,

    /** Импорт IOF XML на телефоне (этап 2). */
    IOF_IMPORT
}
