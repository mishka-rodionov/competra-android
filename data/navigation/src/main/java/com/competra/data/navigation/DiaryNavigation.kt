package com.competra.data.navigation

import androidx.navigation.NavOptionsBuilder
import kotlinx.serialization.Contextual
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * Навигация для раздела "Тренировочный дневник".
 */
@Serializable
sealed class DiaryNavigation : BaseNavigation {

    @Transient
    @Contextual
    override var navOptionsBuilder: (NavOptionsBuilder.() -> Unit)? = null

    @Serializable
    data object DiaryRoute : DiaryNavigation()

    /**
     * Редактор тренировки: [workoutId] — правка существующей, null — новая.
     *
     * @property date День новой тренировки `YYYY-MM-DD` («Запланировать на этот день» из календаря);
     *   null — сегодня.
     * @property status Статус новой тренировки — имя [com.competra.domain.models.diary.WorkoutStatus]
     *   (`PLANNED` / `COMPLETED`); null — «Выполнена».
     */
    @Serializable
    data class WorkoutEditorRoute(
        val workoutId: Long? = null,
        val date: String? = null,
        val status: String? = null
    ) : DiaryNavigation()

    /** «Статистика» дневника: итоги за неделю / месяц / год, объём, виды спорта, зоны. */
    @Serializable
    data object StatsRoute : DiaryNavigation()

    @Serializable
    data class WorkoutDetailRoute(val workoutId: Long) : DiaryNavigation()

    /** «Какая тренировка?» — плитки видов спорта перед стартом записи. */
    @Serializable
    data object WorkoutTypePickerRoute : DiaryNavigation()

    /** Экран live-трекинга. sportType строкой (имя [com.competra.domain.models.diary.SportType]). */
    @Serializable
    data class LiveTrackingRoute(val sportType: String) : DiaryNavigation()

    /** Полноэкранный просмотр записанного трека тренировки. */
    @Serializable
    data class WorkoutTrackRoute(val workoutId: Long) : DiaryNavigation()

    /** «Мой пульсометр»: поиск, тестовое подключение и сохранение BLE-пульсометра. */
    @Serializable
    data object SensorsRoute : DiaryNavigation()

    /** Тренировка азимута: выбор тренировочной дистанции. */
    @Serializable
    data object AzimuthCoursesRoute : DiaryNavigation()

    /** Тренировка азимута: расстановка точек касанием на карте; null — новая дистанция. */
    @Serializable
    data class AzimuthCourseEditorRoute(val courseId: Long? = null) : DiaryNavigation()

    /** Тренировка азимута: подготовка к тренировке по дистанции [courseId] (локальный id). */
    @Serializable
    data class AzimuthSetupRoute(val courseId: Long) : DiaryNavigation()

    /** Тренировка азимута: экран бега (подключается к идущей записи). */
    @Serializable
    data object AzimuthSessionRoute : DiaryNavigation()

    /** Тренировка азимута: разбор тренировки [workoutId] (локальный id). */
    @Serializable
    data class AzimuthAnalysisRoute(val workoutId: Long) : DiaryNavigation()
}
