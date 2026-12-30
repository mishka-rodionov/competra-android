package com.competra.data.navigation

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Куда вернуться после входа, см. [LoginNavigator]. */
class LoginNavigatorTest {

    private val pending = PendingTabNavigationRepository()
    private val navigator = LoginNavigator(NavigationImpl(), pending)

    private fun openLoginFrom(tab: String) = runBlocking { navigator.openLogin(tab) }

    @Test
    fun `экран входа открывается во вкладке профиля`() {
        openLoginFrom(TabRoutes.CENTER)

        assertEquals(TabRoutes.PROFILE, pending.pending.value?.tabRoute)
        assertEquals(ProfileNavigation.AuthRoute, pending.pending.value?.route)
    }

    @Test
    fun `вкладка для возврата отдаётся один раз`() {
        openLoginFrom(TabRoutes.CENTER)

        assertEquals(TabRoutes.CENTER, navigator.consumeReturnTab())
        assertNull(navigator.consumeReturnTab())
    }

    @Test
    fun `из профиля возвращаться некуда`() {
        openLoginFrom(TabRoutes.PROFILE)

        assertNull(navigator.consumeReturnTab())
    }

    @Test
    fun `вход, начатый заново из профиля, забывает прежнюю вкладку`() {
        openLoginFrom(TabRoutes.CENTER)
        navigator.forgetReturnTab()

        assertNull(navigator.consumeReturnTab())
    }
}
