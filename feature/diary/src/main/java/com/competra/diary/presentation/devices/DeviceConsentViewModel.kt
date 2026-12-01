package com.competra.diary.presentation.devices

import androidx.lifecycle.viewModelScope
import com.competra.core.sync.HealthConnectSyncRunner
import com.competra.data.navigation.Navigation
import com.competra.diary.data.devices.DeviceConsentAction
import com.competra.ui.BaseAction
import com.competra.ui.BaseState
import com.competra.ui.viewmodel.BaseViewModel
import kotlinx.coroutines.launch

/** Состояние экрана согласия — пустое: текст постоянный. */
data object DeviceConsentState : BaseState

/**
 * Согласие на получение данных с часов (спека `watch-sync.md`, раздел 8): «Согласен» сохраняет согласие (телефон и
 * сервер, `users.device_sync_consent_at`) и возвращает на «Часы и сервисы», где сразу открывается запрос разрешений.
 */
class DeviceConsentViewModel(
    private val runner: HealthConnectSyncRunner,
    private val navigation: Navigation
) : BaseViewModel<DeviceConsentState>(DeviceConsentState) {

    override fun onAction(action: BaseAction) {
        when (action) {
            DeviceConsentAction.AcceptClick -> viewModelScope.launch {
                runner.giveConsent()
                navigation.back()
            }
            DeviceConsentAction.DeclineClick -> viewModelScope.launch { navigation.back() }
        }
    }
}
