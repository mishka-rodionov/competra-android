package com.competra.domain.diary.healthconnect

import com.competra.domain.models.diary.SportType

/**
 * Вид спорта и приложение-источник записи Health Connect (спека `watch-sync.md`, разделы 5.3 и 5.4).
 *
 * Ключи видов — имена констант `ExerciseSessionRecord.EXERCISE_TYPE_…` в нижнем регистре без префикса (`running`,
 * `biking_stationary`); перевод констант в ключи — `:data:healthconnect`, чтобы `:domain` не зависел от Android.
 */
object HealthConnectMapping {

    /** Приложения производителей: пакет → название и ключ для аналитики. */
    val KNOWN_APPS: Map<String, Pair<String, String>> = mapOf(
        "com.garmin.android.apps.connectmobile" to ("Garmin Connect" to "garmin"),
        "fi.polar.polarflow" to ("Polar Flow" to "polar"),
        "com.sec.android.app.shealth" to ("Samsung Health" to "samsung")
    )

    private val RUNNING = setOf("running", "running_treadmill")
    private val CYCLING = setOf("biking", "biking_stationary")
    private val SKIING = setOf("skiing")
    private val STRENGTH =
        setOf("strength_training", "weightlifting", "calisthenics", "high_intensity_interval_training")
    private val WALKING_HIKING = setOf("walking", "hiking")

    /** Названия сессий «зал / сила» у Polar (раздел 13.2) — `STRENGTH`, хотя вид общий. */
    private val STRENGTH_TITLES = setOf("спорт в зале", "силовая тренировка", "strength training")

    /** Подписи видов, которые не сопоставились, — для заметки у `OTHER` («Плавание»). */
    private val TYPE_LABELS: Map<String, String> = mapOf(
        "swimming_pool" to "Плавание (бассейн)",
        "swimming_open_water" to "Плавание (открытая вода)",
        "yoga" to "Йога",
        "pilates" to "Пилатес",
        "rowing" to "Гребля",
        "rowing_machine" to "Гребной тренажёр",
        "elliptical" to "Эллипс",
        "stair_climbing" to "Подъём по лестнице",
        "stair_climbing_machine" to "Степпер",
        "snowboarding" to "Сноуборд",
        "snowshoeing" to "Снегоступы",
        "ice_skating" to "Коньки",
        "roller_skating" to "Ролики",
        "paddling" to "Гребля на байдарке",
        "rock_climbing" to "Скалолазание",
        "stretching" to "Растяжка",
        "dancing" to "Танцы",
        "football_american" to "Американский футбол",
        "football_australian" to "Австралийский футбол",
        "soccer" to "Футбол",
        "basketball" to "Баскетбол",
        "volleyball" to "Волейбол",
        "tennis" to "Теннис",
        "badminton" to "Бадминтон",
        "table_tennis" to "Настольный теннис",
        "martial_arts" to "Единоборства",
        "boxing" to "Бокс",
        "golf" to "Гольф",
        "other_workout" to "Тренировка",
        "exercise_class" to "Групповое занятие",
        "boot_camp" to "Буткемп",
        "wheelchair" to "Коляска",
        "skating" to "Коньки",
        "sailing" to "Парусный спорт",
        "surfing" to "Сёрфинг",
        "water_polo" to "Водное поло",
        "scuba_diving" to "Дайвинг",
        "paragliding" to "Парапланеризм",
        "frisbee_disc" to "Фрисби",
        "guided_breathing" to "Дыхательная практика"
    )

    /**
     * Вид спорта дневника. Название сессии важнее вида: Polar пишет ориентирование видом «Бег» с именем профиля
     * («Спортивное ориентирование» / «Orienteering»), а зал — общим видом с именем «Спорт в зале». Незнакомое —
     * [SportType.OTHER] (решение 2 раздела 12).
     */
    fun sportType(exerciseType: String, title: String?): SportType {
        val name = title?.trim()?.lowercase().orEmpty()
        if ("ориентир" in name || "orienteering" in name) return SportType.ORIENTEERING
        if (name in STRENGTH_TITLES) return SportType.STRENGTH
        return when (exerciseType) {
            in RUNNING -> SportType.RUNNING
            in CYCLING -> SportType.CYCLING
            in SKIING -> SportType.SKIING
            in STRENGTH -> SportType.STRENGTH
            in WALKING_HIKING -> SportType.WALKING_HIKING
            else -> SportType.OTHER
        }
    }

    /** Как показать вид у источника человеку: подпись из словаря или ключ без подчёркиваний. */
    fun typeLabel(exerciseType: String): String =
        TYPE_LABELS[exerciseType] ?: exerciseType.replace('_', ' ').replaceFirstChar { it.uppercase() }

    /** Название приложения-источника: известное, иначе из системы, иначе пакет. */
    fun appName(packageName: String, systemLabel: String?): String =
        KNOWN_APPS[packageName]?.first ?: systemLabel?.trim()?.takeIf { it.isNotEmpty() } ?: packageName

    /** Ключ приложения для аналитики: `garmin` / `polar` / `samsung` / `other`. */
    fun appKey(packageName: String): String = KNOWN_APPS[packageName]?.second ?: "other"

    /**
     * Короткая подпись источника рядом с видом спорта в списке: «Garmin», «Polar», «Samsung Health»; другое — как
     * записано.
     */
    fun shortAppName(sourceApp: String): String = when (sourceApp) {
        "Garmin Connect" -> "Garmin"
        "Polar Flow" -> "Polar"
        else -> sourceApp
    }
}
