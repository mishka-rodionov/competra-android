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
     * @property status Статус новой тренировки — имя [com.competra.domain.models.diary.WorkoutStatus];
     *   null — «Выполнена». `PLANNED` устарел (план — [PlannedSessionEditorRoute]) и игнорируется.
     * @property plannedSessionId Новая тренировка записывается по плановой (локальный id): вид спорта, тип
     *   и день берутся из плана, тренировка сразу привязана («Записать» на карточке плановой).
     */
    @Serializable
    data class WorkoutEditorRoute(
        val workoutId: Long? = null,
        val date: String? = null,
        val status: String? = null,
        val plannedSessionId: Long? = null
    ) : DiaryNavigation()

    /**
     * Редактор плановой тренировки (этап 2 `training-plan.md`): [plannedSessionId] — правка, null — новая.
     *
     * @property date День новой плановой `YYYY-MM-DD`; null — сегодня.
     * @property fromCalendar Открыт из «Запланировать на этот день» в календаре (для аналитики `source`).
     */
    @Serializable
    data class PlannedSessionEditorRoute(
        val plannedSessionId: Long? = null,
        val date: String? = null,
        val fromCalendar: Boolean = false
    ) : DiaryNavigation()

    /** «Статистика» дневника: итоги за неделю / месяц / год, объём, виды спорта, зоны. */
    @Serializable
    data object StatsRoute : DiaryNavigation()

    /** «Форма»: фитнес (CTL), усталость (ATL) и свежесть (TSB) по нагрузке sRPE, прогноз к старту (этап 3б). */
    @Serializable
    data object FormRoute : DiaryNavigation()

    /** «Сезон»: годовой график, блоки плана и шаблоны недели (этап 3а). */
    @Serializable
    data object SeasonRoute : DiaryNavigation()

    /**
     * Редактор блока плана: [blockId] — правка, null — новый в сезоне [seasonId] с недели [startDate] (`YYYY-MM-DD`).
     */
    @Serializable
    data class BlockEditorRoute(
        val blockId: Long? = null,
        val seasonId: Long? = null,
        val startDate: String? = null
    ) : DiaryNavigation()

    @Serializable
    data class WorkoutDetailRoute(val workoutId: Long) : DiaryNavigation()

    /**
     * Импорт тренировки из файла FIT / GPX / TCX (этап 4а): [uri] — файл из «Открыть с помощью Competra» /
     * «Поделиться» (`content://…`); null — выбрать файл на экране.
     */
    @Serializable
    data class WorkoutImportRoute(val uri: String? = null) : DiaryNavigation()

    /** «Какая тренировка?» — плитки видов спорта перед стартом записи. */
    @Serializable
    data object WorkoutTypePickerRoute : DiaryNavigation()

    /**
     * Экран live-трекинга. sportType строкой (имя [com.competra.domain.models.diary.SportType]);
     * [plannedSessionId] — запись начата с карточки плановой («Начать»), тренировка сразу привязана к плану.
     */
    @Serializable
    data class LiveTrackingRoute(val sportType: String, val plannedSessionId: Long? = null) : DiaryNavigation()

    /** Полноэкранный просмотр записанного трека тренировки. */
    @Serializable
    data class WorkoutTrackRoute(val workoutId: Long) : DiaryNavigation()

    /** «Мой пульсометр»: поиск, тестовое подключение и сохранение BLE-пульсометра. */
    @Serializable
    data object SensorsRoute : DiaryNavigation()

    /** «Часы и сервисы»: Health Connect, позже облака производителей (спека `watch-sync.md`, раздел 4). */
    @Serializable
    data object DeviceConnectionsRoute : DiaryNavigation()

    /** Согласие на получение данных с часов (`watch-sync.md`, раздел 8) — перед первым подключением канала. */
    @Serializable
    data object DeviceConsentRoute : DiaryNavigation()

    /** Тренировка азимута: выбор тренировочной дистанции; [plannedSessionId] — начата с плановой. */
    @Serializable
    data class AzimuthCoursesRoute(val plannedSessionId: Long? = null) : DiaryNavigation()

    /** Тренировка азимута: расстановка точек касанием на карте; null — новая дистанция. */
    @Serializable
    data class AzimuthCourseEditorRoute(val courseId: Long? = null) : DiaryNavigation()

    /**
     * Тренировка азимута: подготовка к тренировке по дистанции [courseId] (локальный id);
     * [plannedSessionId] — начата с плановой.
     */
    @Serializable
    data class AzimuthSetupRoute(val courseId: Long, val plannedSessionId: Long? = null) : DiaryNavigation()

    /** Тренировка азимута: экран бега (подключается к идущей записи). */
    @Serializable
    data object AzimuthSessionRoute : DiaryNavigation()

    /** Тренировка азимута: разбор тренировки [workoutId] (локальный id). */
    @Serializable
    data class AzimuthAnalysisRoute(val workoutId: Long) : DiaryNavigation()
}
