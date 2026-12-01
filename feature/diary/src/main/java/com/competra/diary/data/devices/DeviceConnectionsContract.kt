package com.competra.diary.data.devices

import com.competra.domain.models.diary.DeviceSyncError
import com.competra.domain.models.diary.HealthConnectAccess
import com.competra.domain.models.diary.HealthConnectAvailability
import com.competra.ui.BaseAction
import com.competra.ui.BaseState

/**
 * «Часы и сервисы» (спека `watch-sync.md`, раздел 4).
 *
 * @property availability Health Connect на телефоне; `UNSUPPORTED` — блок скрыт.
 * @property isFlavorWithoutHealthConnect Сборка без Health Connect (`huawei`) — вместо блока «Huawei Health — скоро».
 * @property access Выданный доступ.
 * @property isBackgroundSupported Health Connect умеет фоновое чтение.
 * @property isHistorySupported Health Connect умеет отдавать историю старше 30 дней.
 * @property weekWorkoutsCount Тренировок из Health Connect за последние 7 дней.
 * @property deviceWorkoutsCount Сколько всего тренировок получено с часов (для «Удалить тренировки, полученные с часов»).
 * @property isSyncing Идёт синхронизация.
 * @property isLoadingHistory Идёт «Загрузить историю».
 * @property message Итог последнего действия («Новых тренировок: 2»).
 * @property permissionRequest Экран должен открыть системный запрос разрешений Health Connect.
 * @property openSettings Экран должен открыть разрешения Competra в Health Connect: запрос не показался (отказ раньше,
 *   «дополнительные» разрешения вроде маршрута Health Connect в общем запросе не показывает).
 * @property dialog Открытый диалог подтверждения.
 */
data class DeviceConnectionsState(
    val availability: HealthConnectAvailability = HealthConnectAvailability.UNSUPPORTED,
    val isFlavorWithoutHealthConnect: Boolean = false,
    val isConnected: Boolean = false,
    val access: Set<HealthConnectAccess> = emptySet(),
    val isBackgroundSupported: Boolean = false,
    val isHistorySupported: Boolean = false,
    val historyLoadedAt: Long? = null,
    val lastSyncAt: Long? = null,
    val lastError: DeviceSyncError? = null,
    val skippedCount: Int = 0,
    val weekWorkoutsCount: Int = 0,
    val deviceWorkoutsCount: Int = 0,
    val consentAt: Long? = null,
    val isSyncing: Boolean = false,
    val isLoadingHistory: Boolean = false,
    val message: String? = null,
    val permissionRequest: PermissionRequest? = null,
    val openSettings: Boolean = false,
    val dialog: DeviceDialog? = null
) : BaseState

/** Какие разрешения запросить у Health Connect. */
enum class PermissionRequest {
    /** Подключение: тренировки, маршрут, пульс, дистанция, каденс и мощность. */
    CONNECT,

    /** Маршруты всех тренировок (`READ_EXERCISE_ROUTES`) — отдельным запросом. */
    ROUTES,

    /** Фоновая синхронизация. */
    BACKGROUND,

    /** История старше 30 дней. */
    HISTORY
}

/** Диалоги подтверждения. */
enum class DeviceDialog { DISCONNECT, REVOKE_CONSENT, DELETE_WORKOUTS }

/** Действия экрана «Часы и сервисы». */
sealed class DeviceConnectionsAction : BaseAction {
    data object BackClick : DeviceConnectionsAction()

    /** «Подключить» Health Connect: без согласия — экран согласия, иначе запрос разрешений. */
    data object ConnectClick : DeviceConnectionsAction()

    /** «Разрешить» у строки о недостающем разрешении на тренировки или пульс — запрос недостающих. */
    data object PermissionsClick : DeviceConnectionsAction()

    /** «Разрешить» маршрут. */
    data object RoutesClick : DeviceConnectionsAction()

    /** «Разрешения» — экран разрешений Competra в Health Connect. */
    data object ManagePermissionsClick : DeviceConnectionsAction()

    /** Экран разрешений Health Connect открыт (или открыть не удалось). */
    data object SettingsOpened : DeviceConnectionsAction()

    /** «Разрешить» фоновую синхронизацию. */
    data object BackgroundClick : DeviceConnectionsAction()

    /** Системный запрос разрешений закрыт; [request] — какой был открыт. */
    data class PermissionsResult(val request: PermissionRequest) : DeviceConnectionsAction()

    data object SyncNowClick : DeviceConnectionsAction()

    /** «Загрузить историю» — до года (нужно разрешение на историю). */
    data object LoadHistoryClick : DeviceConnectionsAction()

    data class ShowDialog(val dialog: DeviceDialog?) : DeviceConnectionsAction()

    data object ConfirmDialog : DeviceConnectionsAction()

    /** Экран снова на виду — обновить разрешения и состояние. */
    data object Resumed : DeviceConnectionsAction()
}

/** Действия экрана согласия. */
sealed class DeviceConsentAction : BaseAction {
    data object AcceptClick : DeviceConsentAction()
    data object DeclineClick : DeviceConsentAction()
}
