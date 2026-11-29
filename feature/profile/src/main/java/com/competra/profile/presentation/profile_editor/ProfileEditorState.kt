package com.competra.profile.presentation.profile_editor

import android.net.Uri
import com.competra.domain.diary.HeartRateProfileValidation
import com.competra.domain.diary.HeartRateZones
import com.competra.domain.models.user.User
import com.competra.ui.BaseState

/**
 * Состояние экрана редактирования профиля.
 *
 * @property user Текущие данные пользователя (оригинальные или редактируемые).
 * @property isLoading Флаг загрузки данных пользователя при входе на экран.
 * @property isSaving Флаг процесса сохранения изменений.
 * @property error Сообщение об ошибке, если что-то пошло не так.
 * @property pendingCropUri Uri выбранного, но ещё не подтверждённого в кроппере фото.
 * Пока не null — поверх экрана показан [com.competra.designsystem.components.ImageCropperDialog],
 * а загрузка на сервер не начата.
 * @property maxHeartRateInput Ввод «ЧСС макс» (пусто — не задана).
 * @property restingHeartRateInput Ввод «ЧСС покоя» (пусто — не задана).
 * @property heartRateError Ошибка проверки ЧСС (диапазон 30–250, покоя < макс).
 */
data class ProfileEditorState(
    val user: User? = null,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val error: String? = null,
    val pendingCropUri: Uri? = null,
    val maxHeartRateInput: String = "",
    val restingHeartRateInput: String = "",
    val heartRateError: String? = null
) : BaseState {

    /** ЧСС макс из ввода; null — пусто или не число. */
    val maxHeartRate: Int? get() = maxHeartRateInput.trim().toIntOrNull()

    /** ЧСС покоя из ввода; null — пусто или не число. */
    val restingHeartRate: Int? get() = restingHeartRateInput.trim().toIntOrNull()

    /** Предпросмотр зон по вводу и дате рождения; null — нет ни ЧСС макс, ни даты рождения. */
    fun previewZones(nowMs: Long = System.currentTimeMillis()): HeartRateZones? {
        val max = maxHeartRate?.takeIf { it in HeartRateProfileValidation.MIN_PROFILE_BPM..HeartRateProfileValidation.MAX_PROFILE_BPM }
        val resting = restingHeartRate?.takeIf { it in HeartRateProfileValidation.MIN_PROFILE_BPM..HeartRateProfileValidation.MAX_PROFILE_BPM }
        return HeartRateZones.from(max, resting, user?.birthDate, nowMs)
    }
}
