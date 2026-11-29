package com.competra.eventdetails.data.details

import com.competra.domain.models.cyclic_event.CyclicEventDetails
import com.competra.domain.models.cyclic_event.EventParticipantGroup
import com.competra.domain.models.cyclic_event.GroupEligibility
import com.competra.domain.models.events.EventStatus
import com.competra.domain.models.events.EventType
import com.competra.domain.models.orienteering.Distance
import com.competra.ui.BaseState

/**
 * Состояние экрана деталей события.
 *
 * @param eventDetails Детали события.
 * @param isRegistrationSheetVisible Видимость BottomSheet регистрации.
 * @param selectedGroup Выбранная группа для регистрации.
 * @param isRegistering Флаг процесса регистрации (загрузка).
 * @param isUserRegistered Флаг того, зарегистрирован ли пользователь на это событие.
 * @param organizerClubName Название клуба-организатора, резолвится отдельным запросом по `organizingClubId`.
 * @param liveTrackEntry Что показывать на кнопке онлайн-трека бегуна.
 * @param isLiveTrackConsentVisible Видимость диалога согласия на публикацию трека.
 * @param isStartingLiveTrack Идёт старт сессии трекинга на сервере.
 * @param hasLiveTracks По соревнованию есть онлайн-треки участников (для зрителя).
 * @param groupEligibility Подходит ли группа (по groupId) вошедшему пользователю по полу и возрасту;
 * пусто — пользователь не вошёл. Неподходящие группы в BottomSheet регистрации неактивны.
 * @param trainableDistances Дистанции прошедшего соревнования с координатами старта и всех КП —
 * на них можно тренировать азимут (только для вошедшего пользователя).
 * @param isTrainSheetVisible Видимость выбора дистанции для тренировки.
 */
data class EventDetailsState(
    val eventDetails: CyclicEventDetails? = null,
    val isRegistrationSheetVisible: Boolean = false,
    val selectedGroup: EventParticipantGroup? = null,
    val isRegistering: Boolean = false,
    val isUserRegistered: Boolean = false,
    val error: String? = null,
    val organizerClubName: String? = null,
    val liveTrackEntry: LiveTrackEntry = LiveTrackEntry.HIDDEN,
    val isLiveTrackConsentVisible: Boolean = false,
    val isStartingLiveTrack: Boolean = false,
    val hasLiveTracks: Boolean = false,
    val groupEligibility: Map<String, GroupEligibility> = emptyMap(),
    val trainableDistances: List<Distance> = emptyList(),
    val isTrainSheetVisible: Boolean = false
) : BaseState {

    /**
     * «Тренироваться на этой дистанции»: соревнование по ориентированию уже стартовало (координаты
     * КП открыты всем — то же правило, что у карты дистанции) и есть дистанция с координатами.
     */
    val isTrainButtonVisible: Boolean
        get() = eventDetails?.eventType == EventType.CyclicEvent.Orienteering &&
            eventDetails.hasStarted && trainableDistances.isNotEmpty()


    /**
     * Показывать зрителю кнопку «Онлайн-треки»: соревнование идёт или треки уже есть (архив после
     * финиша). Трек можно включить за сутки до старта, но до старта треки видит только организатор —
     * проверить, что трекинг работает; остальным кнопка появляется со стартом.
     */
    val isLiveTracksButtonVisible: Boolean
        get() = eventDetails?.eventType == EventType.CyclicEvent.Orienteering &&
            (eventDetails.status == EventStatus.STARTED ||
                (hasLiveTracks && (eventDetails.hasStarted || eventDetails.viewerIsOrganizer)))
}

/** Кнопка онлайн-трека бегуна на деталях события. */
enum class LiveTrackEntry {
    /** Не показывать: не зарегистрирован, не день соревнования, не ориентирование. */
    HIDDEN,

    /** «Включить онлайн-трек». */
    START,

    /** Трек уже пишется или досылается — кнопка открывает экран записи. */
    RECORDING
}
