package com.competra.diary.presentation.fileimport

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.viewModelScope
import com.competra.analytics.AnalyticsEvent
import com.competra.analytics.AnalyticsTracker
import com.competra.data.navigation.DiaryNavigation
import com.competra.data.navigation.Navigation
import com.competra.diary.data.fileimport.DuplicateDecision
import com.competra.diary.data.fileimport.ImportSession
import com.competra.diary.data.fileimport.ImportStage
import com.competra.diary.data.fileimport.WorkoutImportAction
import com.competra.diary.data.fileimport.WorkoutImportState
import com.competra.diary.data.interactors.PlannedSessionInteractor
import com.competra.diary.data.interactors.WorkoutInteractor
import com.competra.domain.diary.fileimport.ImportFailure
import com.competra.domain.diary.fileimport.ImportFormat
import com.competra.domain.diary.fileimport.ImportedWorkout
import com.competra.domain.diary.fileimport.WorkoutFileImporter
import com.competra.domain.diary.fileimport.WorkoutImportDuplicates
import com.competra.domain.diary.fileimport.WorkoutImportResult
import com.competra.domain.diary.fileimport.replaceInto
import com.competra.domain.diary.fileimport.toNewWorkout
import com.competra.domain.diary.plan.planPromptCandidates
import com.competra.domain.models.diary.PlannedSession
import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.Workout
import com.competra.domain.models.diary.WorkoutStatus
import com.competra.ui.BaseAction
import com.competra.ui.viewmodel.BaseViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZoneId

/**
 * «Импорт из файла»: читает FIT / GPX / TCX (выбранный на экране или из «Открыть с помощью Competra»), разбирает
 * его на телефоне ([WorkoutFileImporter]) и показывает экран проверки: что распознано, вид спорта, «Это тренировка
 * по плану?», RPE и дубль с выбором «Заменить трек и пульс из файла / Сохранить как новую / Отмена».
 */
class WorkoutImportViewModel(
    private val interactor: WorkoutInteractor,
    private val planInteractor: PlannedSessionInteractor,
    private val navigation: Navigation,
    private val analytics: AnalyticsTracker,
    private val context: Context
) : BaseViewModel<WorkoutImportState>(WorkoutImportState()) {

    private var loadedUri: String? = null
    private var plans: List<PlannedSession> = emptyList()
    private var workouts: List<Workout> = emptyList()

    /** Открыт с файлом из другого приложения — разбирает его один раз. */
    fun load(uri: String?) {
        if (uri != null && uri != loadedUri) readFile(uri)
    }

    override fun onAction(action: BaseAction) {
        when (action) {
            WorkoutImportAction.Back -> viewModelScope.launch { navigation.back() }
            is WorkoutImportAction.FilePicked -> readFile(action.uri)
            is WorkoutImportAction.SelectSport -> updateSession(action.index) { withSport(action.sportType) }
            is WorkoutImportAction.SetRpe -> updateSession(action.index) { copy(rpe = action.rpe) }
            is WorkoutImportAction.SelectPlan -> updateSession(
                action.index
            ) { copy(plannedSessionId = action.plannedSessionId) }
            is WorkoutImportAction.SetDecision -> updateSession(action.index) { copy(decision = action.decision) }
            WorkoutImportAction.Save -> save(stateValue.sessions)
            is WorkoutImportAction.SaveWithDecision -> save(
                stateValue.sessions.map { it.copy(decision = action.decision) }
            )
        }
    }

    private fun updateSession(index: Int, change: ImportSession.() -> ImportSession) = updateState {
        copy(sessions = sessions.mapIndexed { i, session -> if (i == index) session.change() else session })
    }

    private fun readFile(uri: String) {
        loadedUri = uri
        updateState { WorkoutImportState(stage = ImportStage.LOADING) }
        viewModelScope.launch(Dispatchers.IO) {
            val parsed = Uri.parse(uri)
            val name = displayName(parsed)
            val bytes = runCatching { readBytes(parsed) }.getOrElse { error ->
                updateState {
                    WorkoutImportState(
                        stage = ImportStage.ERROR,
                        fileName = name,
                        error = if (error is FileTooLargeException) "Файл слишком большой — больше 64 МБ" else "Не удалось открыть файл"
                    )
                }
                return@launch
            }
            val result = withContext(Dispatchers.Default) { WorkoutFileImporter.parse(bytes) }
            when (result) {
                is WorkoutImportResult.Failure -> updateState {
                    WorkoutImportState(stage = ImportStage.ERROR, fileName = name, error = result.reason.message())
                }
                is WorkoutImportResult.Success -> {
                    plans = planInteractor.getActive()
                    workouts = interactor.getWorkoutsLight().getOrNull().orEmpty()
                    val sessions = result.workouts.map { draft -> ImportSession(
                        draft = draft,
                        sportType = null
                    ).withSport(draft.sportType) }
                    updateState { WorkoutImportState(
                        stage = ImportStage.REVIEW,
                        fileName = name,
                        format = result.format,
                        sessions = sessions
                    ) }
                }
            }
        }
    }

    /** Вид спорта меняет и дубль, и кандидатов плана: оба ищутся по виду спорта. */
    private fun ImportSession.withSport(sport: SportType?): ImportSession {
        if (sport == null) return copy(
                sportType = null,
                duplicate = null,
                planCandidates = emptyList(),
                plannedSessionId = null
            )
        val duplicate = WorkoutImportDuplicates.find(draft, sport, workouts)
        val stub = Workout(sportType = sport, status = WorkoutStatus.COMPLETED, startedAt = draft.startedAt)
        val candidates = planPromptCandidates(stub, plans, workouts, ZoneId.systemDefault())
        return copy(
            sportType = sport,
            duplicate = duplicate,
            planCandidates = candidates,
            plannedSessionId = plannedSessionId?.takeIf { id -> candidates.any { it.id == id } }
        )
    }

    private fun save(sessions: List<ImportSession>) {
        val format = stateValue.format ?: return
        if (stateValue.isSaving) return
        updateState { copy(isSaving = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val savedIds = mutableListOf<Long>()
            for (session in sessions) {
                if (!session.willSave) continue
                saveSession(session, format)?.let { savedIds += it }
            }
            updateState { copy(isSaving = false) }
            val single = savedIds.singleOrNull()
            if (single != null) {
                val detail = DiaryNavigation.WorkoutDetailRoute(single)
                detail.navOptionsBuilder = { popUpTo<DiaryNavigation.WorkoutImportRoute> { inclusive = true } }
                navigation.navigate(detail)
            } else {
                navigation.back()
            }
        }
    }

    /** Сохраняет одну тренировку; возвращает её локальный id. */
    private suspend fun saveSession(session: ImportSession, format: ImportFormat): Long? {
        val sport = session.sportType ?: return null
        val plan = session.plannedSessionId?.let { id -> session.planCandidates.firstOrNull { it.id == id } }
        val duplicate = session.duplicate
        val savedId: Long
        val linkedPlan: Boolean
        val rpeSet: Boolean
        if (duplicate != null && session.decision == DuplicateDecision.REPLACE) {
            val existing = interactor.getWorkoutById(duplicate.id).getOrNull() ?: return null
            val merged = session.draft.replaceInto(existing, session.rpe, plan?.id, plan?.workoutType)
            interactor.updateWorkout(merged).getOrNull() ?: return null
            savedId = existing.workout.id
            linkedPlan = existing.workout.plannedSessionId == null && plan != null
            rpeSet = existing.workout.rpe == null && session.rpe != null
        } else {
            val created = session.draft.toNewWorkout(sport, session.rpe, plan?.id, plan?.workoutType)
            savedId = interactor.saveWorkout(created).getOrNull()?.workout?.id ?: return null
            linkedPlan = plan != null
            rpeSet = session.rpe != null
        }
        // Одна плановая — не больше одной тренировки: ссылка переносится с другой, если была.
        if (linkedPlan && plan != null) {
            interactor.linkToPlan(savedId, plan.id, plan.workoutType)
            analytics.trackEvent(AnalyticsEvent.DiaryWorkoutLinkedToPlan(AnalyticsEvent.DiaryPlanLinkSource.IMPORT))
        }
        if (rpeSet) session.rpe?.let { analytics.trackEvent(
                AnalyticsEvent.DiaryWorkoutRpeSet(it, AnalyticsEvent.DiaryRpeSource.IMPORT)
            ) }
        analytics.trackEvent(
            AnalyticsEvent.DiaryWorkoutImported(
                format = AnalyticsEvent.DiaryImportFormat.valueOf(format.name),
                sourceApp = session.draft.analyticsSourceApp(),
                isDuplicateReplace = session.replacesDuplicate,
                hasHeartRate = session.draft.hasHeartRate
            )
        )
        return savedId
    }

    private fun ImportedWorkout.analyticsSourceApp(): AnalyticsEvent.DiaryImportSourceApp? =
        sourceApp?.let { app -> AnalyticsEvent.DiaryImportSourceApp.entries.firstOrNull { it.name.equals(app, ignoreCase = true) } }
            ?: sourceApp?.let { AnalyticsEvent.DiaryImportSourceApp.OTHER }

    private fun displayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment

    private fun readBytes(uri: Uri): ByteArray {
        val input = context.contentResolver.openInputStream(uri) ?: error("no stream")
        return input.use { stream ->
            val buffer = java.io.ByteArrayOutputStream()
            val chunk = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val read = stream.read(chunk)
                if (read < 0) break
                total += read
                if (total > MAX_READ_BYTES) throw FileTooLargeException()
                buffer.write(chunk, 0, read)
            }
            buffer.toByteArray()
        }
    }

    private class FileTooLargeException : RuntimeException()

    private companion object {
        /** Предел чтения: файл до 20 МБ разбирается как есть, больше — прореживается; совсем огромный — отказ. */
        const val MAX_READ_BYTES = 64L * 1024 * 1024
    }
}

/** Текст ошибки разбора для экрана. */
internal fun ImportFailure.message(): String = when (this) {
    ImportFailure.UNSUPPORTED_FORMAT -> "Это не файл тренировки. Поддерживаются FIT, GPX и TCX"
    ImportFailure.CORRUPTED -> "Файл повреждён — тренировку прочитать не удалось"
    ImportFailure.NO_TIME -> "В файле нет времени — похоже, это маршрут, а не тренировка"
    ImportFailure.NO_ACTIVITY -> "В файле нет тренировки"
}
