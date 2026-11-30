package com.competra.diary.data.fileimport

import com.competra.domain.diary.fileimport.ImportFormat
import com.competra.domain.diary.fileimport.ImportedWorkout
import com.competra.domain.models.diary.PlannedSession
import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.Workout
import com.competra.ui.BaseAction
import com.competra.ui.BaseState

/** Этап экрана импорта. */
enum class ImportStage {
    /** Файл ещё не выбран. */
    PICK,

    /** Файл читается и разбирается. */
    LOADING,

    /** Экран проверки распознанного. */
    REVIEW,

    /** Файл не удалось импортировать — [WorkoutImportState.error]. */
    ERROR
}

/** Что сделать с тренировкой из файла, у которой нашёлся дубль. */
enum class DuplicateDecision {
    /** «Заменить трек и пульс из файла». */
    REPLACE,

    /** «Сохранить как новую». */
    SAVE_AS_NEW,

    /** «Отмена» — эту тренировку не сохранять. */
    SKIP
}

/**
 * Одна тренировка из файла на экране проверки (мультиспорт FIT даёт несколько).
 *
 * @property draft Разобранный черновик.
 * @property sportType Выбранный вид спорта; `null` — файл его не определил, нужно выбрать.
 * @property rpe RPE 1–10 с экрана проверки.
 * @property planCandidates Невыполненные плановые того же дня и вида спорта — вопрос «Это тренировка по плану?».
 * @property plannedSessionId Выбранная плановая; `null` — «Нет».
 * @property duplicate Найденный дубль в дневнике.
 * @property decision Что делать с дублем.
 */
data class ImportSession(
    val draft: ImportedWorkout,
    val sportType: SportType?,
    val rpe: Int? = null,
    val planCandidates: List<PlannedSession> = emptyList(),
    val plannedSessionId: Long? = null,
    val duplicate: Workout? = null,
    val decision: DuplicateDecision = DuplicateDecision.REPLACE
) {
    /** Тренировка будет сохранена (новой или заменой). */
    val willSave: Boolean get() = sportType != null && (duplicate == null || decision != DuplicateDecision.SKIP)

    /** Сохранение заменит трек и пульс у дубля. */
    val replacesDuplicate: Boolean get() = duplicate != null && decision == DuplicateDecision.REPLACE
}

/**
 * Экран «Импорт из файла» (спека `training-plan-stages-3-4.md`, раздел 6.4).
 *
 * @property fileName Имя файла для заголовка.
 * @property format Формат разобранного файла.
 * @property sessions Тренировки из файла по времени начала.
 * @property error Текст ошибки на этапе [ImportStage.ERROR].
 */
data class WorkoutImportState(
    val stage: ImportStage = ImportStage.PICK,
    val fileName: String? = null,
    val format: ImportFormat? = null,
    val sessions: List<ImportSession> = emptyList(),
    val isSaving: Boolean = false,
    val error: String? = null
) : BaseState {
    /** Есть что сохранить; тренировка мультиспорта без выбранного вида спорта (плавание и т. п.) просто не сохраняется. */
    val canSave: Boolean
        get() = !isSaving && sessions.any { it.willSave }
}

/** Действия экрана импорта. */
sealed class WorkoutImportAction : BaseAction {
    data object Back : WorkoutImportAction()

    /** Выбран файл ([uri] — `content://…`). */
    data class FilePicked(val uri: String) : WorkoutImportAction()

    data class SelectSport(val index: Int, val sportType: SportType) : WorkoutImportAction()
    data class SetRpe(val index: Int, val rpe: Int?) : WorkoutImportAction()

    /** Ответ на «Это тренировка по плану?»: плановая или `null` — «Нет». */
    data class SelectPlan(val index: Int, val plannedSessionId: Long?) : WorkoutImportAction()
    data class SetDecision(val index: Int, val decision: DuplicateDecision) : WorkoutImportAction()

    /** Сохранить всё, что отмечено. */
    data object Save : WorkoutImportAction()

    /** Одна тренировка с дублем: кнопка решения сразу сохраняет («Заменить…» / «Сохранить как новую»). */
    data class SaveWithDecision(val decision: DuplicateDecision) : WorkoutImportAction()
}
