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

    private companion object {
        const val PREFS_NAME = "diary_view_prefs"
        const val KEY_VIEW_MODE = "view_mode"
    }
}
