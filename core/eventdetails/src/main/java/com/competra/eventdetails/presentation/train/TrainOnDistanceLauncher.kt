package com.competra.eventdetails.presentation.train

import com.competra.analytics.AnalyticsEvent
import com.competra.analytics.AnalyticsTracker
import com.competra.data.navigation.DiaryNavigation
import com.competra.data.navigation.Navigation
import com.competra.data.navigation.PendingTabNavigationRepository
import com.competra.data.navigation.TabRoutes
import com.competra.domain.diary.azimuth.TrainingCourseFactory
import com.competra.domain.models.orienteering.Distance
import com.competra.domain.repository.diary.TrainingCourseLocalRepository
import kotlinx.coroutines.flow.first

/**
 * «Тренироваться на этой дистанции» у прошедшего соревнования: точки дистанции копируются в
 * тренировочную дистанцию (карта — ссылкой на тот же файл), и открывается подготовка к тренировке
 * азимута во вкладке «Дневник». Повторное нажатие открывает уже созданную дистанцию, а не копию.
 *
 * Координаты КП сервер отдаёт только после старта соревнования (фича `distance-map-visibility`) —
 * то же правило видимости, что у карты дистанции.
 */
class TrainOnDistanceLauncher(
    private val courseRepository: TrainingCourseLocalRepository,
    private val navigation: Navigation,
    private val pendingTabNavigationRepository: PendingTabNavigationRepository,
    private val analytics: AnalyticsTracker
) {

    /** Дистанции, на которых можно тренироваться: у старта и всех КП есть координаты. */
    fun trainable(distances: List<Distance>): List<Distance> = distances.filter { TrainingCourseFactory.canTrainOn(it) }

    /** Создаёт (или находит) тренировочную дистанцию и открывает подготовку. */
    suspend fun launch(distance: Distance, competitionName: String?) {
        val existing = distance.remoteId?.let { remoteId ->
            courseRepository.observeCourses().first().firstOrNull { it.sourceDistanceRemoteId == remoteId }
        }
        val course = existing ?: run {
            val created = TrainingCourseFactory.fromDistance(distance, competitionName) ?: return
            val saved = courseRepository.save(created).getOrNull() ?: return
            analytics.trackEvent(
                AnalyticsEvent.DiaryAzimuthCourseCreated(
                    source = AnalyticsEvent.DiaryAzimuthCourseSource.COMPETITION_DISTANCE,
                    pointsCount = saved.points.size,
                    hasMap = saved.map != null
                )
            )
            saved
        }
        pendingTabNavigationRepository.set(TabRoutes.DIARY, DiaryNavigation.AzimuthSetupRoute(course.id))
        navigation.switchTab(TabRoutes.DIARY)
    }
}
