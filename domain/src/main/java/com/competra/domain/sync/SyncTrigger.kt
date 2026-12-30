package com.competra.domain.sync

/**
 * Контракт «бесшумной» немедленной попытки синхронизации с сервером.
 *
 * Вызывается из Interactor-слоя сразу после успешной локальной мутации.
 * Реализация должна быть fire-and-forget: исключения не пробрасывает,
 * UI про lifecycle ничего не знает. При неудаче запись остаётся `isSynced=false`,
 * а fallback'ом служит уже существующий `SyncCenterWorker`.
 */
interface SyncTrigger {
    fun requestImmediateSync()

    /**
     * Отправить всё, что накопилось без входа: пока сессии не было, сервер отвечал 401. По умолчанию —
     * то же, что [requestImmediateSync]; реализация приложения добавляет дневник.
     */
    fun requestSyncAfterLogin() = requestImmediateSync()
}
