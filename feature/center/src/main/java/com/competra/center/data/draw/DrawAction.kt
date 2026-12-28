package com.competra.center.data.draw

import com.competra.ui.BaseAction

sealed class DrawAction : BaseAction {
    /** Запуск жеребьёвки в одном из режимов. Если она уже проводилась, сначала нужно подтверждение. */
    sealed class Start : DrawAction()

    data object StartDrawOperation : Start()
    data object StartGroupDrawOperation : Start()

    /**
     * Жеребьёвка по дистанциям.
     *
     * @param corridors максимум одновременных стартов в одну стартовую минуту (≥ 1).
     * @param gap минимальный зазор между стартами участников одной дистанции
     *   в числе стартовых интервалов (≥ 1).
     */
    data class StartDistanceDrawOperation(val corridors: Int, val gap: Int) : Start()

    /** Подтвердить повторную жеребьёвку. */
    data object ConfirmRedraw : DrawAction()

    /** Отказаться от повторной жеребьёвки. */
    data object DismissRedraw : DrawAction()
}
