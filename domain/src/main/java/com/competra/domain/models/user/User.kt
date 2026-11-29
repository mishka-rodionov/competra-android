package com.competra.domain.models.user

import com.competra.domain.models.CropRect
import com.competra.domain.models.Gender
import com.competra.domain.models.Qualification
import java.util.Date

/**
 * Представляет модель данных пользователя в системе.
 *
 * @property id Уникальный идентификатор пользователя.
 * @property firstName Имя пользователя.
 * @property lastName Фамилия пользователя.
 * @property middleName Отчество пользователя (может отсутствовать).
 * @property birthDate Дата рождения пользователя (в миллисекундах).
 * @property gender Пол пользователя.
 * @property photo Ссылка на фотографию профиля пользователя.
 * @property phoneNumber Номер телефона пользователя.
 * @property email Адрес электронной почты пользователя.
 * @property qualification Список спортивных квалификаций пользователя.
 * @property avatarCropRect Область кропа аватара, выбранная пользователем (оригинал на сервере не изменяется).
 * @property maxHeartRate ЧСС макс, уд/мин — для пульсовых зон; null — не задана (оценка по возрасту).
 * @property restingHeartRate ЧСС покоя, уд/мин; null — зоны в процентах от ЧСС макс.
 */
data class User(
    val id: String,
    val firstName: String,
    val lastName: String,
    val middleName: String?,
    val birthDate: Long,
    val gender: Gender,
    val avatarUrl: String,
    val phoneNumber: String?,
    val email: String,
    val qualification: List<Qualification>,
    val avatarCropRect: CropRect? = null,
    val maxHeartRate: Int? = null,
    val restingHeartRate: Int? = null
)
