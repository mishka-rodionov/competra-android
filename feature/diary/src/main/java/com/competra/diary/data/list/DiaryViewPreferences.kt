package com.competra.diary.data.list

import android.content.Context

/** Вид «Дневника». */
enum class DiaryViewMode { LIST, CALENDAR }

/**
 * Запоминает выбор «Список | Календарь» между запусками. Это настройка интерфейса, не секрет —
 * обычных SharedPreferences достаточно.
 */
class DiaryViewPreferences(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Последний выбранный вид; по умолчанию — список. */
    var viewMode: DiaryViewMode
        get() = prefs.getString(KEY_VIEW_MODE, null)
            ?.let { runCatching { DiaryViewMode.valueOf(it) }.getOrNull() }
            ?: DiaryViewMode.LIST
        set(value) {
            prefs.edit().putString(KEY_VIEW_MODE, value.name).apply()
        }

    /**
     * Серверные id тренировок-стартов, для которых уже показана шторка RPE (этап 3в): шторка — один раз на
     * тренировку, даже если спортсмен её пропустил.
     */
    var promptedRaceWorkouts: Set<Long>
        get() = prefs.getStringSet(KEY_PROMPTED_RACES, emptySet()).orEmpty().mapNotNull { it.toLongOrNull() }.toSet()
        set(value) {
            prefs.edit().putStringSet(KEY_PROMPTED_RACES, value.map { it.toString() }.toSet()).apply()
        }

    private companion object {
        const val PREFS_NAME = "diary_view_prefs"
        const val KEY_VIEW_MODE = "view_mode"
        const val KEY_PROMPTED_RACES = "prompted_race_workouts"
    }
}
