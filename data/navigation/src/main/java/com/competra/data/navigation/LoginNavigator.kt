package com.competra.data.navigation

/**
 * Вход в аккаунт с любой вкладки. Экран входа живёт в NavHost вкладки «Профиль», поэтому переход
 * отложенный — вместе со сменой вкладки (см. [PendingTabNavigationRepository]). После входа пользователь
 * возвращается туда, откуда пришёл.
 */
class LoginNavigator(
    private val navigation: Navigation,
    private val pendingTabNavigationRepository: PendingTabNavigationRepository
) {

    private var returnTab: String? = null

    /**
     * Открывает экран входа.
     *
     * @param fromTab Вкладка, на которую вернуться после входа (см. [TabRoutes]).
     */
    suspend fun openLogin(fromTab: String) {
        returnTab = fromTab.takeIf { it != TabRoutes.PROFILE }
        val route = ProfileNavigation.AuthRoute.apply { navOptionsBuilder = { launchSingleTop = true } }
        pendingTabNavigationRepository.set(TabRoutes.PROFILE, route)
        navigation.switchTab(TabRoutes.PROFILE)
    }

    /** Пользователь начал вход из самого профиля — возвращать его никуда не нужно. */
    fun forgetReturnTab() {
        returnTab = null
    }

    /** Вкладка для возврата; второй раз не отдаётся. null — остаться в профиле. */
    fun consumeReturnTab(): String? = returnTab.also { returnTab = null }
}
