package com.competra.profile.presentation.auth_code

import androidx.lifecycle.viewModelScope
import com.competra.analytics.AnalyticsEvent
import com.competra.analytics.AnalyticsTracker
import com.competra.data.navigation.LoginNavigator
import com.competra.data.navigation.Navigation
import com.competra.data.navigation.PendingRegistrationRepository
import com.competra.data.navigation.ProfileNavigation
import com.competra.data.navigation.TabRoutes
import com.competra.domain.models.toNetworkErrorEvent
import com.competra.domain.repository.NetworkErrorRepository
import com.competra.profile.data.toAuthFailureReason
import com.competra.profile.data.auth.AuthAction
import com.competra.profile.data.auth.OtpState
import com.competra.profile.data.interactors.AuthInteractor
import com.competra.ui.BaseAction
import com.competra.ui.viewmodel.BaseViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AuthCodeViewModel(
    private val authInteractor: AuthInteractor,
    private val navigation: Navigation,
    private val pendingRegistrationRepository: PendingRegistrationRepository,
    private val loginNavigator: LoginNavigator,
    private val networkErrorRepository: NetworkErrorRepository,
    private val analytics: AnalyticsTracker,
) : BaseViewModel<OtpState>(OtpState()) {

    private var email = ""

    override fun onAction(action: BaseAction) {
        when (action) {
            is AuthAction.AuthCodeEntered -> sendAuthCode(action.code)
            else -> {}
        }
    }

    fun initialize(userEmail: String) {
        email = userEmail
    }

    fun sendAuthCode(code: String) {
        if (stateValue.isLoading) return

        analytics.trackEvent(AnalyticsEvent.AuthCodeSubmitted)
        updateState { copy(isLoading = true) }
        viewModelScope.launch(Dispatchers.IO) {
            authInteractor.authorize(email = email, code = code).onSuccess {
                updateState { copy(isLoading = false) }
                analytics.trackEvent(AnalyticsEvent.AuthLoginSuccess)
                leaveLogin()
            }.onFailure {
                updateState { copy(isLoading = false) }
                analytics.trackEvent(AnalyticsEvent.AuthLoginFailed(it.toAuthFailureReason()))
                handleFailure(it)
            }
        }
    }

    /**
     * Закрывает экраны входа и ведёт туда, где вход понадобился: к отложенной регистрации, на вкладку,
     * с которой его открыли, или в профиль.
     */
    private suspend fun leaveLogin() {
        val returnTab = loginNavigator.consumeReturnTab()
        navigation.navigate(
            ProfileNavigation.MainProfileRoute.apply {
                navOptionsBuilder = { popUpTo<ProfileNavigation.MainProfileRoute> { inclusive = true } }
            }
        )
        val targetTab = if (pendingRegistrationRepository.pending.value != null) TabRoutes.EVENTS else returnTab
        targetTab?.let { navigation.switchTab(it) }
    }

    private fun handleFailure(throwable: Throwable) {
        viewModelScope.launch {
            networkErrorRepository.emit(throwable.toNetworkErrorEvent())
        }
    }

}
