package com.competra.diary.data

import com.competra.diary.data.editor.WorkoutEditorState
import com.competra.diary.data.plan.PlannedSessionEditorState
import com.competra.diary.data.season.BlockEditorState
import com.competra.diary.presentation.common.ZoneSharePreset
import com.competra.domain.models.diary.SportType
import com.competra.domain.models.diary.WorkoutType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Когда редакторы дневника предупреждают о потере правок — `hasUnsavedChanges`. */
class EditorUnsavedChangesTest {

    private val workout = WorkoutEditorState(dateMillis = 1_000L).let { it.copy(savedForm = it.formFields) }
    private val planned = PlannedSessionEditorState().let { it.copy(savedForm = it.formFields) }
    private val block = BlockEditorState().let { it.copy(savedForm = it.formFields) }

    @Test
    fun `пока форма не загружена, предупреждать не о чем`() {
        assertFalse(WorkoutEditorState(notes = "x").hasUnsavedChanges)
        assertFalse(PlannedSessionEditorState(title = "x").hasUnsavedChanges)
        assertFalse(BlockEditorState(title = "x").hasUnsavedChanges)
    }

    @Test
    fun `тренировка - правка, возврат значения и сохранение`() {
        assertFalse(workout.hasUnsavedChanges)
        assertFalse(workout.copy(isSaving = true, manualZonesError = "ошибка").hasUnsavedChanges)
        val edited = workout.copy(sportType = SportType.CYCLING, rpe = 5)
        assertTrue(edited.hasUnsavedChanges)
        assertFalse(edited.copy(sportType = workout.sportType, rpe = null).hasUnsavedChanges)
        assertFalse(edited.copy(isSaved = true).hasUnsavedChanges)
    }

    @Test
    fun `плановая тренировка - правка и служебные поля`() {
        assertFalse(planned.copy(error = "ошибка", isDeleteDialogVisible = true).hasUnsavedChanges)
        assertTrue(planned.copy(workoutType = WorkoutType.LONG).hasUnsavedChanges)
        assertTrue(planned.copy(date = planned.date.plusDays(1)).hasUnsavedChanges)
    }

    @Test
    fun `блок - доли зон важны только в своём распределении`() {
        assertTrue(block.copy(weeksCount = 3).hasUnsavedChanges)
        assertFalse(block.copy(customZones = listOf("80", "10", "5", "5", "0")).hasUnsavedChanges)
        assertTrue(block.copy(zonePreset = ZoneSharePreset.CUSTOM).hasUnsavedChanges)
    }
}
