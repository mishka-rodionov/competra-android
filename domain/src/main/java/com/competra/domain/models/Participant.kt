package com.competra.domain.models

/**
 * Участник соревнования — общее ядро для всех видов спорта.
 *
 * Здесь только то, что имеет смысл в любом виде спорта. Специфичные поля (например, чип в
 * ориентировании) — в реализациях. Код, которому специфика не нужна (старт, протокол, финиш по
 * номерам), должен принимать [Participant], а не конкретную реализацию.
 *
 * @property id Уникальный идентификатор записи участника соревнования.
 * @property userId Идентификатор пользователя в системе; пустая строка — участник без аккаунта.
 * @property competitionId Идентификатор соревнования.
 * @property firstName Имя.
 * @property lastName Фамилия.
 * @property groupId Локальный идентификатор группы.
 * @property groupName Название группы.
 * @property commandName Команда или клуб — подпись для протокола; может быть пустой.
 * @property startNumber Стартовый номер; пустая строка — не назначен.
 * @property startTime Время старта (Unix ms); 0 — не назначено.
 * @property comment Дополнительный комментарий.
 * @property isOutOfCompetition Участник вне конкурса (ВК): результат показывается в протоколе,
 * но не получает места и не идёт в командный зачёт и рейтинг.
 */
interface Participant {
    val id: String
    val userId: String
    val competitionId: String
    val firstName: String
    val lastName: String
    val groupId: Long
    val groupName: String
    val commandName: String
    val startNumber: String
    val startTime: Long
    val comment: String
    val isOutOfCompetition: Boolean
}
