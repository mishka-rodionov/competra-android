package com.competra.diary.data.sensors

import com.competra.domain.models.sensors.DiscoveredSensor
import com.competra.ui.BaseAction

/** Действия на экране «Мой пульсометр». */
sealed class SensorsAction : BaseAction {
    data object BackClick : SensorsAction()

    /** Экран стал видимым — подключиться к сохранённому пульсометру и показывать живой пульс. */
    data object ScreenStarted : SensorsAction()

    /** Экран скрыт — отключиться от пульсометра. */
    data object ScreenStopped : SensorsAction()

    /** «Найти пульсометр» / «Заменить» — разрешения Bluetooth уже выданы экраном. */
    data object SearchClick : SensorsAction()

    /** Пользователь не выдал разрешения Bluetooth. */
    data object PermissionDenied : SensorsAction()

    /** Bluetooth включён из системного диалога — повторить поиск. */
    data object BluetoothEnabled : SensorsAction()

    /** Выбран найденный пульсометр — тестовое подключение с живым пульсом. */
    data class SensorClick(val sensor: DiscoveredSensor) : SensorsAction()

    /** Отменить тестовое подключение. */
    data object CancelTestClick : SensorsAction()

    /** Сохранить подключённый пульсометр (при первом сохранении — через согласие). */
    data object SaveClick : SensorsAction()

    /** Согласие на хранение и синхронизацию пульса принято. */
    data object ConsentAcceptClick : SensorsAction()
    data object ConsentDismiss : SensorsAction()

    data object RemoveClick : SensorsAction()
    data object ConfirmRemoveClick : SensorsAction()
    data object DismissRemoveDialog : SensorsAction()
}
